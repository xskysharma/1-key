use std::collections::HashMap;

use onekey_layout::{KeyGeometry, KeyRole, Point2D};
use serde::{Deserialize, Serialize};

use crate::resample::{
    detect_inflection_points, dist, normalize_shape, path_length, resample_path, SwipePoint,
    RESAMPLE_POINTS,
};

/// Ranked word candidate decoded from a continuous glide/swipe path.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct SwipeCandidate {
    pub word: String,
    pub score: f32,
    pub location_cost: f32,
    pub shape_cost: f32,
}

/// High-speed Word Flow / Gboard-style hybrid Shape + Location + DTW + Language-Prior swipe decoder.
pub struct SwipeDecoder {
    key_centers: HashMap<char, Point2D>,
    avg_key_width: f32,
}

impl SwipeDecoder {
    /// Builds a decoder indexed to the current live keyboard key geometry (works for Standard, Split, Arc, Passport!).
    pub fn from_keys(keys: &[KeyGeometry]) -> Self {
        let mut key_centers = HashMap::new();
        let mut w_sum = 0.0f32;
        let mut count = 0usize;

        for k in keys {
            if k.role == KeyRole::Letter {
                if let Some(ch) = k.label.chars().next() {
                    key_centers.insert(ch.to_lowercase().next().unwrap_or(ch), k.rect.center());
                    w_sum += k.rect.width;
                    count += 1;
                }
            }
        }

        let avg_key_width = if count > 0 {
            (w_sum / count as f32).max(24.0)
        } else {
            36.0
        };

        Self {
            key_centers,
            avg_key_width,
        }
    }

    /// Generates the ideal geometric polyline for a word on the current key layout.
    fn ideal_word_path(&self, word: &str) -> Option<Vec<Point2D>> {
        let mut pts = Vec::with_capacity(word.len());
        let mut last_ch = '\0';
        for ch in word.chars() {
            let lc = ch.to_lowercase().next().unwrap_or(ch);
            if lc == '\'' || lc == '-' {
                continue;
            }
            // Collapse consecutive double letters (e.g., "ll" -> single anchor on 'l')
            if lc == last_ch {
                continue;
            }
            last_ch = lc;
            let center = *self.key_centers.get(&lc)?;
            pts.push(center);
        }
        if pts.is_empty() {
            None
        } else {
            Some(pts)
        }
    }

    /// Returns characters whose key centers lie within `radius` of a touch coordinate.
    fn nearby_chars(&self, p: Point2D, radius: f32) -> Vec<(char, f32)> {
        let mut list: Vec<(char, f32)> = self
            .key_centers
            .iter()
            .filter_map(|(&ch, &c)| {
                let d = dist(p, c);
                if d <= radius {
                    Some((ch, d))
                } else {
                    None
                }
            })
            .collect();
        list.sort_by(|a, b| a.1.partial_cmp(&b.1).unwrap_or(std::cmp::Ordering::Equal));
        list
    }

    /// Decodes a user glide gesture against `(word, log_freq_prior)` dictionary entries.
    pub fn decode<'a, I>(
        &self,
        trace: &[SwipePoint],
        lexicon: I,
        max_results: usize,
    ) -> Vec<SwipeCandidate>
    where
        I: IntoIterator<Item = (&'a str, f32)>,
    {
        if trace.len() < 3 || self.key_centers.is_empty() {
            return Vec::new();
        }

        let raw_pts: Vec<Point2D> = trace.iter().map(|s| s.as_point()).collect();
        let trace_len = path_length(&raw_pts);
        if trace_len < self.avg_key_width * 0.45 {
            // Too short to be a swipe — treat as a tap
            return Vec::new();
        }

        let start_pt = raw_pts[0];
        let end_pt = *raw_pts.last().unwrap();

        let search_radius = self.avg_key_width * 1.65;
        let start_neighbors = self.nearby_chars(start_pt, search_radius);
        let end_neighbors = self.nearby_chars(end_pt, search_radius);
        if start_neighbors.is_empty() || end_neighbors.is_empty() {
            return Vec::new();
        }

        let start_set: Vec<char> = start_neighbors.iter().take(5).map(|x| x.0).collect();
        let end_set: Vec<char> = end_neighbors.iter().take(5).map(|x| x.0).collect();

        let resampled_user = resample_path(&raw_pts, RESAMPLE_POINTS);
        let norm_user = normalize_shape(&resampled_user);
        let inflections = detect_inflection_points(&resampled_user, 138.0);

        let mut results: Vec<SwipeCandidate> = Vec::with_capacity(64);

        for (word, freq_prior) in lexicon {
            if word.len() < 2 {
                continue;
            }
            let mut chars = word.chars().filter(|c| c.is_alphabetic());
            let first = match chars.next() {
                Some(c) => c.to_lowercase().next().unwrap_or(c),
                None => continue,
            };
            let last = chars
                .last()
                .map(|c| c.to_lowercase().next().unwrap_or(c))
                .unwrap_or(first);

            // Stage 1: Ultra-fast start/end neighborhood pruning
            if !start_set.contains(&first) || !end_set.contains(&last) {
                continue;
            }

            let Some(ideal_raw) = self.ideal_word_path(word) else {
                continue;
            };
            let ideal_len = path_length(&ideal_raw);
            // Length sanity prune
            if ideal_len > 1.0 && (trace_len < ideal_len * 0.42 || trace_len > ideal_len * 2.45) {
                continue;
            }

            // Stage 2: Exact endpoint proximity cost
            let d_start = dist(start_pt, ideal_raw[0]) / self.avg_key_width;
            let d_end = dist(end_pt, *ideal_raw.last().unwrap()) / self.avg_key_width;

            // Stage 3: Resampled location distance (absolute coordinate channel)
            let resampled_ideal = resample_path(&ideal_raw, RESAMPLE_POINTS);
            let mut loc_sum = 0.0f32;
            for i in 0..RESAMPLE_POINTS {
                loc_sum += dist(resampled_user[i], resampled_ideal[i]);
            }
            let loc_cost = (loc_sum / RESAMPLE_POINTS as f32) / self.avg_key_width;

            // Stage 4: Scale/translation-invariant shape channel (handles sloppy shifted swipes!)
            let norm_ideal = normalize_shape(&resampled_ideal);
            let mut shape_sum = 0.0f32;
            for i in 0..RESAMPLE_POINTS {
                shape_sum += dist(norm_user[i], norm_ideal[i]);
            }
            let shape_cost = shape_sum / RESAMPLE_POINTS as f32;

            // Stage 5: Inflection coverage bonus — check how closely user's corners hit interior letters
            let mut anchor_penalty = 0.0f32;
            if ideal_raw.len() >= 3 && !inflections.is_empty() {
                for key_pt in &ideal_raw[1..(ideal_raw.len() - 1)] {
                    let min_d = resampled_user
                        .iter()
                        .map(|u| dist(*u, *key_pt))
                        .fold(f32::INFINITY, f32::min);
                    anchor_penalty += (min_d / self.avg_key_width).min(2.5);
                }
                anchor_penalty /= (ideal_raw.len() - 2) as f32;
            }

            // Stage 6: Bayesian fusion of geometric likelihood + language frequency prior
            let total_cost = 0.42 * loc_cost
                + 0.24 * shape_cost
                + 0.22 * anchor_penalty
                + 0.12 * (d_start + d_end) * 0.5;

            if total_cost > 2.35 {
                continue;
            }

            // Higher score = better match
            let score = (-total_cost * 3.8) + (freq_prior * 0.42);
            results.push(SwipeCandidate {
                word: word.to_string(),
                score,
                location_cost: loc_cost,
                shape_cost,
            });
        }

        results.sort_by(|a, b| b.score.partial_cmp(&a.score).unwrap_or(std::cmp::Ordering::Equal));
        results.truncate(max_results);
        results
    }
}
