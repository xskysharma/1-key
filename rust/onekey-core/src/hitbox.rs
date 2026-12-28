use std::collections::HashMap;

use onekey_layout::{KeyGeometry, KeyRole, Point2D};

/// Microsoft Lumia / Windows Phone 8.1-inspired Bayesian Dynamic Invisible Hitbox Engine!
///
/// Visual key rects stay razor-sharp and crisp, while invisible hit probabilities expand
/// dynamically around high-probability next letters AND adapt to each human's subtle thumb
/// landing bias (stored 100% locally, never transmitted, suspended in Incognito Mode).
#[derive(Debug, Clone, Default)]
pub struct AdaptiveHitboxSolver {
    /// Per-key learned thumb landing offset (EMA dx, dy in dp).
    personal_offsets: HashMap<String, (f32, f32, u32)>,
}

/// Resolution result indicating which key won and whether Bayesian adaptation rescued a border near-miss.
#[derive(Debug, Clone)]
pub struct HitResolution<'a> {
    pub key: &'a KeyGeometry,
    pub rescued_near_miss: bool,
}

impl AdaptiveHitboxSolver {
    /// Resolves a touch coordinate `(x, y)` in dp against the active `KeyGeometry` list,
    /// combining geometric distance, personal thumb offset calibration, and next-char language probability.
    pub fn resolve_touch<'a>(
        &self,
        touch: Point2D,
        keys: &'a [KeyGeometry],
        next_char_probs: &HashMap<char, f32>,
        adaptive_enabled: bool,
    ) -> Option<HitResolution<'a>> {
        if keys.is_empty() {
            return None;
        }

        // First find pure geometric winner (strictly contains OR nearest rect center)
        let visual_hit = keys
            .iter()
            .find(|k| k.rect.contains(touch.x, touch.y))
            .or_else(|| nearest_key(touch, keys));

        // Non-letter controls (Shift, Backspace, Enter, Layer, Space, Spine, Rail) NEVER get hijacked by letters.
        // Additionally, protect Spacebar top border (2.5dp cushion) so rapid thumbs tapping the top rim
        // of the spacebar don't accidentally drop 'v'/'b'/'n' into the middle of sentences!
        if let Some(space_key) = keys.iter().find(|k| {
            k.role == KeyRole::Space
                && touch.x >= k.rect.x
                && touch.x <= k.rect.x + k.rect.width
                && touch.y >= (k.rect.y - 2.5)
                && touch.y <= k.rect.y + k.rect.height + 6.0
        }) {
            if visual_hit.map(|v| v.role != KeyRole::Letter || touch.y >= space_key.rect.y - 2.2).unwrap_or(true) {
                return Some(HitResolution {
                    key: space_key,
                    rescued_near_miss: visual_hit.map(|v| v.id != space_key.id).unwrap_or(false),
                });
            }
        }

        if let Some(vh) = visual_hit {
            if vh.role != KeyRole::Letter {
                return Some(HitResolution {
                    key: vh,
                    rescued_near_miss: false,
                });
            }
        }

        if !adaptive_enabled {
            return visual_hit.map(|k| HitResolution {
                key: k,
                rescued_near_miss: false,
            });
        }

        // Bayesian MAP selection among nearby letter keys:
        // maximize: log P(touch | key) + alpha * log P(key | prefix)
        let mut best_key: Option<&KeyGeometry> = None;
        let mut best_log_post = f32::NEG_INFINITY;

        for key in keys {
            if key.role != KeyRole::Letter {
                continue;
            }
            let c = key.rect.center();
            let (ox, oy) = self
                .personal_offsets
                .get(&key.id)
                .map(|&(dx, dy, _)| (dx, dy))
                .unwrap_or((0.0, 0.0));

            let adj_cx = c.x + ox;
            let adj_cy = c.y + oy;

            let sx = (key.rect.width * 0.44).max(12.0);
            let sy = (key.rect.height * 0.44).max(14.0);

            let nx = (touch.x - adj_cx) / sx;
            let ny = (touch.y - adj_cy) / sy;
            let sq_mahalanobis = nx * nx + ny * ny;

            // Prune keys clearly too far (> 2.4 standard radii away)
            if sq_mahalanobis > 5.76 {
                continue;
            }

            let log_spatial = -0.5 * sq_mahalanobis;

            // Language prior from next_char_probs
            let ch = key
                .label
                .chars()
                .next()
                .map(|c| c.to_lowercase().next().unwrap_or(c))
                .unwrap_or('\0');
            let prob = next_char_probs.get(&ch).copied().unwrap_or(0.008).max(0.004);
            let log_prior = prob.ln() * 0.42;

            let posterior = log_spatial + log_prior;
            if posterior > best_log_post {
                best_log_post = posterior;
                best_key = Some(key);
            }
        }

        let winner = best_key.or(visual_hit)?;
        let rescued = visual_hit.map(|v| v.id != winner.id).unwrap_or(false);
        Some(HitResolution {
            key: winner,
            rescued_near_miss: rescued,
        })
    }

    /// Gently updates per-key thumb landing bias using bounded exponential moving average.
    /// Maximum learned drift is clamped to ±6dp so keys never drift unnaturally.
    pub fn record_sample(&mut self, key: &KeyGeometry, touch: Point2D) {
        if key.role != KeyRole::Letter {
            return;
        }
        let c = key.rect.center();
        let dx = (touch.x - c.x).clamp(-10.0, 10.0);
        let dy = (touch.y - c.y).clamp(-10.0, 10.0);

        let entry = self
            .personal_offsets
            .entry(key.id.clone())
            .or_insert((0.0, 0.0, 0));
        let alpha = 0.08f32;
        entry.0 = (entry.0 * (1.0 - alpha) + dx * alpha).clamp(-6.0, 6.0);
        entry.1 = (entry.1 * (1.0 - alpha) + dy * alpha).clamp(-6.0, 6.0);
        entry.2 = entry.2.saturating_add(1);
    }

    pub fn calibrated_key_count(&self) -> usize {
        self.personal_offsets.len()
    }

    pub fn reset_calibration(&mut self) {
        self.personal_offsets.clear();
    }
}

fn nearest_key<'a>(touch: Point2D, keys: &'a [KeyGeometry]) -> Option<&'a KeyGeometry> {
    keys.iter().min_by(|a, b| {
        let da = sq_dist_to_rect(touch, a.rect);
        let db = sq_dist_to_rect(touch, b.rect);
        da.partial_cmp(&db).unwrap_or(std::cmp::Ordering::Equal)
    })
}

fn sq_dist_to_rect(p: Point2D, r: onekey_layout::RectF) -> f32 {
    let cx = p.x.clamp(r.x, r.x + r.width);
    let cy = p.y.clamp(r.y, r.y + r.height);
    let dx = p.x - cx;
    let dy = p.y - cy;
    dx * dx + dy * dy
}
