#[cfg(test)]
mod unit_tests {
    use crate::languages::{detect_language, TranslateLang};
    use crate::privacy_scrubber::PiiScrubber;
    use crate::providers::{
        ProviderCredentials, TranslateFormality, TranslateProviderId, TranslateRequest,
        TranslationHub,
    };

    #[test]
    fn detects_scripts_and_latin_languages_offline() {
        assert_eq!(detect_language("नमस्ते दोस्त"), TranslateLang::Hindi);
        assert_eq!(detect_language("صباح الخير"), TranslateLang::Arabic);
        assert_eq!(detect_language("Доброе утро"), TranslateLang::Russian);
        assert_eq!(detect_language("おはようございます"), TranslateLang::Japanese);
        assert_eq!(detect_language("Hola, ¿cómo estás mañana?"), TranslateLang::Spanish);
        assert_eq!(detect_language("Bonjour merci beaucoup"), TranslateLang::French);
        assert_eq!(detect_language("Guten Morgen danke bitte"), TranslateLang::German);
    }

    #[test]
    fn proton_pii_scrubber_shields_and_restores_secrets() {
        let input = "Email me at alice@proton.me with OTP 482910 or visit https://1wave.dev";
        let scrubbed = PiiScrubber::scrub(input);
        assert!(!scrubbed.scrubbed_text.contains("alice@proton.me"));
        assert!(!scrubbed.scrubbed_text.contains("482910"));
        assert!(!scrubbed.scrubbed_text.contains("https://1wave.dev"));
        assert_eq!(scrubbed.tokens.len(), 3);

        let restored = PiiScrubber::restore(&scrubbed.scrubbed_text, &scrubbed);
        assert_eq!(restored, input);
    }

    #[test]
    fn offline_translator_handles_formality_and_transliteration() {
        let req_formal = TranslateRequest {
            text: "How are you?".to_string(),
            source_lang: TranslateLang::English,
            target_lang: TranslateLang::German,
            provider: TranslateProviderId::DeepL,
            formality: TranslateFormality::Formal,
            context_hint: None,
            scrub_pii: true,
            include_transliteration: true,
        };
        let res_f = TranslationHub::translate_offline(&req_formal);
        assert_eq!(res_f.translated_text, "Wie geht es Ihnen?");

        let mut req_hi = req_formal;
        req_hi.target_lang = TranslateLang::Hindi;
        req_hi.formality = TranslateFormality::Formal;
        let res_hi = TranslationHub::translate_offline(&req_hi);
        assert_eq!(res_hi.translated_text, "आप कैसे हैं?");
        assert_eq!(res_hi.transliteration.as_deref(), Some("Aap kaise hain?"));
    }

    #[test]
    fn builds_and_parses_deepl_google_bing_and_proton_envelopes() {
        let creds = ProviderCredentials {
            deepl_api_key: "test-key:fx".into(),
            deepl_use_pro_endpoint: false,
            google_api_key: "g-key".into(),
            bing_subscription_key: "b-key".into(),
            bing_region: "global".into(),
            proton_relay_endpoint: "https://private-relay.local/v1/translate".into(),
            proton_session_token: "p-tok".into(),
        };

        let make_req = |provider| TranslateRequest {
            text: "Hello alice@proton.me".into(),
            source_lang: TranslateLang::English,
            target_lang: TranslateLang::French,
            provider,
            formality: TranslateFormality::Formal,
            context_hint: Some("Business greeting".into()),
            scrub_pii: true,
            include_transliteration: true,
        };

        // DeepL
        let dl_req = make_req(TranslateProviderId::DeepL);
        let dl_http = TranslationHub::build_external_request(&dl_req, &creds).unwrap();
        assert!(dl_http.url.contains("api-free.deepl.com"));
        assert!(!dl_http.body_json.contains("alice@proton.me"));
        let dl_parsed = TranslationHub::parse_external_response(
            TranslateProviderId::DeepL,
            r#"{"translations":[{"text":"Bonjour ⟦EMAIL_1⟧"}]}"#,
            &dl_req,
            &dl_http.redaction_map,
        )
        .unwrap();
        assert_eq!(dl_parsed.translated_text, "Bonjour alice@proton.me");

        // Google Translate
        let g_req = make_req(TranslateProviderId::GoogleTranslate);
        let g_http = TranslationHub::build_external_request(&g_req, &creds).unwrap();
        assert!(g_http.url.contains("translation.googleapis.com"));
        let g_parsed = TranslationHub::parse_external_response(
            TranslateProviderId::GoogleTranslate,
            r#"{"data":{"translations":[{"translatedText":"Bonjour ⟦EMAIL_1⟧"}]}}"#,
            &g_req,
            &g_http.redaction_map,
        )
        .unwrap();
        assert_eq!(g_parsed.translated_text, "Bonjour alice@proton.me");

        // Microsoft Bing Translator v3.0
        let b_req = make_req(TranslateProviderId::MicrosoftBing);
        let b_http = TranslationHub::build_external_request(&b_req, &creds).unwrap();
        assert!(b_http.url.contains("cognitive.microsofttranslator.com"));
        let b_parsed = TranslationHub::parse_external_response(
            TranslateProviderId::MicrosoftBing,
            r#"[{"translations":[{"text":"Bonjour ⟦EMAIL_1⟧"}]}]"#,
            &b_req,
            &b_http.redaction_map,
        )
        .unwrap();
        assert_eq!(b_parsed.translated_text, "Bonjour alice@proton.me");

        // Proton Private Relay
        let p_req = make_req(TranslateProviderId::ProtonPrivate);
        let p_http = TranslationHub::build_external_request(&p_req, &creds).unwrap();
        assert!(p_http.headers.iter().any(|(k, _)| k == "X-1Key-Zero-Log"));
        let p_parsed = TranslationHub::parse_external_response(
            TranslateProviderId::ProtonPrivate,
            r#"{"translated_text":"Bonjour ⟦EMAIL_1⟧"}"#,
            &p_req,
            &p_http.redaction_map,
        )
        .unwrap();
        assert_eq!(p_parsed.translated_text, "Bonjour alice@proton.me");
    }

    #[test]
    fn hinglish_detection_translation_and_devanagari_transliteration_work() {
        assert_eq!(detect_language("kya haal hai bhai"), TranslateLang::Hinglish);
        assert_eq!(detect_language("kal milte hain yaar"), TranslateLang::Hinglish);

        let to_en = TranslationHub::translate_offline(&TranslateRequest {
            text: "kya haal hai bhai".into(),
            source_lang: TranslateLang::Auto,
            target_lang: TranslateLang::English,
            provider: TranslateProviderId::OneKeyOffline,
            formality: TranslateFormality::Informal,
            context_hint: None,
            scrub_pii: true,
            include_transliteration: true,
        });
        assert_eq!(to_en.detected_source, TranslateLang::Hinglish);
        assert_eq!(to_en.translated_text, "What's up, bro?");

        let to_dev = TranslationHub::translate_offline(&TranslateRequest {
            text: "main abhi ghar mein hoon bhai".into(),
            source_lang: TranslateLang::Hinglish,
            target_lang: TranslateLang::Hindi,
            provider: TranslateProviderId::OneKeyOffline,
            formality: TranslateFormality::Default,
            context_hint: None,
            scrub_pii: true,
            include_transliteration: true,
        });
        assert!(to_dev.translated_text.contains("मैं"));
        assert!(to_dev.translated_text.contains("घर"));
        assert!(to_dev.translated_text.contains("भाई"));
    }
}
