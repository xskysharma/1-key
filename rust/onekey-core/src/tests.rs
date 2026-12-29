#[cfg(test)]
mod unit_tests {
    use onekey_grammar::{GrammarEngine, RewriteTone, WritingStudio};
    use onekey_layout::{
        compute_keyboard_layout, detect_posture, DeviceMetrics, DevicePosture, Handedness,
        LanguageId, LayoutConfig, LayoutLayer, LayoutMode, LayoutVariant,
    };
    use onekey_swipe::{SwipeDecoder, SwipePoint};
    use onekey_vault::{ClipCategory, ClipboardVault, VaultCrypto};

    use crate::calculator::evaluate_inline;
    use crate::engine::KeyboardEngine;
    use crate::types::FieldContext;

    #[test]
    fn detects_all_android_form_factors() {
        // 1. Standard Phone
        let phone = DeviceMetrics::default();
        assert_eq!(detect_posture(&phone), DevicePosture::PhonePortrait);

        // 2. Book-style Foldable Unfolded (Z Fold / Pixel Fold)
        let fold = DeviceMetrics {
            screen_width_dp: 720.0,
            screen_height_dp: 840.0,
            has_vertical_hinge: true,
            hinge_left_dp: 356.0,
            hinge_right_dp: 364.0,
            ..Default::default()
        };
        assert_eq!(detect_posture(&fold), DevicePosture::FoldableUnfoldedSplit);

        // 3. Clamshell Flip Outer Micro Cover Screen
        let flip_cover = DeviceMetrics {
            screen_width_dp: 320.0,
            screen_height_dp: 340.0,
            ..Default::default()
        };
        assert_eq!(detect_posture(&flip_cover), DevicePosture::FlipCoverMicro);

        // 4. Wide Passport-Sized Phone (4:3 / 3:2 wide portrait)
        let passport = DeviceMetrics {
            screen_width_dp: 490.0,
            screen_height_dp: 620.0,
            ..Default::default()
        };
        assert_eq!(detect_posture(&passport), DevicePosture::PassportWide);
    }

    #[test]
    fn computes_passport_side_rails_and_foldable_split_spine() {
        let cfg = LayoutConfig::default();
        let fold = DeviceMetrics {
            screen_width_dp: 720.0,
            screen_height_dp: 840.0,
            has_vertical_hinge: true,
            hinge_left_dp: 356.0,
            hinge_right_dp: 364.0,
            ..Default::default()
        };
        let split_kb = compute_keyboard_layout(
            &fold,
            &cfg,
            LanguageId::English,
            &[LanguageId::English, LanguageId::French],
            LayoutVariant::Qwerty,
            LayoutLayer::AlphaLower,
            "↵",
        );
        assert_eq!(split_kb.mode, LayoutMode::Split);
        assert!(split_kb.split_gap_rect.is_some());
        assert_eq!(split_kb.spacebar_label, "EN • FR");
        assert!(split_kb.keys.iter().any(|k| k.id == "spine_ai"));

        let passport = DeviceMetrics {
            screen_width_dp: 490.0,
            screen_height_dp: 620.0,
            ..Default::default()
        };
        let mut left_cfg = cfg.clone();
        left_cfg.handedness = Handedness::LeftHanded;
        let pass_kb = compute_keyboard_layout(
            &passport,
            &left_cfg,
            LanguageId::English,
            &[LanguageId::English],
            LayoutVariant::Qwerty,
            LayoutLayer::AlphaLower,
            "↵",
        );
        assert_eq!(pass_kb.mode, LayoutMode::PassportRails);
        assert!(pass_kb.keys.iter().any(|k| k.id == "rail_esc"));
        assert!(pass_kb.keys.iter().any(|k| k.id == "rail_ai"));
    }

    #[test]
    fn offline_grammar_and_writing_studio_excel() {
        let grammar = GrammarEngine::default();
        let report = grammar.analyze("i dont think he dont know a apple could of been better then an university");
        assert!(report.corrected_text.contains("I don't"));
        assert!(report.corrected_text.contains("he doesn't"));
        assert!(report.corrected_text.contains("an apple"));
        assert!(report.corrected_text.contains("could have"));
        assert!(report.corrected_text.contains("better than"));
        assert!(report.corrected_text.contains("a university"));

        let studio = WritingStudio::default();
        let prof = studio.rewrite(
            "hey thanks for the good news, i can't sleep waiting for the results!",
            RewriteTone::Professional,
        );
        assert!(prof.output.contains("thank you"));
        assert!(prof.output.contains("cannot"));
        assert!(prof.output.contains("positive update"));
    }

    #[test]
    fn encrypted_vault_detects_and_shreds_otp() {
        let crypto = VaultCrypto::from_master_seed(b"test-hardware-strongbox-seed-32b", b"vault");
        let mut vault = ClipboardVault::new(crypto);
        vault.set_otp_ttl_seconds(60);

        let item = vault.push("482910", 1_000, false).unwrap();
        assert_eq!(item.category, ClipCategory::OtpCode);
        assert_eq!(vault.active_otp(30_000), Some("482910".to_string()));
        // Auto-shredded after 60s!
        assert_eq!(vault.active_otp(62_000), None);

        vault.push("Hello Private World", 70_000, false);
        let blob = vault.export_encrypted(70_000).unwrap();
        vault.wipe_all();
        assert!(vault.list(70_000, None).is_empty());
        let restored = vault.import_encrypted(&blob).unwrap();
        assert_eq!(restored, 1);
    }

    #[test]
    fn inline_calculator_and_unit_converter_work() {
        assert_eq!(evaluate_inline("total is (120+45)/3="), Some(("= 55".into(), "55".into())));
        assert_eq!(evaluate_inline("24*7="), Some(("= 168".into(), "168".into())));
        let conv = evaluate_inline("100km to mi=").unwrap();
        assert!(conv.1.starts_with("62.13"));
    }

    #[test]
    fn swipe_decoder_decodes_hello_on_qwerty() {
        let kb = compute_keyboard_layout(
            &DeviceMetrics::default(),
            &LayoutConfig::default(),
            LanguageId::English,
            &[LanguageId::English],
            LayoutVariant::Qwerty,
            LayoutLayer::AlphaLower,
            "↵",
        );
        let center_of = |ch: &str| {
            kb.keys
                .iter()
                .find(|k| k.label.eq_ignore_ascii_case(ch))
                .unwrap()
                .rect
                .center()
        };
        let trace: Vec<SwipePoint> = ["h", "e", "l", "o"]
            .iter()
            .enumerate()
            .map(|(i, ch)| {
                let p = center_of(ch);
                SwipePoint { x: p.x, y: p.y, t_ms: i as u64 * 40 }
            })
            .collect();
        let decoder = SwipeDecoder::from_keys(&kb.keys);
        let results = decoder.decode(&trace, vec![("hello", 8.5), ("world", 8.5), ("help", 8.0)], 3);
        assert_eq!(results.first().map(|c| c.word.as_str()), Some("hello"));
    }

    #[test]
    fn incognito_blocks_learning_and_vault_capture() {
        let mut engine = KeyboardEngine::new(None);
        engine.on_start_field(
            FieldContext {
                is_password: true,
                ..Default::default()
            },
            1_000,
        );
        assert!(engine.privacy_status().incognito_active);
        assert!(!engine.privacy_status().network_permission_present);
        assert_eq!(engine.privacy_status().bytes_transmitted, 0);
        assert!(engine.vault_push("SuperSecretPass123!", 2_000, false).is_none());
    }

    #[test]
    fn oem_dpi_calibration_keeps_oppo_363_vivo_380_pixel_412_consistent() {
        let cfg = LayoutConfig::default();

        // 6.8" Oppo / Realme / OnePlus (1080x2412, ~394 ppi, OEM smallestWidth = 363dp, density = 2.975)
        let oppo_363 = DeviceMetrics {
            screen_width_dp: 363.0,
            screen_height_dp: 811.0,
            density: 2.975,
            xdpi: 394.0,
            ydpi: 394.0,
            ..Default::default()
        };
        // 6.8" Vivo / iQOO (1080x2412, ~394 ppi, OEM smallestWidth = 380dp, density = 2.842)
        let vivo_380 = DeviceMetrics {
            screen_width_dp: 380.0,
            screen_height_dp: 849.0,
            density: 2.842,
            xdpi: 394.0,
            ydpi: 394.0,
            ..Default::default()
        };
        // 6.8" Pixel / Samsung (1080x2412, ~394 ppi, smallestWidth = 412dp, density = 2.621)
        let pixel_412 = DeviceMetrics {
            screen_width_dp: 412.0,
            screen_height_dp: 920.0,
            density: 2.621,
            xdpi: 394.0,
            ydpi: 394.0,
            ..Default::default()
        };

        let kb_oppo = compute_keyboard_layout(&oppo_363, &cfg, LanguageId::English, &[LanguageId::English], LayoutVariant::Qwerty, LayoutLayer::AlphaLower, "↵");
        let kb_vivo = compute_keyboard_layout(&vivo_380, &cfg, LanguageId::English, &[LanguageId::English], LayoutVariant::Qwerty, LayoutLayer::AlphaLower, "↵");
        let kb_pixel = compute_keyboard_layout(&pixel_412, &cfg, LanguageId::English, &[LanguageId::English], LayoutVariant::Qwerty, LayoutLayer::AlphaLower, "↵");

        // All 3 OEMs stay inside the golden 31%-38% vertical screen budget (never bloated, never tiny!)
        for kb in [&kb_oppo, &kb_vivo, &kb_pixel] {
            assert!(kb.screen_height_fraction >= 0.31 && kb.screen_height_fraction <= 0.385,
                "Expected golden fraction, got {}", kb.screen_height_fraction);
            assert!(kb.physical_total_height_mm >= 50.0 && kb.physical_total_height_mm <= 60.0,
                "Expected golden mm height, got {}", kb.physical_total_height_mm);
        }

        // Physical height across 363dp Oppo, 380dp Vivo, and 412dp Pixel matches within 2.5mm!
        assert!((kb_oppo.physical_total_height_mm - kb_vivo.physical_total_height_mm).abs() <= 2.5);
        assert!((kb_oppo.physical_total_height_mm - kb_pixel.physical_total_height_mm).abs() <= 2.5);
    }

    #[test]
    fn zero_mistake_space_slip_splitter_recovers_missed_spaces() {
        let lex = crate::lexicon::MultiLangLexicon::default();
        assert_eq!(
            lex.try_split_missed_space("goodmorning", &[LanguageId::English]),
            Some("good morning".to_string())
        );
        assert_eq!(
            lex.try_split_missed_space("thankbyou", &[LanguageId::English]),
            Some("thank you".to_string())
        );
    }

    #[test]
    fn context_aware_email_and_uri_fields_swap_bottom_punctuation() {
        let mut engine = KeyboardEngine::new(None);
        engine.on_start_field(
            FieldContext {
                is_email_field: true,
                enter_label: "Next".into(),
                ..Default::default()
            },
            1_000,
        );
        assert!(engine.computed_layout.keys.iter().any(|k| k.label == "@"));

        engine.on_start_field(
            FieldContext {
                is_uri_field: true,
                enter_label: "Go".into(),
                ..Default::default()
            },
            2_000,
        );
        assert!(engine.computed_layout.keys.iter().any(|k| k.label == "/"));
        assert!(engine.computed_layout.keys.iter().any(|k| k.label == ".com"));
    }

    #[test]
    fn hinglish_lexicon_and_bigrams_predict_naturally() {
        let lex = crate::lexicon::MultiLangLexicon::default();
        assert!(lex.contains_word("bahut", &[LanguageId::Hinglish]));
        assert!(lex.contains_word("theek", &[LanguageId::Hinglish]));
        let nexts = lex.predict_next_words("kya", 3);
        assert!(nexts.iter().any(|(w, _)| w == "haal"));
    }

    #[test]
    fn gboard_themes_and_tools_grid_panel_roundtrip() {
        use crate::types::{EngineConfig, KeyboardPanel, ThemePreset};

        for preset in [
            ThemePreset::GboardMint,
            ThemePreset::PureAmoled,
            ThemePreset::PureWhite,
            ThemePreset::OffWhite,
            ThemePreset::LiquidGlassDark,
        ] {
            let mut cfg = EngineConfig::default();
            cfg.theme = preset;
            cfg.gboard_pill_style = true;
            let raw = serde_json::to_string(&cfg).unwrap();
            let decoded: EngineConfig = serde_json::from_str(&raw).unwrap();
            assert_eq!(decoded.theme, preset);
            assert!(decoded.gboard_pill_style);
        }

        let mut engine = KeyboardEngine::new(None);
        let resp = engine.set_panel(KeyboardPanel::ToolsGrid, 1_000);
        assert_eq!(resp.active_panel, KeyboardPanel::ToolsGrid);
    }
}
