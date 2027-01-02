//! Finds the word somebody meant from where their thumbs landed, the slips
//! people make, and what fits the sentence. All costs are in nats (-ln p).
use crate::sentence::Next;
use crate::typo::{fold, Dict, MAX_LEN};
use std::collections::HashMap;

pub type Point = (f32, f32);

// These were found by typing thousands of held-back sentences, see tests/human.rs.
/// How far taps spread around the middle of a key, in key widths and row heights.
const SPREAD_X: f32 = 0.4;
const SPREAD_Y: f32 = 0.35;
/// People land slightly low, because they see less of the key than they touch.
const LOW: f32 = 0.05;
/// Slips that have nothing to do with where a thumb landed.
const OTHER: f32 = 7.0;
const SWAP: f32 = 3.6;
const MISSED: f32 = 4.2;
const EXTRA: f32 = 5.4;
const DOUBLED: f32 = 2.6;
const ACCENT: f32 = 0.4;
const APOSTROPHE: f32 = 1.0;
/// A neighbouring letter when the touch is not known, for example after coming back to a word.
const NEAR: f32 = 2.6;
/// A word that is in no list, such as a name. Long ones are rarer than short ones.
const STRANGER: f32 = 10.9;
const STRANGER_LETTER: f32 = 0.37;
/// How sure to be before a change is made on Space.
const SURE: f32 = 0.6;
/// A word that exists is only changed with very strong evidence.
const SURE_KNOWN: f32 = 0.94;
/// Words above this place are never changed: whoever types them means them.
const COMMON: usize = 2800;
/// How much of the likelihood comes from the word before, when that word is known.
pub const TRUST: f32 = 0.82;
/// The cost of leaving out a space, and of hitting the key above it.
pub const SPACE_MISSED: f32 = 3.4;
pub const SPACE_HIT: f32 = 2.6;

/// Where the letters are, in key widths and row heights.
#[derive(Default, Clone)]
pub struct Keys {
    at: HashMap<char, Point>,
}

impl Keys {
    pub fn new(at: impl Iterator<Item = (char, Point)>) -> Self {
        Keys { at: at.collect() }
    }

    /// The height of the lowest row of letters.
    pub fn bottom(&self) -> f32 {
        self.at.values().map(|p| p.1).fold(0.0, f32::max)
    }

    pub fn row(&self, c: char) -> Option<f32> {
        self.of(c).map(|p| p.1)
    }

    fn of(&self, c: char) -> Option<Point> {
        self.at.get(&c).or_else(|| self.at.get(&fold(c))).copied()
    }
}

fn far(touch: Point, key: Point) -> f32 {
    ((touch.0 - key.0) / SPREAD_X).powi(2) + ((touch.1 - key.1 - LOW) / SPREAD_Y).powi(2)
}

/// The cost of every letter for one tap.
struct Tap {
    typed: char,
    /// For the plain letters, which are most of the work.
    plain: [f32; 26],
    touch: Option<Point>,
    own: f32,
}

impl Tap {
    fn new(keys: &Keys, typed: char, touch: Option<Point>) -> Self {
        let own = match (touch, keys.of(typed)) {
            (Some(t), Some(k)) => far(t, k),
            _ => 0.0,
        };
        let mut tap = Tap { typed, plain: [0.0; 26], touch, own };
        for i in 0..26 {
            tap.plain[i] = tap.work(keys, (b'a' + i as u8) as char);
        }
        tap
    }

    fn work(&self, keys: &Keys, meant: char) -> f32 {
        if meant == self.typed {
            return 0.0;
        }
        if fold(meant) == fold(self.typed) {
            return ACCENT;
        }
        let (Some(typed), Some(key)) = (keys.of(self.typed), keys.of(meant)) else {
            return OTHER;
        };
        match self.touch {
            // How much better the tap fits its own key than the other one.
            Some(touch) => ((far(touch, key) - self.own) / 2.0).clamp(0.15, OTHER),
            None if (typed.0 - key.0).abs() < 1.2 && (typed.1 - key.1).abs() < 1.2 => NEAR,
            None => OTHER,
        }
    }

    fn cost(&self, keys: &Keys, meant: char) -> f32 {
        if meant.is_ascii_lowercase() { self.plain[meant as usize - 97] } else { self.work(keys, meant) }
    }
}

#[derive(Clone, Debug)]
pub struct Guess {
    pub cost: f32,
    /// The part of the cost that comes from slips.
    pub slip: f32,
    pub word: String,
    pub rank: usize,
}

/// Weighted edit distance over taps, or None once every way costs more than `room`.
fn slip(keys: &Keys, taps: &[Tap], word: &[char], room: f32) -> Option<f32> {
    let n = word.len();
    let mut older = [f32::INFINITY; MAX_LEN + 1];
    let mut prev = [f32::INFINITY; MAX_LEN + 1];
    let missed = |j: usize| {
        if word[j] == '\'' {
            APOSTROPHE
        } else if j > 0 && word[j] == word[j - 1] {
            DOUBLED
        } else {
            MISSED
        }
    };
    prev[0] = 0.0;
    for j in 0..n {
        prev[j + 1] = prev[j] + missed(j);
    }
    for (i, tap) in taps.iter().enumerate() {
        let mut next = [f32::INFINITY; MAX_LEN + 1];
        let extra = if i > 0 && taps[i - 1].typed == tap.typed { DOUBLED } else { EXTRA };
        next[0] = prev[0] + extra;
        let mut best = next[0];
        for (j, &w) in word.iter().enumerate() {
            let mut cost = (prev[j] + tap.cost(keys, w)).min(prev[j + 1] + extra).min(next[j] + missed(j));
            if i > 0 && j > 0 && tap.typed != w && tap.typed == word[j - 1] && taps[i - 1].typed == w {
                cost = cost.min(older[j - 1] + SWAP);
            }
            next[j + 1] = cost;
            best = best.min(cost);
        }
        let before = prev[..=n].iter().copied().fold(f32::INFINITY, f32::min);
        if best > room && before > room {
            return None;
        }
        older = prev;
        prev = next;
    }
    (prev[n] <= room).then_some(prev[n])
}

/// How far behind the best guess another one may be.
const BEHIND: f32 = 8.0;

/// The most letters that may differ, so that most words need no closer look.
fn changes(len: usize) -> u32 {
    match len {
        0..=3 => 1,
        4 | 5 => 2,
        6..=8 => 3,
        _ => 4,
    }
}

/// The dearest slips worth looking at.
fn dearest(len: usize) -> f32 {
    match len {
        0..=2 => 5.0,
        3 => 6.5,
        4 | 5 => 9.0,
        6..=8 => 12.0,
        _ => 14.0,
    }
}

/// The best words, cheapest first, without the typed word itself. `own` lists
/// words of the user that are in no dictionary, with their costs.
pub fn guesses(dict: &Dict, keys: &Keys, next: &Next, own: &[(Vec<char>, f32)], typed: &[char], touches: &[Point], bonus: impl Fn(usize) -> f32, count: usize) -> Vec<Guess> {
    if typed.len() < 2 || typed.len() > MAX_LEN || count == 0 {
        return Vec::new();
    }
    let taps: Vec<Tap> = typed.iter().enumerate().map(|(i, &c)| Tap::new(keys, c, touches.get(i).copied().filter(|p| touches.len() == typed.len() && p.0.is_finite() && p.1.is_finite()))).collect();
    let (letters, most, dearest) = (dict.mask(typed), changes(typed.len()), dearest(typed.len()));
    let mut hits: Vec<(f32, f32, usize)> = Vec::new();
    let add = |hits: &mut Vec<(f32, f32, usize)>, hit: (f32, f32, usize)| {
        let at = hits.partition_point(|h| h.0 <= hit.0);
        hits.insert(at, hit);
        hits.truncate(count);
    };
    // Common words of about the right length first, so that the rest soon has to be very close.
    let mut lengths: Vec<usize> = (typed.len().saturating_sub(2).max(1)..=(typed.len() + 2).min(MAX_LEN)).collect();
    lengths.sort_by_key(|len| len.abs_diff(typed.len()));
    for common in [true, false] {
        for &len in &lengths {
            let all = dict.of_length(len);
            let (first, rest) = all.split_at(all.partition_point(|&rank| rank < 2500));
            for &rank in if common { first } else { rest } {
                let other = dict.mask_of(rank);
                if (letters & !other).count_ones().max((other & !letters).count_ones()) > most || dict.word(rank) == typed {
                    continue;
                }
                let likely = next.cost(rank) - bonus(rank);
                let mut room = dearest;
                if let Some(best) = hits.first() {
                    // Anything this far behind the best has no chance.
                    room = room.min(best.0 + BEHIND - likely);
                }
                if hits.len() == count {
                    room = room.min(hits[count - 1].0 - likely);
                }
                if room <= 0.0 {
                    continue;
                }
                if let Some(cost) = slip(keys, &taps, dict.word(rank), room) {
                    add(&mut hits, (cost + likely, cost, rank));
                }
            }
        }
    }
    for (i, (word, likely)) in own.iter().enumerate() {
        if word.as_slice() != typed && word.len() + 2 >= typed.len() && word.len() <= typed.len() + 2 {
            if let Some(cost) = slip(keys, &taps, word, dearest) {
                add(&mut hits, (cost + likely, cost, dict.len() + i));
            }
        }
    }
    let text = |rank: usize| -> String { if rank < dict.len() { dict.word(rank).iter().collect() } else { own[rank - dict.len()].0.iter().collect() } };
    hits.into_iter().map(|(cost, slip, rank)| Guess { cost, slip, word: text(rank), rank }).collect()
}

/// Whether the first guess should replace the typed word. `known` is the place
/// of the typed word in the list, and `kept` what it costs to leave it alone.
pub fn sure(guesses: &[Guess], length: usize, next: &Next, known: Option<usize>, kept: Option<f32>) -> bool {
    let Some(best) = guesses.first() else { return false };
    if known.is_some_and(|rank| rank < COMMON) {
        return false;
    }
    let kept = kept.unwrap_or(STRANGER + STRANGER_LETTER * length as f32 + next.unexpected());
    let all: f32 = guesses.iter().map(|g| (best.cost - g.cost).exp()).sum::<f32>() + (best.cost - kept).exp();
    1.0 / all >= if known.is_some() { SURE_KNOWN } else { SURE }
}
