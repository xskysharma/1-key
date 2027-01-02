use onekey::Engine;
use std::collections::HashMap;

const LETTERS: &str = "qwertyuiopasdfghjklzxcvbnm";

#[test]
fn unified_analysis_matches_independent_calls_and_keeps_real_words() {
    let e = Engine::new("the\nand\nkeyboard\nhello\nhelp\nheld\nworld\n", "", "", LETTERS);
    for typed in ["teh", "keybaord", "hel", "world", ""] {
        let (fix, choices) = e.analyze("", typed, &[], true, 3);
        assert_eq!(fix, e.autocorrect("", typed, &[]));
        assert_eq!(choices, e.suggest("", typed, &[], 3));
    }
    let (fix, choices) = e.analyze("", "keybaord", &[], true, 3);
    assert_eq!(fix.as_deref(), Some("keyboard"));
    assert!(choices.contains(&"keyboard".to_owned()));
    assert_eq!(e.analyze("", "world", &[], true, 3).0, None);
    assert!(e.suggest("", "h", &[], 0).is_empty());
    assert_eq!(e.analyze("", "teh", &[], false, 0), (None, Vec::new()));
}

#[test]
fn partial_tap_geometry_is_safe_and_keeps_correction_candidates() {
    let e = Engine::new("the\nhello\nhelp\nheld\nyellow\n", "", "", LETTERS);
    let taps = [(5.0, 1.5), (f32::NAN, f32::NAN), (8.0, 1.5), (8.0, 1.5)];
    let guesses = e.meanings("", "hell", &taps, 6);
    assert!(!guesses.is_empty());
    assert!(guesses.iter().all(|g| g.cost.is_finite() && g.slip.is_finite()));
}

#[test]
fn longer_context_resolves_identical_glide_shapes() {
    let mut e = Engine::new("al\nall\nalso\n", "we are: all", "", LETTERS);
    let centres = HashMap::from([('a',(0.0,0.0)),('l',(8.0,0.0)),('s',(1.0,0.0)),('o',(7.0,-1.0))]);
    e.place_keys(&centres, 1.0, 1.0);
    let path: Vec<_> = (0..=16).map(|i| (i as f32 / 2.0, 0.0)).collect();
    assert_eq!(e.glide("we are", &path).first().map(String::as_str), Some("all"));
    assert!(e.glide("", &[(f32::NAN, 0.0),(1.0,0.0)]).is_empty());
}

#[test]
fn contextual_completion_works_for_indic_text() {
    let e = Engine::new("मेरा\nनाम\nनमस्ते\nनया\n", "मेरा: नाम नया", "", "मनरायस्ते");
    let (_, choices) = e.analyze("मेरा", "न", &[], false, 3);
    assert_eq!(choices.first().map(String::as_str), Some("नाम"));
}
