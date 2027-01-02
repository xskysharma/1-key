//! Glide typing. Compares the finger's path with the path each word would make
//! on the keys as they are actually laid out, so it works for any alphabet and
//! for split, floating and one-handed keyboards.
use std::collections::HashMap;

const SAMPLES: usize = 40;
/// Start and end keys may be missed by this many key widths.
const END_REACH: f32 = 1.35;

pub type Point = (f32, f32);

fn distance(a: Point, b: Point) -> f32 {
    (a.0 - b.0).hypot(a.1 - b.1)
}

/// Resample a path to evenly spaced points. Returns the points and the length.
fn resample(path: &[Point]) -> Option<([Point; SAMPLES], f32)> {
    let first = *path.first()?;
    let length: f32 = path.windows(2).map(|w| distance(w[0], w[1])).sum();
    let mut out = [first; SAMPLES];
    if length <= f32::EPSILON {
        return Some((out, 0.0));
    }
    let step = length / (SAMPLES - 1) as f32;
    let (mut travelled, mut n) = (0.0, 1);
    for pair in path.windows(2) {
        let part = distance(pair[0], pair[1]);
        if part <= f32::EPSILON {
            continue;
        }
        while n < SAMPLES && step * n as f32 <= travelled + part {
            let t = (step * n as f32 - travelled) / part;
            out[n] = (
                pair[0].0 + t * (pair[1].0 - pair[0].0),
                pair[0].1 + t * (pair[1].1 - pair[0].1),
            );
            n += 1;
        }
        travelled += part;
    }
    let last = *path.last()?;
    for point in &mut out[n..] {
        *point = last;
    }
    Some((out, length))
}

/// Weights found by swiping thousands of sentences the way fingers do. See tests/human.rs.
const SHAPE: f32 = 21.6;
const ENDS: f32 = 2.55;
const PASSES: f32 = 1.8;
const STRETCH: f32 = 0.68;
const DRIFT: f32 = 0.048;

pub struct Glide {
    words: Vec<(String, Vec<char>)>,
    /// Word positions grouped by first and last key.
    ends: HashMap<(char, char), Vec<usize>>,
}

/// The keys a word passes, or None if one of its letters has no key.
pub fn keys_of(word: impl Iterator<Item = char>, key_of: impl Fn(char) -> Option<char>) -> Option<Vec<char>> {
    let mut keys = Vec::new();
    for c in word {
        // Indic vowels, virama and other combining marks can have real keys.
        // Ignore punctuation that has no key, but never silently skip an unmapped letter.
        match key_of(c) {
            Some(key) => keys.push(key),
            None if c.is_alphabetic() => return None,
            None => {}
        }
    }
    keys.dedup();
    (keys.len() > 1).then_some(keys)
}

/// Round the corners of a word's path a little, as a moving finger does.
fn round(path: &[Point; SAMPLES], wide: usize) -> [Point; SAMPLES] {
    std::array::from_fn(|i| {
        let w = wide.min(i).min(SAMPLES - 1 - i);
        let n = (2 * w + 1) as f32;
        path[i - w..=i + w].iter().fold((0.0, 0.0), |s, p| (s.0 + p.0 / n, s.1 + p.1 / n))
    })
}

/// How well the finger passed each key in turn, as squared distances.
fn passes(trace: &[Point; SAMPLES], route: &[Point]) -> f32 {
    let mut best = [0.0f32; SAMPLES];
    for (k, &key) in route.iter().enumerate() {
        let mut so_far = f32::INFINITY;
        for i in 0..SAMPLES {
            so_far = so_far.min(if k == 0 { if i == 0 { 0.0 } else { f32::INFINITY } } else { best[i] });
            let gap = (trace[i].0 - key.0).powi(2) + (trace[i].1 - key.1).powi(2);
            best[i] = so_far + gap;
        }
    }
    best[SAMPLES - 1]
}

impl Glide {
    /// `words` run from most to least common. `key_of` maps a letter to the key
    /// that types it, for example 'é' to 'e', or None if it has no key.
    pub fn new<'a>(
        words: impl Iterator<Item = &'a str>,
        key_of: impl Fn(char) -> Option<char>,
    ) -> Self {
        let mut glide = Glide { words: Vec::new(), ends: HashMap::new() };
        for word in words {
            let keys = keys_of(word.chars(), &key_of).unwrap_or_default();
            if let (Some(&first), Some(&last)) = (keys.first(), keys.last()) {
                glide.ends.entry((first, last)).or_default().push(glide.words.len());
            }
            glide.words.push((word.to_owned(), keys));
        }
        glide
    }

    /// Best matches first. `key_width` and `row_height` are in the same units
    /// as the key centres and the finger's path. `likely` gives the cost of a
    /// word in this sentence by its place in the list, and `own` lists words
    /// of the user that are in no list, with their keys and costs.
    pub fn decode(
        &self,
        centres: &HashMap<char, Point>,
        path: &[Point],
        key_width: f32,
        row_height: f32,
        likely: impl Fn(usize) -> f32,
        own: &[(String, Vec<char>, f32)],
        count: usize,
    ) -> Vec<String> {
        let found = self.decode_pass(centres, path, key_width, row_height, &likely, own, count, END_REACH);
        // A fast stroke can overshoot the first/last key. Retry only when the
        // conservative decoder found no credible word, with the same shape gate.
        if count > 0 && found.is_empty() && path.len() >= 4 {
            self.decode_pass(centres, path, key_width, row_height, &likely, own, count, 1.75)
        } else { found }
    }

    fn decode_pass(
        &self,
        centres: &HashMap<char, Point>,
        path: &[Point],
        key_width: f32,
        row_height: f32,
        likely: impl Fn(usize) -> f32,
        own: &[(String, Vec<char>, f32)],
        count: usize,
        reach: f32,
    ) -> Vec<String> {
        if count == 0 || path.len() < 2 || !key_width.is_finite() || !row_height.is_finite() || key_width <= 0.0 || row_height <= 0.0 || path.iter().any(|p| !p.0.is_finite() || !p.1.is_finite()) {
            return Vec::new();
        }
        let scale = |p: Point| (p.0 / key_width, p.1 / row_height * 1.2);
        let keys: HashMap<char, Point> = centres.iter().map(|(&c, &p)| (c, scale(p))).collect();
        let path: Vec<Point> = path.iter().map(|&p| scale(p)).collect();
        let Some((trace, length)) = resample(&path) else {
            return Vec::new();
        };
        if length < 0.5 {
            return Vec::new();
        }
        let near = |p: Point| -> Vec<(char, f32)> {
            let mut nearby: Vec<_> = keys.iter()
                .map(|(&c, &k)| (c, distance(k, p)))
                .filter(|&(_, d)| d <= reach)
                .collect();
            nearby.sort_by(|a, b| a.1.total_cmp(&b.1).then(a.0.cmp(&b.0)));
            nearby
        };
        let (starts, finishes) = (near(trace[0]), near(trace[SAMPLES - 1]));

        let mut hits: Vec<(f32, &str)> = Vec::new();
        let mut route = Vec::new();
        let mut look = |word: &'_ [char], gaps: f32, likely: f32, room: f32| -> Option<f32> {
            route.clear();
            route.extend(word.iter().filter_map(|c| keys.get(c).copied()));
            if route.len() != word.len() {
                return None;
            }
            let ideal_length: f32 = route.windows(2).map(|w| distance(w[0], w[1])).sum();
            let stretch = (ideal_length - length).abs();
            if stretch > length * 0.5 + 1.2 {
                return None;
            }
            let mut cost = likely + ENDS * gaps + STRETCH * stretch;
            if cost > room {
                return None;
            }
            cost += PASSES * passes(&trace, &route);
            if cost > room {
                return None;
            }
            let (ideal, _) = resample(&route)?;
            let ideal = round(&ideal, 1);
            let shape: f32 = (0..SAMPLES)
                .map(|i| {
                    // Allow for speeding up and slowing down.
                    (i.saturating_sub(3)..=(i + 3).min(SAMPLES - 1))
                        .map(|j| {
                            let d = distance(trace[i], ideal[j]) + DRIFT * i.abs_diff(j) as f32;
                            d * d
                        })
                        .fold(f32::INFINITY, f32::min)
                })
                .sum::<f32>()
                / SAMPLES as f32;
            cost += SHAPE * shape;
            (cost <= room && shape < 0.8).then_some(cost)
        };
        for &(first, first_gap) in &starts {
            for &(last, last_gap) in &finishes {
                let gaps = first_gap * first_gap + last_gap * last_gap;
                let group = self.ends.get(&(first, last)).map_or(&[][..], Vec::as_slice);
                let listed = group.iter().map(|&i| (self.words[i].0.as_str(), self.words[i].1.as_slice(), None, i));
                let added = own.iter().filter(|o| o.1.first() == Some(&first) && o.1.last() == Some(&last)).map(|o| (o.0.as_str(), o.1.as_slice(), Some(o.2), 0));
                for (word, letters, cost, place) in listed.chain(added) {
                    let room = if hits.len() == count { hits[count - 1].0 } else { f32::INFINITY };
                    if let Some(cost) = look(letters, gaps, cost.unwrap_or_else(|| likely(place)), room) {
                        let at = hits.partition_point(|h| h.0 < cost || h.0 == cost && h.1 <= word);
                        hits.insert(at, (cost, word));
                        hits.truncate(count);
                    }
                }
            }
        }
        hits.into_iter().map(|(_, word)| word.to_owned()).collect()
    }
}

#[cfg(test)]
mod glide_tests {
    use super::*;

    const WIDTH: f32 = 100.0;
    const HEIGHT: f32 = 150.0;

    fn layout(rows: &[&str], gap_after: usize, gap: f32) -> HashMap<char, Point> {
        let mut keys = HashMap::new();
        for (r, row) in rows.iter().enumerate() {
            let inset = [0.0, 0.5, 1.5][r];
            for (i, c) in row.chars().enumerate() {
                let split = if i >= gap_after { gap } else { 0.0 };
                keys.insert(c, ((i as f32 + inset + 0.5) * WIDTH + split, (r as f32 + 0.5) * HEIGHT));
            }
        }
        keys
    }

    fn qwerty() -> HashMap<char, Point> {
        layout(&["qwertyuiop", "asdfghjkl", "zxcvbnm"], 99, 0.0)
    }

    fn latin(c: char) -> Option<char> {
        match c {
            'é' | 'è' | 'ê' => Some('e'),
            'ç' => Some('c'),
            'ñ' => Some('n'),
            'a'..='z' => Some(c),
            _ => None,
        }
    }

    /// A finger path through a word's keys with a repeatable wobble.
    fn finger(keys: &HashMap<char, Point>, word: &str, wobble: f32) -> Vec<Point> {
        let stops: Vec<Point> = word.chars().map(|c| keys[&c]).collect();
        let mut path = Vec::new();
        for (i, pair) in stops.windows(2).enumerate() {
            for step in 0..10 {
                let t = step as f32 / 10.0;
                let sway = ((i * 10 + step) as f32 * 0.7).sin() * wobble;
                path.push((
                    pair[0].0 + t * (pair[1].0 - pair[0].0) + sway,
                    pair[0].1 + t * (pair[1].1 - pair[0].1) - sway,
                ));
            }
        }
        path.push(stops[stops.len() - 1]);
        path
    }

    const WORDS: &str = "the to and you hello world keyboard kaise namaste good tomorrow \
                         thanks theek nahi café niño this that there their help held";

    #[test]
    fn keeps_indic_vowel_signs_and_virama() {
        let letters = "কিতাবে্";
        let got = keys_of("কিতাব".chars(), |c| letters.contains(c).then_some(c));
        assert_eq!(got, Some("কিতাব".chars().collect()));
        assert!(keys_of("aβ".chars(), |c| (c == 'a').then_some(c)).is_none());
    }

    #[test]
    fn reads_wobbly_paths() {
        let (glide, keys) = (Glide::new(WORDS.split_whitespace(), latin), qwerty());
        for word in ["the", "you", "hello", "world", "keyboard", "kaise", "namaste", "tomorrow", "theek"] {
            let found = glide.decode(&keys, &finger(&keys, word, 14.0), WIDTH, HEIGHT, |i| (i as f32 + 2.7).ln(), &[], 3);
            assert_eq!(found.first().map(String::as_str), Some(word), "{found:?}");
        }
    }

    #[test]
    fn reads_split_keyboards() {
        let keys = layout(&["qwertyuiop", "asdfghjkl", "zxcvbnm"], 5, 420.0);
        let glide = Glide::new(WORDS.split_whitespace(), latin);
        for word in ["hello", "keyboard", "namaste"] {
            let found = glide.decode(&keys, &finger(&keys, word, 10.0), WIDTH, HEIGHT, |i| (i as f32 + 2.7).ln(), &[], 3);
            assert_eq!(found.first().map(String::as_str), Some(word), "{found:?}");
        }
    }

    #[test]
    fn returns_accents_and_other_scripts() {
        let keys = qwerty();
        let glide = Glide::new(WORDS.split_whitespace(), latin);
        assert_eq!(glide.decode(&keys, &finger(&keys, "cafe", 8.0), WIDTH, HEIGHT, |i| (i as f32 + 2.7).ln(), &[], 1), ["café"]);

        let keys = layout(&["йцукенгшщзх", "фывапролджэ", "ячсмитьбю"], 99, 0.0);
        let glide = Glide::new("привет спасибо хорошо".split(' '), Some);
        assert_eq!(glide.decode(&keys, &finger(&keys, "привет", 8.0), WIDTH, HEIGHT, |i| (i as f32 + 2.7).ln(), &[], 1), ["привет"]);
    }

    #[test]
    fn ignores_taps_and_bad_input() {
        let (glide, keys) = (Glide::new(WORDS.split_whitespace(), latin), qwerty());
        assert!(glide.decode(&keys, &[(50.0, 75.0), (60.0, 78.0)], WIDTH, HEIGHT, |i| (i as f32 + 2.7).ln(), &[], 3).is_empty());
        assert!(glide.decode(&keys, &[], WIDTH, HEIGHT, |i| (i as f32 + 2.7).ln(), &[], 3).is_empty());
        assert!(glide.decode(&HashMap::new(), &[(0.0, 0.0), (500.0, 0.0)], WIDTH, HEIGHT, |i| (i as f32 + 2.7).ln(), &[], 3).is_empty());
    }
}
