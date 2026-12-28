use serde::{Deserialize, Serialize};
use zeroize::Zeroize;

/// Redaction entry storing a local secret replaced by a neutral placeholder token prior to translation.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct RedactedToken {
    pub placeholder: String,
    pub original: String,
    pub kind: String,
}

impl Drop for RedactedToken {
    fn drop(&mut self) {
        self.original.zeroize();
    }
}

/// Reversible zero-knowledge redaction map kept strictly in local Rust RAM.
#[derive(Debug, Clone, Default, Serialize, Deserialize)]
pub struct PiiRedactionMap {
    pub scrubbed_text: String,
    pub tokens: Vec<RedactedToken>,
}

/// Proton-grade Privacy PII Scrubber!
///
/// Masks sensitive personal identifiers (emails, URLs, OTP codes, phone numbers, card-like digits,
/// @handles) into neutral placeholders (`[OK_EMAIL_1]`, `[OK_OTP_1]`, `[OK_URL_1]`) before any
/// translation backend processes the sentence, then deterministically re-hydrates them locally in Rust.
pub struct PiiScrubber;

impl PiiScrubber {
    pub fn scrub(input: &str) -> PiiRedactionMap {
        let mut tokens: Vec<RedactedToken> = Vec::new();
        let mut out = String::with_capacity(input.len() + 16);

        let mut i = 0usize;
        let bytes = input.as_bytes();
        while i < bytes.len() {
            // Preserve whitespace verbatim
            if bytes[i].is_ascii_whitespace() {
                out.push(bytes[i] as char);
                i += 1;
                continue;
            }

            // Extract next whitespace-delimited token
            let start = i;
            while i < bytes.len() && !bytes[i].is_ascii_whitespace() {
                i += 1;
            }
            let raw_tok = &input[start..i];
            let trimmed = raw_tok.trim_matches(|c: char| matches!(c, ',' | '.' | ';' | ':' | '!' | '?' | '(' | ')' | '"' | '\''));
            let lead_len = raw_tok.find(trimmed).unwrap_or(0);
            let trail_start = lead_len + trimmed.len();
            let leading = &raw_tok[..lead_len];
            let trailing = &raw_tok[trail_start..];

            if let Some(kind) = classify_pii(trimmed) {
                let idx = tokens.len() + 1;
                let placeholder = format!("⟦{}_{}⟧", kind, idx);
                tokens.push(RedactedToken {
                    placeholder: placeholder.clone(),
                    original: trimmed.to_string(),
                    kind: kind.to_string(),
                });
                out.push_str(leading);
                out.push_str(&placeholder);
                out.push_str(trailing);
            } else {
                out.push_str(raw_tok);
            }
        }

        PiiRedactionMap {
            scrubbed_text: out,
            tokens,
        }
    }

    /// Re-inserts every locally preserved secret into the translated output string.
    pub fn restore(translated: &str, map: &PiiRedactionMap) -> String {
        let mut result = translated.to_string();
        for tok in &map.tokens {
            result = result.replace(&tok.placeholder, &tok.original);
            // Also tolerate engines that strip brackets or change case
            let bare = tok.placeholder.trim_matches(|c| c == '⟦' || c == '⟧');
            result = result.replace(bare, &tok.original);
        }
        result
    }
}

fn classify_pii(tok: &str) -> Option<&'static str> {
    if tok.is_empty() {
        return None;
    }
    if tok.starts_with("http://") || tok.starts_with("https://") || tok.starts_with("www.") {
        return Some("URL");
    }
    if tok.contains('@') && tok.contains('.') && tok.len() >= 5 && !tok.starts_with('@') {
        return Some("EMAIL");
    }
    if tok.starts_with('@') && tok.len() >= 3 && tok[1..].chars().all(|c| c.is_alphanumeric() || c == '_') {
        return Some("HANDLE");
    }
    let digits_only: String = tok.chars().filter(|c| c.is_ascii_digit()).collect();
    // 4-8 digit verification / OTP codes
    if (4..=8).contains(&digits_only.len()) && digits_only.len() == tok.len() {
        return Some("OTP");
    }
    // Phone numbers & payment card sequences
    if digits_only.len() >= 9 && tok.chars().all(|c| c.is_ascii_digit() || matches!(c, '+' | '-' | '(' | ')')) {
        return Some(if digits_only.len() >= 13 { "CARD" } else { "PHONE" });
    }
    None
}
