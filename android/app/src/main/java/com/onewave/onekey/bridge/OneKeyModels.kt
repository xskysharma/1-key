package com.onewave.onekey.bridge

import kotlinx.serialization.Serializable

@Serializable
data class Point2DDto(
    val x: Float = 0f,
    val y: Float = 0f,
)

@Serializable
data class SwipePointDto(
    val x: Float,
    val y: Float,
    val t_ms: Long,
)

@Serializable
data class RectFDto(
    val x: Float = 0f,
    val y: Float = 0f,
    val width: Float = 0f,
    val height: Float = 0f,
)

@Serializable
data class DeviceMetricsDto(
    val screen_width_dp: Float = 412f,
    val screen_height_dp: Float = 915f,
    val density: Float = 2.625f,
    val xdpi: Float = 440f,
    val ydpi: Float = 440f,
    val is_landscape: Boolean = false,
    val has_vertical_hinge: Boolean = false,
    val has_horizontal_hinge: Boolean = false,
    val hinge_left_dp: Float = 0f,
    val hinge_right_dp: Float = 0f,
    val is_half_folded: Boolean = false,
    val bottom_inset_dp: Float = 24f,
)

@Serializable
data class LayoutConfigDto(
    val handedness: String = "Balanced",
    val forced_mode: String? = null,
    val show_number_row: Boolean = true,
    val show_bottom_utility_dock: Boolean = true,
    val show_trackpoint_nub: Boolean = false,
    val show_spacebar_slider_hint: Boolean = true,
    val split_center_spine: Boolean = true,
    val passport_side_rails: Boolean = true,
    val height_scale: Float = 1.0f,
    val key_gap_h_dp: Float = 4.5f,
    val key_gap_v_dp: Float = 7.5f,
    val side_padding_dp: Float = 6.0f,
    val bottom_lift_dp: Float = 8.0f,
    val split_gap_ratio: Float = 0.22f,
    val one_handed_width_ratio: Float = 0.78f,
)

@Serializable
data class EngineConfigDto(
    val theme: String = "GboardMint",
    val clear_glass: Boolean = false,
    val focus_mode: Boolean = false,
    val gboard_pill_style: Boolean = true,
    val primary_language: String = "English",
    val active_languages: List<String> = listOf("English"),
    val layout_variant: String = "Qwerty",
    val layout: LayoutConfigDto = LayoutConfigDto(),
    val auto_correct: Boolean = true,
    val auto_capitalize: Boolean = true,
    val double_space_period: Boolean = true,
    val swipe_typing: Boolean = true,
    val adaptive_hitboxes: Boolean = true,
    val flick_gestures: Boolean = true,
    val grammar_check_live: Boolean = true,
    val inline_calculator: Boolean = true,
    val emoji_predictions: Boolean = true,
    val haptics_enabled: Boolean = true,
    val haptic_strength: Float = 0.72f,
    val key_sound_enabled: Boolean = false,
    val long_press_delay_ms: Int = 260,
    val learn_personal_words: Boolean = true,
    val otp_auto_shred_sec: Long = 60L,
    val translate_provider: String = "OneKeyOffline",
    val translate_target_lang: String = "Spanish",
    val translate_formality: String = "Default",
    val translate_scrub_pii: Boolean = true,
    val translate_include_transliteration: Boolean = true,
    val private_app_packages: List<String> = listOf(
        "org.torproject.torbrowser",
        "com.duckduckgo.mobile.android",
        "com.x8bit.bitwarden",
        "keepass2android.keepass2android",
        "me.proton.android.pass",
    ),
)

@Serializable
data class KeyActionDto(
    val kind: String = "Text",
    val arg: String? = null,
)

@Serializable
data class KeyGeometryDto(
    val id: String = "",
    val label: String = "",
    val secondary_label: String? = null,
    val flick_up: String? = null,
    val alternates: List<String> = emptyList(),
    val rect: RectFDto = RectFDto(),
    val role: String = "Letter",
    val action: KeyActionDto = KeyActionDto(),
    val rotation_deg: Float = 0f,
    val row: Int = 0,
)

@Serializable
data class TrackPointAnchorDto(
    val center: Point2DDto = Point2DDto(),
    val radius_dp: Float = 12f,
    val enabled: Boolean = false,
)

@Serializable
data class ComputedKeyboardDto(
    val posture: String = "PhonePortrait",
    val mode: String = "Standard",
    val layer: String = "AlphaLower",
    val language: String = "English",
    val variant: String = "Qwerty",
    val is_rtl: Boolean = false,
    val total_width_dp: Float = 412f,
    val total_height_dp: Float = 270f,
    val toolbar_height_dp: Float = 38f,
    val key_font_sp: Float = 19.5f,
    val physical_total_height_mm: Float = 54.5f,
    val screen_height_fraction: Float = 0.35f,
    val content_rect: RectFDto = RectFDto(),
    val split_gap_rect: RectFDto? = null,
    val keys: List<KeyGeometryDto> = emptyList(),
    val trackpoint: TrackPointAnchorDto = TrackPointAnchorDto(),
    val spacebar_label: String = "English",
    val show_spacebar_slider: Boolean = true,
)

@Serializable
data class FieldContextDto(
    val package_name: String = "",
    val is_password: Boolean = false,
    val is_no_personalized_learning: Boolean = false,
    val is_email_field: Boolean = false,
    val is_uri_field: Boolean = false,
    val is_numeric_field: Boolean = false,
    val auto_cap_sentences: Boolean = true,
    val enter_label: String = "↵",
    val text_before_cursor: String = "",
)

@Serializable
data class SuggestionItemDto(
    val label: String = "",
    val insert_text: String = "",
    val kind: String = "Completion",
    val badge: String? = null,
    val confidence: Float = 0f,
)

@Serializable
data class InputCommandDto(
    val type: String = "",
    val text: String? = null,
    val before_chars: Int = 0,
    val after_chars: Int = 0,
    val replacement: String? = null,
    val append_space: Boolean = false,
    val delta_chars: Int = 0,
    val delta_lines: Int = 0,
    val key_name: String? = null,
    val style: String? = null,
    val panel: String? = null,
    val items: List<SuggestionItemDto> = emptyList(),
)

@Serializable
data class PrivacyStatusDto(
    val network_permission_present: Boolean = false,
    val incognito_active: Boolean = false,
    val incognito_reason: String? = null,
    val focus_mode_active: Boolean = false,
    val encrypted_vault_ready: Boolean = true,
    val bytes_transmitted: Long = 0L,
)

@Serializable
data class EngineResponseDto(
    val commands: List<InputCommandDto> = emptyList(),
    val suggestions: List<SuggestionItemDto> = emptyList(),
    val active_layer: String = "AlphaLower",
    val active_panel: String = "Keys",
    val active_language: String = "English",
    val composing_word: String = "",
    val live_grammar_issues: Int = 0,
    val privacy: PrivacyStatusDto = PrivacyStatusDto(),
)

@Serializable
data class GrammarIssueDto(
    val start_byte: Int = 0,
    val end_byte: Int = 0,
    val original: String = "",
    val replacement: String = "",
    val severity: String = "Grammar",
    val message: String = "",
)

@Serializable
data class GrammarReportDto(
    val original_text: String = "",
    val corrected_text: String = "",
    val issues: List<GrammarIssueDto> = emptyList(),
    val quality_score: Int = 100,
)

@Serializable
data class RewriteResultDto(
    val tone: String = "Proofread",
    val label: String = "Proofread",
    val output: String = "",
    val issues_fixed: Int = 0,
    val engine_source: String = "1-Key Offline Rust NLP",
)

@Serializable
data class WritingAssistBundleDto(
    val grammar_report: GrammarReportDto = GrammarReportDto(),
    val rewrite_cards: List<RewriteResultDto> = emptyList(),
)

@Serializable
data class ClipItemDto(
    val id: Long = 0L,
    val preview: String = "",
    val content: String = "",
    val category: String = "Text",
    val pinned: Boolean = false,
    val created_at_ms: Long = 0L,
    val expires_at_ms: Long? = null,
)

@Serializable
data class EmojiEntryDto(
    val symbol: String = "",
    val name: String = "",
    val category: String = "",
    val keywords: List<String> = emptyList(),
)

@Serializable
data class SnippetEntryDto(
    val trigger: String = "",
    val expansion: String = "",
    val description: String = "",
)

@Serializable
data class LocalStatsDto(
    val total_words_typed: Long = 0L,
    val typos_saved_by_hitbox: Long = 0L,
    val grammar_fixes_applied: Long = 0L,
    val swipes_decoded: Long = 0L,
    val personal_vocab_size: Int = 0,
    val calibrated_keys_count: Int = 0,
)

@Serializable
data class RedactedTokenDto(
    val placeholder: String = "",
    val original: String = "",
    val kind: String = "",
)

@Serializable
data class PiiRedactionMapDto(
    val scrubbed_text: String = "",
    val tokens: List<RedactedTokenDto> = emptyList(),
)

@Serializable
data class ProviderCredentialsDto(
    val deepl_api_key: String = "",
    val deepl_use_pro_endpoint: Boolean = false,
    val google_api_key: String = "",
    val bing_subscription_key: String = "",
    val bing_region: String = "global",
    val proton_relay_endpoint: String = "",
    val proton_session_token: String = "",
)

@Serializable
data class TranslateRequestDto(
    val text: String = "",
    val source_lang: String = "Auto",
    val target_lang: String = "Spanish",
    val provider: String = "OneKeyOffline",
    val formality: String = "Default",
    val context_hint: String? = null,
    val scrub_pii: Boolean = true,
    val include_transliteration: Boolean = true,
)

@Serializable
data class TranslateResultDto(
    val provider: String = "OneKeyOffline",
    val provider_label: String = "1-Key Offline",
    val detected_source: String = "English",
    val target_lang: String = "Spanish",
    val original_text: String = "",
    val translated_text: String = "",
    val transliteration: String? = null,
    val pii_items_shielded: Int = 0,
    val is_offline_result: Boolean = true,
    val confidence: Float = 1.0f,
    val engine_note: String = "",
)

@Serializable
data class ExternalHttpRequestDto(
    val provider: String = "",
    val method: String = "POST",
    val url: String = "",
    val headers: List<List<String>> = emptyList(),
    val body_json: String = "",
    val redaction_map: PiiRedactionMapDto = PiiRedactionMapDto(),
)
