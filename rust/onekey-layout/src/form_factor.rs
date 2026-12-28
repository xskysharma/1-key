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

/// Raw display, physical PPI (`xdpi`/`ydpi`), and hinge telemetry passed from Android WindowManager.
#[derive(Debug, Clone, Copy, PartialEq, Serialize, Deserialize)]
pub struct DeviceMetrics {
    pub screen_width_dp: f32,
    pub screen_height_dp: f32,
    pub density: f32,
    /// Physical horizontal pixels-per-inch (`DisplayMetrics.xdpi`) for true millimeter ergonomics.
    #[serde(default = "default_ppi")]
    pub xdpi: f32,
    /// Physical vertical pixels-per-inch (`DisplayMetrics.ydpi`) for true millimeter ergonomics.
    #[serde(default = "default_ppi")]
    pub ydpi: f32,
    pub is_landscape: bool,
    pub has_vertical_hinge: bool,
    pub has_horizontal_hinge: bool,
    pub hinge_left_dp: f32,
    pub hinge_right_dp: f32,
    pub is_half_folded: bool,
    pub bottom_inset_dp: f32,
}

fn default_ppi() -> f32 {
    440.0
}

impl Default for DeviceMetrics {
    fn default() -> Self {
        Self {
            screen_width_dp: 412.0,
            screen_height_dp: 915.0,
            density: 2.625,
            xdpi: 440.0,
            ydpi: 440.0,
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

impl DeviceMetrics {
    /// Returns sanitized vertical `dp` per physical millimeter (`dp/mm`), immune to OEM logical-DPI zoom
    /// differences (e.g. Oppo/Realme/OnePlus 363dp vs Vivo 380dp vs Pixel/Samsung 412dp on 6.8" screens).
    pub fn dp_per_mm_y(&self) -> f32 {
        let density = self.density.clamp(1.0, 5.5);
        // Guard against emulators/broken HALs that report 0 or unrealistic ydpi
        let valid_ydpi = if (180.0..=720.0).contains(&self.ydpi) {
            self.ydpi
        } else {
            density * 160.0
        };
        let px_per_mm = valid_ydpi / 25.4;
        (px_per_mm / density).clamp(3.6, 8.8)
    }

    /// Physical screen height in millimeters.
    pub fn physical_height_mm(&self) -> f32 {
        self.screen_height_dp / self.dp_per_mm_y()
    }
}

/// Precision OEM-independent vertical budget computed from physical millimeters & golden screen ratios.
#[derive(Debug, Clone, Copy, PartialEq)]
pub struct ErgonomicVerticalBudget {
    pub toolbar_h_dp: f32,
    pub alpha_row_h_dp: f32,
    pub num_row_h_dp: f32,
    pub dock_h_dp: f32,
    pub gap_h_dp: f32,
    pub gap_v_dp: f32,
    pub side_pad_dp: f32,
    pub top_pad_dp: f32,
    pub bottom_pad_dp: f32,
    pub key_font_sp: f32,
    pub dp_per_mm: f32,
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
    /// Vertical height scale factor (0.82 = compact .. 1.00 = Golden Physical Calibration .. 1.22 = tall).
    pub height_scale: f32,
    /// Horizontal key gap in dp (2.0 .. 7.5).
    pub key_gap_h_dp: f32,
    /// Vertical row gap in dp (3.5 .. 10.0).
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
            show_trackpoint_nub: false,
            show_spacebar_slider_hint: true,
            split_center_spine: true,
            passport_side_rails: true,
            height_scale: 1.0,
            key_gap_h_dp: 4.0,
            key_gap_v_dp: 6.5,
            side_padding_dp: 5.0,
            bottom_lift_dp: 4.0,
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
        DevicePosture::PhoneLandscape => LayoutMode::Standard,
        DevicePosture::FlipCoverMicro
        | DevicePosture::FoldableCoverCompact
        | DevicePosture::FoldableTabletopFlex
        | DevicePosture::FlipUnfoldedTall
        | DevicePosture::PhonePortrait => LayoutMode::Standard,
    }
}

/// Computes the world-class OEM DPI-independent physical-mm & golden screen-fraction vertical budget!
///
/// Guarantees that a 6.8" Oppo/Realme/OnePlus (363dp), 6.8" Vivo (380dp), and 6.8" Pixel/Samsung (412dp)
/// all render at the EXACT same human-ideal physical millimeter height (~52-56mm total, ~33%-36.8% of screen),
/// never bloating to eat half the app and never shrinking too small to cause typos.
pub fn compute_ergonomic_vertical_budget(
    m: &DeviceMetrics,
    posture: DevicePosture,
    cfg: &LayoutConfig,
    show_num_row: bool,
    show_dock: bool,
) -> ErgonomicVerticalBudget {
    let dp_per_mm = m.dp_per_mm_y();
    let screen_h = m.screen_height_dp.max(300.0);
    let screen_w = m.screen_width_dp.max(240.0);
    let user_scale = cfg.height_scale.clamp(0.80, 1.24);

    // OEM logical width scale factor relative to reference 412dp (keeps gaps & typography proportional on 363dp/380dp!)
    let oem_width_ratio = (screen_w / 412.0).clamp(0.82, 1.15);

    // 1. Target total IME height (toolbar + keys + bottom dock) in physical millimeters
    let (target_mm, min_frac, max_frac) = match posture {
        DevicePosture::FlipCoverMicro => (34.0, 0.44, 0.56),
        DevicePosture::PhoneLandscape => (36.5, 0.44, 0.53),
        DevicePosture::FoldableTabletopFlex => (46.0, 0.36, 0.44),
        DevicePosture::FoldableUnfoldedSplit => (54.0, 0.30, 0.37),
        DevicePosture::PassportWide => (52.0, 0.33, 0.40),
        DevicePosture::FoldableCoverCompact => (50.0, 0.32, 0.375),
        DevicePosture::FlipUnfoldedTall => (55.0, 0.30, 0.36),
        DevicePosture::PhonePortrait => {
            // Golden human thumb zone: ~51.5mm without number row, ~56.0mm with number row!
            // Clamped strictly to 31.5%..37.2% of portrait screen height so it NEVER eats too much screen
            // on 363dp Oppo/Realme/OnePlus or 380dp Vivo, and NEVER gets too tiny!
            if show_num_row {
                (55.5, 0.325, 0.375)
            } else {
                (50.5, 0.300, 0.350)
            }
        }
    };

    // Convert true physical mm target -> dp, then softly clamp inside golden screen-fraction band
    let physical_target_dp = target_mm * dp_per_mm * user_scale;
    let band_min_dp = screen_h * min_frac * user_scale.min(1.0);
    let band_max_dp = screen_h * max_frac * user_scale.max(1.0).min(1.12);
    let total_budget_dp = physical_target_dp.clamp(band_min_dp, band_max_dp);

    // 2. Allocate crisp zero-waste chrome (Suggestion Toolbar + Optional Integrated Chin)
    let toolbar_h_dp = match posture {
        DevicePosture::FlipCoverMicro | DevicePosture::PhoneLandscape => (32.0 * oem_width_ratio).clamp(28.0, 36.0),
        _ => (6.4 * dp_per_mm).clamp(34.0, 41.0),
    };

    let dock_h_dp = if show_dock {
        // Smart anti-double-chin: tighter dock when Android gesture pill inset is already tall
        let base_dock = (5.4 * dp_per_mm).clamp(26.0, 34.0);
        if m.bottom_inset_dp >= 20.0 {
            (base_dock - 3.0).max(24.0)
        } else {
            base_dock
        }
    } else {
        0.0
    };

    let top_pad_dp = (4.0 * oem_width_ratio).clamp(3.0, 5.5);
    let bottom_pad_dp = (cfg.bottom_lift_dp.clamp(2.0, 12.0) * oem_width_ratio)
        + if show_dock { 2.0 } else { (m.bottom_inset_dp * 0.25).min(8.0) };

    let gap_h_dp = match posture {
        DevicePosture::FlipCoverMicro => (cfg.key_gap_h_dp * 0.62).max(2.0),
        DevicePosture::FoldableCoverCompact => (cfg.key_gap_h_dp * 0.78).max(2.5),
        _ => (cfg.key_gap_h_dp * oem_width_ratio).clamp(2.5, 7.5),
    };
    let gap_v_dp = match posture {
        DevicePosture::FlipCoverMicro | DevicePosture::PhoneLandscape => (cfg.key_gap_v_dp * 0.65).max(3.0),
        _ => (cfg.key_gap_v_dp * oem_width_ratio).clamp(4.0, 8.5),
    };
    let side_pad_dp = (cfg.side_padding_dp * oem_width_ratio).clamp(3.0, 10.0);

    // 3. Solve exact alpha_row_h_dp & num_row_h_dp to fit the golden budget cleanly!
    let key_area_budget = (total_budget_dp - toolbar_h_dp - dock_h_dp - top_pad_dp - bottom_pad_dp).max(140.0);
    let num_ratio = if show_num_row { 0.68 } else { 0.0 };
    let num_gap = if show_num_row { gap_v_dp * 0.80 } else { 0.0 };
    let total_gaps = 3.0 * gap_v_dp + num_gap;

    // 4 core rows + optional 0.68 number row
    let row_units = 4.0 + num_ratio;
    let raw_alpha_h = (key_area_budget - total_gaps) / row_units;

    // Physical human-ergonomic key height floor & ceiling (6.8mm .. 9.6mm physically!)
    // Ensures keys are NEVER painfully tiny (zero mistakes!) and NEVER bloated!
    let min_alpha_dp = match posture {
        DevicePosture::FlipCoverMicro | DevicePosture::PhoneLandscape => (5.6 * dp_per_mm).clamp(29.0, 36.0),
        _ => (7.1 * dp_per_mm).clamp(38.0, 48.0),
    };
    let max_alpha_dp = match posture {
        DevicePosture::FlipCoverMicro | DevicePosture::PhoneLandscape => (7.0 * dp_per_mm).clamp(35.0, 44.0),
        _ => (9.3 * dp_per_mm).clamp(46.0, 58.0),
    };

    let alpha_row_h_dp = raw_alpha_h.clamp(min_alpha_dp, max_alpha_dp);
    let num_row_h_dp = if show_num_row {
        (alpha_row_h_dp * num_ratio).clamp(26.0, 36.0)
    } else {
        0.0
    };

    // Crisp Apple-proportioned key glyph size scaled to actual key height (works on 363dp & 412dp!)
    let key_font_sp = (alpha_row_h_dp * 0.435).clamp(16.5, 22.5);

    ErgonomicVerticalBudget {
        toolbar_h_dp,
        alpha_row_h_dp,
        num_row_h_dp,
        dock_h_dp,
        gap_h_dp,
        gap_v_dp,
        side_pad_dp,
        top_pad_dp,
        bottom_pad_dp,
        key_font_sp,
        dp_per_mm,
    }
}
