use onekey_layout::Point2D;
use serde::{Deserialize, Serialize};

/// Fixed sample count used for geometric template comparison (fast, cache-friendly, O(N) friendly).
pub const RESAMPLE_POINTS: usize = 32;

/// Timestamped touch sample captured from Android `MotionEvent` at up to 240Hz.
#[derive(Debug, Clone, Copy, PartialEq, Serialize, Deserialize)]
pub struct SwipePoint {
    pub x: f32,
    pub y: f32,
    pub t_ms: u64,
}

impl SwipePoint {
    pub fn as_point(&self) -> Point2D {
        Point2D { x: self.x, y: self.y }
    }
}

#[inline]
pub fn dist(a: Point2D, b: Point2D) -> f32 {
    let dx = a.x - b.x;
    let dy = a.y - b.y;
    (dx * dx + dy * dy).sqrt()
}

/// Computes total Euclidean arc length of a polyline.
pub fn path_length(pts: &[Point2D]) -> f32 {
    if pts.len() < 2 {
        return 0.0;
    }
    pts.windows(2).map(|w| dist(w[0], w[1])).sum()
}

/// Resamples any variable-length gesture trace into `n` uniformly spaced points along arc length.
pub fn resample_path(raw: &[Point2D], n: usize) -> Vec<Point2D> {
    if raw.is_empty() || n == 0 {
        return Vec::new();
    }
    if raw.len() == 1 || n == 1 {
        return vec![raw[0]; n];
    }

    let total_len = path_length(raw);
    if total_len < 1e-4 {
        return vec![raw[0]; n];
    }

    let step = total_len / (n - 1) as f32;
    let mut out = Vec::with_capacity(n);
    out.push(raw[0]);

    let mut accum = 0.0f32;
    let mut prev = raw[0];
    let mut i = 1usize;

    while i < raw.len() && out.len() < n {
        let curr = raw[i];
        let seg = dist(prev, curr);
        if seg < 1e-5 {
            i += 1;
            continue;
        }
        if accum + seg >= step {
            let t = (step - accum) / seg;
            let nx = prev.x + t * (curr.x - prev.x);
            let ny = prev.y + t * (curr.y - prev.y);
            let interpolated = Point2D { x: nx, y: ny };
            out.push(interpolated);
            prev = interpolated;
            accum = 0.0;
        } else {
            accum += seg;
            prev = curr;
            i += 1;
        }
    }

    while out.len() < n {
        out.push(*raw.last().unwrap());
    }
    out
}

/// Detects salient corner/turning points (inflections where direction changes sharply)
/// which correspond to intentional letter anchors in Word Flow / Gboard glide gestures.
pub fn detect_inflection_points(pts: &[Point2D], angle_threshold_deg: f32) -> Vec<Point2D> {
    if pts.len() < 3 {
        return pts.to_vec();
    }
    let cos_thresh = angle_threshold_deg.to_radians().cos();
    let mut corners = Vec::new();
    corners.push(pts[0]);

    for i in 1..(pts.len() - 1) {
        let v1x = pts[i].x - pts[i - 1].x;
        let v1y = pts[i].y - pts[i - 1].y;
        let v2x = pts[i + 1].x - pts[i].x;
        let v2y = pts[i + 1].y - pts[i].y;
        let l1 = (v1x * v1x + v1y * v1y).sqrt();
        let l2 = (v2x * v2x + v2y * v2y).sqrt();
        if l1 < 2.0 || l2 < 2.0 {
            continue;
        }
        let cos_angle = ((v1x * v2x + v1y * v2y) / (l1 * l2)).clamp(-1.0, 1.0);
        // Smaller cos_angle means sharper bend
        if cos_angle < cos_thresh {
            corners.push(pts[i]);
        }
    }

    corners.push(*pts.last().unwrap());
    corners
}

/// Normalizes a resampled path to zero mean & unit scale for translation/scale-invariant shape scoring.
pub fn normalize_shape(pts: &[Point2D]) -> Vec<Point2D> {
    if pts.is_empty() {
        return Vec::new();
    }
    let n = pts.len() as f32;
    let cx = pts.iter().map(|p| p.x).sum::<f32>() / n;
    let cy = pts.iter().map(|p| p.y).sum::<f32>() / n;
    let mut max_span = 1e-4f32;
    for p in pts {
        max_span = max_span.max((p.x - cx).abs()).max((p.y - cy).abs());
    }
    pts.iter()
        .map(|p| Point2D {
            x: (p.x - cx) / max_span,
            y: (p.y - cy) / max_span,
        })
        .collect()
}
