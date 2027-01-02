//! The 1-key typing engine. Everything runs on the device and nothing here
//! can reach the network.
pub mod famous;
pub mod glide;
pub mod meant;
pub mod predict;
pub mod sentence;
pub mod typo;

use glide::Glide;
use meant::{Guess, Keys, Point};
use predict::Predictor;
use sentence::Sentence;
use std::collections::HashMap;
use typo::Dict;

/// A word of the user's own counts once it was written this often.
const HABIT: u32 = 3;

pub struct Engine {
    dict: Dict,
    glide: Glide,
    predictor: Predictor,
    sentence: Sentence,
    letters: String,
    /// The keyboard as it is on screen now.
    centres: HashMap<char, Point>,
    size: Point,
    keys: Keys,
    /// Set for languages where only an obvious slip may be changed.
    careful: bool,
}

fn key_of(letters: &str, c: char) -> Option<char> {
    let plain = typo::fold(c);
    if letters.contains(c) {
        Some(c)
    } else {
        letters.contains(plain).then_some(plain)
    }
}

impl Engine {
    /// `words` has one word per line, most common first. `pairs` lists what
    /// follows each word, see [`Sentence::new`]. `letters` lists the letters
    /// that have their own key in this language's layout.
    pub fn new(words: &str, phrases: &str, pairs: &str, letters: &str) -> Self {
        let dict = Dict::new(words.lines());
        // Every part counts places the same way.
        let list: Vec<String> = dict.words().iter().map(|w| w.iter().collect()).collect();
        let list = || list.iter().map(String::as_str);
        let mut engine = Engine {
            glide: Glide::new(list(), |c| key_of(letters, c)),
            predictor: Predictor::new(list(), phrases),
            sentence: Sentence::new(list(), pairs),
            dict,
            letters: letters.to_owned(),
            centres: HashMap::new(),
            size: (0.0, 0.0),
            keys: Keys::default(),
            careful: false,
        };
        // Until the real keyboard is known, assume an ordinary one.
        let rows = [("qwertyuiop", 0.5), ("asdfghjkl", 1.0), ("zxcvbnm", 2.0)];
        let usual = rows.iter().enumerate().flat_map(|(r, (row, inset))| row.chars().enumerate().map(move |(i, c)| (c, (i as f32 + inset, r as f32 + 0.5))));
        engine.place_keys(&usual.collect(), 1.0, 1.0);
        engine
    }

    /// Tell the engine where the keys are, whenever that changes.
    pub fn place_keys(&mut self, centres: &HashMap<char, Point>, key_width: f32, row_height: f32) {
        if key_width > 0.0 && row_height > 0.0 {
            self.keys = Keys::new(centres.iter().map(|(&c, p)| (c, (p.0 / key_width, p.1 / row_height))));
            self.centres = centres.clone();
            self.size = (key_width, row_height);
        }
    }

    pub fn knows(&self, word: &str) -> bool {
        self.dict.knows(word)
    }

    /// See [`Dict::careful`].
    pub fn be_careful(&mut self, careful: bool) {
        self.careful = careful;
    }

    /// For Hinglish: see [`Dict::accept_sounds`].
    pub fn accept_sounds(&mut self, romans: &str) {
        self.dict.accept_sounds(romans);
    }

    /// The words this person uses that change the odds: by place, and those in no list.
    fn habits(&self, previous: &str) -> (HashMap<usize, f32>, Vec<(Vec<char>, f32)>) {
        let context = previous.split_whitespace().last().unwrap_or("");
        let (mut listed, mut own) = (HashMap::new(), Vec::new());
        for (word, times) in self.predictor.habits() {
            let habit = self.predictor.habit(context, word);
            match self.dict.rank(word) {
                Some(rank) => drop(listed.insert(rank, habit)),
                None if times >= HABIT => own.push((word.chars().collect(), 11.0 - habit)),
                None => {}
            }
        }
        // Apply context and personal vocabulary before pruning, not after the
        // best alternatives have already been discarded.
        for word in self.predictor.expected(previous) {
            if let Some(rank) = self.dict.rank(word) {
                *listed.entry(rank).or_default() += self.predictor.expected_bonus(previous, word);
            }
        }
        (listed, own)
    }

    /// The likeliest meanings of what was typed, best first. `touches` holds
    /// where each letter was tapped, or nothing when that is not known.
    pub fn meanings(&self, previous: &str, typed: &str, touches: &[Point], count: usize) -> Vec<Guess> {
        let typed: Vec<char> = typed.to_lowercase().chars().collect();
        let next = self.sentence.after(previous);
        let previous_folded = previous.to_lowercase();
        let (listed, own) = self.habits(&previous_folded);
        let touches: Vec<Point> = touches.iter().map(|t| (t.0 / self.size.0, t.1 / self.size.1)).collect();
        // Word lists made from real writing hold these slips too, always far down. The right word
        // has to be an everyday one. Other languages mix in some English, but never this much "the".
        let text: String = typed.iter().collect();
        if let Some((word, rank)) = famous::famous(&text).filter(|_| self.dict.rank("the").is_some_and(|r| r < 100) && self.dict.rank(&text).is_none_or(|r| r > 12_000)).and_then(|w| Some((w, self.dict.rank(w.split(' ').last()?).filter(|&r| r < 20_000)?))) {
            return vec![Guess { cost: 0.0, slip: 0.0, word: word.to_owned(), rank }];
        }
        let mut found = meant::guesses(&self.dict, &self.keys, &next, &own, &typed, &touches,
            |rank| listed.get(&rank).copied().unwrap_or(0.0), count + 4);
        let mut two = self.two_words(previous, &typed, &touches);
        // Exact letters of a usual pair beat a rarer word with a letter changed.
        if let Some(guess) = two.as_mut().filter(|g| self.belongs_together(&text, &g.word)) {
            guess.cost = guess.slip;
        }
        found.extend(two);
        found.sort_by(|a, b| a.cost.total_cmp(&b.cost));
        found.truncate(count);
        found
    }

    /// "howare" and "hownare": the space was missed, or the thumb hit a key just above it.
    fn two_words(&self, previous: &str, typed: &[char], touches: &[Point]) -> Option<Guess> {
        if typed.len() < 4 || self.careful {
            return None;
        }
        let text: String = typed.iter().collect();
        if self.dict.knows(&text) || self.dict.sounds_right(&text) {
            return None;
        }
        let at: Vec<usize> = text.char_indices().map(|(i, _)| i).chain([text.len()]).collect();
        let lowest = self.keys.bottom();
        let mut best: Option<Guess> = None;
        for i in 1..typed.len() {
            for skip in 0..=1 {
                if i + skip >= typed.len() {
                    continue;
                }
                let slip = if skip == 0 {
                    meant::SPACE_MISSED
                } else {
                    // Only a tap on the lowest letters can have been meant for Space.
                    match (self.keys.row(typed[i]), touches.get(i)) {
                        (Some(row), Some(touch)) if row == lowest && touches.len() == typed.len() && touch.0.is_finite() && touch.1.is_finite() => {
                            meant::SPACE_HIT + 6.0 * (lowest + 0.35 - touch.1).max(0.0)
                        }
                        _ => continue,
                    }
                };
                let (a, b) = (&text[..at[i]], &text[at[i + skip]..]);
                let (Some(first), Some(second)) = (self.dict.rank(a), self.dict.rank(b)) else { continue };
                // Short scraps of letters are words by accident.
                if first > 5000 || second > 5000 || (a.chars().count() == 1 && first > 60) || (b.chars().count() == 1 && second > 60) {
                    continue;
                }
                let cost = slip + self.sentence.after(previous).cost(first) + self.sentence.after(a).cost(second);
                if best.as_ref().is_none_or(|g| cost < g.cost) {
                    best = Some(Guess { cost, slip, word: format!("{a} {b}"), rank: usize::MAX });
                }
            }
        }
        best
    }

    /// Whether the best meaning should replace the typed word.
    fn is_slip(&self, previous: &str, typed: &str, found: &[Guess]) -> bool {
        let typed = typed.to_lowercase();
        if famous::famous(&typed).is_some() && found.first().is_some_and(|g| g.cost == 0.0) {
            return true;
        }
        if !typed.chars().all(char::is_alphabetic) || self.dict.sounds_right(&typed) {
            return false;
        }
        if found.first().is_some_and(|g| self.belongs_together(&typed, &g.word)) {
            return true;
        }
        let context = previous.to_lowercase().split_whitespace().last().unwrap_or("").to_owned();
        let times = self.predictor.habits_of(&typed);
        // Somebody who keeps writing it means it.
        if times >= HABIT {
            return false;
        }
        let known = self.dict.rank(&typed);
        let kept = known.map(|rank| self.sentence.after(previous).cost(rank) - self.predictor.habit(&context, &typed) - self.predictor.expected_bonus(&previous.to_lowercase(), &typed));
        meant::sure(found, typed.chars().count(), &self.sentence.after(previous), known, kept)
    }

    /// Two everyday words that usually follow each other, typed exactly but without the space.
    /// Nothing else is spelt like that, whatever the sentence was about so far.
    fn belongs_together(&self, typed: &str, two: &str) -> bool {
        let Some((a, b)) = two.split_once(' ').filter(|(a, b)| a.len() > 2 && b.len() > 2) else { return false };
        let (Some(first), Some(second)) = (self.dict.rank(a), self.dict.rank(b)) else { return false };
        typed.len() == two.len() - 1 && typed.starts_with(a) && typed.ends_with(b)
            && self.predictor.habits_of(typed) < HABIT && self.dict.rank(typed).is_none()
            && first < 1000 && second < 1000 && self.sentence.after(a).cost(second) < 5.3
    }

    /// Rank once for both the suggestion strip and the replacement on Space.
    /// This is the hot path of a tap; it avoids two full dictionary searches.
    pub fn analyze(&self, previous: &str, typed: &str, touches: &[Point], want_fix: bool, count: usize) -> (Option<String>, Vec<String>) {
        let can_fix = want_fix && !typed.is_empty() &&
            !typed.chars().skip(1).any(char::is_uppercase) &&
            (self.careful || !self.dict.rank(typed).is_some_and(|rank| rank < 1000));
        let found = if !typed.is_empty() && (count > 0 || can_fix && !self.careful) {
            self.meanings(previous, typed, touches, count.max(6))
        } else { Vec::new() };
        let fix = if !can_fix { None } else if self.careful {
            self.dict.careful(typed)
        } else {
            self.correction_from(previous, typed, &found[..found.len().min(6)])
        };
        let suggestions = if count == 0 { Vec::new() } else {
            self.suggestions_from(previous, typed, &found[..found.len().min(count.max(2))], count)
        };
        (fix, suggestions)
    }

    fn suggestions_from(&self, previous: &str, typed: &str, found: &[Guess], count: usize) -> Vec<String> {
        let next = self.sentence.after(previous);
        let mut out = self.predictor.complete(previous, typed, |rank| next.cost(rank), count);
        if typed.is_empty() {
            for word in self.sentence.likely(&next, self.dict.words(), count * 2) {
                let word: String = word.iter().collect();
                if out.len() < count && !out.contains(&word) && !previous.is_empty() {
                    out.push(word);
                }
            }
            return out;
        }
        let known = self.dict.knows(typed) || self.dict.sounds_right(typed);
        let clear = found.first().filter(|g| self.is_slip(previous, typed, found) && !g.word.starts_with(&typed.to_lowercase()));
        if let Some(best) = clear {
            out.retain(|w| *w != best.word);
            let expected = out.first().is_some_and(|w| self.predictor.expects(previous, w));
            out.insert(usize::from(expected), best.word.clone());
        }
        if let Some(other) = found.iter().find(|g| !out.iter().take(count.saturating_sub(1)).any(|w| *w == g.word)) {
            if (!known || other.slip < 3.0) && out.len() >= count && count > 1 {
                out.truncate(count - 1);
                out.push(other.word.clone());
            }
        }
        for guess in found {
            if out.len() < count && !out.contains(&guess.word) {
                out.push(guess.word.clone());
            }
        }
        out.truncate(count);
        out
    }

    fn correction_from(&self, previous: &str, typed: &str, found: &[Guess]) -> Option<String> {
        if !self.is_slip(previous, typed, found) { return None; }
        let word = &found.first()?.word;
        let next = self.sentence.after(previous);
        let unfinished = word.starts_with(&typed.to_lowercase());
        (!unfinished || self.predictor.complete(previous, typed, |rank| next.cost(rank), 1).first() == Some(word)).then(|| word.clone())
    }

    pub fn suggest(&self, previous: &str, typed: &str, touches: &[Point], count: usize) -> Vec<String> {
        self.analyze(previous, typed, touches, false, count).1
    }

    pub fn autocorrect(&self, previous: &str, typed: &str, touches: &[Point]) -> Option<String> {
        self.analyze(previous, typed, touches, true, 0).0
    }

    pub fn glide(&self, previous: &str, path: &[Point]) -> Vec<String> {
        let next = self.sentence.after(previous);
        let previous_folded = previous.to_lowercase();
        let (listed, own) = self.habits(&previous_folded);
        let own: Vec<_> = own
            .into_iter()
            .filter_map(|(word, cost)| Some((word.iter().collect(), glide::keys_of(word.iter().copied(), |c| key_of(&self.letters, c))?, cost)))
            .collect();
        let likely = |rank: usize| next.cost(rank) - listed.get(&rank).copied().unwrap_or(0.0);
        let mut found = self.glide.decode(&self.centres, path, self.size.0, self.size.1, likely, &own, 6);
        // "helo" has the same shape as "hello", and nobody swipes a misspelling on purpose.
        let english = self.dict.rank("the").is_some_and(|r| r < 100);
        found.retain(|w| !english || famous::famous(w).is_none());
        found.truncate(4);
        found
    }

    pub fn predictor(&mut self) -> &mut Predictor {
        &mut self.predictor
    }
}

#[cfg(target_os = "android")]
mod android {
    use super::*;
    use jni::objects::{JClass, JFloatArray, JString};
    use jni::sys::{jboolean, jfloat, jint, jlong, jstring};
    use jni::JNIEnv;
    use std::panic::{catch_unwind, AssertUnwindSafe};
    use std::sync::Mutex;

    type Handle = Mutex<Engine>;

    fn text(env: &mut JNIEnv, value: &JString) -> String {
        env.get_string(value).map(Into::into).unwrap_or_default()
    }

    fn reply(env: &mut JNIEnv, value: String) -> jstring {
        env.new_string(value).map_or(std::ptr::null_mut(), |s| s.into_raw())
    }

    /// Run `work` on the engine. A failure gives an empty answer, because a
    /// missing suggestion is far better than a keyboard that closes.
    fn with<T: Default>(handle: jlong, work: impl FnOnce(&mut Engine) -> T) -> T {
        if handle == 0 {
            return T::default();
        }
        // SAFETY: the handle comes from `create` and Kotlin clears it on destroy.
        let engine = unsafe { &*(handle as *const Handle) };
        catch_unwind(AssertUnwindSafe(|| {
            work(&mut engine.lock().unwrap_or_else(|e| e.into_inner()))
        }))
        .unwrap_or_default()
    }

    fn floats(env: &mut JNIEnv, array: &JFloatArray) -> Vec<f32> {
        let len = env.get_array_length(array).unwrap_or(0).max(0) as usize;
        let mut out = vec![0.0; len];
        if env.get_float_array_region(array, 0, &mut out).is_err() {
            out.clear();
        }
        out
    }

    /// x and y in turn.
    fn points(env: &mut JNIEnv, array: &JFloatArray) -> Vec<Point> {
        floats(env, array).chunks_exact(2).map(|p| (p[0], p[1])).collect()
    }

    #[no_mangle]
    pub extern "system" fn Java_com_onewave_onekey_engine_Native_create(
        mut env: JNIEnv, _: JClass, words: JString, phrases: JString, pairs: JString, letters: JString, sounds: JString, careful: jboolean,
    ) -> jlong {
        let (words, phrases, letters) =
            (text(&mut env, &words), text(&mut env, &phrases), text(&mut env, &letters));
        let (sounds, pairs) = (text(&mut env, &sounds), text(&mut env, &pairs));
        catch_unwind(|| {
            let mut engine = Engine::new(&words, &phrases, &pairs, &letters);
            engine.accept_sounds(&sounds);
            engine.be_careful(careful != 0);
            Box::into_raw(Box::new(Mutex::new(engine))) as jlong
        })
        .unwrap_or(0)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_onewave_onekey_engine_Native_destroy(
        _: JNIEnv, _: JClass, handle: jlong,
    ) {
        if handle != 0 {
            // SAFETY: Kotlin calls this once, after its last use of the handle.
            drop(unsafe { Box::from_raw(handle as *mut Handle) });
        }
    }

    #[no_mangle]
    pub extern "system" fn Java_com_onewave_onekey_engine_Native_suggest(
        mut env: JNIEnv, _: JClass, handle: jlong, previous: JString, typed: JString, touches: JFloatArray, count: jint,
    ) -> jstring {
        let (previous, typed) = (text(&mut env, &previous), text(&mut env, &typed));
        let touches = points(&mut env, &touches);
        let out = with(handle, |e| e.suggest(&previous, &typed, &touches, count.clamp(0, 12) as usize).join("\n"));
        reply(&mut env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_onewave_onekey_engine_Native_analyze(
        mut env: JNIEnv, _: JClass, handle: jlong, previous: JString, typed: JString, touches: JFloatArray, correct: jboolean, count: jint,
    ) -> jstring {
        let (previous, typed) = (text(&mut env, &previous), text(&mut env, &typed));
        let touches = points(&mut env, &touches);
        let out = with(handle, |e| {
            let (fix, words) = e.analyze(&previous, &typed, &touches, correct != 0, count.clamp(0, 12) as usize);
            format!("{}\n{}", fix.unwrap_or_default(), words.join("\n"))
        });
        reply(&mut env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_onewave_onekey_engine_Native_autocorrect(
        mut env: JNIEnv, _: JClass, handle: jlong, previous: JString, typed: JString, touches: JFloatArray,
    ) -> jstring {
        let (previous, typed) = (text(&mut env, &previous), text(&mut env, &typed));
        let touches = points(&mut env, &touches);
        let out = with(handle, |e| e.autocorrect(&previous, &typed, &touches).unwrap_or_default());
        reply(&mut env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_onewave_onekey_engine_Native_placeKeys(
        mut env: JNIEnv, _: JClass, handle: jlong, letters: JString, centres: JFloatArray, key_width: jfloat, row_height: jfloat,
    ) {
        let (letters, centres) = (text(&mut env, &letters), points(&mut env, &centres));
        let keys = letters.chars().zip(centres).collect();
        with(handle, |e| e.place_keys(&keys, key_width, row_height));
    }

    #[no_mangle]
    pub extern "system" fn Java_com_onewave_onekey_engine_Native_glide(
        mut env: JNIEnv, _: JClass, handle: jlong, previous: JString, path: JFloatArray,
    ) -> jstring {
        let previous = text(&mut env, &previous);
        let path = points(&mut env, &path);
        let out = with(handle, |e| e.glide(&previous, &path).join("\n"));
        reply(&mut env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_onewave_onekey_engine_Native_learn(
        mut env: JNIEnv, _: JClass, handle: jlong, previous: JString, word: JString,
    ) {
        let (previous, word) = (text(&mut env, &previous), text(&mut env, &word));
        with(handle, |e| e.predictor().learn(&previous, &word));
    }

    #[no_mangle]
    pub extern "system" fn Java_com_onewave_onekey_engine_Native_forget(
        mut env: JNIEnv, _: JClass, handle: jlong, word: JString,
    ) {
        let word = text(&mut env, &word);
        with(handle, |e| e.predictor().forget(&word));
    }

    #[no_mangle]
    pub extern "system" fn Java_com_onewave_onekey_engine_Native_clear(
        _: JNIEnv, _: JClass, handle: jlong,
    ) {
        with(handle, |e| e.predictor().clear());
    }

    #[no_mangle]
    pub extern "system" fn Java_com_onewave_onekey_engine_Native_save(
        mut env: JNIEnv, _: JClass, handle: jlong,
    ) -> jstring {
        let out = with(handle, |e| e.predictor().export());
        reply(&mut env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_onewave_onekey_engine_Native_restore(
        mut env: JNIEnv, _: JClass, handle: jlong, saved: JString,
    ) {
        let saved = text(&mut env, &saved);
        with(handle, |e| e.predictor().import(&saved));
    }
}
