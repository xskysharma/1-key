use serde::{Deserialize, Serialize};

use crate::rules::{
    requires_an_article, CLARITY_RULES, CONTRACTIONS_AND_TYPOS, GRAMMAR_PHRASE_RULES,
};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum IssueSeverity {
    Spelling,
    Grammar,
    Punctuation,
    Clarity,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct GrammarIssue {
    pub start_byte: usize,
    pub end_byte: usize,
    pub original: String,
    pub replacement: String,
    pub severity: IssueSeverity,
    pub message: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct GrammarReport {
    pub original_text: String,
    pub corrected_text: String,
    pub issues: Vec<GrammarIssue>,
    pub quality_score: u8,
}

/// Token with byte offsets inside the source string.
#[derive(Debug, Clone)]
struct WordSpan<'a> {
    text: &'a str,
    start: usize,
    end: usize,
}

fn tokenize_words(input: &str) -> Vec<WordSpan<'_>> {
    let mut out = Vec::new();
    let mut in_word = false;
    let mut start = 0usize;

    for (idx, ch) in input.char_indices() {
        let is_word_ch = ch.is_alphanumeric() || ch == '\'' || ch == '’';
        if is_word_ch && !in_word {
            start = idx;
            in_word = true;
        } else if !is_word_ch && in_word {
            out.push(WordSpan {
                text: &input[start..idx],
                start,
                end: idx,
            });
            in_word = false;
        }
    }
    if in_word {
        out.push(WordSpan {
            text: &input[start..],
            start,
            end: input.len(),
        });
    }
    out
}

fn preserve_case(source: &str, replacement: &str) -> String {
    if source.is_empty() || replacement.is_empty() {
        return replacement.to_string();
    }
    // Keep explicit uppercase like "I'm"
    if replacement.starts_with("I'") || replacement == "I" {
        return replacement.to_string();
    }
    let all_upper = source.len() > 1 && source.chars().all(|c| !c.is_alphabetic() || c.is_uppercase());
    if all_upper {
        return replacement.to_uppercase();
    }
    if source.chars().next().map(|c| c.is_uppercase()).unwrap_or(false) {
        let mut chars = replacement.chars();
        if let Some(first) = chars.next() {
            return format!("{}{}", first.to_uppercase(), chars.as_str());
        }
    }
    replacement.to_string()
}

/// Offline, sub-millisecond multi-pass grammar & proofreading engine.
#[derive(Debug, Clone)]
pub struct GrammarEngine {
    pub check_clarity: bool,
    pub check_punctuation: bool,
}

impl Default for GrammarEngine {
    fn default() -> Self {
        Self {
            check_clarity: true,
            check_punctuation: true,
        }
    }
}

impl GrammarEngine {
    pub fn analyze(&self, text: &str) -> GrammarReport {
        if text.trim().is_empty() {
            return GrammarReport {
                original_text: text.to_string(),
                corrected_text: text.to_string(),
                issues: Vec::new(),
                quality_score: 100,
            };
        }

        let mut issues: Vec<GrammarIssue> = Vec::new();
        let lower = text.to_lowercase();

        // Pass 1: Multi-word grammar rules (subject-verb, homophones, verb forms)
        for &(wrong, right, msg) in GRAMMAR_PHRASE_RULES {
            find_phrase_matches(text, &lower, wrong, right, IssueSeverity::Grammar, msg, &mut issues);
        }

        // Pass 2: Clarity & conciseness rules
        if self.check_clarity {
            for &(wordy, concise, msg) in CLARITY_RULES {
                find_phrase_matches(text, &lower, wordy, concise, IssueSeverity::Clarity, msg, &mut issues);
            }
        }

        let words = tokenize_words(text);

        // Pass 3: Word-level spelling, contractions, standalone "i" -> "I", double-words, and phonetic a/an
        for i in 0..words.len() {
            let w = &words[i];
            let wl = w.text.to_lowercase();

            // Skip spans already covered by phrase-level grammar rules
            if issues.iter().any(|iss| !(w.end <= iss.start_byte || w.start >= iss.end_byte)) {
                continue;
            }

            // 3a. Standalone lowercase "i" -> "I"
            if w.text == "i" {
                issues.push(GrammarIssue {
                    start_byte: w.start,
                    end_byte: w.end,
                    original: w.text.to_string(),
                    replacement: "I".to_string(),
                    severity: IssueSeverity::Grammar,
                    message: "Capitalize the pronoun 'I'.".to_string(),
                });
                continue;
            }

            // 3b. Contractions & common typos
            if let Some(&fixed) = CONTRACTIONS_AND_TYPOS.get(wl.as_str()) {
                if fixed != wl {
                    let cased = preserve_case(w.text, fixed);
                    if cased != w.text {
                        issues.push(GrammarIssue {
                            start_byte: w.start,
                            end_byte: w.end,
                            original: w.text.to_string(),
                            replacement: cased,
                            severity: IssueSeverity::Spelling,
                            message: format!("Suggested spelling/contraction: '{}'.", fixed),
                        });
                        continue;
                    }
                }
            }

            // 3c. Duplicate consecutive word ("the the" -> "the")
            if i + 1 < words.len() {
                let next = &words[i + 1];
                let between = &text[w.end..next.start];
                if between.chars().all(|c| c == ' ') && !between.is_empty() && wl == next.text.to_lowercase() && wl.len() > 1 {
                    // Allow valid English pairs like "had had", "that that"
                    if !matches!(wl.as_str(), "had" | "that") {
                        issues.push(GrammarIssue {
                            start_byte: w.start,
                            end_byte: next.end,
                            original: text[w.start..next.end].to_string(),
                            replacement: w.text.to_string(),
                            severity: IssueSeverity::Grammar,
                            message: "Repeated word detected.".to_string(),
                        });
                        continue;
                    }
                }

                // 3d. Phonetic a / an agreement
                if (wl == "a" || wl == "an") && between == " " {
                    let next_word = next.text;
                    if next_word.chars().next().map(|c| c.is_alphabetic()).unwrap_or(false) {
                        let needs_an = requires_an_article(next_word);
                        if wl == "a" && needs_an {
                            let rep = preserve_case(w.text, "an");
                            issues.push(GrammarIssue {
                                start_byte: w.start,
                                end_byte: w.end,
                                original: w.text.to_string(),
                                replacement: rep,
                                severity: IssueSeverity::Grammar,
                                message: format!("Use 'an' before vowel-sound word '{}'.", next_word),
                            });
                        } else if wl == "an" && !needs_an {
                            let rep = preserve_case(w.text, "a");
                            issues.push(GrammarIssue {
                                start_byte: w.start,
                                end_byte: w.end,
                                original: w.text.to_string(),
                                replacement: rep,
                                severity: IssueSeverity::Grammar,
                                message: format!("Use 'a' before consonant-sound word '{}'.", next_word),
                            });
                        }
                    }
                }
            }

            // 3e. Sentence-start capitalization
            if self.check_punctuation && is_sentence_start(text, w.start) {
                if let Some(first_ch) = w.text.chars().next() {
                    if first_ch.is_lowercase() {
                        let capitalized = format!("{}{}", first_ch.to_uppercase(), &w.text[first_ch.len_utf8()..]);
                        issues.push(GrammarIssue {
                            start_byte: w.start,
                            end_byte: w.end,
                            original: w.text.to_string(),
                            replacement: capitalized,
                            severity: IssueSeverity::Punctuation,
                            message: "Capitalize the first word of a sentence.".to_string(),
                        });
                    }
                }
            }
        }

        // Pass 4: Stray space before punctuation ("hello , world" -> "hello, world")
        if self.check_punctuation {
            let bytes = text.as_bytes();
            for i in 1..bytes.len() {
                if bytes[i - 1] == b' ' && matches!(bytes[i], b',' | b'.' | b'!' | b'?' | b';' | b':') {
                    // Don't touch ellipsis or decimal numbers
                    if i + 1 < bytes.len() && bytes[i] == b'.' && bytes[i + 1].is_ascii_digit() {
                        continue;
                    }
                    let start = i - 1;
                    let end = i + 1;
                    if !issues.iter().any(|iss| !(end <= iss.start_byte || start >= iss.end_byte)) {
                        issues.push(GrammarIssue {
                            start_byte: start,
                            end_byte: end,
                            original: text[start..end].to_string(),
                            replacement: text[i..end].to_string(),
                            severity: IssueSeverity::Punctuation,
                            message: "Remove extra space before punctuation.".to_string(),
                        });
                    }
                }
            }
        }

        // Sort & deduplicate overlapping spans cleanly
        issues.sort_by_key(|iss| (iss.start_byte, std::cmp::Reverse(iss.end_byte)));
        let mut non_overlapping: Vec<GrammarIssue> = Vec::with_capacity(issues.len());
        let mut last_end = 0usize;
        for iss in issues {
            if iss.start_byte >= last_end {
                last_end = iss.end_byte;
                non_overlapping.push(iss);
            }
        }

        // Construct corrected string cleanly in a single pass
        let corrected_text = apply_issues(text, &non_overlapping);

        let penalty = (non_overlapping.len() as u16 * 12).min(70);
        let quality_score = (100 - penalty) as u8;

        GrammarReport {
            original_text: text.to_string(),
            corrected_text,
            issues: non_overlapping,
            quality_score,
        }
    }

    /// Fast inline check for the last completed word (used on spacebar press for zero-latency auto-fix).
    pub fn quick_fix_word(&self, word: &str, prev_word: Option<&str>) -> Option<String> {
        let wl = word.to_lowercase();
        if word == "i" {
            return Some("I".to_string());
        }
        if let Some(&fixed) = CONTRACTIONS_AND_TYPOS.get(wl.as_str()) {
            if fixed != wl {
                return Some(preserve_case(word, fixed));
            }
        }
        if let Some(prev) = prev_word {
            let pair = format!("{} {}", prev.to_lowercase(), wl);
            for &(wrong, right, _) in GRAMMAR_PHRASE_RULES {
                if pair == wrong {
                    // Return the corrected second part if prefix matches
                    if let Some(rest) = right.strip_prefix(&format!("{} ", prev.to_lowercase())) {
                        return Some(rest.to_string());
                    }
                }
            }
        }
        None
    }
}

fn find_phrase_matches(
    original: &str,
    lower: &str,
    needle: &str,
    replacement: &str,
    severity: IssueSeverity,
    msg: &str,
    out: &mut Vec<GrammarIssue>,
) {
    let mut search_from = 0usize;
    while let Some(rel) = lower[search_from..].find(needle) {
        let start = search_from + rel;
        let end = start + needle.len();
        search_from = end;

        // Ensure ASCII/Unicode word boundaries on both sides
        let left_ok = start == 0
            || !lower[..start]
                .chars()
                .next_back()
                .map(|c| c.is_alphanumeric() || c == '\'')
                .unwrap_or(false);
        let right_ok = end == lower.len()
            || !lower[end..]
                .chars()
                .next()
                .map(|c| c.is_alphanumeric() || c == '\'')
                .unwrap_or(false);

        if left_ok && right_ok && original.is_char_boundary(start) && original.is_char_boundary(end) {
            let orig_slice = &original[start..end];
            let cased = preserve_case(orig_slice, replacement);
            out.push(GrammarIssue {
                start_byte: start,
                end_byte: end,
                original: orig_slice.to_string(),
                replacement: cased,
                severity,
                message: msg.to_string(),
            });
        }
    }
}

fn is_sentence_start(text: &str, byte_idx: usize) -> bool {
    let prefix = text[..byte_idx].trim_end();
    if prefix.is_empty() {
        return true;
    }
    matches!(prefix.chars().next_back(), Some('.' | '!' | '?' | '\n'))
}

fn apply_issues(text: &str, issues: &[GrammarIssue]) -> String {
    let mut out = String::with_capacity(text.len() + 16);
    let mut cursor = 0usize;
    for iss in issues {
        if iss.start_byte >= cursor && iss.end_byte <= text.len() {
            out.push_str(&text[cursor..iss.start_byte]);
            out.push_str(&iss.replacement);
            cursor = iss.end_byte;
        }
    }
    out.push_str(&text[cursor..]);
    out
}
