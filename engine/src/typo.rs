//! Typing correction for any alphabetic language.
//!
//! Each candidate is scored by how likely the slip is (neighbouring key, swap,
//! missed or doubled letter, missing accent) plus how common the word is.
//! `autocorrect` stays silent unless one candidate is clearly the best.
use std::collections::{HashMap, HashSet};
use std::sync::LazyLock;

pub(crate) const MAX_LEN: usize = 24;
const NEAR: f32 = 0.55;
const FAR: f32 = 1.0;
const SWAP: f32 = 0.6;
const GAP: f32 = 0.8;
const DOUBLED: f32 = 0.45;
const ACCENT: f32 = 0.1;
/// How much one full mistake costs compared with word frequency.
const SLIP_WEIGHT: f32 = 4.0;
const RANK_WEIGHT: f32 = 0.45;
/// The best candidate must beat the runner-up by this much to be applied.
const MARGIN: f32 = 0.6;
/// Limits for [`Dict::careful`]: shortest word, rarest answer, largest slip and clearest lead.
const CAREFUL_LEN: usize = 6;
const CAREFUL_RANK: usize = 5000;
const CAREFUL_COST: f32 = 0.81;
const CAREFUL_MARGIN: f32 = 2.0;

pub struct Dict {
    words: Vec<Vec<char>>,
    by_len: Vec<Vec<usize>>,
    /// A bit per letter, used to skip words that cannot be close enough.
    masks: Vec<u64>,
    known: HashMap<String, usize>,
    /// How each Hindi word sounds, for people who spell it their own way.
    sounds: HashSet<String>,
}

/// Remove common Latin accents so that "cafe" can reach "café".
pub(crate) fn fold(c: char) -> char {
    match c {
        'à' | 'á' | 'â' | 'ã' | 'ä' | 'å' | 'ā' | 'ą' | 'ă' => 'a',
        'ç' | 'ć' | 'č' => 'c',
        'è' | 'é' | 'ê' | 'ë' | 'ē' | 'ę' | 'ě' | 'ė' => 'e',
        'ì' | 'í' | 'î' | 'ï' | 'ī' | 'ı' | 'į' => 'i',
        'ñ' | 'ń' | 'ň' | 'ņ' => 'n',
        'ò' | 'ó' | 'ô' | 'õ' | 'ö' | 'ø' | 'ō' | 'ő' => 'o',
        'ù' | 'ú' | 'û' | 'ü' | 'ū' | 'ů' | 'ű' | 'ų' => 'u',
        'ý' | 'ÿ' => 'y',
        'ś' | 'š' | 'ş' | 'ș' => 's',
        'ź' | 'ż' | 'ž' => 'z',
        'ț' | 'ţ' | 'ť' => 't',
        'ď' | 'đ' | 'ð' => 'd',
        'ķ' => 'k',
        'ğ' | 'ģ' => 'g',
        'ł' | 'ļ' | 'ľ' | 'ĺ' => 'l',
        'ř' | 'ŕ' => 'r',
        'ά' => 'α',
        'έ' => 'ε',
        'ή' => 'η',
        'ί' | 'ϊ' | 'ΐ' => 'ι',
        'ό' => 'ο',
        'ύ' | 'ϋ' | 'ΰ' => 'υ',
        'ώ' => 'ω',
        'ς' => 'σ',
        'ё' | 'ѐ' => 'е',
        'ґ' => 'г',
        'ѝ' => 'и',
        _ => c,
    }
}

fn position(c: char) -> Option<(f32, f32)> {
    for (row, (keys, offset)) in [("qwertyuiop", 0.0), ("asdfghjkl", 0.5), ("zxcvbnm", 1.5)]
        .into_iter()
        .enumerate()
    {
        if let Some(i) = keys.find(c) {
            return Some((i as f32 + offset, row as f32));
        }
    }
    None
}

/// The cost between every pair of plain letters, worked out once. Finding keys
/// again for each comparison took most of the time spent on a correction.
static LETTERS: LazyLock<[[f32; 26]; 26]> = LazyLock::new(|| {
    let letter = |i: usize| (b'a' + i as u8) as char;
    std::array::from_fn(|a| std::array::from_fn(|b| compare(letter(a), letter(b))))
});

fn substitution(a: char, b: char) -> f32 {
    if a == b {
        0.0
    } else if a.is_ascii_lowercase() && b.is_ascii_lowercase() {
        LETTERS[a as usize - 97][b as usize - 97]
    } else {
        compare(a, b)
    }
}

fn compare(a: char, b: char) -> f32 {
    if a == b {
        return 0.0;
    }
    let (a, b) = (fold(a), fold(b));
    if a == b {
        return ACCENT;
    }
    match (position(a), position(b)) {
        (Some((x, y)), Some((u, v))) if (x - u).powi(2) + (y - v).powi(2) <= 1.3 => NEAR,
        _ => FAR,
    }
}

/// Weighted edit distance. Returns None once every path exceeds `limit`.
fn slip(typed: &[char], word: &[char], limit: f32) -> Option<f32> {
    let n = word.len();
    let mut older = [f32::INFINITY; MAX_LEN + 1];
    let mut prev = [f32::INFINITY; MAX_LEN + 1];
    prev[0] = 0.0;
    for j in 0..n {
        let doubled = j > 0 && word[j] == word[j - 1];
        prev[j + 1] = prev[j] + if doubled { DOUBLED } else { GAP };
    }
    for (i, &t) in typed.iter().enumerate() {
        let mut next = [f32::INFINITY; MAX_LEN + 1];
        let extra = if i > 0 && typed[i - 1] == t { DOUBLED } else { GAP };
        next[0] = prev[0] + extra;
        let mut best = next[0];
        for (j, &w) in word.iter().enumerate() {
            let missed = if j > 0 && word[j - 1] == w { DOUBLED } else { GAP };
            let mut cost = (prev[j] + substitution(t, w))
                .min(prev[j + 1] + extra)
                .min(next[j] + missed);
            if i > 0 && j > 0 && t != w && t == word[j - 1] && typed[i - 1] == w {
                cost = cost.min(older[j - 1] + SWAP);
            }
            next[j + 1] = cost;
            best = best.min(cost);
        }
        // A swap can still reach back one row, so both rows must be over.
        let previous_best = prev[..=n].iter().copied().fold(f32::INFINITY, f32::min);
        if best > limit && previous_best > limit {
            return None;
        }
        older = prev;
        prev = next;
    }
    (prev[n] <= limit + 0.001).then_some(prev[n])
}

fn mask(word: &[char]) -> u64 {
    word.iter().fold(0, |m, &c| m | 1 << (fold(c) as u32 % 64))
}

fn limit(len: usize) -> f32 {
    match len {
        0 | 1 => 0.0,
        2 | 3 => 0.6,
        4 | 5 => 1.1,
        6..=8 => 1.7,
        _ => 2.2,
    }
}

/// One form for every spelling of the same sound. Keep in step with Devanagari.kt.
fn sound(roman: &str) -> String {
    let mut s = roman.to_lowercase();
    for (from, to) in [
        ("aa", "a"), ("ee", "i"), ("ii", "i"), ("oo", "u"), ("ou", "au"), ("w", "v"), ("ph", "f"), ("z", "j"),
        ("chh", "ch"), ("x", "ks"), ("ey", "e"), ("y", "i"),
    ] {
        s = s.replace(from, to);
    }
    let mut out = String::new();
    for c in s.chars() {
        if !out.ends_with(c) {
            out.push(c);
        }
    }
    if out.len() > 3 && out.ends_with('h') {
        out.pop();
    }
    out
}

impl Dict {
    /// `words` must be ordered from most to least common.
    pub fn new<'a>(words: impl Iterator<Item = &'a str>) -> Self {
        let mut dict = Dict {
            words: Vec::new(),
            by_len: vec![Vec::new(); MAX_LEN + 1],
            masks: Vec::new(),
            known: HashMap::new(),
            sounds: HashSet::new(),
        };
        for word in words {
            let chars: Vec<char> = word.chars().collect();
            if chars.is_empty() || chars.len() > MAX_LEN || dict.known.contains_key(word) {
                continue;
            }
            dict.known.insert(word.to_owned(), dict.words.len());
            dict.masks.push(mask(&chars));
            dict.by_len[chars.len()].push(dict.words.len());
            dict.words.push(chars);
        }
        dict
    }

    /// Hindi has no fixed spelling in English letters: bhukh, bhookh and bhook
    /// are one word. `romans` lists one spelling of each word per line.
    pub fn accept_sounds(&mut self, romans: &str) {
        self.sounds = romans.lines().map(sound).filter(|s| s.len() > 2).collect();
    }

    /// Does this sound like a real Hindi word? Then it is a spelling, not a slip.
    /// Short words are left out, because there almost anything sounds like something.
    pub fn sounds_right(&self, typed: &str) -> bool {
        typed.len() > 3 && !self.sounds.is_empty() && self.sounds.contains(&sound(typed))
    }

    pub fn knows(&self, word: &str) -> bool {
        self.known.contains_key(&word.to_lowercase())
    }

    /// The place of a word in the list, where 0 is the most common.
    pub fn rank(&self, word: &str) -> Option<usize> {
        self.known.get(word).copied()
    }

    pub(crate) fn len(&self) -> usize {
        self.words.len()
    }

    pub(crate) fn word(&self, rank: usize) -> &[char] {
        &self.words[rank]
    }

    pub(crate) fn words(&self) -> &[Vec<char>] {
        &self.words
    }

    pub(crate) fn of_length(&self, len: usize) -> &[usize] {
        &self.by_len[len]
    }

    pub(crate) fn mask_of(&self, rank: usize) -> u64 {
        self.masks[rank]
    }

    pub(crate) fn mask(&self, word: &[char]) -> u64 {
        mask(word)
    }

    /// Best corrections first, as (score, word). Lower scores are better.
    pub fn candidates(&self, typed: &str, count: usize) -> Vec<(f32, String)> {
        let typed: Vec<char> = typed.to_lowercase().chars().collect();
        if count == 0 || typed.len() < 2 || typed.len() > MAX_LEN {
            return Vec::new();
        }
        let limit = limit(typed.len());
        let letters = mask(&typed);
        let mut hits: Vec<(f32, usize)> = Vec::new();
        let lengths = typed.len().saturating_sub(2).max(1)..=(typed.len() + 2).min(MAX_LEN);
        for len in lengths {
            for &rank in &self.by_len[len] {
                // One slip changes at most one letter on each side.
                let other = self.masks[rank];
                let changed = (letters & !other).count_ones().max((other & !letters).count_ones());
                if changed as f32 * NEAR > limit + 0.001 || self.words[rank] == typed {
                    continue;
                }
                // Once enough good words are found, a rarer one must be closer to join them.
                let rarity = (rank as f32 + 1.0).ln() * RANK_WEIGHT;
                let room = match hits.last() {
                    Some(worst) if hits.len() == count => limit.min((worst.0 - rarity) / SLIP_WEIGHT),
                    _ => limit,
                };
                if room <= 0.0 {
                    continue;
                }
                if let Some(cost) = slip(&typed, &self.words[rank], room) {
                    let score = cost * SLIP_WEIGHT + rarity;
                    let at = hits.partition_point(|h| h.0 <= score);
                    hits.insert(at, (score, rank));
                    hits.truncate(count);
                }
            }
        }
        hits.into_iter()
            .map(|(score, rank)| (score, self.words[rank].iter().collect()))
            .collect()
    }

    /// The word to insert on Space, or None when the typing should be kept.
    pub fn autocorrect(&self, typed: &str) -> Option<String> {
        if self.knows(typed) || !typed.chars().all(char::is_alphabetic) {
            return None;
        }
        // Mixed capitals usually mean a name, brand or acronym.
        if typed.chars().skip(1).any(char::is_uppercase) {
            return None;
        }
        if self.sounds_right(typed) {
            return None;
        }
        clear_winner(&self.candidates(typed, 2)).map(str::to_owned)
    }

    /// For languages that build long words from endings, where no list has every
    /// real word. Only an obvious slip inside a long word becomes a common word.
    pub fn careful(&self, typed: &str) -> Option<String> {
        let letters: Vec<char> = typed.chars().collect();
        if letters.len() < CAREFUL_LEN || self.knows(typed) {
            return None;
        }
        let best = self.candidates(typed, 2);
        let (score, word) = best.first()?;
        let rank = self.known[word];
        let cost = (score - (rank as f32 + 1.0).ln() * RANK_WEIGHT) / SLIP_WEIGHT;
        let alone = best.get(1).is_none_or(|next| next.0 - score >= CAREFUL_MARGIN);
        let right: Vec<char> = word.chars().collect();
        // A different beginning or ending is more often another word than a slip.
        let ends = letters[0] == right[0] && letters[letters.len() - 2..] == right[right.len() - 2..];
        (rank < CAREFUL_RANK && cost <= CAREFUL_COST && alone && ends).then(|| word.clone())
    }

    /// A rare word one small slip away from a very common one is probably a
    /// mistake. This is only ever suggested, never applied.
    pub fn suspicious(&self, typed: &str, candidates: &[(f32, String)]) -> bool {
        let typed = typed.to_lowercase();
        let (Some(&rank), Some((score, best))) = (self.known.get(&typed), candidates.first()) else {
            return false;
        };
        let common = self.known[best];
        let cost = (score - (common as f32 + 1.0).ln() * RANK_WEIGHT) / SLIP_WEIGHT;
        rank > 8000 && common * 20 < rank && cost <= GAP + 0.001
    }
}

/// The first candidate, when it is clearly better than the second.
pub fn clear_winner(candidates: &[(f32, String)]) -> Option<&str> {
    match candidates {
        [only] => Some(&only.1),
        [first, second, ..] if second.0 - first.0 >= MARGIN => Some(&first.1),
        _ => None,
    }
}

#[cfg(test)]
mod typo_tests {
    use super::*;

    fn english() -> Dict {
        Dict::new(
            "the to and of in you is for that it on with this have can will from your what we \
             when how good happy friend keyboard tomorrow because receive ten hello world tech \
             bat cat rat fined separate really coffee"
                .split_whitespace(),
        )
    }

    #[test]
    fn fixes_common_slips() {
        let d = english();
        for (typed, wanted) in [
            ("teh", "the"),
            ("hte", "the"),
            ("hapoy", "happy"),
            ("hapy", "happy"),
            ("frined", "friend"),
            ("keybaord", "keyboard"),
            ("keyborad", "keyboard"),
            ("tomorow", "tomorrow"),
            ("becuase", "because"),
            ("recieve", "receive"),
            ("helllo", "hello"),
            ("realy", "really"),
        ] {
            assert_eq!(d.autocorrect(typed).as_deref(), Some(wanted), "{typed}");
        }
    }

    #[test]
    fn leaves_good_or_unclear_typing_alone() {
        let d = english();
        for typed in ["the", "Hello", "xqzvkp", "NASA", "iPhone", "a", "h3llo"] {
            assert_eq!(d.autocorrect(typed), None, "{typed}");
        }
        // Equally close, similarly common words: do not guess.
        assert_eq!(Dict::new("cat bat".split(' ')).autocorrect("vat"), None);
    }

    #[test]
    fn restores_accents() {
        let d = Dict::new("été café français niño mañana".split(' '));
        assert_eq!(d.autocorrect("cafe").as_deref(), Some("café"));
        assert_eq!(d.autocorrect("francais").as_deref(), Some("français"));
        assert_eq!(d.autocorrect("manana").as_deref(), Some("mañana"));
    }

    #[test]
    fn handles_other_scripts() {
        let d = Dict::new("привет спасибо хорошо".split(' '));
        assert_eq!(d.autocorrect("првиет").as_deref(), Some("привет"));
        assert_eq!(d.autocorrect("спасбо").as_deref(), Some("спасибо"));
    }
}
