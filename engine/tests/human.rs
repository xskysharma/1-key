//! Types and glides whole held-back sentences the way thumbs really do, with
//! taps spread around each key, slips, cut corners and overshoot. Run with
//! `cargo test --release --test human -- --nocapture`.
use onekey::Engine;
use std::collections::HashMap;

const LETTERS: &str = "qwertyuiopasdfghjklzxcvbnm";
type Point = (f32, f32);

struct Dice(u64);
impl Dice {
    fn next(&mut self) -> f32 {
        self.0 ^= self.0 << 13;
        self.0 ^= self.0 >> 7;
        self.0 ^= self.0 << 17;
        (self.0 >> 40) as f32 / (1u64 << 24) as f32
    }
    fn normal(&mut self) -> f32 {
        (-2.0 * self.next().max(1e-7).ln()).sqrt() * (std::f32::consts::TAU * self.next()).cos()
    }
}

fn read(path: &str) -> String {
    std::fs::read_to_string(path).unwrap_or_default()
}

/// One phone keyboard with keys 100 wide and rows 150 high.
fn qwerty() -> HashMap<char, Point> {
    let mut keys = HashMap::new();
    for (r, (row, inset)) in [("qwertyuiop", 0.5), ("asdfghjkl", 1.0), ("zxcvbnm", 2.0)].iter().enumerate() {
        for (i, c) in row.chars().enumerate() {
            keys.insert(c, ((i as f32 + inset) * 100.0, (r as f32 + 0.5) * 150.0));
        }
    }
    keys
}

fn nearest(keys: &HashMap<char, Point>, p: Point) -> char {
    *keys.iter().min_by(|a, b| {
        let far = |k: &Point| (k.0 - p.0).abs().max((k.1 - p.1).abs() / 1.5) + 0.001 * (k.0 - p.0).hypot(k.1 - p.1);
        far(a.1).total_cmp(&far(b.1))
    }).unwrap().0
}

fn engine(lang: &str) -> Engine {
    let root = concat!(env!("CARGO_MANIFEST_DIR"), "/../assets");
    let base = if lang == "en-hi" { "en" } else { lang };
    let mut phrases = read(&format!("{root}/phrases/{base}.txt"));
    let mut pairs = read(&format!("{root}/pairs/{base}.txt"));
    if lang == "en-hi" {
        phrases += &("\n".to_owned() + &read(&format!("{root}/phrases/en-hi.txt")));
        pairs += &("\n".to_owned() + &read(&format!("{root}/pairs/en-hi.txt")));
    }
    let mut e = Engine::new(&read(&format!("{root}/dict/{lang}.txt")), &phrases, &pairs, LETTERS);
    if lang == "en-hi" {
        e.accept_sounds(&read(&format!("{root}/dict/roman-hi.txt")).lines().filter_map(|l| l.split('\t').next()).collect::<Vec<_>>().join("\n"));
    }
    e.place_keys(&qwerty(), 100.0, 150.0);
    e
}

fn sentences(lang: &str, most: usize) -> Vec<Vec<String>> {
    let held = std::env::var("ONEKEY_HELD").unwrap_or_else(|_| concat!(env!("CARGO_MANIFEST_DIR"), "/tests/held").into());
    read(&format!("{held}/{lang}.txt"))
        .lines()
        .map(|l| l.split(' ').map(str::to_owned).collect::<Vec<_>>())
        .filter(|w: &Vec<String>| w.iter().all(|w| w.chars().all(|c| c.is_ascii_lowercase() || c == '\'')))
        .take(most)
        .collect()
}

/// What the keyboard gets when somebody means `word`.
fn thumbs(keys: &HashMap<char, Point>, dice: &mut Dice, word: &str, spread: f32) -> (String, Vec<Point>) {
    let mut letters: Vec<char> = word.chars().filter(|c| *c != '\'').collect();
    let n = letters.len();
    if n > 2 {
        let at = (dice.next() * (n - 1) as f32) as usize;
        let luck = dice.next();
        let much = n as f32 * spread * 0.02;
        if luck < much {
            letters.remove(at + 1);
        } else if luck < much * 1.7 {
            letters.swap(at, at + 1);
        } else if luck < much * 2.1 {
            letters.insert(at, letters[at]);
        }
    }
    let touches: Vec<Point> = letters.iter().map(|c| {
        let k = keys[c];
        (k.0 + dice.normal() * spread * 100.0, k.1 + (0.05 + dice.normal() * spread * 0.85) * 150.0)
    }).collect();
    (touches.iter().map(|&t| nearest(keys, t)).collect(), touches)
}

/// A swipe through a word: keys are missed a little, corners are cut and the end is overshot.
fn swipe(keys: &HashMap<char, Point>, dice: &mut Dice, word: &str, mess: f32) -> Vec<Point> {
    let mut letters: Vec<char> = word.chars().filter(|c| *c != '\'').collect();
    letters.dedup();
    let last = letters.len() - 1;
    let stops: Vec<Point> = letters.iter().enumerate().map(|(i, c)| {
        let k = keys[c];
        let m = if i == 0 || i == last { mess * 0.8 } else { mess * 1.15 };
        (k.0 + dice.normal() * m * 100.0, k.1 + dice.normal() * m * 105.0)
    }).collect();
    let mut dense = Vec::new();
    for w in stops.windows(2) {
        let steps = ((w[1].0 - w[0].0).hypot(w[1].1 - w[0].1) / 5.0).ceil().max(1.0) as usize;
        dense.extend((0..steps).map(|i| { let t = i as f32 / steps as f32; (w[0].0 + t * (w[1].0 - w[0].0), w[0].1 + t * (w[1].1 - w[0].1)) }));
    }
    dense.push(stops[last]);
    if dice.next() < 0.3 && last > 0 {
        let (a, b) = (stops[last - 1], stops[last]);
        let len = (b.0 - a.0).hypot(b.1 - a.1).max(1.0);
        let over = dice.next() * 35.0;
        dense.push((b.0 + (b.0 - a.0) / len * over, b.1 + (b.1 - a.1) / len * over));
    }
    // A finger cannot turn on the spot, so each corner is rounded.
    let round = (mess * 45.0) as isize / 5 + 3;
    let end = dense.len() as isize - 1;
    (0..=end).step_by(3).chain([end]).map(|i| {
        let wide = round.min(i).min(end - i);
        let n = (2 * wide + 1) as f32;
        (-wide..=wide).fold((0.0, 0.0), |s, d| { let p = dense[(i + d) as usize]; (s.0 + p.0 / n, s.1 + p.1 / n) })
    }).collect()
}

struct Score { words: usize, raw: usize, right: usize, spoiled: usize, strip: usize }

fn type_all(e: &Engine, all: &[Vec<String>], spread: f32) -> Score {
    let (keys, mut dice) = (qwerty(), Dice(42));
    let mut s = Score { words: 0, raw: 0, right: 0, spoiled: 0, strip: 0 };
    for line in all {
        for (i, word) in line.iter().enumerate() {
            let previous = line[i.saturating_sub(2)..i].join(" ");
            let (typed, touches) = thumbs(&keys, &mut dice, word, spread);
            let got = e.autocorrect(&previous, &typed, &touches).unwrap_or_else(|| typed.clone());
            s.words += 1;
            s.raw += usize::from(typed == *word);
            s.right += usize::from(got == *word);
            s.spoiled += usize::from(typed == *word && got != *word);
            s.strip += usize::from(got == *word || e.suggest(&previous, &typed, &touches, 3).contains(word));
        }
    }
    s
}

fn glide_all(e: &Engine, all: &[Vec<String>], mess: f32) -> (usize, usize, usize, HashMap<String, usize>) {
    let (keys, mut dice) = (qwerty(), Dice(7));
    let (mut words, mut first, mut four) = (0, 0, 0);
    let mut wrong = HashMap::new();
    for line in all {
        for (i, word) in line.iter().enumerate() {
            let mut plain: Vec<char> = word.chars().filter(|c| *c != '\'').collect();
            plain.dedup();
            if plain.len() < 2 { continue }
            let previous = line[i.saturating_sub(2)..i].join(" ");
            let found = e.glide(&previous, &swipe(&keys, &mut dice, word, mess));
            words += 1;
            four += usize::from(found.contains(word));
            if found.first() == Some(word) { first += 1 } else { *wrong.entry(format!("{word}>{}", found.first().map_or("", |s| s))).or_insert(0) += 1 }
        }
    }
    (words, first, four, wrong)
}

/// Words the engine has never seen, typed exactly right or nearly, must be left alone.
fn strangers(e: &Engine, lang: &str) -> (usize, usize) {
    let keys = qwerty(); let mut dice = Dice(5);
    let list = if lang == "en" { read(concat!(env!("CARGO_MANIFEST_DIR"), "/../assets/dict/roman-hi.txt")).lines().filter_map(|l| l.split('\t').next()).map(str::to_owned).collect::<Vec<_>>() }
        else { read(concat!(env!("CARGO_MANIFEST_DIR"), "/../assets/dict/es.txt")).lines().map(str::to_owned).collect() };
    let (mut n, mut bad) = (0, 0);
    for w in list.iter().filter(|w| w.len() > 2 && w.chars().all(|c| c.is_ascii_lowercase())).skip(300).step_by(3).take(2500) {
        let (typed, touches) = thumbs(&keys, &mut dice, w, 0.18);
        if typed != *w || e.knows(w) { continue }
        n += 1;
        bad += usize::from(e.autocorrect("", &typed, &touches).is_some());
    }
    (n, bad)
}

fn per(n: usize, of: usize) -> f32 { 100.0 * n as f32 / of.max(1) as f32 }

#[test]
fn thumbs_are_understood() {
    let wanted = std::env::var("ONEKEY_LANGS").unwrap_or_else(|_| "en en-hi".into());
    for lang in wanted.split(' ') {
        let (e, all) = (engine(lang), sentences(lang, 1200));
        if all.is_empty() { println!("{lang}: no held-back sentences here"); continue }
        for (name, spread) in [("careful", 0.18), ("normal", 0.25), ("fast", 0.32)] {
            let s = type_all(&e, &all, spread);
            println!("{lang} typing {name}: as typed {:.1}%, right after Space {:.1}%, right or offered {:.1}%, spoiled {:.2}% of {}", per(s.raw, s.words), per(s.right, s.words), per(s.strip, s.words), per(s.spoiled, s.words), s.words);
        }
        for (name, mess) in [("careful", 0.15), ("normal", 0.25), ("fast", 0.35)] {
            let (words, first, four, wrong) = glide_all(&e, &all, mess);
            println!("{lang} swiping {name}: first choice {:.1}%, in four {:.1}% of {words}", per(first, words), per(four, words));
            let mut w: Vec<_> = wrong.into_iter().collect();
            w.sort_by_key(|x| std::cmp::Reverse(x.1));
            println!("   {}", w.iter().take(14).map(|(a, n)| format!("{a} {n}")).collect::<Vec<_>>().join(", "));
        }
        if !["en", "en-hi"].contains(&lang) { continue }
        let (words, changed) = strangers(&e, lang);
        println!("{lang}: {changed} of {words} unknown words changed");
        // Fails if a later change makes typing or swiping worse.
        let (s, (words_glided, first, ..)) = (type_all(&e, &all, 0.25), glide_all(&e, &all, 0.25));
        assert!(per(s.right, s.words) > 90.0 && per(s.spoiled, s.words) < 0.2 && per(first, words_glided) > 92.0 && per(changed, words) < 3.5);
    }
}
