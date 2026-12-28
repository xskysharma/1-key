use std::collections::VecDeque;

use onekey_grammar::{GrammarEngine, WritingStudio};
use onekey_layout::{
    compute_keyboard_layout_for_field, ComputedKeyboard, DeviceMetrics, InputFieldKind, KeyAction,
    KeyGeometry, KeyRole, LanguageId, LayoutLayer, LayoutMode, Point2D,
};
use onekey_swipe::{SwipeDecoder, SwipePoint};
use onekey_translate::{
    detect_language, ExternalHttpRequest, PiiRedactionMap, ProviderCredentials, TranslateLang,
    TranslateProviderId, TranslateRequest, TranslateResult, TranslationHub,
};
use onekey_vault::{ClipItem, ClipboardVault, VaultCrypto};

use crate::calculator::evaluate_inline;
use crate::emoji::{EmojiEngine, EmojiEntry};
use crate::hitbox::AdaptiveHitboxSolver;
use crate::lexicon::MultiLangLexicon;
use crate::snippets::{SnippetEngine, SnippetEntry};
use crate::types::*;

/// Saved deletion slice enabling 1-tap restore after SwiftKey-style Backspace swipe-delete.
#[derive(Debug, Clone)]
struct UndoWordSnapshot {
    deleted_text: String,
}

/// Complete unified Rust brain for 1-Key Android IME.
pub struct KeyboardEngine {
    pub config: EngineConfig,
    pub metrics: DeviceMetrics,
    pub field: FieldContext,
    pub active_layer: LayoutLayer,
    pub active_panel: KeyboardPanel,
    pub computed_layout: ComputedKeyboard,
    pub composing_word: String,
    pub last_committed_word: String,
    pub manual_incognito: bool,
    pub stats: LocalStats,

    lexicon: MultiLangLexicon,
    hitboxes: AdaptiveHitboxSolver,
    grammar: GrammarEngine,
    writing_studio: WritingStudio,
    vault: ClipboardVault,
    emoji: EmojiEngine,
    snippets: SnippetEngine,

    last_space_ms: u64,
    undo_delete_restore: Option<UndoWordSnapshot>,
    undo_stack: VecDeque<String>,
    redo_stack: VecDeque<String>,
}

impl KeyboardEngine {
    pub fn new(master_seed: Option<&[u8]>) -> Self {
        let config = EngineConfig::default();
        let metrics = DeviceMetrics::default();
        let field = FieldContext {
            enter_label: "↵".to_string(),
            auto_cap_sentences: true,
            ..Default::default()
        };
        let active_layer = LayoutLayer::AlphaUpper; // Start capitalized at start of empty field
        let computed_layout = compute_keyboard_layout_for_field(
            &metrics,
            &config.layout,
            config.primary_language,
            &config.active_languages,
            config.layout_variant,
            active_layer,
            &field.enter_label,
            InputFieldKind::Normal,
        );

        let crypto = match master_seed {
            Some(seed) if !seed.is_empty() => VaultCrypto::from_master_seed(seed, b"clipboard-vault"),
            _ => VaultCrypto::ephemeral(),
        };

        Self {
            config,
            metrics,
            field,
            active_layer,
            active_panel: KeyboardPanel::Keys,
            computed_layout,
            composing_word: String::new(),
            last_committed_word: String::new(),
            manual_incognito: false,
            stats: LocalStats::default(),
            lexicon: MultiLangLexicon::default(),
            hitboxes: AdaptiveHitboxSolver::default(),
            grammar: GrammarEngine::default(),
            writing_studio: WritingStudio::default(),
            vault: ClipboardVault::new(crypto),
            emoji: EmojiEngine::default(),
            snippets: SnippetEngine::default(),
            last_space_ms: 0,
            undo_delete_restore: None,
            undo_stack: VecDeque::with_capacity(32),
            redo_stack: VecDeque::with_capacity(32),
        }
    }

    pub fn is_incognito(&self) -> (bool, Option<String>) {
        if self.config.focus_mode {
            return (true, Some("Focus Mode active".to_string()));
        }
        if self.manual_incognito {
            return (true, Some("Stealth Mode enabled".to_string()));
        }
        if self.field.is_password {
            return (true, Some("Password field protected".to_string()));
        }
        if self.field.is_no_personalized_learning {
            return (true, Some("App requested private input".to_string()));
        }
        if self
            .config
            .private_app_packages
            .iter()
            .any(|p| p == &self.field.package_name)
        {
            return (true, Some("Private app guard active".to_string()));
        }
        (false, None)
    }

    pub fn privacy_status(&self) -> PrivacyStatus {
        let (incog, reason) = self.is_incognito();
        PrivacyStatus {
            network_permission_present: false,
            incognito_active: incog,
            incognito_reason: reason,
            focus_mode_active: self.config.focus_mode,
            encrypted_vault_ready: true,
            bytes_transmitted: 0,
        }
    }

    pub fn recompute_layout(&mut self) {
        let enter_label = if self.field.enter_label.is_empty() {
            "↵"
        } else {
            &self.field.enter_label
        };
        let field_kind = if self.field.is_email_field {
            InputFieldKind::Email
        } else if self.field.is_uri_field {
            InputFieldKind::Uri
        } else {
            InputFieldKind::Normal
        };
        self.computed_layout = compute_keyboard_layout_for_field(
            &self.metrics,
            &self.config.layout,
            self.config.primary_language,
            &self.config.active_languages,
            self.config.layout_variant,
            self.active_layer,
            enter_label,
            field_kind,
        );
    }

    /// Updates Android display / Foldable / Flip / Passport metrics and recalculates layout geometry.
    pub fn update_metrics(&mut self, metrics: DeviceMetrics) -> ComputedKeyboard {
        self.metrics = metrics;
        self.recompute_layout();
        self.computed_layout.clone()
    }

    /// Updates configuration (theme, handedness, Clear Glass, Focus Mode, languages, sliders, etc.).
    pub fn update_config(&mut self, config: EngineConfig) -> ComputedKeyboard {
        self.vault.set_otp_ttl_seconds(config.otp_auto_shred_sec);
        self.config = config;
        if self.config.active_languages.is_empty() {
            self.config.active_languages.push(self.config.primary_language);
        }
        self.recompute_layout();
        self.computed_layout.clone()
    }

    /// Called on Android `onStartInputView` when focusing a new text field.
    pub fn on_start_field(&mut self, field: FieldContext, now_ms: u64) -> EngineResponse {
        self.field = field;
        self.composing_word.clear();
        self.undo_delete_restore = None;
        self.active_panel = KeyboardPanel::Keys;

        self.active_layer = if self.field.is_numeric_field {
            LayoutLayer::Numpad
        } else if self.should_auto_capitalize() {
            LayoutLayer::AlphaUpper
        } else {
            LayoutLayer::AlphaLower
        };

        self.recompute_layout();
        self.build_response(vec![InputCommand::LayoutInvalidated], now_ms)
    }

    /// Core tap handler: runs Lumia Bayesian Adaptive Hitbox resolution -> processes key action -> updates predictions & live grammar.
    pub fn handle_tap(&mut self, x_dp: f32, y_dp: f32, now_ms: u64) -> EngineResponse {
        let touch = Point2D { x: x_dp, y: y_dp };
        let next_probs = if self.config.adaptive_hitboxes {
            self.lexicon
                .next_char_probabilities(&self.composing_word, &self.config.active_languages)
        } else {
            Default::default()
        };

        let resolved = self
            .hitboxes
            .resolve_touch(touch, &self.computed_layout.keys, &next_probs, self.config.adaptive_hitboxes)
            .map(|r| (r.key.clone(), r.rescued_near_miss));

        let Some((key, rescued)) = resolved else {
            return self.build_response(Vec::new(), now_ms);
        };

        let (incog, _) = self.is_incognito();
        if !incog && self.config.adaptive_hitboxes {
            self.hitboxes.record_sample(&key, touch);
            self.stats.calibrated_keys_count = self.hitboxes.calibrated_key_count();
        }
        if rescued {
            self.stats.typos_saved_by_hitbox = self.stats.typos_saved_by_hitbox.saturating_add(1);
        }

        self.execute_key_action(&key, now_ms)
    }

    /// Flick-Up gesture handler (Yandex / BlackBerry instant secondary symbol without waiting for long-press!).
    pub fn handle_flick_up(&mut self, x_dp: f32, y_dp: f32, now_ms: u64) -> EngineResponse {
        if !self.config.flick_gestures {
            return self.handle_tap(x_dp, y_dp, now_ms);
        }
        let touch = Point2D { x: x_dp, y: y_dp };
        let key = self
            .computed_layout
            .keys
            .iter()
            .find(|k| k.rect.contains(touch.x, touch.y))
            .cloned();

        let Some(k) = key else {
            return self.build_response(Vec::new(), now_ms);
        };

        if let Some(flick_text) = k.flick_up {
            let mut cmds = Vec::new();
            self.flush_composing_into(&mut cmds);
            cmds.push(InputCommand::Haptic { style: HapticStyle::ModifierTap });
            cmds.push(InputCommand::CommitText { text: flick_text.clone() });
            self.field.text_before_cursor.push_str(&flick_text);
            return self.build_response(cmds, now_ms);
        }

        self.execute_key_action(&k, now_ms)
    }

    /// Glide / Swipe shape-writing completion handler!
    pub fn handle_swipe(&mut self, trace: &[SwipePoint], now_ms: u64) -> EngineResponse {
        if !self.config.swipe_typing || trace.len() < 3 {
            return self.build_response(Vec::new(), now_ms);
        }

        let decoder = SwipeDecoder::from_keys(&self.computed_layout.keys);
        let words = self.lexicon.active_words(&self.config.active_languages);
        let candidates = decoder.decode(trace, words, 6);

        let Some(best) = candidates.first() else {
            return self.build_response(Vec::new(), now_ms);
        };

        let mut word = best.word.clone();
        if matches!(self.active_layer, LayoutLayer::AlphaUpper | LayoutLayer::AlphaCapsLock) {
            if self.active_layer == LayoutLayer::AlphaCapsLock {
                word = word.to_uppercase();
            } else {
                let mut chars = word.chars();
                if let Some(f) = chars.next() {
                    word = format!("{}{}", f.to_uppercase(), chars.as_str());
                }
            }
        }

        let mut cmds = Vec::new();
        self.flush_composing_into(&mut cmds);

        // Auto-prepend space if preceding char is alphanumeric
        let needs_leading_space = self
            .field
            .text_before_cursor
            .chars()
            .next_back()
            .map(|c| c.is_alphanumeric() || matches!(c, '.' | ',' | '!' | '?'))
            .unwrap_or(false);

        let commit = if needs_leading_space {
            format!(" {}", word)
        } else {
            word.clone()
        };

        self.push_undo_state();
        cmds.push(InputCommand::Haptic { style: HapticStyle::SwipeCommit });
        cmds.push(InputCommand::CommitText { text: commit.clone() });
        self.field.text_before_cursor.push_str(&commit);
        self.last_committed_word = word.clone();
        self.stats.swipes_decoded = self.stats.swipes_decoded.saturating_add(1);
        self.stats.total_words_typed = self.stats.total_words_typed.saturating_add(1);

        if self.active_layer == LayoutLayer::AlphaUpper {
            self.active_layer = LayoutLayer::AlphaLower;
            self.recompute_layout();
            cmds.push(InputCommand::LayoutInvalidated);
        }

        let mut resp = self.build_response(cmds, now_ms);
        // Surface alternative swipe candidates directly on the suggestion bar so user can 1-tap swap!
        resp.suggestions = candidates
            .into_iter()
            .skip(1)
            .take(4)
            .map(|c| SuggestionItem {
                label: c.word.clone(),
                insert_text: c.word,
                kind: SuggestionKind::AutoCorrect,
                badge: Some("swipe".to_string()),
                confidence: c.score,
            })
            .collect();
        resp
    }

    /// SwiftKey-style Backspace Swipe-Left Word Delete with 1-tap Undo Restore!
    pub fn handle_backspace_swipe_delete(&mut self, word_count: usize, now_ms: u64) -> EngineResponse {
        let count = word_count.clamp(1, 12);
        let mut cmds = Vec::new();
        self.flush_composing_into(&mut cmds);

        let text = &self.field.text_before_cursor;
        if text.is_empty() {
            return self.build_response(cmds, now_ms);
        }

        let chars: Vec<char> = text.chars().collect();
        let mut cut = chars.len();
        let mut deleted_words = 0usize;

        while cut > 0 && deleted_words < count {
            // Skip trailing spaces
            while cut > 0 && chars[cut - 1].is_whitespace() {
                cut -= 1;
            }
            // Skip word chars
            while cut > 0 && !chars[cut - 1].is_whitespace() {
                cut -= 1;
            }
            deleted_words += 1;
        }

        let delete_len = chars.len() - cut;
        if delete_len > 0 {
            let deleted: String = chars[cut..].iter().collect();
            self.push_undo_state();
            self.undo_delete_restore = Some(UndoWordSnapshot { deleted_text: deleted });
            self.field.text_before_cursor = chars[..cut].iter().collect();
            cmds.push(InputCommand::Haptic { style: HapticStyle::DeleteTap });
            cmds.push(InputCommand::DeleteSurrounding {
                before_chars: delete_len,
                after_chars: 0,
            });
        }

        self.build_response(cmds, now_ms)
    }

    /// Handles applying a tapped suggestion chip (completion, autocorrect, OTP, calculator, snippet, grammar fix, or undo restore).
    pub fn apply_suggestion(&mut self, item: &SuggestionItem, now_ms: u64) -> EngineResponse {
        let mut cmds = Vec::new();
        self.push_undo_state();

        match item.kind {
            SuggestionKind::UndoRestore => {
                if let Some(snap) = self.undo_delete_restore.take() {
                    cmds.push(InputCommand::CommitText { text: snap.deleted_text.clone() });
                    self.field.text_before_cursor.push_str(&snap.deleted_text);
                }
            }
            SuggestionKind::Calculator => {
                let text = format!(" {}", item.insert_text);
                cmds.push(InputCommand::CommitText { text: text.clone() });
                self.field.text_before_cursor.push_str(&text);
            }
            SuggestionKind::OtpCode => {
                self.flush_composing_into(&mut cmds);
                cmds.push(InputCommand::CommitText { text: item.insert_text.clone() });
                self.field.text_before_cursor.push_str(&item.insert_text);
            }
            SuggestionKind::GrammarFix => {
                let report = self.grammar.analyze(&self.field.text_before_cursor);
                self.field.text_before_cursor = report.corrected_text.clone();
                self.composing_word.clear();
                self.stats.grammar_fixes_applied = self.stats.grammar_fixes_applied.saturating_add(1);
                cmds.push(InputCommand::Haptic { style: HapticStyle::GrammarFix });
                cmds.push(InputCommand::ReplaceEntireField {
                    text: report.corrected_text,
                });
            }
            SuggestionKind::Snippet | SuggestionKind::Completion | SuggestionKind::AutoCorrect => {
                let replace_len = self.composing_word.chars().count();
                if replace_len > 0 {
                    self.trim_tail_chars(replace_len);
                }
                let final_text = format!("{} ", item.insert_text);
                cmds.push(InputCommand::ReplaceCurrentWord {
                    replacement: item.insert_text.clone(),
                    append_space: true,
                });
                self.field.text_before_cursor.push_str(&final_text);
                self.last_committed_word = item.insert_text.clone();
                self.composing_word.clear();
                self.stats.total_words_typed = self.stats.total_words_typed.saturating_add(1);
            }
            SuggestionKind::NextWord | SuggestionKind::Emoji => {
                let commit = format!("{} ", item.insert_text);
                cmds.push(InputCommand::CommitText { text: commit.clone() });
                self.field.text_before_cursor.push_str(&commit);
                if item.kind == SuggestionKind::Emoji {
                    self.emoji.record_use(&item.insert_text);
                }
            }
        }

        cmds.push(InputCommand::Haptic { style: HapticStyle::KeyTap });
        self.build_response(cmds, now_ms)
    }

    /// Generates full Grammar Analysis + all Samsung/iOS Writing Assist tone cards offline in Rust!
    pub fn analyze_writing_assist(&self, text: &str) -> WritingAssistBundle {
        let target = if text.trim().is_empty() {
            &self.field.text_before_cursor
        } else {
            text
        };
        WritingAssistBundle {
            grammar_report: self.grammar.analyze(target),
            rewrite_cards: self.writing_studio.generate_all_cards(target),
        }
    }

    // --- Deep Multi-Engine Translation Delegation (Offline, Proton, DeepL, Google, Microsoft Bing) ---

    pub fn translate_offline(&self, req: &TranslateRequest) -> TranslateResult {
        TranslationHub::translate_offline(req)
    }

    pub fn compare_translations_offline(&self, req: &TranslateRequest) -> Vec<TranslateResult> {
        TranslationHub::compare_providers_offline(req)
    }

    pub fn build_translate_http_request(
        &self,
        req: &TranslateRequest,
        creds: &ProviderCredentials,
    ) -> Option<ExternalHttpRequest> {
        TranslationHub::build_external_request(req, creds)
    }

    pub fn parse_translate_http_response(
        &self,
        provider: TranslateProviderId,
        raw_json: &str,
        req: &TranslateRequest,
        redaction_map: &PiiRedactionMap,
    ) -> Option<TranslateResult> {
        TranslationHub::parse_external_response(provider, raw_json, req, redaction_map)
    }

    pub fn detect_text_language(&self, text: &str) -> TranslateLang {
        detect_language(text)
    }

    // --- Clipboard Vault Delegation ---

    pub fn vault_push(&mut self, text: &str, now_ms: u64, sensitive: bool) -> Option<ClipItem> {
        let (incog, _) = self.is_incognito();
        if incog {
            return None;
        }
        self.vault.push(text, now_ms, sensitive)
    }

    pub fn vault_list(&mut self, now_ms: u64, query: Option<&str>) -> Vec<ClipItem> {
        self.vault.list(now_ms, query)
    }

    pub fn vault_toggle_pin(&mut self, id: u64) -> bool {
        self.vault.toggle_pin(id)
    }

    pub fn vault_delete(&mut self, id: u64) -> bool {
        self.vault.delete(id)
    }

    pub fn vault_wipe(&mut self) {
        self.vault.wipe_all();
    }

    pub fn vault_export_encrypted(&mut self, now_ms: u64) -> Result<String, String> {
        self.vault.export_encrypted(now_ms).map_err(|e| e.to_string())
    }

    pub fn vault_import_encrypted(&mut self, blob: &str) -> Result<usize, String> {
        self.vault.import_encrypted(blob).map_err(|e| e.to_string())
    }

    // --- Emoji & Snippets Delegation ---

    pub fn search_emoji(&self, query: &str, category: Option<&str>) -> Vec<EmojiEntry> {
        self.emoji.search(query, category)
    }

    pub fn list_snippets(&self) -> Vec<SnippetEntry> {
        self.snippets.list()
    }

    pub fn upsert_snippet(&mut self, trigger: &str, expansion: &str, desc: &str) {
        self.snippets.upsert(trigger, expansion, desc);
    }

    pub fn remove_snippet(&mut self, trigger: &str) -> bool {
        self.snippets.remove(trigger)
    }

    pub fn list_personal_words(&self) -> Vec<String> {
        self.lexicon.list_personal_words()
    }

    pub fn wipe_personal_data(&mut self) {
        self.lexicon.wipe_personal_dictionary();
        self.hitboxes.reset_calibration();
        self.stats.personal_vocab_size = 0;
        self.stats.calibrated_keys_count = 0;
    }

    pub fn set_panel(&mut self, panel: KeyboardPanel, now_ms: u64) -> EngineResponse {
        self.active_panel = panel;
        self.build_response(vec![InputCommand::OpenPanel { panel }], now_ms)
    }

    pub fn undo(&mut self, now_ms: u64) -> EngineResponse {
        if let Some(prev) = self.undo_stack.pop_back() {
            self.redo_stack.push_back(self.field.text_before_cursor.clone());
            self.field.text_before_cursor = prev.clone();
            self.composing_word.clear();
            return self.build_response(
                vec![
                    InputCommand::Haptic { style: HapticStyle::ModifierTap },
                    InputCommand::ReplaceEntireField { text: prev },
                ],
                now_ms,
            );
        }
        self.build_response(Vec::new(), now_ms)
    }

    pub fn redo(&mut self, now_ms: u64) -> EngineResponse {
        if let Some(next) = self.redo_stack.pop_back() {
            self.undo_stack.push_back(self.field.text_before_cursor.clone());
            self.field.text_before_cursor = next.clone();
            self.composing_word.clear();
            return self.build_response(
                vec![
                    InputCommand::Haptic { style: HapticStyle::ModifierTap },
                    InputCommand::ReplaceEntireField { text: next },
                ],
                now_ms,
            );
        }
        self.build_response(Vec::new(), now_ms)
    }

    // --- Internal Key Action State Machine ---

    fn execute_key_action(&mut self, key: &KeyGeometry, now_ms: u64) -> EngineResponse {
        let mut cmds = Vec::new();
        self.undo_delete_restore = None;

        match &key.action {
            KeyAction::Text(text) => {
                cmds.push(InputCommand::Haptic { style: HapticStyle::KeyTap });
                let is_alpha = key.role == KeyRole::Letter && text.chars().all(|c| c.is_alphabetic() || c == '\'');

                if is_alpha {
                    self.composing_word.push_str(text);
                    self.field.text_before_cursor.push_str(text);
                    cmds.push(InputCommand::SetComposingText {
                        text: self.composing_word.clone(),
                    });

                    // Drop single-shot Shift back to lowercase after first letter
                    if self.active_layer == LayoutLayer::AlphaUpper {
                        self.active_layer = LayoutLayer::AlphaLower;
                        self.recompute_layout();
                        cmds.push(InputCommand::LayoutInvalidated);
                    }
                } else {
                    self.flush_composing_into(&mut cmds);
                    // Zero-mistake punctuation snap: if user taps `. , ! ? ; :` right after an auto-inserted
                    // trailing space (e.g. after picking a suggestion), cleanly pull punctuation back onto the word!
                    if matches!(text.as_str(), "." | "," | "!" | "?" | ";" | ":")
                        && self.field.text_before_cursor.ends_with(' ')
                        && self
                            .field
                            .text_before_cursor
                            .trim_end()
                            .chars()
                            .next_back()
                            .map(|c| c.is_alphanumeric())
                            .unwrap_or(false)
                    {
                        self.trim_tail_chars(1);
                        cmds.push(InputCommand::DeleteSurrounding {
                            before_chars: 1,
                            after_chars: 0,
                        });
                        cmds.push(InputCommand::CommitText {
                            text: format!("{} ", text),
                        });
                        self.field.text_before_cursor.push_str(text);
                        self.field.text_before_cursor.push(' ');
                    } else {
                        cmds.push(InputCommand::CommitText { text: text.clone() });
                        self.field.text_before_cursor.push_str(text);
                    }

                    // Auto-capitalize after sentence-ending punctuation
                    if matches!(text.as_str(), "." | "!" | "?") && self.should_auto_capitalize() {
                        if self.active_layer == LayoutLayer::AlphaLower {
                            self.active_layer = LayoutLayer::AlphaUpper;
                            self.recompute_layout();
                            cmds.push(InputCommand::LayoutInvalidated);
                        }
                    }
                }
            }
            KeyAction::Space => {
                cmds.push(InputCommand::Haptic { style: HapticStyle::KeyTap });

                // Check double-space period shortcut (iOS / Gboard classic)
                if self.config.double_space_period
                    && self.composing_word.is_empty()
                    && now_ms.saturating_sub(self.last_space_ms) <= 380
                    && self.field.text_before_cursor.ends_with(' ')
                    && self
                        .field
                        .text_before_cursor
                        .trim_end()
                        .chars()
                        .next_back()
                        .map(|c| c.is_alphanumeric())
                        .unwrap_or(false)
                {
                    self.trim_tail_chars(1);
                    self.field.text_before_cursor.push_str(". ");
                    cmds.push(InputCommand::DeleteSurrounding { before_chars: 1, after_chars: 0 });
                    cmds.push(InputCommand::CommitText { text: ". ".to_string() });
                    self.last_space_ms = 0;

                    if self.should_auto_capitalize() {
                        self.active_layer = LayoutLayer::AlphaUpper;
                        self.recompute_layout();
                        cmds.push(InputCommand::LayoutInvalidated);
                    }
                    return self.build_response(cmds, now_ms);
                }

                // Inline snippet expansion or instant auto-correction / grammar quick-fix on Space!
                if !self.composing_word.is_empty() {
                    let typed = self.composing_word.clone();
                    let replacement = if let Some(snip) = self.snippets.lookup(&typed) {
                        Some(snip.expansion.clone())
                    } else if self.config.auto_correct {
                        self.grammar
                            .quick_fix_word(
                                &typed,
                                if self.last_committed_word.is_empty() {
                                    None
                                } else {
                                    Some(self.last_committed_word.as_str())
                                },
                            )
                            .or_else(|| {
                                self.lexicon
                                    .try_split_missed_space(&typed, &self.config.active_languages)
                            })
                    } else {
                        None
                    };

                    if let Some(fixed) = replacement {
                        self.push_undo_state();
                        let len = typed.chars().count();
                        self.trim_tail_chars(len);
                        self.field.text_before_cursor.push_str(&fixed);
                        self.field.text_before_cursor.push(' ');
                        cmds.push(InputCommand::ReplaceCurrentWord {
                            replacement: fixed.clone(),
                            append_space: true,
                        });
                        self.last_committed_word = fixed;
                        self.composing_word.clear();
                    } else {
                        self.learn_if_allowed(&typed);
                        self.last_committed_word = typed;
                        self.composing_word.clear();
                        cmds.push(InputCommand::FinishComposing);
                        cmds.push(InputCommand::CommitText { text: " ".to_string() });
                        self.field.text_before_cursor.push(' ');
                    }
                    self.stats.total_words_typed = self.stats.total_words_typed.saturating_add(1);
                } else {
                    cmds.push(InputCommand::CommitText { text: " ".to_string() });
                    self.field.text_before_cursor.push(' ');
                }
                self.last_space_ms = now_ms;
            }
            KeyAction::Backspace => {
                cmds.push(InputCommand::Haptic { style: HapticStyle::DeleteTap });
                if !self.composing_word.is_empty() {
                    self.composing_word.pop();
                    self.trim_tail_chars(1);
                    if self.composing_word.is_empty() {
                        cmds.push(InputCommand::SetComposingText { text: String::new() });
                        cmds.push(InputCommand::FinishComposing);
                    } else {
                        cmds.push(InputCommand::SetComposingText {
                            text: self.composing_word.clone(),
                        });
                    }
                } else {
                    self.trim_tail_chars(1);
                    cmds.push(InputCommand::DeleteSurrounding { before_chars: 1, after_chars: 0 });
                }
            }
            KeyAction::Shift => {
                cmds.push(InputCommand::Haptic { style: HapticStyle::ModifierTap });
                self.active_layer = match self.active_layer {
                    LayoutLayer::AlphaLower => LayoutLayer::AlphaUpper,
                    LayoutLayer::AlphaUpper => LayoutLayer::AlphaCapsLock,
                    LayoutLayer::AlphaCapsLock => LayoutLayer::AlphaLower,
                    other => other,
                };
                self.recompute_layout();
                cmds.push(InputCommand::LayoutInvalidated);
            }
            KeyAction::Enter => {
                cmds.push(InputCommand::Haptic { style: HapticStyle::ModifierTap });
                self.flush_composing_into(&mut cmds);
                cmds.push(InputCommand::PerformEnterAction);
                self.field.text_before_cursor.push('\n');
                if self.should_auto_capitalize() {
                    self.active_layer = LayoutLayer::AlphaUpper;
                    self.recompute_layout();
                    cmds.push(InputCommand::LayoutInvalidated);
                }
            }
            KeyAction::SwitchLayer(layer) => {
                cmds.push(InputCommand::Haptic { style: HapticStyle::ModifierTap });
                self.flush_composing_into(&mut cmds);
                self.active_layer = *layer;
                self.recompute_layout();
                cmds.push(InputCommand::LayoutInvalidated);
            }
            KeyAction::SwitchLanguage => {
                cmds.push(InputCommand::Haptic { style: HapticStyle::ModifierTap });
                self.cycle_language();
                self.recompute_layout();
                cmds.push(InputCommand::LayoutInvalidated);
            }
            KeyAction::OpenEmoji => {
                self.active_panel = KeyboardPanel::Emoji;
                cmds.push(InputCommand::OpenPanel { panel: KeyboardPanel::Emoji });
            }
            KeyAction::OpenVoice => {
                self.active_panel = KeyboardPanel::Voice;
                cmds.push(InputCommand::OpenPanel { panel: KeyboardPanel::Voice });
            }
            KeyAction::OpenWritingAssist => {
                self.active_panel = KeyboardPanel::WritingAssist;
                cmds.push(InputCommand::OpenPanel { panel: KeyboardPanel::WritingAssist });
            }
            KeyAction::OpenClipboard => {
                self.active_panel = KeyboardPanel::Clipboard;
                cmds.push(InputCommand::OpenPanel { panel: KeyboardPanel::Clipboard });
            }
            KeyAction::OpenTextEdit => {
                self.active_panel = KeyboardPanel::TextEdit;
                cmds.push(InputCommand::OpenPanel { panel: KeyboardPanel::TextEdit });
            }
            KeyAction::Undo => return self.undo(now_ms),
            KeyAction::Redo => return self.redo(now_ms),
            KeyAction::SelectAll => {
                cmds.push(InputCommand::SendKeyEvent { key_name: "SELECT_ALL".to_string() });
            }
            KeyAction::CursorLeft => {
                cmds.push(InputCommand::Haptic { style: HapticStyle::CursorTick });
                cmds.push(InputCommand::MoveCursor { delta_chars: -1 });
            }
            KeyAction::CursorRight => {
                cmds.push(InputCommand::Haptic { style: HapticStyle::CursorTick });
                cmds.push(InputCommand::MoveCursor { delta_chars: 1 });
            }
            KeyAction::CursorUp => {
                cmds.push(InputCommand::Haptic { style: HapticStyle::CursorTick });
                cmds.push(InputCommand::MoveCursorVertical { delta_lines: -1 });
            }
            KeyAction::CursorDown => {
                cmds.push(InputCommand::Haptic { style: HapticStyle::CursorTick });
                cmds.push(InputCommand::MoveCursorVertical { delta_lines: 1 });
            }
            KeyAction::Tab => {
                cmds.push(InputCommand::CommitText { text: "\t".to_string() });
                self.field.text_before_cursor.push('\t');
            }
            KeyAction::Escape => {
                cmds.push(InputCommand::SendKeyEvent { key_name: "ESCAPE".to_string() });
            }
            KeyAction::ToggleOneHandedSide => {
                self.config.layout.forced_mode = match self.computed_layout.mode {
                    LayoutMode::OneHandedLeft => Some(LayoutMode::OneHandedRight),
                    LayoutMode::OneHandedRight => Some(LayoutMode::OneHandedLeft),
                    LayoutMode::LumiaArcLeft => Some(LayoutMode::LumiaArcRight),
                    LayoutMode::LumiaArcRight => Some(LayoutMode::LumiaArcLeft),
                    other => Some(other),
                };
                self.recompute_layout();
                cmds.push(InputCommand::LayoutInvalidated);
            }
            KeyAction::ExitOneHanded => {
                self.config.layout.forced_mode = None;
                self.recompute_layout();
                cmds.push(InputCommand::LayoutInvalidated);
            }
        }

        self.build_response(cmds, now_ms)
    }

    fn cycle_language(&mut self) {
        if self.config.active_languages.len() <= 1 {
            let all = [
                LanguageId::English,
                LanguageId::Spanish,
                LanguageId::French,
                LanguageId::German,
                LanguageId::Russian,
                LanguageId::Arabic,
                LanguageId::Hindi,
                LanguageId::Hinglish,
            ];
            let pos = all
                .iter()
                .position(|&l| l == self.config.primary_language)
                .unwrap_or(0);
            self.config.primary_language = all[(pos + 1) % all.len()];
            self.config.active_languages = vec![self.config.primary_language];
        } else {
            let pos = self
                .config
                .active_languages
                .iter()
                .position(|&l| l == self.config.primary_language)
                .unwrap_or(0);
            self.config.primary_language =
                self.config.active_languages[(pos + 1) % self.config.active_languages.len()];
        }
        self.config.layout_variant = self.config.primary_language.default_variant();
    }

    fn flush_composing_into(&mut self, cmds: &mut Vec<InputCommand>) {
        if !self.composing_word.is_empty() {
            let w = std::mem::take(&mut self.composing_word);
            self.learn_if_allowed(&w);
            self.last_committed_word = w;
            cmds.push(InputCommand::FinishComposing);
        }
    }

    fn learn_if_allowed(&mut self, word: &str) {
        let (incog, _) = self.is_incognito();
        if !incog && self.config.learn_personal_words {
            self.lexicon.learn_word(word);
            self.stats.personal_vocab_size = self.lexicon.personal_vocab_size();
        }
    }

    fn should_auto_capitalize(&self) -> bool {
        if !self.config.auto_capitalize || !self.field.auto_cap_sentences || self.field.is_password || self.field.is_uri_field || self.field.is_email_field {
            return false;
        }
        let trimmed = self.field.text_before_cursor.trim_end();
        trimmed.is_empty() || matches!(trimmed.chars().next_back(), Some('.' | '!' | '?' | '\n'))
    }

    fn trim_tail_chars(&mut self, count: usize) {
        for _ in 0..count {
            self.field.text_before_cursor.pop();
        }
    }

    fn push_undo_state(&mut self) {
        if self.undo_stack.len() >= 32 {
            self.undo_stack.pop_front();
        }
        self.undo_stack.push_back(self.field.text_before_cursor.clone());
        self.redo_stack.clear();
    }

    fn build_response(&mut self, mut commands: Vec<InputCommand>, now_ms: u64) -> EngineResponse {
        let suggestions = self.compute_suggestions(now_ms);
        let is_hinglish_text = self
            .config
            .active_languages
            .contains(&LanguageId::Hinglish)
            && self
                .field
                .text_before_cursor
                .to_lowercase()
                .split_whitespace()
                .any(|w| {
                    matches!(
                        w.trim_matches(|c: char| !c.is_alphabetic()),
                        "kya" | "hai" | "hain" | "nahi" | "nahin" | "haan" | "hoon" | "bhai"
                            | "yaar" | "theek" | "accha" | "achha" | "bahut" | "mein" | "toh"
                            | "kaise" | "kahan" | "chalo" | "milte"
                    )
                });
        let live_grammar_issues = if self.config.grammar_check_live
            && !self.config.focus_mode
            && !is_hinglish_text
        {
            self.grammar.analyze(&self.field.text_before_cursor).issues.len()
        } else {
            0
        };

        commands.push(InputCommand::UpdateSuggestions {
            items: suggestions.clone(),
        });

        EngineResponse {
            commands,
            suggestions,
            active_layer: self.active_layer,
            active_panel: self.active_panel,
            active_language: self.config.primary_language,
            composing_word: self.composing_word.clone(),
            live_grammar_issues,
            privacy: self.privacy_status(),
        }
    }

    fn compute_suggestions(&mut self, now_ms: u64) -> Vec<SuggestionItem> {
        if self.config.focus_mode || self.field.is_password {
            return Vec::new();
        }

        let mut out = Vec::with_capacity(6);

        // Priority 0: 1-tap Undo Restore after SwiftKey backspace swipe-delete
        if let Some(ref snap) = self.undo_delete_restore {
            out.push(SuggestionItem {
                label: format!("↶ {}", snap.deleted_text.trim()),
                insert_text: snap.deleted_text.clone(),
                kind: SuggestionKind::UndoRestore,
                badge: Some("undo".to_string()),
                confidence: 10.0,
            });
        }

        // Priority 1: Unexpired OTP code pill from encrypted vault!
        if let Some(otp) = self.vault.active_otp(now_ms) {
            out.push(SuggestionItem {
                label: format!("OTP {}", otp),
                insert_text: otp,
                kind: SuggestionKind::OtpCode,
                badge: Some("vault".to_string()),
                confidence: 9.9,
            });
        }

        // Priority 2: Inline Calculator / Unit Converter (`24*7=` or `100km to mi=`)
        if self.config.inline_calculator {
            if let Some((label, value)) = evaluate_inline(&self.field.text_before_cursor) {
                out.push(SuggestionItem {
                    label,
                    insert_text: value,
                    kind: SuggestionKind::Calculator,
                    badge: Some("calc".to_string()),
                    confidence: 9.8,
                });
            }
        }

        // Priority 3: Snippet expansion preview (`;shrug`, `;omw`, etc.)
        if !self.composing_word.is_empty() {
            if let Some(snip) = self.snippets.lookup(&self.composing_word) {
                out.push(SuggestionItem {
                    label: snip.expansion.clone(),
                    insert_text: snip.expansion.clone(),
                    kind: SuggestionKind::Snippet,
                    badge: Some("macro".to_string()),
                    confidence: 9.7,
                });
            }
        }

        // Priority 4: Live Grammar Fix Pill when issues exist in current sentence (skipped for Hinglish code-switching!)
        let is_hinglish_ctx = self.config.active_languages.contains(&LanguageId::Hinglish)
            && self.field.text_before_cursor.to_lowercase().split_whitespace().any(|w| {
                matches!(
                    w.trim_matches(|c: char| !c.is_alphabetic()),
                    "kya" | "hai" | "nahi" | "haan" | "hoon" | "bhai" | "yaar" | "theek" | "accha" | "mein" | "toh"
                )
            });
        if self.config.grammar_check_live && self.composing_word.is_empty() && !is_hinglish_ctx {
            let report = self.grammar.analyze(&self.field.text_before_cursor);
            if let Some(first_issue) = report.issues.first() {
                out.push(SuggestionItem {
                    label: format!("✓ {}", first_issue.replacement),
                    insert_text: report.corrected_text,
                    kind: SuggestionKind::GrammarFix,
                    badge: Some(format!("{} fix", report.issues.len())),
                    confidence: 9.5,
                });
            }
        }

        // Priority 5: Zero-mistake space-slip split + Prefix completions & multilingual autocorrect
        if !self.composing_word.is_empty() {
            if let Some(split) = self
                .lexicon
                .try_split_missed_space(&self.composing_word, &self.config.active_languages)
            {
                out.push(SuggestionItem {
                    label: split.clone(),
                    insert_text: split,
                    kind: SuggestionKind::AutoCorrect,
                    badge: Some("split".to_string()),
                    confidence: 9.6,
                });
            }
            let preds = self
                .lexicon
                .predict_completions(&self.composing_word, &self.config.active_languages, 4);
            for (word, score, is_corr) in preds {
                out.push(SuggestionItem {
                    label: word.clone(),
                    insert_text: word,
                    kind: if is_corr {
                        SuggestionKind::AutoCorrect
                    } else {
                        SuggestionKind::Completion
                    },
                    badge: None,
                    confidence: score,
                });
            }

            // Priority 6: Inline Emoji prediction for current word
            if self.config.emoji_predictions {
                if let Some(e) = self.emoji.predict_for_word(&self.composing_word) {
                    out.push(SuggestionItem {
                        label: e.symbol.clone(),
                        insert_text: e.symbol.clone(),
                        kind: SuggestionKind::Emoji,
                        badge: None,
                        confidence: 8.2,
                    });
                }
            }
        } else {
            let nexts = self.lexicon.predict_next_words(&self.last_committed_word, 4);
            for (w, score) in nexts {
                out.push(SuggestionItem {
                    label: w.clone(),
                    insert_text: w,
                    kind: SuggestionKind::NextWord,
                    badge: None,
                    confidence: score,
                });
            }
        }

        out.truncate(5);
        out
    }
}
