//! Real words that are missing from the list must survive careful correction.
use onekey::typo::Dict;

const LANGUAGES: [&str; 9] = ["ko", "ta", "te", "kn", "ml", "mr", "gu", "pa", "ne"];

/// Korean is corrected letter by letter, as in Hangul.kt.
fn letters(word: &str) -> String {
    const FIRST: [&str; 19] = ["ㄱ", "ㄲ", "ㄴ", "ㄷ", "ㄸ", "ㄹ", "ㅁ", "ㅂ", "ㅃ", "ㅅ", "ㅆ", "ㅇ", "ㅈ", "ㅉ", "ㅊ", "ㅋ", "ㅌ", "ㅍ", "ㅎ"];
    const VOWEL: [&str; 21] = ["ㅏ", "ㅐ", "ㅑ", "ㅒ", "ㅓ", "ㅔ", "ㅕ", "ㅖ", "ㅗ", "ㅗㅏ", "ㅗㅐ", "ㅗㅣ", "ㅛ", "ㅜ", "ㅜㅓ", "ㅜㅔ", "ㅜㅣ", "ㅠ", "ㅡ", "ㅡㅣ", "ㅣ"];
    const LAST: [&str; 28] = ["", "ㄱ", "ㄲ", "ㄱㅅ", "ㄴ", "ㄴㅈ", "ㄴㅎ", "ㄷ", "ㄹ", "ㄹㄱ", "ㄹㅁ", "ㄹㅂ", "ㄹㅅ", "ㄹㅌ", "ㄹㅍ", "ㄹㅎ", "ㅁ", "ㅂ", "ㅂㅅ", "ㅅ", "ㅆ", "ㅇ", "ㅈ", "ㅊ", "ㅋ", "ㅌ", "ㅍ", "ㅎ"];
    word.chars()
        .map(|c| match (c as usize).checked_sub(0xAC00).filter(|&n| n < 11172) {
            Some(n) => [FIRST[n / 588], VOWEL[n % 588 / 28], LAST[n % 28]].concat(),
            None => c.to_string(),
        })
        .collect()
}

#[test]
fn careful_correction_rarely_touches_a_real_word() {
    for code in LANGUAGES {
        let path = format!("{}/../assets/dict/{code}.txt", env!("CARGO_MANIFEST_DIR"));
        let words: Vec<String> = std::fs::read_to_string(path).unwrap().lines().map(letters).collect();
        // The rarer third stands for real words that the list does not have.
        let (listed, unseen) = words.split_at(words.len() * 2 / 3);
        let dict = Dict::new(listed.iter().map(String::as_str));
        let mut changed = Vec::new();
        for word in unseen.iter().step_by(5) {
            if let Some(other) = dict.careful(word) {
                changed.push(format!("{word}>{other}"));
            }
        }
        let tried = unseen.len().div_ceil(5);
        let (mut slips, mut fixed, mut wrong) = (0, 0, 0);
        for (i, word) in listed.iter().take(3000).enumerate().filter(|(_, w)| w.chars().count() >= 6) {
            let mut typed: Vec<char> = word.chars().collect();
            let at = 1 + i % (typed.len() - 4);
            // Two neighbours swapped, or one letter left out.
            if i % 2 == 0 { typed.swap(at, at + 1) } else { typed.remove(at); }
            let typed: String = typed.into_iter().collect();
            if typed == *word || dict.knows(&typed) { continue }
            slips += 1;
            match dict.careful(&typed) {
                Some(w) if w == *word => fixed += 1,
                Some(_) => wrong += 1,
                None => {}
            }
        }
        let rate = changed.len() as f32 * 100.0 / tried as f32;
        println!("{code}: {rate:.2}% of {tried} unseen words changed; {fixed} of {slips} slips fixed, {wrong} wrongly; {:?}", &changed[..changed.len().min(4)]);
        assert!(rate < 1.0, "{code} changes too many real words: {rate:.2}%");
        assert!(wrong * 100 <= slips, "{code} fixes too many slips wrongly");
    }
}
