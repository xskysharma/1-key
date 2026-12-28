use serde::{Deserialize, Serialize};

/// Hardware form-factor posture automatically detected from Android WindowManager metrics.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum DevicePosture {
    /// Standard slab smartphone in portrait orientation.
    PhonePortrait,
    /// Standard slab smartphone in landscape orientation.
    PhoneLandscape,
    /// Book-style foldable (Z Fold, Pixel Fold, OnePlus Open) unfolded inner display.
    FoldableUnfoldedSplit,
    /// Book-style foldable folded outer narrow cover display (< 350dp).
    FoldableCoverCompact,
    /// Half-folded tabletop / flex mode with horizontal crease.
    FoldableTabletopFlex,
    /// Clamshell flip phone (Z Flip, Razr) outer micro cover screen.
    FlipCoverMicro,
    /// Clamshell flip phone unfolded ultra-tall display (aspect ratio > 2.25).
    FlipUnfoldedTall,
    /// Wide passport-sized smartphone (4:3 / 3:2 / wide portrait 430-620dp).
    PassportWide,
}

/// Active ergonomic keyboard layout geometry mode.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum LayoutMode {
    /// Full-width classic balanced layout.
    Standard,
    /// Ergonomic thumb-split layout with optional center utility spine & hinge avoidance.
    Split,
    /// Docked compact one-handed layout aligned to the left edge.
    OneHandedLeft,
    /// Docked compact one-handed layout aligned to the right edge.
    OneHandedRight,
    /// Lumia Word Flow curved radial arc layout for left thumb.
    LumiaArcLeft,
    /// Lumia Word Flow curved radial arc layout for right thumb.
    LumiaArcRight,
    /// Wide Passport layout: ergonomic thumb-zone QWERTY flanked by programmable side rails.
    PassportRails,
    /// Undocked free-floating Liquid Glass capsule keyboard.
    Floating,
}

/// Handedness preference; mirrors ergonomics, punctuation priority, side rails, and one-handed defaults.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum Handedness {
    #[default]
    Balanced,
    RightHanded,
    LeftHanded,
}

/// Raw display and hinge telemetry passed from Android Jetpack WindowManager.
#[derive(Debug, Clone, Copy, PartialEq, Serialize, Deserialize)]
pub struct DeviceMetrics {
    pub screen_width_dp: f32,
    pub screen_height_dp: f32,
    pub density: f32,
    pub is_landscape: bool,
    pub has_vertical_hinge: bool,
    pub has_horizontal_hinge: bool,
    pub hinge_left_dp: f32,
    pub hinge_right_dp: f32,
    pub is_half_folded: bool,
    pub bottom_inset_dp: f32,
}

impl Default for DeviceMetrics {
    fn default() -> Self {
        Self {
            screen_width_dp: 412.0,
            screen_height_dp: 915.0,
            density: 3.0,
            is_landscape: false,
            has_vertical_hinge: false,
            has_horizontal_hinge: false,
            hinge_left_dp: 0.0,
            hinge_right_dp: 0.0,
            is_half_folded: false,
            bottom_inset_dp: 24.0,
        }
    }
}

/// User-tunable precision geometry preferences.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct LayoutConfig {
    pub handedness: Handedness,
    /// If `Some`, overrides auto-selected form-factor layout mode.
    pub forced_mode: Option<LayoutMode>,
    /// Show dedicated 0-9 number row above QWERTY (Samsung / Yandex style).
    pub show_number_row: bool,
    /// Show bottom iOS-style utility chin (Emoji/Globe left, Mic right).
    pub show_bottom_utility_dock: bool,
    /// Show Lumia Windows 10 Mobile virtual TrackPoint cursor nub between G/H/B.
    pub show_trackpoint_nub: bool,
    /// Show Yandex-style inline `<|>` cursor trackpad indicator on the spacebar.
    pub show_spacebar_slider_hint: bool,
    /// Show center macro/navigation spine inside Foldable Split gap.
    pub split_center_spine: bool,
    /// Show left/right productivity rails on Wide Passport devices.
    pub passport_side_rails: bool,
    /// Vertical height scale factor (0.78 = ultra-compact .. 1.30 = tall).
    pub height_scale: f32,
    /// Horizontal key gap in dp (2.0 .. 8.0).
    pub key_gap_h_dp: f32,
    /// Vertical row gap in dp (4.0 .. 12.0).
    pub key_gap_v_dp: f32,
    /// Outer horizontal margin in dp.
    pub side_padding_dp: f32,
    /// Extra ergonomic bottom lift above gesture bar in dp.
    pub bottom_lift_dp: f32,
    /// Split gap ratio for unfolded foldables (0.14 .. 0.34).
    pub split_gap_ratio: f32,
    /// One-handed width ratio (0.70 .. 0.86).
    pub one_handed_width_ratio: f32,
}

impl Default for LayoutConfig {
    fn default() -> Self {
        Self {
            handedness: Handedness::Balanced,
            forced_mode: None,
            show_number_row: true,
            show_bottom_utility_dock: true,
            show_trackpoint_nub: true,
            show_spacebar_slider_hint: true,
            split_center_spine: true,
            passport_side_rails: true,
            height_scale: 1.0,
            key_gap_h_dp: 4.5,
            key_gap_v_dp: 7.5,
            side_padding_dp: 6.0,
            bottom_lift_dp: 8.0,
            split_gap_ratio: 0.22,
            one_handed_width_ratio: 0.78,
        }
    }
}

/// Automatically classifies the current Android device hardware posture.
pub fn detect_posture(m: &DeviceMetrics) -> DevicePosture {
    let w = m.screen_width_dp.max(1.0);
    let h = m.screen_height_dp.max(1.0);
    let aspect = h / w;

    // 1. Half-folded tabletop / flex mode on flip or book foldable
    if m.is_half_folded && m.has_horizontal_hinge {
        return DevicePosture::FoldableTabletopFlex;
    }

    // 2. Clamshell flip outer micro cover display (small square/compact screen)
    if w <= 360.0 && h <= 420.0 {
        return DevicePosture::FlipCoverMicro;
    }

    // 3. Book-style foldable unfolded inner display (vertical hinge OR tablet-like inner aspect >= 580dp)
    if m.has_vertical_hinge || (w >= 580.0 && !m.is_landscape) || (w >= 660.0 && aspect < 1.35) {
        return DevicePosture::FoldableUnfoldedSplit;
    }

    // 4. Wide Passport-sized upcoming Android phone (430dp..580dp wide in portrait, 4:3 / 3:2 / wide ratio)
    if !m.is_landscape && w >= 430.0 && w < 580.0 && (0.95..=1.62).contains(&aspect) {
        return DevicePosture::PassportWide;
    }

    // 5. Book-style foldable narrow outer cover screen (e.g. Z Fold cover ~310-345dp)
    if !m.is_landscape && w < 350.0 && aspect > 2.1 {
        return DevicePosture::FoldableCoverCompact;
    }

    // 6. Clamshell flip unfolded tall aspect ratio (21.5:9 / 22:9)
    if !m.is_landscape && aspect >= 2.25 {
        return DevicePosture::FlipUnfoldedTall;
    }

    // 7. Standard slab landscape vs portrait
    if m.is_landscape || w > h {
        DevicePosture::PhoneLandscape
    } else {
        DevicePosture::PhonePortrait
    }
}

/// Resolves the optimal ergonomic `LayoutMode` for a detected posture and user config.
pub fn resolve_layout_mode(posture: DevicePosture, cfg: &LayoutConfig) -> LayoutMode {
    if let Some(forced) = cfg.forced_mode {
        return forced;
    }
    match posture {
        DevicePosture::FoldableUnfoldedSplit => LayoutMode::Split,
        DevicePosture::PassportWide => {
            if cfg.passport_side_rails {
                LayoutMode::PassportRails
            } else {
                LayoutMode::Split
            }
        }
        DevicePosture::PhoneLandscape => {
            // Wide landscape phones benefit from gentle thumb split if very wide
            LayoutMode::Standard
        }
        DevicePosture::FlipCoverMicro
        | DevicePosture::FoldableCoverCompact
        | DevicePosture::FoldableTabletopFlex
        | DevicePosture::FlipUnfoldedTall
        | DevicePosture::PhonePortrait => LayoutMode::Standard,
    }
}
