//! Voice typing that never leaves the phone.
use std::time::Instant;
use tinyasr::{Event, Models, Options, Session, Word};

/// One dictation. `settled` never changes again; `open` may still be improved.
pub struct Dictation {
    // Declared before `models`, so it is always dropped first.
    session: Session<'static>,
    _models: Box<Models>,
    pub settled: String,
    pub open: String,
}

fn join(out: &mut String, words: &[Word]) {
    for w in words {
        if !w.join && !out.is_empty() && !out.ends_with('\n') {
            out.push(' ');
        }
        out.push_str(&w.text);
    }
}

impl Dictation {
    pub fn new(speech: &str, silence: &str, language: &str, threads: usize) -> Result<Self, String> {
        let mut models = Box::new(Models::load_file(speech, silence)?);
        models.set_threads(threads);
        // SAFETY: the box keeps its address when moved and outlives the session that borrows it.
        let borrowed: &'static Models = unsafe { &*(&*models as *const Models) };
        let start = Instant::now();
        let options = Options { clock: Some(Box::new(move || start.elapsed().as_secs_f64())), ..Default::default() };
        let session = Session::new(borrowed, language, options)?;
        Ok(Dictation { session, _models: models, settled: String::new(), open: String::new() })
    }

    pub fn push(&mut self, sound: &[f32]) {
        let events = self.session.push(sound);
        self.take(events);
    }

    pub fn finish(&mut self) {
        let events = self.session.finish();
        self.take(events);
        self.open.clear();
    }

    fn take(&mut self, events: Vec<Event>) {
        for event in events {
            match event {
                Event::Commit(words) => {
                    join(&mut self.settled, &words);
                    self.open.clear();
                }
                Event::Replace(words) => {
                    self.settled.clear();
                    join(&mut self.settled, &words);
                }
                Event::Partial { open, tail } => {
                    self.open.clear();
                    join(&mut self.open, &open);
                    join(&mut self.open, &tail);
                }
                Event::Eou { .. } => {}
            }
        }
    }
}

#[cfg(target_os = "android")]
mod android {
    use super::*;
    use jni::objects::{JClass, JFloatArray, JString};
    use jni::sys::{jboolean, jint, jstring};
    use jni::JNIEnv;
    use std::panic::{catch_unwind, AssertUnwindSafe};
    use std::sync::Mutex;

    struct Held(Dictation);
    // SAFETY: the mutex lets only one thread use it at a time.
    unsafe impl Send for Held {}
    static CURRENT: Mutex<Option<Held>> = Mutex::new(None);

    fn reply(env: &JNIEnv, d: &Dictation) -> jstring {
        env.new_string(format!("{}\u{1}{}", d.settled, d.open)).map_or(std::ptr::null_mut(), |s| s.into_raw())
    }

    #[no_mangle]
    pub extern "system" fn Java_com_onewave_onekey_engine_Voice_start(
        mut env: JNIEnv, _: JClass, speech: JString, silence: JString, language: JString, threads: jint,
    ) -> jboolean {
        let mut read = |s: &JString| env.get_string(s).map(String::from).unwrap_or_default();
        let (speech, silence, language) = (read(&speech), read(&silence), read(&language));
        let made = catch_unwind(|| Dictation::new(&speech, &silence, &language, threads.clamp(1, 4) as usize).ok()).ok().flatten();
        let ok = made.is_some();
        *CURRENT.lock().unwrap_or_else(|e| e.into_inner()) = made.map(Held);
        ok.into()
    }

    /// Returns the settled text and the open text, separated by a control character.
    #[no_mangle]
    pub extern "system" fn Java_com_onewave_onekey_engine_Voice_push(
        env: JNIEnv, _: JClass, sound: JFloatArray, count: jint,
    ) -> jstring {
        let mut data = vec![0f32; count.max(0) as usize];
        if env.get_float_array_region(&sound, 0, &mut data).is_err() {
            return std::ptr::null_mut();
        }
        let mut guard = CURRENT.lock().unwrap_or_else(|e| e.into_inner());
        let Some(held) = guard.as_mut() else { return std::ptr::null_mut() };
        if catch_unwind(AssertUnwindSafe(|| held.0.push(&data))).is_err() {
            return std::ptr::null_mut();
        }
        reply(&env, &held.0)
    }

    /// End the dictation and free its memory.
    #[no_mangle]
    pub extern "system" fn Java_com_onewave_onekey_engine_Voice_stop(env: JNIEnv, _: JClass) -> jstring {
        let Some(mut held) = CURRENT.lock().unwrap_or_else(|e| e.into_inner()).take() else { return std::ptr::null_mut() };
        if catch_unwind(AssertUnwindSafe(|| held.0.finish())).is_err() {
            return std::ptr::null_mut();
        }
        reply(&env, &held.0)
    }
}
