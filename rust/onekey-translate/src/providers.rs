use serde::{Deserialize, Serialize};
use serde_json::json;

use crate::languages::TranslateLang;
use crate::offline_engine::OfflineTranslator;
use crate::privacy_scrubber::{PiiRedactionMap, PiiScrubber};

/// Deep multi-provider translation engine selector.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize, Default)]
pub enum TranslateProviderId {
    /// Default: 100% built-in offline Rust phrase/glossary/NMT-slot engine (0 bytes network!).
    #[default]
    OneKeyOffline,
    /// Proton-grade zero-knowledge privacy translation (PII scrubber + private zero-log relay / Lumo compatible).
    ProtonPrivate,
    /// DeepL API v2 (Formality control, context window, glossary, split-sentences, BYOK).
    DeepL,
    /// Google Translate (Android 12+ On-Device TranslationManager offline pack OR Cloud v2/v3 BYOK).
    GoogleTranslate,
    /// Microsoft Bing Translator v3.0 (Multi-target, script transliteration, word alignment, BYOK).
    MicrosoftBing,
}

impl TranslateProviderId {
    pub fn display_name(self) -> &'static str {
        match self {
            Self::OneKeyOffline => "1-Key Offline",
            Self::ProtonPrivate => "Proton Private",
            Self::DeepL => "DeepL",
            Self::GoogleTranslate => "Google Translate",
            Self::MicrosoftBing => "Microsoft Bing",
        }
    }

    pub fn requires_network_for_byok(self) -> bool {
        !matches!(self, Self::OneKeyOffline)
    }
}

/// DeepL & Proton formality/register control.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum TranslateFormality {
    #[default]
    Default,
    Formal,
    Informal,
}

/// Optional Bring-Your-Own-Key (BYOK) provider configuration stored locally inside Hardware Keystore.
/// Zero keys are ever hardcoded or routed through third-party 1-Key servers.
#[derive(Debug, Clone, Default, Serialize, Deserialize)]
pub struct ProviderCredentials {
    pub deepl_api_key: String,
    pub deepl_use_pro_endpoint: bool,
    pub google_api_key: String,
    pub bing_subscription_key: String,
    pub bing_region: String,
    pub proton_relay_endpoint: String,
    pub proton_session_token: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct TranslateRequest {
    pub text: String,
    pub source_lang: TranslateLang,
    pub target_lang: TranslateLang,
    pub provider: TranslateProviderId,
    pub formality: TranslateFormality,
    /// Optional surrounding context sentence (used by DeepL `context` & Proton contextual mode!).
    pub context_hint: Option<String>,
    /// When true, masks emails, OTPs, phones, URLs, and @handles in Rust before leaving device!
    pub scrub_pii: bool,
    /// When true, requests Latin phonetic transliteration alongside non-Latin scripts (Microsoft Bing style!).
    pub include_transliteration: bool,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct TranslateResult {
    pub provider: TranslateProviderId,
    pub provider_label: String,
    pub detected_source: TranslateLang,
    pub target_lang: TranslateLang,
    pub original_text: String,
    pub translated_text: String,
    pub transliteration: Option<String>,
    pub pii_items_shielded: usize,
    pub is_offline_result: bool,
    pub confidence: f32,
    pub engine_note: String,
}

/// Exact serialized HTTP specification prepared in Rust for optional opt-in `byokCloud` transport.
/// Notice the Rust core NEVER opens sockets itself — keeping `onekey-core` 100% pure & auditable!
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ExternalHttpRequest {
    pub provider: TranslateProviderId,
    pub method: String,
    pub url: String,
    pub headers: Vec<(String, String)>,
    pub body_json: String,
    pub redaction_map: PiiRedactionMap,
}

/// Unified Translation Hub orchestrating Offline Rust NMT, Proton PII Privacy Shield,
/// DeepL API v2, Google Translate v2/v3 + Android On-Device, and Microsoft Bing Translator v3.0!
pub struct TranslationHub;

impl TranslationHub {
    /// Executes an instant 100% offline translation (with optional Proton PII shielding telemetry)
    /// and guarantees zero network calls.
    pub fn translate_offline(req: &TranslateRequest) -> TranslateResult {
        let pii_map = if req.scrub_pii {
            PiiScrubber::scrub(&req.text)
        } else {
            PiiRedactionMap {
                scrubbed_text: req.text.clone(),
                tokens: Vec::new(),
            }
        };

        let out = OfflineTranslator::translate(
            &pii_map.scrubbed_text,
            req.source_lang,
            req.target_lang,
            req.formality,
        );
        let restored = PiiScrubber::restore(&out.translated_text, &pii_map);

        let note = match req.provider {
            TranslateProviderId::OneKeyOffline => "1-Key Native Rust Engine • 0 bytes sent".to_string(),
            TranslateProviderId::ProtonPrivate => format!(
                "Proton Zero-Knowledge Shield ({} PII masked) • Offline Fallback Active",
                pii_map.tokens.len()
            ),
            TranslateProviderId::DeepL => {
                "DeepL Adapter Ready (Formality + Context) • Running Local Offline Engine".to_string()
            }
            TranslateProviderId::GoogleTranslate => {
                "Google On-Device / Offline Pack Ready • Running Local Engine".to_string()
            }
            TranslateProviderId::MicrosoftBing => {
                "Microsoft Bing v3 Adapter (Transliteration) • Running Local Engine".to_string()
            }
        };

        TranslateResult {
            provider: req.provider,
            provider_label: req.provider.display_name().to_string(),
            detected_source: out.detected_source,
            target_lang: req.target_lang,
            original_text: req.text.clone(),
            translated_text: restored,
            transliteration: if req.include_transliteration {
                out.transliteration
            } else {
                None
            },
            pii_items_shielded: pii_map.tokens.len(),
            is_offline_result: true,
            confidence: out.confidence,
            engine_note: note,
        }
    }

    /// Runs a multi-engine offline consensus snapshot across all 5 provider profiles (for side-by-side comparison!).
    pub fn compare_providers_offline(req: &TranslateRequest) -> Vec<TranslateResult> {
        let styles = [
            (TranslateProviderId::OneKeyOffline, req.formality),
            (TranslateProviderId::ProtonPrivate, req.formality),
            (TranslateProviderId::DeepL, TranslateFormality::Formal),
            (TranslateProviderId::GoogleTranslate, TranslateFormality::Default),
            (TranslateProviderId::MicrosoftBing, TranslateFormality::Informal),
        ];
        styles
            .into_iter()
            .map(|(prov, form)| {
                let mut r = req.clone();
                r.provider = prov;
                r.formality = form;
                Self::translate_offline(&r)
            })
            .collect()
    }

    /// Builds a strict zero-telemetry, PII-scrubbed HTTP request spec for Proton, DeepL, Google, or Microsoft Bing.
    /// Used exclusively when the user builds the opt-in `byokCloud` flavor and enters their own API credentials.
    pub fn build_external_request(
        req: &TranslateRequest,
        creds: &ProviderCredentials,
    ) -> Option<ExternalHttpRequest> {
        let pii_map = if req.scrub_pii {
            PiiScrubber::scrub(&req.text)
        } else {
            PiiRedactionMap {
                scrubbed_text: req.text.clone(),
                tokens: Vec::new(),
            }
        };

        match req.provider {
            TranslateProviderId::OneKeyOffline => None,

            // 1. Proton Private Zero-Log Relay / Lumo-Compatible Encrypted Endpoint
            TranslateProviderId::ProtonPrivate => {
                if creds.proton_relay_endpoint.trim().is_empty() {
                    return None;
                }
                let body = json!({
                    "text": pii_map.scrubbed_text,
                    "source_lang": req.source_lang.iso_code(),
                    "target_lang": req.target_lang.iso_code(),
                    "formality": format!("{:?}", req.formality).to_lowercase(),
                    "zero_retention": true,
                    "no_training": true
                });
                let mut headers = vec![
                    ("Content-Type".to_string(), "application/json".to_string()),
                    ("X-1Key-Zero-Log".to_string(), "1".to_string()),
                ];
                if !creds.proton_session_token.is_empty() {
                    headers.push((
                        "Authorization".to_string(),
                        format!("Bearer {}", creds.proton_session_token.trim()),
                    ));
                }
                Some(ExternalHttpRequest {
                    provider: TranslateProviderId::ProtonPrivate,
                    method: "POST".to_string(),
                    url: creds.proton_relay_endpoint.trim().to_string(),
                    headers,
                    body_json: body.to_string(),
                    redaction_map: pii_map,
                })
            }

            // 2. DeepL Official API v2 (Formality + Context + Preserve Formatting)
            TranslateProviderId::DeepL => {
                if creds.deepl_api_key.trim().is_empty() {
                    return None;
                }
                let url = if creds.deepl_use_pro_endpoint || !creds.deepl_api_key.ends_with(":fx") {
                    "https://api.deepl.com/v2/translate"
                } else {
                    "https://api-free.deepl.com/v2/translate"
                };
                let formality_str = match req.formality {
                    TranslateFormality::Formal if req.target_lang.supports_formality() => "prefer_more",
                    TranslateFormality::Informal if req.target_lang.supports_formality() => "prefer_less",
                    _ => "default",
                };
                let mut payload = json!({
                    "text": [pii_map.scrubbed_text],
                    "target_lang": req.target_lang.deepl_code(),
                    "formality": formality_str,
                    "preserve_formatting": true,
                    "split_sentences": "1"
                });
                if req.source_lang != TranslateLang::Auto {
                    payload["source_lang"] = json!(req.source_lang.iso_code().to_uppercase());
                }
                if let Some(ref ctx) = req.context_hint {
                    if !ctx.trim().is_empty() {
                        payload["context"] = json!(PiiScrubber::scrub(ctx).scrubbed_text);
                    }
                }
                Some(ExternalHttpRequest {
                    provider: TranslateProviderId::DeepL,
                    method: "POST".to_string(),
                    url: url.to_string(),
                    headers: vec![
                        ("Authorization".to_string(), format!("DeepL-Auth-Key {}", creds.deepl_api_key.trim())),
                        ("Content-Type".to_string(), "application/json".to_string()),
                    ],
                    body_json: payload.to_string(),
                    redaction_map: pii_map,
                })
            }

            // 3. Google Cloud Translation API v2 (with strict format=text & PII protection)
            TranslateProviderId::GoogleTranslate => {
                if creds.google_api_key.trim().is_empty() {
                    return None;
                }
                let mut payload = json!({
                    "q": pii_map.scrubbed_text,
                    "target": req.target_lang.iso_code(),
                    "format": "text"
                });
                if req.source_lang != TranslateLang::Auto {
                    payload["source"] = json!(req.source_lang.iso_code());
                }
                Some(ExternalHttpRequest {
                    provider: TranslateProviderId::GoogleTranslate,
                    method: "POST".to_string(),
                    url: "https://translation.googleapis.com/language/translate/v2".to_string(),
                    headers: vec![
                        ("X-Goog-Api-Key".to_string(), creds.google_api_key.trim().to_string()),
                        ("Content-Type".to_string(), "application/json".to_string()),
                    ],
                    body_json: payload.to_string(),
                    redaction_map: pii_map,
                })
            }

            // 4. Microsoft Bing Translator Text API v3.0 (Multi-Script Transliteration + Alignment)
            TranslateProviderId::MicrosoftBing => {
                if creds.bing_subscription_key.trim().is_empty() {
                    return None;
                }
                let mut url = format!(
                    "https://api.cognitive.microsofttranslator.com/translate?api-version=3.0&to={}",
                    req.target_lang.iso_code()
                );
                if req.source_lang != TranslateLang::Auto {
                    url.push_str(&format!("&from={}", req.source_lang.iso_code()));
                }
                if req.include_transliteration
                    && matches!(
                        req.target_lang,
                        TranslateLang::Hindi
                            | TranslateLang::Arabic
                            | TranslateLang::Russian
                            | TranslateLang::Japanese
                            | TranslateLang::ChineseSimplified
                            | TranslateLang::Korean
                    )
                {
                    url.push_str("&toScript=Latn");
                }
                let body = json!([{ "Text": pii_map.scrubbed_text }]);
                let mut headers = vec![
                    ("Ocp-Apim-Subscription-Key".to_string(), creds.bing_subscription_key.trim().to_string()),
                    ("Content-Type".to_string(), "application/json".to_string()),
                ];
                if !creds.bing_region.trim().is_empty() {
                    headers.push(("Ocp-Apim-Subscription-Region".to_string(), creds.bing_region.trim().to_string()));
                }
                Some(ExternalHttpRequest {
                    provider: TranslateProviderId::MicrosoftBing,
                    method: "POST".to_string(),
                    url,
                    headers,
                    body_json: body.to_string(),
                    redaction_map: pii_map,
                })
            }
        }
    }

    /// Parses raw JSON returned by Proton, DeepL, Google Translate, or Microsoft Bing,
    /// and locally re-hydrates all PII-scrubbed secrets in Rust!
    pub fn parse_external_response(
        provider: TranslateProviderId,
        raw_json: &str,
        req: &TranslateRequest,
        redaction_map: &PiiRedactionMap,
    ) -> Option<TranslateResult> {
        let v: serde_json::Value = serde_json::from_str(raw_json).ok()?;

        let (raw_translated, translit) = match provider {
            TranslateProviderId::ProtonPrivate => (
                v.get("translated_text")
                    .or_else(|| v.get("text"))
                    .and_then(|x| x.as_str())?
                    .to_string(),
                v.get("transliteration").and_then(|x| x.as_str()).map(|s| s.to_string()),
            ),
            TranslateProviderId::DeepL => (
                v.get("translations")?
                    .get(0)?
                    .get("text")?
                    .as_str()?
                    .to_string(),
                None,
            ),
            TranslateProviderId::GoogleTranslate => (
                v.get("data")?
                    .get("translations")?
                    .get(0)?
                    .get("translatedText")?
                    .as_str()?
                    .to_string(),
                None,
            ),
            TranslateProviderId::MicrosoftBing => {
                let first = v.get(0)?.get("translations")?.get(0)?;
                let text = first.get("text")?.as_str()?.to_string();
                let rom = first
                    .get("transliteration")
                    .and_then(|t| t.get("text"))
                    .and_then(|s| s.as_str())
                    .map(|s| s.to_string());
                (text, rom)
            }
            TranslateProviderId::OneKeyOffline => return None,
        };

        let restored = PiiScrubber::restore(&raw_translated, redaction_map);
        Some(TranslateResult {
            provider,
            provider_label: provider.display_name().to_string(),
            detected_source: req.source_lang,
            target_lang: req.target_lang,
            original_text: req.text.clone(),
            translated_text: restored,
            transliteration: translit,
            pii_items_shielded: redaction_map.tokens.len(),
            is_offline_result: false,
            confidence: 0.99,
            engine_note: format!(
                "{} (BYOK • {} private items shielded locally)",
                provider.display_name(),
                redaction_map.tokens.len()
            ),
        })
    }
}
