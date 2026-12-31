//! Grammar fixing that runs entirely on the phone. English goes through Harper
//! and 1-key's own rules. Hinglish is only tidied, never "corrected" into English.
mod rules;

use harper_core::linting::{LintGroup, LintKind, Linter, Suggestion};
use harper_core::parsers::PlainEnglish;
use harper_core::spell::{Dictionary, FstDictionary};
use harper_core::{remove_overlaps, Dialect, Document};
use rules::Rules;
use std::cmp::Reverse;
use onekey::typo::Dict;
use std::collections::HashSet;

pub struct Checker {
    group: LintGroup,
    rules: Rules,
    /// Hindi words typed in English letters, without those that are also English.
    hinglish: HashSet<String>,
    dict: Dict,
    /// Lower-case words long enough to judge, not part of a link or a tag.
    slips: regex::Regex,
    helper_past: regex::Regex,
}

pub struct Fixed {
    pub text: String,
    /// Short reasons, in the order they were found.
    pub notes: Vec<String>,
}

fn words(text: &str) -> impl Iterator<Item = &str> {
    text.split(|c: char| !c.is_alphanumeric() && c != '\'').filter(|w| !w.is_empty())
}

impl Checker {
    pub fn new(english: &str, hinglish: &str) -> Self {
        let mut dict = Dict::new(english.lines());
        let hinglish: HashSet<String> = hinglish.lines().map(str::to_lowercase).filter(|w| w.len() > 1 && !dict.knows(w) && !rules::is_short_form(w)).collect();
        // So "bhookh" is known as another spelling of "bhukh" and left alone.
        dict.accept_sounds(&hinglish.iter().map(String::as_str).collect::<Vec<_>>().join("\n"));
        Checker {
            group: LintGroup::new_curated(FstDictionary::curated(), Dialect::Indian),
            rules: Rules::new(),
            hinglish,
            dict,
            helper_past: regex::Regex::new(r"(?i)\b(will|would|can|could|should|must|may|might|did not|didn't|don't|doesn't|won't|can't|couldn't|wouldn't|shouldn't) ([a-z]+)ed\b").expect("rule"),
            slips: regex::Regex::new(r"(?-u:\b)[a-z]{4,}(?-u:\b)").expect("rule"),
        }
    }

    fn is_hinglish(&self, sentence: &str) -> bool {
        let (mut hindi, mut total) = (0, 0);
        for word in words(sentence) {
            let word = word.to_lowercase();
            total += 1;
            hindi += usize::from(self.hinglish.contains(&word) || rules::HINDI_MARKERS.contains(&word.as_str()));
        }
        hindi > 0 && hindi * 4 >= total
    }

    /// Fix each sentence on its own, so one Hinglish line never affects an English one.
    pub fn fix(&mut self, text: &str) -> Fixed {
        let mut out = String::with_capacity(text.len() + 16);
        let mut notes = Vec::new();
        for piece in rules::sentences(text) {
            let body = piece.trim();
            if body.is_empty() || !body.chars().any(char::is_alphabetic) || !rules::latin(body) {
                out.push_str(piece);
                continue;
            }
            let start = piece.len() - piece.trim_start().len();
            let end = start + body.len();
            out.push_str(&piece[..start]);
            let fixed = if self.is_hinglish(body) {
                self.rules.tidy_hinglish(body)
            } else {
                self.fix_english(body, &mut notes)
            };
            out.push_str(&fixed);
            out.push_str(&piece[end..]);
        }
        let mut seen = HashSet::new();
        notes.retain(|n| seen.insert(n.clone()));
        Fixed { text: out, notes }
    }

    fn fix_english(&mut self, sentence: &str, notes: &mut Vec<String>) -> String {
        let mut text = self.rules.before(sentence);
        let known = FstDictionary::curated();
        // Unknown words first, using how often each word is really used. Names keep their capitals.
        text = self.slips.replace_all(&text, |c: &regex::Captures| {
            let word = &c[0];
            let lower = word.to_lowercase();
            if let Some(past) = rules::irregular(&lower) {
                return past.to_owned();
            }
            if self.hinglish.contains(&lower) || known.contains_word_str(&lower) {
                return word.to_owned();
            }
            self.dict.autocorrect(&lower).unwrap_or_else(|| word.to_owned())
        }).into_owned();
        // "will explained" becomes "will explain". The stem must be a real word, so "will proceed" is safe.
        text = self.helper_past.replace_all(&text, |c: &regex::Captures| {
            let stem = &c[2];
            for end in ["", "e"] {
                let word = format!("{stem}{end}");
                if stem.len() > 2 && known.contains_word_str(&word) {
                    return format!("{} {word}", &c[1]);
                }
            }
            c[0].to_owned()
        }).into_owned();
        // A fix can uncover another, such as "childs is" to "children is" to "children are".
        for _ in 0..3 {
            let next = self.pass(&text, notes);
            let next = self.rules.after(&next);
            if next == text {
                break;
            }
            text = next;
        }
        self.rules.finish(&text)
    }

    fn pass(&mut self, text: &str, notes: &mut Vec<String>) -> String {
        let document = Document::new(text, &PlainEnglish, &FstDictionary::curated());
        let source: Vec<char> = text.chars().collect();
        let mut lints = self.group.lint(&document);
        lints.retain(|l| {
            let part: String = l.span.get_content_string(&source);
            !l.suggestions.is_empty() && self.wanted(l.lint_kind, &part, l.span.start == 0)
        });
        remove_overlaps(&mut lints);
        lints.sort_by_key(|l| Reverse(l.span.start));
        let mut chars = source;
        for lint in &lints {
            let word = lint.span.get_content_string(&chars);
            let own = (lint.lint_kind == LintKind::Spelling).then(|| self.spelling(&word)).flatten();
            match own {
                Some(word) => Suggestion::ReplaceWith(word.chars().collect()).apply(lint.span, &mut chars),
                None => lint.suggestions[0].apply(lint.span, &mut chars),
            }
            notes.push(lint.message.clone());
        }
        chars.into_iter().collect()
    }

    /// The spelling fix from 1-key's own typing engine, which knows how often each word is used.
    fn spelling(&self, word: &str) -> Option<String> {
        let lower = word.to_lowercase();
        let found = self.dict.candidates(&lower, 3);
        let best = found.first()?.1.clone();
        let mut letters = best.chars();
        Some(if word.starts_with(char::is_uppercase) {
            letters.next()?.to_uppercase().collect::<String>() + letters.as_str()
        } else {
            best
        })
    }

    fn wanted(&self, kind: LintKind, part: &str, first: bool) -> bool {
        match kind {
            LintKind::Spelling => {
                let lower = part.to_lowercase();
                let name = !first && part.chars().next().is_some_and(char::is_uppercase);
                let rare = self.dict.suspicious(&lower, &self.dict.candidates(&lower, 3));
                let known = self.hinglish.contains(&lower) || self.dict.knows(&lower) && !rare || self.dict.sounds_right(&lower);
                // "schoolNow" or "iPhone": a capital inside a word is a name or a missing space, not a slip.
                let joined = part.chars().any(char::is_lowercase) && part.chars().skip(1).any(char::is_uppercase);
                !name && !known && !joined && part.len() > 2 && !part.chars().any(|c| c.is_ascii_digit())
            }
            // Matters of taste are left alone. This fixes mistakes, not style.
            LintKind::Enhancement | LintKind::Readability | LintKind::Style | LintKind::Regionalism => false,
            _ => true,
        }
    }
}

#[cfg(target_os = "android")]
mod android {
    use super::*;
    use jni::objects::{JClass, JString};
    use jni::sys::{jlong, jstring};
    use jni::JNIEnv;
    use std::panic::{catch_unwind, AssertUnwindSafe};
    use std::sync::Mutex;

    fn text(env: &mut JNIEnv, value: &JString) -> String {
        env.get_string(value).map(Into::into).unwrap_or_default()
    }

    #[no_mangle]
    pub extern "system" fn Java_com_onewave_onekey_engine_Grammar_create(
        mut env: JNIEnv, _: JClass, english: JString, hinglish: JString,
    ) -> jlong {
        let (english, hinglish) = (text(&mut env, &english), text(&mut env, &hinglish));
        catch_unwind(|| Box::into_raw(Box::new(Mutex::new(Checker::new(&english, &hinglish)))) as jlong).unwrap_or(0)
    }

    /// The fixed text, then each reason, separated by a zero byte.
    #[no_mangle]
    pub extern "system" fn Java_com_onewave_onekey_engine_Grammar_fix(
        mut env: JNIEnv, _: JClass, handle: jlong, input: JString,
    ) -> jstring {
        let input = text(&mut env, &input);
        if handle == 0 {
            return std::ptr::null_mut();
        }
        // SAFETY: the handle comes from `create` and is kept for the life of the app.
        let checker = unsafe { &*(handle as *const Mutex<Checker>) };
        let out = catch_unwind(AssertUnwindSafe(|| {
            let fixed = checker.lock().unwrap_or_else(|e| e.into_inner()).fix(&input);
            std::iter::once(fixed.text).chain(fixed.notes).collect::<Vec<_>>().join("\u{1}")
        }));
        match out {
            Ok(out) => env.new_string(out).map_or(std::ptr::null_mut(), |s| s.into_raw()),
            Err(_) => std::ptr::null_mut(),
        }
    }
}
