//! Private translation that runs entirely on the phone, using Firefox's models.
use bergamot_sys::{BlockingService, TranslationModel};
use std::path::Path;

/// The engine tells file types apart by their endings, so those matter.
/// One direction, such as Hindi to English. `folder` holds its downloaded files.
pub fn open(folder: &str) -> Result<TranslationModel, String> {
    let file = |name: &str| Path::new(folder).join(name).is_file().then(|| format!("{folder}/{name}"));
    let model = file("model.bin").ok_or("model is missing")?;
    let shortlist = file("lexicalShortlist.bin").ok_or("shortlist is missing")?;
    let source = file("vocab.spm").or_else(|| file("srcVocab.spm")).ok_or("vocabulary is missing")?;
    let target = file("vocab.spm").or_else(|| file("trgVocab.spm")).ok_or("vocabulary is missing")?;
    TranslationModel::from_config(&format!(
        "models:
  - {model}
vocabs:
  - {source}
  - {target}
shortlist:
  - {shortlist}
  - false
beam-size: 1
normalize: 1.0
word-penalty: 0
max-length-break: 128
mini-batch-words: 1024
max-length-factor: 2.0
skip-cost: true
cpu-threads: 0
quiet: true
quiet-translation: true
gemm-precision: int8shiftAlphaAll
alignment: soft
"
    ))
}

/// Translate, going through English when `second` is given. Line breaks are kept.
pub fn translate(service: &BlockingService, first: &TranslationModel, second: Option<&TranslationModel>, text: &str) -> String {
    let clean = text.replace('\0', "");
    let lines: Vec<&str> = clean.split('\n').collect();
    let full: Vec<&str> = lines.iter().copied().filter(|l| !l.trim().is_empty()).collect();
    if full.is_empty() {
        return text.to_owned();
    }
    let mut done = match second {
        Some(second) => service.pivot(first, second, &full, false),
        None => service.translate(first, &full, false),
    }
    .into_iter()
    .zip(&full)
    .map(|(new, old)| once(old, new));
    let out: Vec<String> = lines.iter().map(|l| if l.trim().is_empty() { (*l).to_owned() } else { done.next().unwrap_or_default() }).collect();
    out.join("\n")
}

/// The small models sometimes say a very short text twice ("Hola. Hola."). Keep one.
fn once(old: &str, new: String) -> String {
    let half = |t: &str| {
        let words: Vec<&str> = t.split_whitespace().collect();
        let n = words.len() / 2;
        (n > 0 && words.len() % 2 == 0 && words[..n] == words[n..]).then(|| words[..n].join(" "))
    };
    match half(&new) {
        Some(single) if half(old).is_none() => single,
        _ => new,
    }
}

#[cfg(test)]
mod tests {
    use super::once;

    #[test]
    fn only_echoes_are_removed() {
        assert_eq!(once("Hello.", "Hola. Hola.".into()), "Hola.");
        assert_eq!(once("bye bye", "adiós adiós".into()), "adiós adiós");
        assert_eq!(once("How are you?", "¿Cómo estás?".into()), "¿Cómo estás?");
    }
}

#[cfg(target_os = "android")]
mod android {
    use super::*;
    use jni::objects::{JClass, JString};
    use jni::sys::jstring;
    use jni::JNIEnv;
    use std::panic::{catch_unwind, AssertUnwindSafe};
    use std::sync::Mutex;

    struct Loaded {
        service: BlockingService,
        /// The newest are last. Two are enough for any pair of languages.
        models: Vec<(String, TranslationModel)>,
    }
    static LOADED: Mutex<Option<Loaded>> = Mutex::new(None);

    /// `second` is empty unless the translation goes through English.
    #[no_mangle]
    pub extern "system" fn Java_com_onewave_onekey_engine_OfflineEngine_run(
        mut env: JNIEnv, _: JClass, first: JString, second: JString, text: JString,
    ) -> jstring {
        let mut read = |s: &JString| env.get_string(s).map(String::from).unwrap_or_default();
        let (first, second, text) = (read(&first), read(&second), read(&text));
        let out = catch_unwind(AssertUnwindSafe(|| -> Result<String, String> {
            let mut guard = LOADED.lock().unwrap_or_else(|e| e.into_inner());
            let loaded = guard.get_or_insert_with(|| Loaded { service: BlockingService::new(64), models: Vec::new() });
            for folder in [&first, &second] {
                if !folder.is_empty() && !loaded.models.iter().any(|m| m.0 == *folder) {
                    if loaded.models.len() > 1 {
                        let old = loaded.models.iter().position(|m| m.0 != first && m.0 != second).unwrap_or(0);
                        loaded.models.remove(old);
                    }
                    loaded.models.push((folder.clone(), open(folder)?));
                }
            }
            let find = |f: &str| loaded.models.iter().find(|m| m.0 == f).map(|m| &m.1);
            let a = find(&first).ok_or("not loaded")?;
            Ok(translate(&loaded.service, a, find(&second), &text))
        }));
        match out {
            Ok(Ok(out)) => env.new_string(out).map_or(std::ptr::null_mut(), |s| s.into_raw()),
            _ => std::ptr::null_mut(),
        }
    }
}
