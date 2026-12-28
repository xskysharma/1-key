use serde::{Deserialize, Serialize};

use crate::form_factor::{
    compute_ergonomic_vertical_budget, detect_posture, resolve_layout_mode, DeviceMetrics,
    DevicePosture, Handedness, LayoutConfig, LayoutMode,
};
use crate::languages::{rows_for, LanguageId, LayoutLayer, LayoutVariant, PhysicalKeySpec};

#[derive(Debug, Clone, Copy, PartialEq, Serialize, Deserialize, Default)]
pub struct Point2D {
    pub x: f32,
    pub y: f32,
}

#[derive(Debug, Clone, Copy, PartialEq, Serialize, Deserialize, Default)]
pub struct RectF {
    pub x: f32,
    pub y: f32,
    pub width: f32,
    pub height: f32,
}

impl RectF {
    pub fn center(&self) -> Point2D {
        Point2D {
            x: self.x + self.width * 0.5,
            y: self.y + self.height * 0.5,
        }
    }

    pub fn contains(&self, x: f32, y: f32) -> bool {
        x >= self.x && x <= self.x + self.width && y >= self.y && y <= self.y + self.height
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum KeyRole {
    Letter,
    Number,
    Symbol,
    Shift,
    Backspace,
    LayerSwitch,
    Space,
    Enter,
    Emoji,
    Globe,
    Voice,
    Punctuation,
    RailMacro,
    SpineTool,
    OneHandedControl,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(tag = "kind", content = "arg")]
pub enum KeyAction {
    Text(String),
    Shift,
    Backspace,
    Enter,
    Space,
    SwitchLayer(LayoutLayer),
    SwitchLanguage,
    OpenEmoji,
    OpenVoice,
    OpenWritingAssist,
    OpenClipboard,
    OpenTextEdit,
    Undo,
    Redo,
    SelectAll,
    CursorLeft,
    CursorRight,
    CursorUp,
    CursorDown,
    Tab,
    Escape,
    ToggleOneHandedSide,
    ExitOneHanded,
}

/// Fully projected visual & hit-test key geometry in dp coordinates.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct KeyGeometry {
    pub id: String,
    pub label: String,
    pub secondary_label: Option<String>,
    pub flick_up: Option<String>,
    pub alternates: Vec<String>,
    pub rect: RectF,
    pub role: KeyRole,
    pub action: KeyAction,
    /// Rotation angle in degrees (used by Lumia Word Flow Arc mode).
    pub rotation_deg: f32,
    /// Row index (0 = top number row or top alpha row).
    pub row: u8,
}

/// Anchor position for the Windows 10 Mobile / Lumia virtual TrackPoint cursor nub.
#[derive(Debug, Clone, Copy, PartialEq, Serialize, Deserialize)]
pub struct TrackPointAnchor {
    pub center: Point2D,
    pub radius_dp: f32,
    pub enabled: bool,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum InputFieldKind {
    #[default]
    Normal,
    Email,
    Uri,
}

/// Complete computed keyboard frame sent to Android Compose renderer and Rust hit-tester.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct ComputedKeyboard {
    pub posture: DevicePosture,
    pub mode: LayoutMode,
    pub layer: LayoutLayer,
    pub language: LanguageId,
    pub variant: LayoutVariant,
    pub is_rtl: bool,
    pub total_width_dp: f32,
    pub total_height_dp: f32,
    pub toolbar_height_dp: f32,
    pub key_font_sp: f32,
    pub physical_total_height_mm: f32,
    pub screen_height_fraction: f32,
    pub content_rect: RectF,
    pub split_gap_rect: Option<RectF>,
    pub keys: Vec<KeyGeometry>,
    pub trackpoint: TrackPointAnchor,
    pub spacebar_label: String,
    pub show_spacebar_slider: bool,
}

/// Computes pixel-accurate ergonomic layout geometry across every Android device form factor.
pub fn compute_keyboard_layout(
    metrics: &DeviceMetrics,
    cfg: &LayoutConfig,
    language: LanguageId,
    active_languages: &[LanguageId],
    variant: LayoutVariant,
    layer: LayoutLayer,
    enter_label: &str,
) -> ComputedKeyboard {
    compute_keyboard_layout_for_field(
        metrics,
        cfg,
        language,
        active_languages,
        variant,
        layer,
        enter_label,
        InputFieldKind::Normal,
    )
}

/// Context-aware variant supplying smart `@`, `/`, and `.com` bottom-row keys for Email & URL fields.
#[allow(clippy::too_many_arguments)]
pub fn compute_keyboard_layout_for_field(
    metrics: &DeviceMetrics,
    cfg: &LayoutConfig,
    language: LanguageId,
    active_languages: &[LanguageId],
    variant: LayoutVariant,
    layer: LayoutLayer,
    enter_label: &str,
    field_kind: InputFieldKind,
) -> ComputedKeyboard {
    let posture = detect_posture(metrics);
    let mode = resolve_layout_mode(posture, cfg);

    let total_width = metrics.screen_width_dp.max(240.0);

    let show_num_row = cfg.show_number_row
        && matches!(
            layer,
            LayoutLayer::AlphaLower | LayoutLayer::AlphaUpper | LayoutLayer::AlphaCapsLock
        )
        && posture != DevicePosture::FlipCoverMicro;

    let show_dock = cfg.show_bottom_utility_dock
        && posture != DevicePosture::FlipCoverMicro
        && posture != DevicePosture::PhoneLandscape;

    // OEM DPI-Independent Physical-MM & Golden Screen-Fraction Ergonomic Budget!
    // Keeps keyboard physically identical across Oppo/Realme/OnePlus (363dp), Vivo (380dp), and Pixel/Samsung (412dp).
    let budget = compute_ergonomic_vertical_budget(metrics, posture, cfg, show_num_row, show_dock);
    let base_row_h = budget.alpha_row_h_dp;
    let gap_h = budget.gap_h_dp;
    let gap_v = budget.gap_v_dp;
    let pad = budget.side_pad_dp;
    let top_pad = budget.top_pad_dp;
    let dock_h = budget.dock_h_dp;
    let bottom_pad = budget.bottom_pad_dp;

    let num_row_h = budget.num_row_h_dp;
    let num_row_gap = if show_num_row { gap_v * 0.80 } else { 0.0 };
    let core_rows_count = 4.0; // 3 char rows + 1 bottom spacebar row
    let core_h = core_rows_count * base_row_h + 3.0 * gap_v;
    let total_height = top_pad + num_row_h + num_row_gap + core_h + dock_h + bottom_pad;
    let total_with_toolbar = total_height + budget.toolbar_h_dp;
    let physical_total_height_mm = total_with_toolbar / budget.dp_per_mm;
    let screen_height_fraction = (total_with_toolbar / metrics.screen_height_dp.max(1.0)).clamp(0.15, 0.75);

    // Resolve horizontal content area based on One-Handed / Floating / Passport Rails
    let (content_x, content_w) = match mode {
        LayoutMode::OneHandedLeft | LayoutMode::LumiaArcLeft => {
            let w = (total_width * cfg.one_handed_width_ratio.clamp(0.68, 0.88)).min(total_width - 56.0);
            (pad, w)
        }
        LayoutMode::OneHandedRight | LayoutMode::LumiaArcRight => {
            let w = (total_width * cfg.one_handed_width_ratio.clamp(0.68, 0.88)).min(total_width - 56.0);
            (total_width - w - pad, w)
        }
        LayoutMode::Floating => {
            let w = (total_width * 0.86).min(380.0);
            ((total_width - w) * 0.5, w)
        }
        LayoutMode::PassportRails => {
            // Reserve sleek 48dp productivity rails on left and right so QWERTY sits in natural thumb comfort zone
            let rail_w = 48.0;
            let rail_gap = 8.0;
            let inner_w = (total_width - 2.0 * (pad + rail_w + rail_gap)).max(280.0);
            (pad + rail_w + rail_gap, inner_w)
        }
        LayoutMode::Standard | LayoutMode::Split => (pad, total_width - 2.0 * pad),
    };

    let content_rect = RectF {
        x: content_x,
        y: top_pad,
        width: content_w,
        height: num_row_h + num_row_gap + core_h,
    };

    // Split geometry (hinge-aware on real foldables!)
    let split_gap_rect = if mode == LayoutMode::Split {
        let (gx, gw) = if metrics.has_vertical_hinge && metrics.hinge_right_dp > metrics.hinge_left_dp {
            let hinge_center = (metrics.hinge_left_dp + metrics.hinge_right_dp) * 0.5;
            let min_gap = (metrics.hinge_right_dp - metrics.hinge_left_dp + 36.0)
                .max(content_w * cfg.split_gap_ratio.clamp(0.14, 0.34));
            (hinge_center - min_gap * 0.5, min_gap)
        } else {
            let gw = content_w * cfg.split_gap_ratio.clamp(0.14, 0.34);
            (content_x + (content_w - gw) * 0.5, gw)
        };
        Some(RectF {
            x: gx,
            y: content_rect.y,
            width: gw,
            height: content_rect.height,
        })
    } else {
        None
    };

    let mut keys: Vec<KeyGeometry> = Vec::with_capacity(64);
    let mut cursor_y = top_pad;
    let mut row_idx: u8 = 0;

    // 1. Optional Dedicated Number Row
    if show_num_row {
        let digits = ["1", "2", "3", "4", "5", "6", "7", "8", "9", "0"];
        let alts = ["!", "@", "#", "$", "%", "^", "&", "*", "(", ")"];
        let num_specs: Vec<PhysicalKeySpec> = digits
            .iter()
            .zip(alts.iter())
            .map(|(d, a)| PhysicalKeySpec {
                primary: (*d).to_string(),
                secondary: Some((*a).to_string()),
                flick_up: Some((*a).to_string()),
                alternates: vec![(*a).to_string()],
                weight: 1.0,
            })
            .collect();

        layout_key_row(
            &mut keys,
            &num_specs,
            KeyRole::Number,
            row_idx,
            content_x,
            content_w,
            cursor_y,
            num_row_h,
            gap_h,
            split_gap_rect,
            mode,
            0.0,
        );
        cursor_y += num_row_h + num_row_gap;
        row_idx += 1;
    }

    // 2. Three Character Rows
    let mut alpha_rows = rows_for(variant, layer, language);

    // Row 0 (QWERTYUIOP)
    if let Some(r0) = alpha_rows.first() {
        layout_key_row(
            &mut keys,
            r0,
            if matches!(layer, LayoutLayer::SymbolsPrimary | LayoutLayer::SymbolsSecondary | LayoutLayer::Numpad) {
                KeyRole::Symbol
            } else {
                KeyRole::Letter
            },
            row_idx,
            content_x,
            content_w,
            cursor_y,
            base_row_h,
            gap_h,
            split_gap_rect,
            mode,
            0.0,
        );
    }
    cursor_y += base_row_h + gap_v;
    row_idx += 1;

    // Row 1 (ASDFGHJKL) - slight ergonomic inset on 9-key Latin row when non-split
    if let Some(r1) = alpha_rows.get(1) {
        let inset = if r1.len() <= 9 && split_gap_rect.is_none() && layer != LayoutLayer::Numpad {
            (content_w / 10.0) * 0.48
        } else {
            0.0
        };
        layout_key_row(
            &mut keys,
            r1,
            if matches!(layer, LayoutLayer::SymbolsPrimary | LayoutLayer::SymbolsSecondary | LayoutLayer::Numpad) {
                KeyRole::Symbol
            } else {
                KeyRole::Letter
            },
            row_idx,
            content_x + inset,
            content_w - 2.0 * inset,
            cursor_y,
            base_row_h,
            gap_h,
            split_gap_rect,
            mode,
            0.0,
        );
    }
    cursor_y += base_row_h + gap_v;
    row_idx += 1;

    // Row 2 (Shift + ZXCVBNM + Backspace)
    let r2_chars = alpha_rows.pop().unwrap_or_default();
    layout_third_row_with_modifiers(
        &mut keys,
        &r2_chars,
        layer,
        row_idx,
        content_x,
        content_w,
        cursor_y,
        base_row_h,
        gap_h,
        split_gap_rect,
        mode,
        cfg.handedness,
    );
    cursor_y += base_row_h + gap_v;
    row_idx += 1;

    // Row 3 (Bottom functional row: 123, context-aware ,/@//, Spacebar, ., Enter)
    let spacebar_label = build_spacebar_label(language, active_languages, variant);
    layout_bottom_row(
        &mut keys,
        layer,
        row_idx,
        content_x,
        content_w,
        cursor_y,
        base_row_h,
        gap_h,
        split_gap_rect,
        mode,
        cfg.handedness,
        show_dock,
        &spacebar_label,
        enter_label,
        field_kind,
    );
    cursor_y += base_row_h;

    // Optional iOS 26 Bottom Utility Dock (compact zero-double-chin height)
    if show_dock {
        let dock_y = cursor_y + 2.0;
        let btn_w = 44.0;
        let btn_h = (dock_h - 4.0).clamp(24.0, 32.0);
        let left_x = content_x + 8.0;
        let right_x = content_x + content_w - btn_w - 8.0;

        let (emoji_x, mic_x) = if cfg.handedness == Handedness::LeftHanded {
            (right_x, left_x)
        } else {
            (left_x, right_x)
        };

        keys.push(KeyGeometry {
            id: "dock_emoji".to_string(),
            label: "☺".to_string(),
            secondary_label: None,
            flick_up: None,
            alternates: vec![],
            rect: RectF { x: emoji_x, y: dock_y, width: btn_w, height: btn_h },
            role: KeyRole::Emoji,
            action: KeyAction::OpenEmoji,
            rotation_deg: 0.0,
            row: row_idx + 1,
        });

        keys.push(KeyGeometry {
            id: "dock_voice".to_string(),
            label: "mic".to_string(),
            secondary_label: None,
            flick_up: None,
            alternates: vec![],
            rect: RectF { x: mic_x, y: dock_y, width: btn_w, height: btn_h },
            role: KeyRole::Voice,
            action: KeyAction::OpenVoice,
            rotation_deg: 0.0,
            row: row_idx + 1,
        });
    }

    // Optional Foldable Split Center Spine (Undo, Clipboard, Arrows, Writing Assist right in the hinge-safe center)
    if let Some(gap) = split_gap_rect {
        if cfg.split_center_spine && gap.width >= 56.0 {
            add_split_center_spine(&mut keys, gap, base_row_h, gap_v);
        }
    }

    // Optional Wide Passport Side Productivity Rails (mirrored cleanly for Left vs Right Handedness!)
    if mode == LayoutMode::PassportRails {
        add_passport_side_rails(
            &mut keys,
            total_width,
            pad,
            content_rect.y,
            content_rect.height,
            gap_v,
            cfg.handedness,
        );
    }

    // Optional One-Handed Side Dock Controls (Flip L/R, Expand to Full, Voice)
    if matches!(
        mode,
        LayoutMode::OneHandedLeft
            | LayoutMode::OneHandedRight
            | LayoutMode::LumiaArcLeft
            | LayoutMode::LumiaArcRight
    ) {
        add_one_handed_controls(&mut keys, total_width, content_rect, mode, pad);
    }

    // Compute Lumia Virtual TrackPoint Cursor Nub anchor between G / H / B
    let trackpoint = compute_trackpoint_anchor(&keys, cfg.show_trackpoint_nub && matches!(
        layer,
        LayoutLayer::AlphaLower | LayoutLayer::AlphaUpper | LayoutLayer::AlphaCapsLock
    ));

    ComputedKeyboard {
        posture,
        mode,
        layer,
        language,
        variant,
        is_rtl: language.is_rtl(),
        total_width_dp: total_width,
        total_height_dp: total_height,
        toolbar_height_dp: budget.toolbar_h_dp,
        key_font_sp: budget.key_font_sp,
        physical_total_height_mm,
        screen_height_fraction,
        content_rect,
        split_gap_rect,
        keys,
        trackpoint,
        spacebar_label,
        show_spacebar_slider: cfg.show_spacebar_slider_hint,
    }
}

fn build_spacebar_label(
    primary: LanguageId,
    active_languages: &[LanguageId],
    variant: LayoutVariant,
) -> String {
    if variant == LayoutVariant::Programmer {
        return "CODE • ".to_string() + primary.short_code();
    }
    if active_languages.len() > 1 {
        active_languages
            .iter()
            .take(3)
            .map(|l| l.short_code())
            .collect::<Vec<_>>()
            .join(" • ")
    } else {
        primary.display_name().to_string()
    }
}

#[allow(clippy::too_many_arguments)]
fn layout_key_row(
    out: &mut Vec<KeyGeometry>,
    specs: &[PhysicalKeySpec],
    role: KeyRole,
    row_idx: u8,
    start_x: f32,
    row_width: f32,
    y: f32,
    h: f32,
    gap_h: f32,
    split_gap: Option<RectF>,
    mode: LayoutMode,
    _extra: f32,
) {
    if specs.is_empty() {
        return;
    }

    if let Some(gap) = split_gap {
        // Split left half and right half around the hardware hinge
        let split_at = (specs.len() + 1) / 2;
        let (left_specs, right_specs) = specs.split_at(split_at);
        let left_w = (gap.x - start_x - gap_h).max(40.0);
        let right_x = gap.x + gap.width + gap_h;
        let right_w = (start_x + row_width - right_x).max(40.0);

        layout_contiguous_slice(out, left_specs, role, row_idx, start_x, left_w, y, h, gap_h, mode, 0, specs.len());
        layout_contiguous_slice(out, right_specs, role, row_idx, right_x, right_w, y, h, gap_h, mode, split_at, specs.len());
    } else {
        layout_contiguous_slice(out, specs, role, row_idx, start_x, row_width, y, h, gap_h, mode, 0, specs.len());
    }
}

#[allow(clippy::too_many_arguments)]
fn layout_contiguous_slice(
    out: &mut Vec<KeyGeometry>,
    specs: &[PhysicalKeySpec],
    role: KeyRole,
    row_idx: u8,
    start_x: f32,
    slice_w: f32,
    y: f32,
    h: f32,
    gap_h: f32,
    mode: LayoutMode,
    global_offset: usize,
    total_in_row: usize,
) {
    if specs.is_empty() {
        return;
    }
    let total_weight: f32 = specs.iter().map(|s| s.weight).sum();
    let usable_w = (slice_w - gap_h * (specs.len().saturating_sub(1) as f32)).max(10.0);
    let mut x = start_x;

    for (i, spec) in specs.iter().enumerate() {
        let w = usable_w * (spec.weight / total_weight);
        let global_i = global_offset + i;
        let (arc_dy, arc_rot) = compute_lumia_arc_transform(mode, global_i, total_in_row, row_idx);

        out.push(KeyGeometry {
            id: format!("r{}_k{}_{}", row_idx, global_i, spec.primary),
            label: spec.primary.clone(),
            secondary_label: spec.secondary.clone(),
            flick_up: spec.flick_up.clone(),
            alternates: spec.alternates.clone(),
            rect: RectF {
                x,
                y: y + arc_dy,
                width: w,
                height: h,
            },
            role,
            action: KeyAction::Text(spec.primary.clone()),
            rotation_deg: arc_rot,
            row: row_idx,
        });
        x += w + gap_h;
    }
}

/// Lumia Word Flow ergonomic radial arc offset & slight key tilt for effortless single-thumb reach.
fn compute_lumia_arc_transform(
    mode: LayoutMode,
    col: usize,
    cols: usize,
    row_idx: u8,
) -> (f32, f32) {
    let norm = if cols <= 1 {
        0.5
    } else {
        col as f32 / (cols - 1) as f32
    };
    let row_amp = 1.0 - (row_idx as f32 * 0.14).min(0.45);
    match mode {
        LayoutMode::LumiaArcRight => {
            // Right thumb pivots from bottom-right: leftmost keys curve gently downward
            let dist = 1.0 - norm;
            let dy = dist * dist * 16.0 * row_amp;
            let rot = -dist * 7.5 * row_amp;
            (dy, rot)
        }
        LayoutMode::LumiaArcLeft => {
            // Left thumb pivots from bottom-left: rightmost keys curve gently downward
            let dist = norm;
            let dy = dist * dist * 16.0 * row_amp;
            let rot = dist * 7.5 * row_amp;
            (dy, rot)
        }
        _ => (0.0, 0.0),
    }
}

#[allow(clippy::too_many_arguments)]
fn layout_third_row_with_modifiers(
    out: &mut Vec<KeyGeometry>,
    chars: &[PhysicalKeySpec],
    layer: LayoutLayer,
    row_idx: u8,
    start_x: f32,
    row_width: f32,
    y: f32,
    h: f32,
    gap_h: f32,
    split_gap: Option<RectF>,
    mode: LayoutMode,
    _handedness: Handedness,
) {
    let (shift_label, shift_action) = match layer {
        LayoutLayer::SymbolsPrimary => ("=\\<", KeyAction::SwitchLayer(LayoutLayer::SymbolsSecondary)),
        LayoutLayer::SymbolsSecondary => ("123", KeyAction::SwitchLayer(LayoutLayer::SymbolsPrimary)),
        LayoutLayer::Numpad => ("ABC", KeyAction::SwitchLayer(LayoutLayer::AlphaLower)),
        LayoutLayer::AlphaCapsLock => ("⇪", KeyAction::Shift),
        LayoutLayer::AlphaUpper => ("⬆", KeyAction::Shift),
        LayoutLayer::AlphaLower => ("⇧", KeyAction::Shift),
    };

    let mod_w = if split_gap.is_some() {
        (row_width * 0.105).clamp(44.0, 68.0)
    } else {
        (row_width * 0.138).clamp(42.0, 64.0)
    };

    // Left modifier (Shift / Alt-Symbols)
    out.push(KeyGeometry {
        id: format!("r{}_shift", row_idx),
        label: shift_label.to_string(),
        secondary_label: None,
        flick_up: None,
        alternates: vec![],
        rect: RectF { x: start_x, y, width: mod_w, height: h },
        role: KeyRole::Shift,
        action: shift_action,
        rotation_deg: 0.0,
        row: row_idx,
    });

    // Middle character slice
    let mid_x = start_x + mod_w + gap_h * 1.4;
    let mid_w = (row_width - 2.0 * (mod_w + gap_h * 1.4)).max(120.0);
    layout_key_row(
        out,
        chars,
        if matches!(layer, LayoutLayer::SymbolsPrimary | LayoutLayer::SymbolsSecondary | LayoutLayer::Numpad) {
            KeyRole::Symbol
        } else {
            KeyRole::Letter
        },
        row_idx,
        mid_x,
        mid_w,
        y,
        h,
        gap_h,
        split_gap,
        mode,
        0.0,
    );

    // Right modifier (Backspace with swipe-left word delete!)
    out.push(KeyGeometry {
        id: format!("r{}_backspace", row_idx),
        label: "⌫".to_string(),
        secondary_label: None,
        flick_up: None,
        alternates: vec![],
        rect: RectF {
            x: start_x + row_width - mod_w,
            y,
            width: mod_w,
            height: h,
        },
        role: KeyRole::Backspace,
        action: KeyAction::Backspace,
        rotation_deg: 0.0,
        row: row_idx,
    });
}

#[allow(clippy::too_many_arguments)]
fn layout_bottom_row(
    out: &mut Vec<KeyGeometry>,
    layer: LayoutLayer,
    row_idx: u8,
    start_x: f32,
    row_width: f32,
    y: f32,
    h: f32,
    gap_h: f32,
    split_gap: Option<RectF>,
    _mode: LayoutMode,
    handedness: Handedness,
    show_dock: bool,
    spacebar_label: &str,
    enter_label: &str,
    field_kind: InputFieldKind,
) {
    let layer_toggle_label = if matches!(layer, LayoutLayer::SymbolsPrimary | LayoutLayer::SymbolsSecondary | LayoutLayer::Numpad) {
        "ABC"
    } else {
        "?123"
    };
    let layer_toggle_target = if matches!(layer, LayoutLayer::SymbolsPrimary | LayoutLayer::SymbolsSecondary | LayoutLayer::Numpad) {
        LayoutLayer::AlphaLower
    } else {
        LayoutLayer::SymbolsPrimary
    };

    // Context-aware left/right punctuation keys (fixes Gboard's awkward Email/URL typing!)
    let (left_punct_label, left_punct_alts): (&str, Vec<&str>) = match field_kind {
        InputFieldKind::Email => ("@", vec![".", "_", "-", "+"]),
        InputFieldKind::Uri => ("/", vec![":", "?", "&", "=", "#"]),
        InputFieldKind::Normal => (",", vec!["?", "!", ";", ":"]),
    };
    let (right_punct_label, right_punct_alts): (&str, Vec<&str>) = match field_kind {
        InputFieldKind::Email => (".", vec![".com", ".org", ".net", ".io", ".me"]),
        InputFieldKind::Uri => (".com", vec![".", ".org", ".net", ".io", ".dev", ".co"]),
        InputFieldKind::Normal => (".", vec![",", "?", "!", "…", "@", ".com"]),
    };

    if let Some(gap) = split_gap {
        // Split bottom row: dual thumb spacebars! (Left spacebar + Right spacebar!)
        let left_w = (gap.x - start_x - gap_h).max(120.0);
        let right_x = gap.x + gap.width + gap_h;
        let right_w = (start_x + row_width - right_x).max(120.0);

        let sym_w = left_w * 0.28;
        let comma_w = left_w * 0.18;
        let l_space_w = (left_w - sym_w - comma_w - 2.0 * gap_h).max(52.0);

        out.push(KeyGeometry {
            id: "bottom_layer".to_string(),
            label: layer_toggle_label.to_string(),
            secondary_label: None,
            flick_up: Some("123".to_string()),
            alternates: vec!["123".to_string()],
            rect: RectF { x: start_x, y, width: sym_w, height: h },
            role: KeyRole::LayerSwitch,
            action: KeyAction::SwitchLayer(layer_toggle_target),
            rotation_deg: 0.0,
            row: row_idx,
        });
        out.push(KeyGeometry {
            id: "bottom_comma".to_string(),
            label: left_punct_label.to_string(),
            secondary_label: None,
            flick_up: left_punct_alts.first().map(|s| (*s).to_string()),
            alternates: left_punct_alts.iter().map(|s| (*s).to_string()).collect(),
            rect: RectF { x: start_x + sym_w + gap_h, y, width: comma_w, height: h },
            role: KeyRole::Punctuation,
            action: KeyAction::Text(left_punct_label.to_string()),
            rotation_deg: 0.0,
            row: row_idx,
        });
        out.push(KeyGeometry {
            id: "bottom_space_left".to_string(),
            label: spacebar_label.to_string(),
            secondary_label: None,
            flick_up: None,
            alternates: vec![],
            rect: RectF { x: start_x + sym_w + comma_w + 2.0 * gap_h, y, width: l_space_w, height: h },
            role: KeyRole::Space,
            action: KeyAction::Space,
            rotation_deg: 0.0,
            row: row_idx,
        });

        // Right half: Spacebar + Period + Enter
        let enter_w = right_w * 0.28;
        let dot_w = right_w * 0.18;
        let r_space_w = (right_w - enter_w - dot_w - 2.0 * gap_h).max(52.0);

        out.push(KeyGeometry {
            id: "bottom_space_right".to_string(),
            label: spacebar_label.to_string(),
            secondary_label: None,
            flick_up: None,
            alternates: vec![],
            rect: RectF { x: right_x, y, width: r_space_w, height: h },
            role: KeyRole::Space,
            action: KeyAction::Space,
            rotation_deg: 0.0,
            row: row_idx,
        });
        out.push(KeyGeometry {
            id: "bottom_period".to_string(),
            label: right_punct_label.to_string(),
            secondary_label: None,
            flick_up: right_punct_alts.first().map(|s| (*s).to_string()),
            alternates: right_punct_alts.iter().map(|s| (*s).to_string()).collect(),
            rect: RectF { x: right_x + r_space_w + gap_h, y, width: dot_w, height: h },
            role: KeyRole::Punctuation,
            action: KeyAction::Text(right_punct_label.to_string()),
            rotation_deg: 0.0,
            row: row_idx,
        });
        out.push(KeyGeometry {
            id: "bottom_enter".to_string(),
            label: enter_label.to_string(),
            secondary_label: None,
            flick_up: None,
            alternates: vec![],
            rect: RectF { x: right_x + r_space_w + dot_w + 2.0 * gap_h, y, width: enter_w, height: h },
            role: KeyRole::Enter,
            action: KeyAction::Enter,
            rotation_deg: 0.0,
            row: row_idx,
        });
        return;
    }

    // Standard contiguous bottom row (supports Left-Handed / Right-Handed ergonomic priority!)
    // Weights: [?123] [Globe/Emoji or ,] [Spacebar] [.] [Enter]
    let items: Vec<(&str, &str, f32, KeyRole, KeyAction, Vec<&str>)> = if show_dock {
        let lp_w: f32 = if left_punct_label.len() > 1 { 1.15 } else { 0.95 };
        let rp_w: f32 = if right_punct_label.len() > 1 { 1.25 } else { 0.95 };
        let space_w: f32 = (6.60f32 - lp_w - rp_w).max(3.80f32);
        // When iOS utility dock is below, keep bottom row ultra-clean with smart context punctuation
        if handedness == Handedness::LeftHanded {
            vec![
                ("bottom_layer", layer_toggle_label, 1.45, KeyRole::LayerSwitch, KeyAction::SwitchLayer(layer_toggle_target), vec!["123"]),
                ("bottom_period", right_punct_label, rp_w, KeyRole::Punctuation, KeyAction::Text(right_punct_label.to_string()), right_punct_alts),
                ("bottom_space", spacebar_label, space_w, KeyRole::Space, KeyAction::Space, vec![]),
                ("bottom_comma", left_punct_label, lp_w, KeyRole::Punctuation, KeyAction::Text(left_punct_label.to_string()), left_punct_alts),
                ("bottom_enter", enter_label, 1.95, KeyRole::Enter, KeyAction::Enter, vec![]),
            ]
        } else {
            vec![
                ("bottom_layer", layer_toggle_label, 1.45, KeyRole::LayerSwitch, KeyAction::SwitchLayer(layer_toggle_target), vec!["123"]),
                ("bottom_comma", left_punct_label, lp_w, KeyRole::Punctuation, KeyAction::Text(left_punct_label.to_string()), left_punct_alts),
                ("bottom_space", spacebar_label, space_w, KeyRole::Space, KeyAction::Space, vec![]),
                ("bottom_period", right_punct_label, rp_w, KeyRole::Punctuation, KeyAction::Text(right_punct_label.to_string()), right_punct_alts),
                ("bottom_enter", enter_label, 1.95, KeyRole::Enter, KeyAction::Enter, vec![]),
            ]
        }
    } else {
        // Compact / Landscape / Flip Cover: include inline Emoji/Globe & Mic right on bottom row
        vec![
            ("bottom_layer", layer_toggle_label, 1.35, KeyRole::LayerSwitch, KeyAction::SwitchLayer(layer_toggle_target), vec![]),
            ("bottom_emoji", "☺", 0.95, KeyRole::Emoji, KeyAction::OpenEmoji, vec![]),
            ("bottom_space", spacebar_label, 4.10, KeyRole::Space, KeyAction::Space, vec![]),
            ("bottom_period", ".", 0.85, KeyRole::Punctuation, KeyAction::Text(".".to_string()), vec![",", "?", "!"]),
            ("bottom_voice", "mic", 0.95, KeyRole::Voice, KeyAction::OpenVoice, vec![]),
            ("bottom_enter", enter_label, 1.60, KeyRole::Enter, KeyAction::Enter, vec![]),
        ]
    };

    let total_weight: f32 = items.iter().map(|i| i.2).sum();
    let usable_w = (row_width - gap_h * (items.len().saturating_sub(1) as f32)).max(100.0);
    let mut x = start_x;
    for (id, label, w_ratio, role, action, alts) in items {
        let w = usable_w * (w_ratio / total_weight);
        out.push(KeyGeometry {
            id: id.to_string(),
            label: label.to_string(),
            secondary_label: None,
            flick_up: alts.first().map(|s| (*s).to_string()),
            alternates: alts.into_iter().map(|s| s.to_string()).collect(),
            rect: RectF { x, y, width: w, height: h },
            role,
            action,
            rotation_deg: 0.0,
            row: row_idx,
        });
        x += w + gap_h;
    }
}

/// Foldable Split center spine: turns wasted hinge dead-zone into tactile quick-access utilities.
fn add_split_center_spine(out: &mut Vec<KeyGeometry>, gap: RectF, row_h: f32, gap_v: f32) {
    let tools = [
        ("spine_ai", "=A", KeyAction::OpenWritingAssist),
        ("spine_clip", "📋", KeyAction::OpenClipboard),
        ("spine_undo", "↶", KeyAction::Undo),
        ("spine_edit", "✛", KeyAction::OpenTextEdit),
    ];
    let btn_w = (gap.width - 14.0).clamp(36.0, 64.0);
    let btn_x = gap.x + (gap.width - btn_w) * 0.5;
    let total_h = tools.len() as f32 * row_h * 0.84 + (tools.len() - 1) as f32 * gap_v;
    let mut y = gap.y + (gap.height - total_h).max(0.0) * 0.5;

    for (i, (id, label, action)) in tools.into_iter().enumerate() {
        out.push(KeyGeometry {
            id: id.to_string(),
            label: label.to_string(),
            secondary_label: None,
            flick_up: None,
            alternates: vec![],
            rect: RectF { x: btn_x, y, width: btn_w, height: row_h * 0.84 },
            role: KeyRole::SpineTool,
            action,
            rotation_deg: 0.0,
            row: i as u8,
        });
        y += row_h * 0.84 + gap_v;
    }
}

/// Wide Passport-sized phone side rails: effortless thumb productivity macros flanking the ergonomic center.
fn add_passport_side_rails(
    out: &mut Vec<KeyGeometry>,
    total_width: f32,
    pad: f32,
    start_y: f32,
    height: f32,
    gap_v: f32,
    handedness: Handedness,
) {
    let rail_w = 48.0;
    let left_tools = [
        ("rail_esc", "ESC", KeyAction::Escape),
        ("rail_tab", "TAB", KeyAction::Tab),
        ("rail_undo", "↶", KeyAction::Undo),
        ("rail_clip", "CLIP", KeyAction::OpenClipboard),
    ];
    let right_tools = [
        ("rail_ai", "=A", KeyAction::OpenWritingAssist),
        ("rail_voice", "MIC", KeyAction::OpenVoice),
        ("rail_left", "←", KeyAction::CursorLeft),
        ("rail_right", "→", KeyAction::CursorRight),
    ];

    let (left_set, right_set) = if handedness == Handedness::LeftHanded {
        (right_tools, left_tools)
    } else {
        (left_tools, right_tools)
    };

    let btn_h = ((height - 3.0 * gap_v) / 4.0).max(36.0);
    for (i, (id, label, action)) in left_set.into_iter().enumerate() {
        out.push(KeyGeometry {
            id: id.to_string(),
            label: label.to_string(),
            secondary_label: None,
            flick_up: None,
            alternates: vec![],
            rect: RectF {
                x: pad,
                y: start_y + i as f32 * (btn_h + gap_v),
                width: rail_w,
                height: btn_h,
            },
            role: KeyRole::RailMacro,
            action,
            rotation_deg: 0.0,
            row: i as u8,
        });
    }

    let right_x = total_width - pad - rail_w;
    for (i, (id, label, action)) in right_set.into_iter().enumerate() {
        out.push(KeyGeometry {
            id: id.to_string(),
            label: label.to_string(),
            secondary_label: None,
            flick_up: None,
            alternates: vec![],
            rect: RectF {
                x: right_x,
                y: start_y + i as f32 * (btn_h + gap_v),
                width: rail_w,
                height: btn_h,
            },
            role: KeyRole::RailMacro,
            action,
            rotation_deg: 0.0,
            row: i as u8,
        });
    }
}

/// Side strip shown in the empty gutter next to One-Handed / Lumia Arc keyboards for instant hand switching.
fn add_one_handed_controls(
    out: &mut Vec<KeyGeometry>,
    total_width: f32,
    content: RectF,
    mode: LayoutMode,
    pad: f32,
) {
    let is_left_docked = matches!(mode, LayoutMode::OneHandedLeft | LayoutMode::LumiaArcLeft);
    let gutter_x = if is_left_docked {
        content.x + content.width + 6.0
    } else {
        pad
    };
    let gutter_w = if is_left_docked {
        (total_width - gutter_x - pad).max(38.0)
    } else {
        (content.x - pad - 6.0).max(38.0)
    };
    let btn_w = gutter_w.min(44.0);
    let x = gutter_x + (gutter_w - btn_w) * 0.5;
    let btn_h = 44.0;
    let mid_y = content.y + content.height * 0.5;

    let flip_label = if is_left_docked { "→" } else { "←" };
    out.push(KeyGeometry {
        id: "onehand_expand".to_string(),
        label: "⤢".to_string(),
        secondary_label: None,
        flick_up: None,
        alternates: vec![],
        rect: RectF { x, y: mid_y - btn_h - 10.0, width: btn_w, height: btn_h },
        role: KeyRole::OneHandedControl,
        action: KeyAction::ExitOneHanded,
        rotation_deg: 0.0,
        row: 0,
    });
    out.push(KeyGeometry {
        id: "onehand_flip".to_string(),
        label: flip_label.to_string(),
        secondary_label: None,
        flick_up: None,
        alternates: vec![],
        rect: RectF { x, y: mid_y + 10.0, width: btn_w, height: btn_h },
        role: KeyRole::OneHandedControl,
        action: KeyAction::ToggleOneHandedSide,
        rotation_deg: 0.0,
        row: 1,
    });
}

/// Anchors the iconic Lumia Windows 10 Mobile virtual TrackPoint nub as a compact
/// subtle translucent ring tucked neatly in the vertical gap between G/H and B/N —
/// NEVER blocking letter glyphs while keeping effortless 360° cursor control!
fn compute_trackpoint_anchor(keys: &[KeyGeometry], enabled: bool) -> TrackPointAnchor {
    let find_key = |ch: &str| {
        keys.iter().find(|k| {
            k.role == KeyRole::Letter && k.label.eq_ignore_ascii_case(ch)
        })
    };

    if let (Some(g), Some(h)) = (find_key("g"), find_key("h")) {
        let cx = (g.rect.x + g.rect.width + h.rect.x) * 0.5;
        let cy = g.rect.y + g.rect.height + 3.2;
        TrackPointAnchor {
            center: Point2D { x: cx, y: cy },
            radius_dp: 8.5,
            enabled,
        }
    } else {
        TrackPointAnchor {
            center: Point2D { x: 0.0, y: 0.0 },
            radius_dp: 8.5,
            enabled: false,
        }
    }
}
