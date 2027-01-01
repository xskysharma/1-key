//! English and Hinglish typed together, using the shipped lists.
use onekey::Engine;
use std::collections::HashMap;

fn engine() -> Engine {
    let root = concat!(env!("CARGO_MANIFEST_DIR"), "/../assets");
    let read = |name: &str| std::fs::read_to_string(format!("{root}/{name}")).expect("run the tools first");
    let phrases = read("phrases/en.txt") + "\n" + &read("phrases/en-hi.txt");
    let mut engine = Engine::new(&read("dict/en-hi.txt"), &phrases, &(read("pairs/en.txt") + "\n" + &read("pairs/en-hi.txt")), "qwertyuiopasdfghjklzxcvbnm");
    engine.accept_sounds(&romans());
    engine
}

fn romans() -> String {
    let all = std::fs::read_to_string(concat!(env!("CARGO_MANIFEST_DIR"), "/../assets/dict/roman-hi.txt")).unwrap();
    all.lines().filter_map(|l| l.split('\t').next()).collect::<Vec<_>>().join("\n")
}

/// Everyone spells Hindi their own way, and a "fix" can change the meaning:
/// bhookh is hunger, bhikh is begging.
#[test]
fn never_changes_another_spelling_of_a_hindi_word() {
    let e = engine();
    let (mut tried, mut changed) = (0, Vec::new());
    for word in romans().lines().take(4000).filter(|w| w.len() > 3) {
        for (from, to) in [("u", "oo"), ("i", "ee"), ("a", "aa"), ("oo", "u"), ("ee", "i"), ("aa", "a"), ("v", "w"), ("z", "j"), ("f", "ph")] {
            let Some(at) = word.find(from) else { continue };
            let other = format!("{}{to}{}", &word[..at], &word[at + from.len()..]);
            if other.contains("aaa") || other.contains("ooo") || other.contains("eee") || other.len() < 4 { continue }
            tried += 1;
            if let Some(fix) = e.autocorrect("", &other, &[]) {
                changed.push(format!("{other} -> {fix}"));
            }
        }
    }
    println!("{} of {tried} spellings changed: {:?}", changed.len(), &changed[..changed.len().min(12)]);
    assert!(changed.len() * 200 < tried, "{} of {tried} changed", changed.len());
    for word in ["bhookh", "bhook", "bheekh", "kaisey", "pyaas", "khoobsoorat", "zindagee", "doosra", "mushkeel"] {
        assert_eq!(e.autocorrect("", word, &[]), None, "{word}");
    }
}

/// Protecting Hindi must not stop ordinary English slips from being fixed.
#[test]
fn still_fixes_english_slips() {
    let e = engine();
    let slips = [
        ("keybaord", "keyboard"), ("tomorow", "tomorrow"), ("beautifl", "beautiful"), ("seperate", "separate"), ("goverment", "government"),
        ("diffrent", "different"), ("mesage", "message"), ("languge", "language"), ("sugestion", "suggestion"), ("birthdsy", "birthday"),
        ("peopel", "people"), ("freind", "friend"), ("becuase", "because"), ("recieve", "receive"), ("tonigth", "tonight"), ("shoud", "should"),
    ];
    let missed: Vec<_> = slips.iter().filter(|(t, w)| e.autocorrect("", t, &[]).as_deref() != Some(*w)).map(|(t, _)| format!("{t} -> {:?}", e.autocorrect("", t, &[]))).collect();
    println!("English slips fixed: {}/{}; not fixed: {missed:?}", slips.len() - missed.len(), slips.len());
    assert!(missed.len() <= 3, "{missed:?}");
}

#[test]
fn keeps_words_from_both_languages() {
    let e = engine();
    let text = "aap kaise ho main theek hoon kya kar rahe tum kahan nahi nhi bahut bht accha acha \
                achha yaar bhai kal milte hain abhi ghar pahunch kyu kyun thoda zyada shukriya hello \
                how are you meeting office please call tomorrow the home time phone kr rha hu mje";
    let changed: Vec<_> = text
        .split_whitespace()
        .filter_map(|w| e.autocorrect("", w, &[]).map(|fix| format!("{w} -> {fix}")))
        .collect();
    assert!(changed.is_empty(), "wrongly changed: {changed:?}");
}

#[test]
fn offers_fixes_in_both_languages() {
    let e = engine();
    let wrong: Vec<_> = [
        ("kaisr", "kaise"), ("namasye", "namaste"), ("shukirya", "shukriya"), ("zindgi", "zindagi"),
        ("keybaord", "keyboard"), ("tomorow", "tomorrow"), ("pleasr", "please"),
    ]
    .iter()
    .filter_map(|&(typed, wanted)| {
        let found = e.suggest("", typed, &[], 3);
        (!found.iter().any(|w| w == wanted)).then(|| format!("{typed} -> {found:?}, wanted {wanted}"))
    })
    .collect();
    assert!(wrong.is_empty(), "{wrong:#?}");
}

#[test]
fn predicts_chat_phrases() {
    let e = engine();
    assert_eq!(e.suggest("aap kaise", "", &[], 2), ["ho", "hain"]);
    assert_eq!(e.suggest("koi baat", "", &[], 1), ["nahi"]);
    assert_eq!(e.suggest("happy", "bir", &[], 1), ["birthday"]);
}

#[test]
fn glides_hinglish_and_english() {
    let mut e = engine();
    let mut keys = HashMap::new();
    for (r, (row, inset)) in [("qwertyuiop", 0.5), ("asdfghjkl", 1.0), ("zxcvbnm", 2.0)].iter().enumerate() {
        for (i, c) in row.chars().enumerate() {
            keys.insert(c, ((i as f32 + inset) * 100.0, (r as f32 + 0.5) * 150.0));
        }
    }
    e.place_keys(&keys, 100.0, 150.0);
    let words = ["kaise", "namaste", "theek", "nahi", "bahut", "shukriya", "zindagi", "kahan", "milte", "hello", "please", "tomorrow"];
    let (mut first, mut missed) = (0, Vec::new());
    for word in words {
        let stops: Vec<(f32, f32)> = word.chars().map(|c| keys[&c]).collect();
        let mut path = Vec::new();
        for (i, w) in stops.windows(2).enumerate() {
            for s in 0..12 {
                let (t, sway) = (s as f32 / 12.0, ((i * 12 + s) as f32 * 0.6).sin() * 12.0);
                path.push((w[0].0 + t * (w[1].0 - w[0].0) + sway, w[0].1 + t * (w[1].1 - w[0].1) - sway));
            }
        }
        path.push(stops[stops.len() - 1]);
        let found = e.glide("", &path);
        first += usize::from(found.first().is_some_and(|w| w == word));
        if !found.iter().any(|w| w == word) {
            missed.push(format!("{word} -> {found:?}"));
        }
    }
    println!("first choice {first}/{}; missed {missed:?}", words.len());
    assert!(missed.is_empty() && first >= 10, "first choice {first}, missed {missed:?}");
}

#[test]
fn parts_joined_words() {
    let e = engine();
    for (typed, wanted) in [("howare", "how are"), ("goodmorning", "good morning"), ("kyahaal", "kya haal"), ("areyou", "are you"), ("seeyou", "see you"), ("ofcourse", "of course"), ("haanbhai", "haan bhai")] {
        assert_eq!(e.autocorrect("", typed, &[]).as_deref(), Some(wanted), "{typed}");
    }
    // Real words that only look joined, and the slip that started all this.
    for word in ["together", "office", "forget", "mummy", "papa", "priyanka"] {
        assert_ne!(e.autocorrect("", word, &[]).map(|w| w.contains(' ')), Some(true), "{word}");
    }
    for previous in ["Hello", "so", "bhai"] {
        assert_eq!(e.autocorrect(previous, "howare", &[]).as_deref(), Some("how are"), "{previous}");
    }
    assert_eq!(e.autocorrect("how are", "yoy", &[]).as_deref(), Some("you"));
}