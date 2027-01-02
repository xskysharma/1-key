//! Word completion and next-word prediction.
//!
//! Learning is held in memory and only leaves it through `export`, which the
//! app stores in its private folder. The caller must not call `learn` for
//! password fields, private mode or fields that ask for no learning.
use std::collections::HashMap;

/// Keep the learned data small enough to stay fast and easy to clear.
const MAX_PAIRS: usize = 20_000;
const MAX_WORDS: usize = 8_000;
const MAX_LETTERS: usize = 24;

pub struct Predictor {
    /// (lowercase word, position in the frequency list), sorted by word.
    sorted: Vec<(String, usize)>,
    /// Phrases that ship with the language: context -> next words, best first.
    phrases: HashMap<String, Vec<String>>,
    words: HashMap<String, u32>,
    pairs: HashMap<(String, String), u32>,
}

fn learnable(word: &str) -> bool {
    let letters = word.chars().count();
    letters > 0
        && letters <= MAX_LETTERS
        && word.chars().all(|c| c.is_alphabetic() || c == '\'' || is_mark(c))
}

/// Vowel signs and joiners used inside Indic and Arabic words.
fn is_mark(c: char) -> bool {
    matches!(c as u32,
        0x0300..=0x036F | 0x064B..=0x065F | 0x0670 | 0x0900..=0x0903 | 0x093A..=0x094F
        | 0x0962..=0x0963 | 0x0981..=0x0983 | 0x09BC..=0x09CD | 0x09D7 | 0x200C | 0x200D)
}

fn trim<K: Clone + Eq + std::hash::Hash>(map: &mut HashMap<K, u32>, max: usize) {
    if map.len() <= max {
        return;
    }
    // Halve every count and forget what was only seen once.
    map.retain(|_, n| {
        *n /= 2;
        *n > 0
    });
    if map.len() > max {
        let mut counts: Vec<u32> = map.values().copied().collect();
        counts.sort_unstable_by(|a, b| b.cmp(a));
        let floor = counts[max];
        map.retain(|_, n| *n > floor);
    }
}

impl Predictor {
    /// `phrases` lines look like `aap kaise: hain ho the`.
    pub fn new<'a>(words: impl Iterator<Item = &'a str>, phrases: &str) -> Self {
        let mut sorted: Vec<(String, usize)> =
            words.enumerate().map(|(rank, w)| (w.to_lowercase(), rank)).collect();
        sorted.sort();
        sorted.dedup_by(|b, a| a.0 == b.0);
        let phrases = phrases
            .lines()
            .filter_map(|line| line.split_once(':'))
            .map(|(k, v)| {
                (k.trim().to_lowercase(), v.split_whitespace().map(str::to_owned).collect())
            })
            .collect();
        Predictor { sorted, phrases, words: HashMap::new(), pairs: HashMap::new() }
    }

    /// Completions of `prefix`. `likely` is the cost of a word in this sentence
    /// by its place in the list.
    pub fn complete<'a>(&'a self, previous: &str, prefix: &str, likely: impl Fn(usize) -> f32, count: usize) -> Vec<String> {
        if count == 0 { return Vec::new(); }
        let (previous, prefix) = (previous.to_lowercase(), prefix.to_lowercase());
        if prefix.is_empty() {
            return self.next(&previous, count);
        }
        let context = previous.split_whitespace().last().unwrap_or("").to_owned();
        let expected = self.phrase(&previous);
        let score = |word: &str, rank: usize| -> f32 {
            let phrase = Self::phrase_bonus(expected, word);
            phrase + self.habit(&context, word) - likely(rank)
        };
        // A one-letter prefix may match tens of thousands of entries. Keep only
        // the requested best few instead of building and sorting a full hash map.
        let mut hits: Vec<(&'a str, f32)> = Vec::with_capacity(count.min(32));
        let mut add = |word: &'a str, rank: usize| {
            if word == prefix || hits.iter().any(|(w, _)| *w == word) { return; }
            let cost = score(word, rank);
            let at = hits.partition_point(|(w, n)| *n > cost || *n == cost && *w < word);
            if at < count {
                // All words passed here are owned by self, not by the typed prefix.
                hits.insert(at, (word, cost));
                hits.truncate(count);
            }
        };
        let start = self.sorted.partition_point(|(w, _)| w.as_str() < prefix.as_str());
        for (word, rank) in &self.sorted[start..] {
            if !word.starts_with(&prefix) { break; }
            add(word, *rank);
        }
        let unknown = self.sorted.len().max(1000);
        for word in self.words.iter().filter(|(_, &n)| n >= 2).map(|(w, _)| w) {
            if word.starts_with(&prefix) { add(word, unknown); }
        }
        for word in expected {
            if word.starts_with(&prefix) { add(word, unknown); }
        }
        hits.into_iter().map(|(w, _)| w.to_owned()).collect()
    }

    /// The curated list is ordered by likelihood; the earlier words get more weight.
    fn phrase_bonus(expected: &[String], word: &str) -> f32 {
        expected.iter().position(|w| w == word)
            .map_or(0.0, |i| 3.0 / (1.0 + 0.24 * i as f32))
    }

    pub(crate) fn expected(&self, previous: &str) -> &[String] {
        self.phrase(previous)
    }

    pub(crate) fn expected_bonus(&self, previous: &str, word: &str) -> f32 {
        Self::phrase_bonus(self.phrase(previous), word)
    }

    /// How much more often this person writes a word than others do, in nats.
    pub fn habit(&self, context: &str, word: &str) -> f32 {
        let used = self.words.get(word).copied().unwrap_or(0) as f32;
        if used == 0.0 {
            return 0.0;
        }
        let paired = self.pairs.get(&(context.to_owned(), word.to_owned())).copied().unwrap_or(0) as f32;
        (0.5 * (1.0 + used).ln()).min(2.5) + (1.3 * (1.0 + paired).ln()).min(4.0)
    }

    /// How often this person has written a word.
    pub fn habits_of(&self, word: &str) -> u32 {
        self.words.get(word).copied().unwrap_or(0)
    }

    /// Words with a habit, so that only those need a closer look.
    pub fn habits(&self) -> impl Iterator<Item = (&str, u32)> {
        self.words.iter().map(|(w, &n)| (w.as_str(), n))
    }

    /// Whether the sentence so far makes `word` likely.
    pub fn expects(&self, previous: &str, word: &str) -> bool {
        let previous = previous.to_lowercase();
        let context = previous.split_whitespace().last().unwrap_or("").to_owned();
        self.phrase(&previous).iter().any(|w| w == word)
            || self.pairs.get(&(context, word.to_owned())).is_some_and(|&n| n >= 2)
    }

    /// The longest matching phrase: two words of context, then one.
    fn phrase(&self, previous: &str) -> &[String] {
        let words: Vec<&str> = previous.split_whitespace().collect();
        (1..=words.len().min(2))
            .rev()
            .find_map(|n| self.phrases.get(&words[words.len() - n..].join(" ")))
            .map_or(&[], Vec::as_slice)
    }

    fn next(&self, previous: &str, count: usize) -> Vec<String> {
        let context = previous.split_whitespace().last().unwrap_or("");
        if context.is_empty() {
            return Vec::new();
        }
        let mut learned: Vec<(&str, u32)> = self
            .pairs
            .iter()
            .filter(|((first, _), &n)| first == context && n >= 2)
            .map(|((_, second), &n)| (second.as_str(), n))
            .collect();
        learned.sort_by(|a, b| b.1.cmp(&a.1).then(a.0.cmp(b.0)));
        let mut out: Vec<String> = Vec::new();
        for word in learned.into_iter().map(|(w, _)| w).chain(self.phrase(previous).iter().map(String::as_str)) {
            if !out.iter().any(|o| o == word) {
                out.push(word.to_owned());
            }
            if out.len() == count {
                break;
            }
        }
        out
    }

    pub fn learn(&mut self, previous: &str, word: &str) {
        let (previous, word) = (previous.to_lowercase(), word.to_lowercase());
        if !learnable(&word) {
            return;
        }
        *self.words.entry(word.clone()).or_default() += 1;
        trim(&mut self.words, MAX_WORDS);
        if learnable(&previous) {
            *self.pairs.entry((previous, word)).or_default() += 1;
            trim(&mut self.pairs, MAX_PAIRS);
        }
    }

    /// Remove one word everywhere, for "don't suggest this again".
    pub fn forget(&mut self, word: &str) {
        let word = word.to_lowercase();
        self.words.remove(&word);
        self.pairs.retain(|(a, b), _| *a != word && *b != word);
    }

    pub fn clear(&mut self) {
        self.words.clear();
        self.pairs.clear();
    }

    pub fn export(&self) -> String {
        let mut lines: Vec<String> = self.words.iter().map(|(w, n)| format!("{n}\t{w}")).collect();
        lines.extend(self.pairs.iter().map(|((a, b), n)| format!("{n}\t{a}\t{b}")));
        lines.sort();
        lines.join("\n")
    }

    /// Damaged lines are skipped so a bad file can never stop the keyboard.
    pub fn import(&mut self, saved: &str) {
        for line in saved.lines() {
            let parts: Vec<&str> = line.split('\t').collect();
            let Some(Ok(n)) = parts.first().map(|n| n.parse::<u32>()) else {
                continue;
            };
            match parts[1..] {
                [word] if learnable(word) => {
                    self.words.insert(word.to_owned(), n);
                }
                [a, b] if learnable(a) && learnable(b) => {
                    self.pairs.insert((a.to_owned(), b.to_owned()), n);
                }
                _ => {}
            }
        }
        trim(&mut self.words, MAX_WORDS);
        trim(&mut self.pairs, MAX_PAIRS);
    }
}

#[cfg(test)]
mod predict_tests {
    use super::*;

    const RANK: fn(usize) -> f32 = |i| (i as f32 + 2.7).ln();

    fn predictor() -> Predictor {
        Predictor::new(
            "the to and hello help held hai hain ho kaise kahan good morning".split(' '),
            "aap: kaise kahan kya\naap kaise: hain ho\ngood: morning night evening",
        )
    }

    #[test]
    fn completes_by_frequency_and_context() {
        let p = predictor();
        assert_eq!(p.complete("", "hel", RANK, 3), ["hello", "help", "held"]);
        assert_eq!(p.complete("aap", "k", RANK, 1), ["kaise"]);
        assert_eq!(p.complete("aap kaise", "h", RANK, 2), ["hain", "ho"]);
    }

    #[test]
    fn predicts_next_word_from_longest_phrase() {
        let p = predictor();
        assert_eq!(p.complete("aap kaise", "", RANK, 3), ["hain", "ho"]);
        assert_eq!(p.complete("Good", "", RANK, 2), ["morning", "night"]);
        assert!(p.complete("", "", RANK, 3).is_empty());
    }

    #[test]
    fn learns_and_forgets() {
        let mut p = predictor();
        p.learn("dear", "Priyanka");
        assert!(p.complete("dear", "pri", RANK, 3).is_empty(), "one use is not a habit");
        p.learn("dear", "Priyanka");
        assert_eq!(p.complete("dear", "pri", RANK, 3), ["priyanka"]);
        assert_eq!(p.complete("dear", "", RANK, 3), ["priyanka"]);
        p.forget("priyanka");
        assert!(p.complete("dear", "", RANK, 3).is_empty());
        assert!(p.export().is_empty());
    }

    #[test]
    fn never_learns_numbers_or_codes() {
        let mut p = predictor();
        for secret in ["482913", "abc123", "4111-1111", "user@mail", ""] {
            p.learn("code", secret);
        }
        assert!(p.export().is_empty());
    }

    #[test]
    fn saves_and_restores() {
        let mut p = predictor();
        for _ in 0..3 {
            p.learn("मेरा", "नाम");
        }
        let mut q = predictor();
        q.import(&p.export());
        q.import("broken line\nx\ty\n5\tbad1\n");
        assert_eq!(q.complete("मेरा", "", RANK, 1), ["नाम"]);
        assert_eq!(q.export(), p.export());
    }

    #[test]
    fn stays_within_its_limits() {
        let mut map: HashMap<u32, u32> = (0..500).map(|i| (i, i)).collect();
        trim(&mut map, 100);
        assert!(map.len() <= 100 && map.contains_key(&499));
    }
}
