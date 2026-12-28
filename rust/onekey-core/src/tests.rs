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
}
