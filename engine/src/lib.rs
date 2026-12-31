//! The 1-key typing engine. Everything runs on the device and nothing here
//! can reach the network.
pub mod glide;
pub mod predict;
pub mod typo;

use glide::{Glide, Point};
use predict::Predictor;
use std::collections::HashMap;
use typo::Dict;

pub struct Engine {
    dict: Dict,
    glide: Glide,
    predictor: Predictor,
}

impl Engine {
    /// `words` has one word per line, most common first. `letters` lists the
    /// letters that have their own key in this language's layout.
    pub fn new(words: &str, phrases: &str, letters: &str) -> Self {
        let key_of = |c: char| {
            let plain = typo::fold(c);
            if letters.contains(c) {
                Some(c)
            } else {
                letters.contains(plain).then_some(plain)
            }
        };
        Engine {
            dict: Dict::new(words.lines()),
            glide: Glide::new(words.lines(), key_of),
            predictor: Predictor::new(words.lines(), phrases),
        }
    }

    /// For Hinglish: see [`Dict::accept_sounds`].
    pub fn accept_sounds(&mut self, romans: &str) {
        self.dict.accept_sounds(romans);
    }

    /// Words for the suggestion strip: completions, then likely corrections.
    pub fn suggest(&self, previous: &str, typed: &str, count: usize) -> Vec<String> {
        let mut out = self.predictor.complete(previous, typed, count);
        if typed.is_empty() {
            return out;
        }
        let fixes = self.dict.candidates(typed, count.max(2));
        // A clear correction goes first; otherwise fixes only fill gaps.
        let fix = if self.dict.knows(typed) {
            if !self.dict.suspicious(typed, &fixes) {
                return out;
            }
            fixes.first().map(|f| f.1.as_str())
        } else if self.dict.sounds_right(typed) {
            None
        } else {
            typo::clear_winner(&fixes)
        };
        // "hel" is an unfinished word, not a slip for "hell", so completions decide.
        let first = fix.filter(|w| !w.starts_with(&typed.to_lowercase()));
        if let Some(best) = first {
            out.retain(|w| w != best);
            // A word the sentence expects still comes before a spelling fix.
            let expected = out.first().is_some_and(|w| self.predictor.expects(previous, w));
            out.insert(usize::from(expected), best.to_owned());
        }
        for (_, word) in fixes {
            if out.len() < count && !out.contains(&word) {
                out.push(word);
            }
        }
        out.truncate(count);
        out
    }

    pub fn autocorrect(&self, typed: &str) -> Option<String> {
        let word = self.dict.autocorrect(typed)?;
        // For an unfinished word, only finish it when the likeliest word is the same.
        let unfinished = word.starts_with(&typed.to_lowercase());
        (!unfinished || self.predictor.complete("", typed, 1).first() == Some(&word)).then_some(word)
    }

    pub fn glide(
        &self,
        centres: &HashMap<char, Point>,
        path: &[Point],
        key_width: f32,
        row_height: f32,
    ) -> Vec<String> {
        self.glide.decode(centres, path, key_width, row_height, 4)
    }

    pub fn predictor(&mut self) -> &mut Predictor {
        &mut self.predictor
    }
}

#[cfg(target_os = "android")]
mod android {
    use super::*;
    use jni::objects::{JClass, JFloatArray, JString};
    use jni::sys::{jfloat, jint, jlong, jstring};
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

    #[no_mangle]
    pub extern "system" fn Java_com_onewave_onekey_engine_Native_create(
        mut env: JNIEnv, _: JClass, words: JString, phrases: JString, letters: JString, sounds: JString,
    ) -> jlong {
        let (words, phrases, letters) =
            (text(&mut env, &words), text(&mut env, &phrases), text(&mut env, &letters));
        let sounds = text(&mut env, &sounds);
        catch_unwind(|| {
            let mut engine = Engine::new(&words, &phrases, &letters);
            engine.accept_sounds(&sounds);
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
        mut env: JNIEnv, _: JClass, handle: jlong, previous: JString, typed: JString, count: jint,
    ) -> jstring {
        let (previous, typed) = (text(&mut env, &previous), text(&mut env, &typed));
        let out = with(handle, |e| e.suggest(&previous, &typed, count.clamp(0, 12) as usize).join("\n"));
        reply(&mut env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_onewave_onekey_engine_Native_autocorrect(
        mut env: JNIEnv, _: JClass, handle: jlong, typed: JString,
    ) -> jstring {
        let typed = text(&mut env, &typed);
        let out = with(handle, |e| e.autocorrect(&typed).unwrap_or_default());
        reply(&mut env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_onewave_onekey_engine_Native_glide(
        mut env: JNIEnv, _: JClass, handle: jlong, letters: JString, centres: JFloatArray,
        path: JFloatArray, key_width: jfloat, row_height: jfloat,
    ) -> jstring {
        let letters = text(&mut env, &letters);
        let (centres, path) = (floats(&mut env, &centres), floats(&mut env, &path));
        let keys = letters.chars().zip(centres.chunks_exact(2).map(|p| (p[0], p[1]))).collect();
        let path: Vec<Point> = path.chunks_exact(2).map(|p| (p[0], p[1])).collect();
        let out = with(handle, |e| e.glide(&keys, &path, key_width, row_height).join("\n"));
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
