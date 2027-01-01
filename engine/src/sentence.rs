//! How likely a word is after the word before it. Costs are in nats (-ln p),
//! so they add up with the cost of a slip or of a crooked glide.
use crate::meant::TRUST;
use std::collections::HashMap;

/// The word that stands for the start of a sentence in the pair lists.
pub const START: &str = "^";

pub struct Sentence {
    known: HashMap<String, u32>,
    /// By the word before: (next word, likelihood), sorted by word.
    pairs: HashMap<u32, Vec<(u32, f32)>>,
    /// The same likelihoods for the first word of a sentence.
    start: Vec<(u32, f32)>,
    /// Sum of 1/(rank+2.7), so that the list adds up to one.
    whole: f32,
}

/// What may follow one particular word.
pub struct Next<'a> {
    of: &'a [(u32, f32)],
    whole: f32,
    /// How much of what follows is listed.
    seen: f32,
}

impl Sentence {
    /// `words` from most to least common. Each line of `pairs` is a word, then
    /// the words that follow it, each with -10 ln(p).
    pub fn new<'a>(words: impl Iterator<Item = &'a str>, pairs: &str) -> Self {
        let mut known = HashMap::new();
        for (rank, word) in words.enumerate() {
            known.entry(word.to_owned()).or_insert(rank as u32);
        }
        let whole = (0..known.len().max(1)).map(|r| 1.0 / (r as f32 + 2.7)).sum();
        let mut sentence = Sentence { known, pairs: HashMap::new(), start: Vec::new(), whole };
        for line in pairs.lines() {
            let mut parts = line.split(' ');
            let Some(before) = parts.next() else { continue };
            let mut next = Vec::new();
            while let (Some(word), Some(cost)) = (parts.next(), parts.next()) {
                if let (Some(&id), Ok(cost)) = (sentence.known.get(word), cost.parse::<f32>()) {
                    next.push((id, (-cost / 10.0).exp()));
                }
            }
            if before == START {
                sentence.merge(None, next);
            } else if let Some(&id) = sentence.known.get(before) {
                sentence.merge(Some(id), next);
            }
        }
        sentence
    }

    /// Hinglish has English pairs and its own, and a word can be in both.
    fn merge(&mut self, before: Option<u32>, mut next: Vec<(u32, f32)>) {
        let list = match before {
            Some(id) => self.pairs.entry(id).or_default(),
            None => &mut self.start,
        };
        if !list.is_empty() {
            for (_, p) in list.iter_mut().chain(next.iter_mut()) {
                *p *= 0.5;
            }
        }
        list.append(&mut next);
        list.sort_by_key(|p| p.0);
        list.dedup_by(|b, a| {
            let same = a.0 == b.0;
            if same {
                a.1 += b.1;
            }
            same
        });
    }

    /// `previous` is the text so far, or empty at the start of a sentence.
    pub fn after(&self, previous: &str) -> Next<'_> {
        let of = match previous.split_whitespace().last() {
            None => self.start.as_slice(),
            Some(word) => {
                self.known.get(&word.to_lowercase()).and_then(|id| self.pairs.get(id)).map_or(&[][..], Vec::as_slice)
            }
        };
        Next { of, whole: self.whole, seen: of.iter().map(|p| p.1).sum::<f32>().min(1.0) }
    }

    /// The likeliest next words, best first.
    pub fn likely<'a>(&self, next: &Next, words: &'a [Vec<char>], count: usize) -> Vec<&'a [char]> {
        let mut best: Vec<(u32, f32)> = next.of.to_vec();
        best.sort_by(|a, b| b.1.total_cmp(&a.1));
        best.iter().take(count).filter_map(|p| words.get(p.0 as usize).map(Vec::as_slice)).collect()
    }
}

impl Next<'_> {
    pub fn cost(&self, rank: usize) -> f32 {
        let alone = 1.0 / ((rank as f32 + 2.7) * self.whole);
        if self.of.is_empty() {
            return -alone.ln();
        }
        let here = self.of.binary_search_by_key(&(rank as u32), |p| p.0).map_or(0.0, |i| self.of[i].1);
        // The rarer the word before, the less its list says about everything else.
        -(TRUST * here + (1.0 - TRUST * self.seen) * alone).ln()
    }

    /// What every word pays for not being one that usually follows.
    pub fn unexpected(&self) -> f32 {
        -(1.0 - TRUST * self.seen).ln()
    }

    /// No word can be likelier than this at a rank, except the ones that follow.
    pub fn follows(&self, rank: usize) -> bool {
        self.of.binary_search_by_key(&(rank as u32), |p| p.0).is_ok()
    }
}

#[cfg(test)]
mod sentence_tests {
    use super::*;

    #[test]
    fn the_word_before_decides() {
        let s = Sentence::new("the to too go much".split(' '), "^ go 10\ngo to 5\ntoo much 5\nbroken x y\ngo");
        let after = s.after("we GO");
        assert!(after.cost(1) < s.after("the").cost(1));
        assert!(after.follows(1) && !after.follows(2));
        assert!(s.after("").cost(3) < s.after("the").cost(3));
        // Everything keeps some chance, and nothing is certain.
        for rank in 0..5 {
            assert!(after.cost(rank) > 0.0 && after.cost(rank).is_finite());
        }
    }
}
