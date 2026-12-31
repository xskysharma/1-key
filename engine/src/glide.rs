//! Glide typing. Compares the finger's path with the path each word would make
//! on the keys as they are actually laid out, so it works for any alphabet and
//! for split, floating and one-handed keyboards.
use std::collections::HashMap;

const SAMPLES: usize = 40;
/// Start and end keys may be missed by this many key widths.
const END_REACH: f32 = 1.35;
const RANK_WEIGHT: f32 = 0.035;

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

pub struct Glide {
    words: Vec<(String, Vec<char>)>,
    /// Word positions grouped by first and last key.
    ends: HashMap<(char, char), Vec<usize>>,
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
            let letters = word.chars().filter(|c| c.is_alphabetic());
            let Some(mut keys) = letters.map(&key_of).collect::<Option<Vec<char>>>() else {
                continue;
            };
            keys.dedup();
            if keys.len() < 2 {
                continue;
            }
            let ends = (keys[0], keys[keys.len() - 1]);
            glide.ends.entry(ends).or_default().push(glide.words.len());
            glide.words.push((word.to_owned(), keys));
        }
        glide
    }

    /// Best matches first. `key_width` and `row_height` are in the same units
    /// as the key centres and the finger's path.
    pub fn decode(
        &self,
        centres: &HashMap<char, Point>,
        path: &[Point],
        key_width: f32,
        row_height: f32,
        count: usize,
    ) -> Vec<String> {
        if path.len() < 2 || key_width <= 0.0 || row_height <= 0.0 {
            return Vec::new();
        }
        let scale = |p: Point| (p.0 / key_width, p.1 / row_height * 1.2);
        let keys: HashMap<char, Point> = centres.iter().map(|(&c, &p)| (c, scale(p))).collect();
        let path: Vec<Point> = path.iter().map(|&p| scale(p)).collect();
        let Some((trace, length)) = resample(&path) else {
            return Vec::new();
        };
        if length < 0.8 {
            return Vec::new();
        }
        let near = |p: Point| -> Vec<(char, f32)> {
            keys.iter()
                .map(|(&c, &k)| (c, distance(k, p)))
                .filter(|&(_, d)| d <= END_REACH)
                .collect()
        };
        let (starts, finishes) = (near(trace[0]), near(trace[SAMPLES - 1]));

        let mut hits: Vec<(f32, usize)> = Vec::new();
        let mut route = Vec::new();
        for &(first, first_gap) in &starts {
            for &(last, last_gap) in &finishes {
                let Some(group) = self.ends.get(&(first, last)) else {
                    continue;
                };
                for &rank in group {
                    route.clear();
                    route.extend(self.words[rank].1.iter().filter_map(|c| keys.get(c).copied()));
                    if route.len() != self.words[rank].1.len() {
                        continue;
                    }
                    let Some((ideal, ideal_length)) = resample(&route) else {
                        continue;
                    };
                    let stretch = (ideal_length - length).abs();
                    if stretch > length * 0.5 + 1.0 {
                        continue;
                    }
                    let shape: f32 = (0..SAMPLES)
                        .map(|i| {
                            // Allow for speeding up and slowing down.
                            (i.saturating_sub(2)..=(i + 2).min(SAMPLES - 1))
                                .map(|j| distance(trace[i], ideal[j]) + 0.03 * i.abs_diff(j) as f32)
                                .fold(f32::INFINITY, f32::min)
                        })
                        .sum::<f32>()
                        / SAMPLES as f32;
                    let score = shape
                        + 0.18 * (first_gap + last_gap)
                        + 0.10 * stretch
                        + RANK_WEIGHT * (rank as f32 + 1.0).ln();
                    if score < 1.6 {
                        hits.push((score, rank));
                    }
                }
            }
        }
        hits.sort_by(|a, b| a.0.total_cmp(&b.0));
        hits.truncate(count);
        hits.into_iter().map(|(_, rank)| self.words[rank].0.clone()).collect()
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
    fn reads_wobbly_paths() {
        let (glide, keys) = (Glide::new(WORDS.split_whitespace(), latin), qwerty());
        for word in ["the", "you", "hello", "world", "keyboard", "kaise", "namaste", "tomorrow", "theek"] {
            let found = glide.decode(&keys, &finger(&keys, word, 14.0), WIDTH, HEIGHT, 3);
            assert_eq!(found.first().map(String::as_str), Some(word), "{found:?}");
        }
    }

    #[test]
    fn reads_split_keyboards() {
        let keys = layout(&["qwertyuiop", "asdfghjkl", "zxcvbnm"], 5, 420.0);
        let glide = Glide::new(WORDS.split_whitespace(), latin);
        for word in ["hello", "keyboard", "namaste"] {
            let found = glide.decode(&keys, &finger(&keys, word, 10.0), WIDTH, HEIGHT, 3);
            assert_eq!(found.first().map(String::as_str), Some(word), "{found:?}");
        }
    }

    #[test]
    fn returns_accents_and_other_scripts() {
        let keys = qwerty();
        let glide = Glide::new(WORDS.split_whitespace(), latin);
        assert_eq!(glide.decode(&keys, &finger(&keys, "cafe", 8.0), WIDTH, HEIGHT, 1), ["café"]);

        let keys = layout(&["йцукенгшщзх", "фывапролджэ", "ячсмитьбю"], 99, 0.0);
        let glide = Glide::new("привет спасибо хорошо".split(' '), Some);
        assert_eq!(glide.decode(&keys, &finger(&keys, "привет", 8.0), WIDTH, HEIGHT, 1), ["привет"]);
    }

    #[test]
    fn ignores_taps_and_bad_input() {
        let (glide, keys) = (Glide::new(WORDS.split_whitespace(), latin), qwerty());
        assert!(glide.decode(&keys, &[(50.0, 75.0), (60.0, 78.0)], WIDTH, HEIGHT, 3).is_empty());
        assert!(glide.decode(&keys, &[], WIDTH, HEIGHT, 3).is_empty());
        assert!(glide.decode(&HashMap::new(), &[(0.0, 0.0), (500.0, 0.0)], WIDTH, HEIGHT, 3).is_empty());
    }
}
