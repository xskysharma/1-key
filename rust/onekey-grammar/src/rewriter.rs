use serde::{Deserialize, Serialize};

use crate::checker::GrammarEngine;

/// Writing Assist rewrite styles (inspired by Samsung Galaxy AI & Apple Writing Tools, 100% offline!).
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum RewriteTone {
    Proofread,
    Professional,
    Casual,
    Concise,
    Polite,
    EmailDraft,
    Summarize,
}

impl RewriteTone {
    pub fn label(self) -> &'static str {
        match self {
            RewriteTone::Proofread => "Proofread",
            RewriteTone::Professional => "Professional",
            RewriteTone::Casual => "Casual",
            RewriteTone::Concise => "Concise",
            RewriteTone::Polite => "Polite",
            RewriteTone::EmailDraft => "Email Polish",
            RewriteTone::Summarize => "Summarize",
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct RewriteResult {
    pub tone: RewriteTone,
    pub label: String,
    pub output: String,
    pub issues_fixed: usize,
    pub engine_source: String,
}

/// Optional plugin trait allowing users to attach a local on-device GGUF/LiteRT LLM
/// without ever adding network permissions or telemetry.
pub trait LocalLlmBackend: Send + Sync {
    fn rewrite(&self, input: &str, tone: RewriteTone) -> Option<String>;
}

/// 100% offline Writing Assist Studio combining our Rust GrammarEngine + deterministic style transformers
/// and an optional local-only LLM hook.
pub struct WritingStudio {
    grammar: GrammarEngine,
    llm_backend: Option<Box<dyn LocalLlmBackend>>,
}

impl Default for WritingStudio {
    fn default() -> Self {
        Self {
            grammar: GrammarEngine::default(),
            llm_backend: None,
        }
    }
}

impl WritingStudio {
    pub fn with_local_llm(mut self, backend: Box<dyn LocalLlmBackend>) -> Self {
        self.llm_backend = Some(backend);
        self
    }

    /// Generates all Writing Assist cards simultaneously for the Samsung/iOS inline card deck!
    pub fn generate_all_cards(&self, input: &str) -> Vec<RewriteResult> {
        let tones = [
            RewriteTone::Proofread,
            RewriteTone::Professional,
            RewriteTone::Casual,
            RewriteTone::Concise,
            RewriteTone::Polite,
            RewriteTone::EmailDraft,
            RewriteTone::Summarize,
        ];
        tones.iter().map(|&t| self.rewrite(input, t)).collect()
    }

    pub fn rewrite(&self, input: &str, tone: RewriteTone) -> RewriteResult {
        let report = self.grammar.analyze(input);
        let base = report.corrected_text.trim().to_string();

        if base.is_empty() {
            return RewriteResult {
                tone,
                label: tone.label().to_string(),
                output: String::new(),
                issues_fixed: 0,
                engine_source: "1-Key Offline Rust NLP".to_string(),
            };
        }

        // If a user-installed local on-device LLM is loaded, allow it to refine the tone offline
        if let Some(ref llm) = self.llm_backend {
            if let Some(refined) = llm.rewrite(&base, tone) {
                return RewriteResult {
                    tone,
                    label: tone.label().to_string(),
                    output: refined,
                    issues_fixed: report.issues.len(),
                    engine_source: "Local On-Device LLM".to_string(),
                };
            }
        }

        let output = match tone {
            RewriteTone::Proofread => ensure_terminal_punctuation(&base),
            RewriteTone::Professional => transform_professional(&base),
            RewriteTone::Casual => transform_casual(&base),
            RewriteTone::Concise => transform_concise(&base),
            RewriteTone::Polite => transform_polite(&base),
            RewriteTone::EmailDraft => transform_email_draft(&base),
            RewriteTone::Summarize => transform_summarize(&base),
        };

        RewriteResult {
            tone,
            label: tone.label().to_string(),
            output,
            issues_fixed: report.issues.len(),
            engine_source: "1-Key Offline Rust NLP".to_string(),
        }
    }
}

fn replace_word_pairs(input: &str, pairs: &[(&str, &str)]) -> String {
    let mut text = input.to_string();
    for &(from, to) in pairs {
        let lower = text.to_lowercase();
        if let Some(idx) = lower.find(from) {
            let end = idx + from.len();
            let left_ok = idx == 0 || !lower[..idx].chars().next_back().map(|c| c.is_alphanumeric()).unwrap_or(false);
            let right_ok = end == lower.len() || !lower[end..].chars().next().map(|c| c.is_alphanumeric()).unwrap_or(false);
            if left_ok && right_ok && text.is_char_boundary(idx) && text.is_char_boundary(end) {
                let replacement = if text[idx..end].chars().next().map(|c| c.is_uppercase()).unwrap_or(false) {
                    let mut chars = to.chars();
                    match chars.next() {
                        Some(f) => format!("{}{}", f.to_uppercase(), chars.as_str()),
                        None => String::new(),
                    }
                } else {
                    to.to_string()
                };
                text.replace_range(idx..end, &replacement);
            }
        }
    }
    text
}

fn ensure_terminal_punctuation(s: &str) -> String {
    let trimmed = s.trim();
    if trimmed.is_empty() {
        return String::new();
    }
    if matches!(trimmed.chars().next_back(), Some('.' | '!' | '?' | '…')) {
        trimmed.to_string()
    } else {
        format!("{}.", trimmed)
    }
}

fn transform_professional(input: &str) -> String {
    let upgrades = [
        ("thanks", "thank you"),
        ("thx", "thank you"),
        ("asap", "at your earliest convenience"),
        ("gonna", "going to"),
        ("wanna", "would like to"),
        ("gotta", "need to"),
        ("kinda", "somewhat"),
        ("sorta", "somewhat"),
        ("yeah", "yes"),
        ("yep", "yes"),
        ("nope", "no"),
        ("hey", "Hello"),
        ("hi there", "Hello"),
        ("awesome", "excellent"),
        ("cool", "great"),
        ("super", "very"),
        ("fix", "resolve"),
        ("check out", "review"),
        ("get back to", "follow up with"),
        ("let me know", "please let me know"),
        ("sorry", "I apologize"),
        ("can't", "cannot"),
        ("won't", "will not"),
        ("don't", "do not"),
        ("doesn't", "does not"),
        ("didn't", "did not"),
        ("i'm", "I am"),
        ("it's", "it is"),
        ("couldn't", "could not"),
        ("wouldn't", "would not"),
        ("good news", "positive update"),
        ("waiting for", "awaiting"),
        ("talk soon", "I look forward to speaking with you soon"),
    ];
    let mut s = replace_word_pairs(input, &upgrades);
    s = s.replace("!!", ".").replace('!', ".");
    ensure_terminal_punctuation(&s)
}

fn transform_casual(input: &str) -> String {
    let casuals = [
        ("i appreciate", "thanks so much for"),
        ("thank you very much", "thanks a ton"),
        ("at your earliest convenience", "whenever you get a chance"),
        ("cannot", "can't"),
        ("will not", "won't"),
        ("do not", "don't"),
        ("does not", "doesn't"),
        ("i am", "I'm"),
        ("it is", "it's"),
        ("hello", "Hey"),
        ("greetings", "Hey"),
        ("assist", "help"),
        ("regarding", "about"),
        ("positive update", "good news"),
        ("resolve", "sort out"),
        ("excellent", "awesome"),
    ];
    let s = replace_word_pairs(input, &casuals);
    ensure_terminal_punctuation(&s)
}

fn transform_concise(input: &str) -> String {
    let fillers = [
        ("just wanted to ", ""),
        ("i just wanted to ", ""),
        ("basically ", ""),
        ("actually ", ""),
        ("honestly ", ""),
        ("literally ", ""),
        ("in order to ", "to "),
        ("due to the fact that ", "because "),
        ("at this point in time", "now"),
        ("really very ", "very "),
        ("please be advised that ", ""),
        ("i think that ", ""),
        ("kind of ", ""),
        ("sort of ", ""),
    ];
    let mut s = replace_word_pairs(input, &fillers);
    while s.contains("  ") {
        s = s.replace("  ", " ");
    }
    let trimmed = s.trim();
    let mut chars = trimmed.chars();
    let cap = match chars.next() {
        Some(f) => format!("{}{}", f.to_uppercase(), chars.as_str()),
        None => String::new(),
    };
    ensure_terminal_punctuation(&cap)
}

fn transform_polite(input: &str) -> String {
    let mut s = transform_professional(input);
    let lower = s.to_lowercase();
    if lower.starts_with("send ")
        || lower.starts_with("give ")
        || lower.starts_with("update ")
        || lower.starts_with("review ")
        || lower.starts_with("share ")
        || lower.starts_with("check ")
    {
        let mut chars = s.chars();
        if let Some(f) = chars.next() {
            s = format!("Could you please {}{}", f.to_lowercase(), chars.as_str());
            if s.ends_with('.') {
                s.pop();
            }
            s.push('?');
        }
    } else if !lower.contains("thank") && !lower.contains("please") && !lower.contains("appreciate") {
        s = format!("{} Thank you for your time.", s);
    }
    s
}

fn transform_email_draft(input: &str) -> String {
    let body = transform_professional(input);
    let lower = body.to_lowercase();
    let has_greeting = lower.starts_with("hi") || lower.starts_with("hello") || lower.starts_with("dear");
    let has_signoff = lower.contains("regards") || lower.contains("sincerely") || lower.contains("best,");

    let mut out = String::new();
    if !has_greeting {
        out.push_str("Hello,\n\n");
    }
    out.push_str(&body);
    if !has_signoff {
        out.push_str("\n\nBest regards,");
    }
    out
}

fn transform_summarize(input: &str) -> String {
    let sentences: Vec<&str> = input
        .split(['.', '!', '?'])
        .map(|s| s.trim())
        .filter(|s| !s.is_empty())
        .collect();
    if sentences.len() <= 1 {
        return transform_concise(input);
    }
    let bullets: Vec<String> = sentences
        .into_iter()
        .take(3)
        .map(|s| format!("• {}", transform_concise(s)))
        .collect();
    bullets.join("\n")
}
