//! Checks against the dictionaries that ship in the app.
use onekey::Engine;
use std::collections::HashMap;
use std::time::Instant;

const LATIN: &str = "qwertyuiopasdfghjklzxcvbnm";

fn engine(lang: &str, letters: &str) -> Engine {
    let path = format!("{}/../assets/dict/{lang}.txt", env!("CARGO_MANIFEST_DIR"));
    let words = std::fs::read_to_string(&path).expect("run tools/dictionaries.py first");
    Engine::new(&words, "", "", letters)
}

fn qwerty() -> HashMap<char, (f32, f32)> {
    let mut keys = HashMap::new();
    for (r, (row, inset)) in [("qwertyuiop", 0.5), ("asdfghjkl", 1.0), ("zxcvbnm", 2.0)].iter().enumerate() {
        for (i, c) in row.chars().enumerate() {
            keys.insert(c, ((i as f32 + inset) * 100.0, (r as f32 + 0.5) * 150.0));
        }
    }
    keys
}

fn finger(keys: &HashMap<char, (f32, f32)>, word: &str) -> Vec<(f32, f32)> {
    let stops: Vec<_> = word.chars().map(|c| keys[&c]).collect();
    let mut path = Vec::new();
    for (i, w) in stops.windows(2).enumerate() {
        for s in 0..12 {
            let (t, sway) = (s as f32 / 12.0, ((i * 12 + s) as f32 * 0.6).sin() * 12.0);
            path.push((w[0].0 + t * (w[1].0 - w[0].0) + sway, w[0].1 + t * (w[1].1 - w[0].1) - sway));
        }
    }
    path.push(stops[stops.len() - 1]);
    path
}

#[test]
fn corrects_real_english_slips() {
    let e = engine("en", LATIN);
    let cases = [
        ("keybaord", "keyboard"), ("tomorow", "tomorrow"), ("beautifl", "beautiful"),
        ("definately", "definitely"), ("seperate", "separate"), ("occured", "occurred"),
        ("goverment", "government"), ("diffrent", "different"), ("mesage", "message"),
        ("languge", "language"), ("sugestion", "suggestion"), ("birthdsy", "birthday"),
        ("wprld", "world"), ("peopel", "people"), ("thabks", "thanks"), ("freind", "friend"),
    ];
    let wrong: Vec<_> = cases
        .iter()
        .filter_map(|&(typed, wanted)| {
            let top = e.suggest("", typed, &[], 3);
            (!top.iter().any(|w| w == wanted)).then(|| format!("{typed} -> {top:?}, wanted {wanted}"))
        })
        .collect();
    assert!(wrong.is_empty(), "not offered:\n{}", wrong.join("\n"));
    let applied = cases.iter().filter(|(t, w)| e.autocorrect("", t, &[]).as_deref() == Some(*w)).count();
    let harmful: Vec<_> = cases
        .iter()
        .filter_map(|(t, w)| e.autocorrect("", t, &[]).filter(|got| got != w).map(|got| format!("{t} -> {got}")))
        .collect();
    println!("applied automatically: {applied}/{}; wrong: {harmful:?}", cases.len());
    assert!(harmful.is_empty(), "wrong automatic corrections: {harmful:?}");
}

#[test]
fn glides_common_words() {
    let (mut e, keys) = (engine("en", LATIN), qwerty());
    e.place_keys(&keys, 100.0, 150.0);
    let words = [
        "the", "and", "you", "that", "this", "with", "have", "hello", "good", "morning",
        "people", "because", "think", "keyboard", "tomorrow", "beautiful", "world", "please",
        "thanks", "friend", "family", "message", "where", "when", "what", "great", "really",
    ];
    let mut first = 0;
    let mut missed = Vec::new();
    for word in words {
        let found = e.glide("", &finger(&keys, word));
        first += usize::from(found.first().is_some_and(|w| w == word));
        if !found.iter().any(|w| w == word) {
            missed.push(format!("{word} -> {found:?}"));
        }
    }
    println!("first choice: {first}/{}; missed: {missed:?}", words.len());
    assert!(missed.is_empty(), "{missed:?}");
    assert!(first * 100 >= words.len() * 85, "first choice only {first}/{}", words.len());
}

#[test]
fn answers_quickly() {
    let start = Instant::now();
    let (mut e, keys) = (engine("en", LATIN), qwerty());
    e.place_keys(&keys, 100.0, 150.0);
    println!("load: {:?}", start.elapsed());
    let path = finger(&keys, "tomorrow");
    let time = |name: &str, work: &dyn Fn()| {
        let mut runs: Vec<f64> = (0..60)
            .map(|_| {
                let t = Instant::now();
                work();
                t.elapsed().as_secs_f64() * 1000.0
            })
            .collect();
        runs.sort_by(f64::total_cmp);
        println!("{name}: median {:.2} ms, slowest {:.2} ms", runs[30], runs[59]);
        runs[30]
    };
    let slowest = [
        time("suggest one letter", &|| drop(e.suggest("", "s", &[], 3))),
        time("suggest mistyped", &|| drop(e.suggest("", "tomorriw", &[], 3))),
        time("autocorrect long", &|| drop(e.autocorrect("", "govermnet", &[]))),
        time("glide", &|| drop(e.glide("", &path))),
    ]
    .into_iter()
    .fold(0.0, f64::max);
    if !cfg!(debug_assertions) {
        assert!(slowest < 16.0, "slower than one 60 Hz frame: {slowest:.2} ms");
    }
}

#[test]
fn unfinished_words_lead_to_the_likeliest_word() {
    let e = engine("en-hi", LATIN);
    for (typed, wanted) in [("hel", "hello"), ("morn", "morning"), ("tomo", "tomorrow"), ("than", "thanks"), ("birthd", "birthday")] {
        let top = e.suggest("", typed, &[], 3);
        assert!(top.iter().any(|w| w == wanted), "{typed} -> {top:?}");
    }
    assert_eq!(e.suggest("", "hel", &[], 3)[0], "hello");
    assert_eq!(e.autocorrect("", "hel", &[]), None);
}
