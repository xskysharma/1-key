use onekey_grammar::{GrammarReport, RewriteResult};
use onekey_layout::{DeviceMetrics, Handedness, LanguageId, LayoutConfig, LayoutLayer, LayoutVariant};
use onekey_translate::{TranslateFormality, TranslateLang, TranslateProviderId};
use serde::{Deserialize, Serialize};

/// Visual Liquid Glass & Gboard Material You theme presets.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum ThemePreset {
    #[default]
    GboardMint,
    LiquidGlassDark,
    PureAmoled,
    PureWhite,
    OffWhite,
    ClearGlass,
    LiquidGlassLight,
    LumiaMidnight,
    FocusMonolith,
    MaterialYouGlass,
}

/// Persistent user configuration for 1-Key.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct EngineConfig {
    pub theme: ThemePreset,
    pub clear_glass: bool,
    pub focus_mode: bool,
    #[serde(default = "default_true")]
    pub gboard_pill_style: bool,
    pub primary_language: LanguageId,
    pub active_languages: Vec<LanguageId>,
    pub layout_variant: LayoutVariant,
    pub layout: LayoutConfig,
    pub auto_correct: bool,
    pub auto_capitalize: bool,
    pub double_space_period: bool,
    pub swipe_typing: bool,
    pub adaptive_hitboxes: bool,
    pub flick_gestures: bool,
    pub grammar_check_live: bool,
    pub inline_calculator: bool,
    pub emoji_predictions: bool,
    pub haptics_enabled: bool,
    pub haptic_strength: f32,
    pub key_sound_enabled: bool,
    pub long_press_delay_ms: u32,
    pub learn_personal_words: bool,
    pub otp_auto_shred_sec: u64,
    #[serde(default)]
    pub translate_provider: TranslateProviderId,
    #[serde(default = "default_translate_target")]
    pub translate_target_lang: TranslateLang,
    #[serde(default)]
    pub translate_formality: TranslateFormality,
    #[serde(default = "default_true")]
    pub translate_scrub_pii: bool,
    #[serde(default = "default_true")]
    pub translate_include_transliteration: bool,
    pub private_app_packages: Vec<String>,
}

fn default_translate_target() -> TranslateLang {
    TranslateLang::Spanish
}

fn default_true() -> bool {
    true
}

impl Default for EngineConfig {
    fn default() -> Self {
        Self {
            theme: ThemePreset::GboardMint,
            clear_glass: false,
            focus_mode: false,
            gboard_pill_style: true,
            primary_language: LanguageId::English,
            active_languages: vec![LanguageId::English],
            layout_variant: LayoutVariant::Qwerty,
            layout: LayoutConfig::default(),
            auto_correct: true,
            auto_capitalize: true,
            double_space_period: true,
            swipe_typing: true,
            adaptive_hitboxes: true,
            flick_gestures: true,
            grammar_check_live: true,
            inline_calculator: true,
            emoji_predictions: true,
            haptics_enabled: true,
            haptic_strength: 0.72,
            key_sound_enabled: false,
            long_press_delay_ms: 260,
            learn_personal_words: true,
            otp_auto_shred_sec: 60,
            translate_provider: TranslateProviderId::OneKeyOffline,
            translate_target_lang: TranslateLang::Spanish,
            translate_formality: TranslateFormality::Default,
            translate_scrub_pii: true,
            translate_include_transliteration: true,
            private_app_packages: vec![
                "org.torproject.torbrowser".to_string(),
                "com.duckduckgo.mobile.android".to_string(),
                "com.x8bit.bitwarden".to_string(),
                "keepass2android.keepass2android".to_string(),
                "me.proton.android.pass".to_string(),
            ],
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum SuggestionKind {
    Completion,
    AutoCorrect,
    NextWord,
    Emoji,
    Calculator,
    Snippet,
    GrammarFix,
    OtpCode,
    UndoRestore,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct SuggestionItem {
    pub label: String,
    pub insert_text: String,
    pub kind: SuggestionKind,
    pub badge: Option<String>,
    pub confidence: f32,
}

/// Commands emitted from the pure Rust engine to Android's `InputConnection` and UI layer.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(tag = "type")]
pub enum InputCommand {
    CommitText { text: String },
    SetComposingText { text: String },
    FinishComposing,
    DeleteSurrounding { before_chars: usize, after_chars: usize },
    ReplaceCurrentWord { replacement: String, append_space: bool },
    ReplaceEntireField { text: String },
    MoveCursor { delta_chars: i32 },
    MoveCursorVertical { delta_lines: i32 },
    PerformEnterAction,
    SendKeyEvent { key_name: String },
    Haptic { style: HapticStyle },
    OpenPanel { panel: KeyboardPanel },
    UpdateSuggestions { items: Vec<SuggestionItem> },
    LayoutInvalidated,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum HapticStyle {
    KeyTap,
    ModifierTap,
    DeleteTap,
    LongPress,
    SwipeCommit,
    CursorTick,
    GrammarFix,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum KeyboardPanel {
    #[default]
    Keys,
    ToolsGrid,
    Emoji,
    Clipboard,
    WritingAssist,
    Translate,
    Voice,
    TextEdit,
}

/// Runtime privacy status reflected in UI shield indicators.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize, Default)]
pub struct PrivacyStatus {
    pub network_permission_present: bool,
    pub incognito_active: bool,
    pub incognito_reason: Option<String>,
    pub focus_mode_active: bool,
    pub encrypted_vault_ready: bool,
    pub bytes_transmitted: u64,
}

/// Complete response envelope returned from Rust JNI calls to Android.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct EngineResponse {
    pub commands: Vec<InputCommand>,
    pub suggestions: Vec<SuggestionItem>,
    pub active_layer: LayoutLayer,
    pub active_panel: KeyboardPanel,
    pub active_language: LanguageId,
    pub composing_word: String,
    pub live_grammar_issues: usize,
    pub privacy: PrivacyStatus,
}

/// Local-only typing telemetry displayed on the Studio overview (zero external transmission).
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize, Default)]
pub struct LocalStats {
    pub total_words_typed: u64,
    pub typos_saved_by_hitbox: u64,
    pub grammar_fixes_applied: u64,
    pub swipes_decoded: u64,
    pub personal_vocab_size: usize,
    pub calibrated_keys_count: usize,
}

/// Editor context metadata supplied by Android `onStartInputView`.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize, Default)]
pub struct FieldContext {
    pub package_name: String,
    pub is_password: bool,
    pub is_no_personalized_learning: bool,
    pub is_email_field: bool,
    pub is_uri_field: bool,
    pub is_numeric_field: bool,
    pub auto_cap_sentences: bool,
    pub enter_label: String,
    pub text_before_cursor: String,
}

/// Snapshot passed when requesting Writing Assist analysis.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct WritingAssistBundle {
    pub grammar_report: GrammarReport,
    pub rewrite_cards: Vec<RewriteResult>,
}

/// Form factor preview descriptor.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct FormFactorSnapshot {
    pub metrics: DeviceMetrics,
    pub handedness: Handedness,
}
