use serde::{Deserialize, Serialize};
use std::collections::HashMap;

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct SnippetEntry {
    pub trigger: String,
    pub expansion: String,
    pub description: String,
}

/// Local text-expander & macro engine (like iOS Text Replacement + SwiftKey shortcuts + dynamic tokens).
#[derive(Debug, Clone)]
pub struct SnippetEngine {
    snippets: HashMap<String, SnippetEntry>,
}

impl Default for SnippetEngine {
    fn default() -> Self {
        let mut eng = Self {
            snippets: HashMap::new(),
        };
        let defaults = [
            (";shrug", "¯\\_(ツ)_/¯", "Shrug kaomoji"),
            (";omw", "On my way!", "Quick transit reply"),
            (";ty", "Thank you so much!", "Warm thanks"),
            (";brb", "Be right back.", "Quick pause"),
            (";sig", "Best regards,", "Email sign-off"),
            (";check", "✅ ", "Verified checkmark"),
            (";arrow", "→ ", "Right arrow"),
            (";shield", "🛡️ Zero-tracking private message", "Privacy badge"),
            (";phone", "+1 (555) 010-9900", "Sample phone macro (editable)"),
            (";mail", "hello@example.com", "Sample email macro (editable)"),
        ];
        for (trig, exp, desc) in defaults {
            eng.upsert(trig, exp, desc);
        }
        eng
    }
}

impl SnippetEngine {
    pub fn upsert(&mut self, trigger: &str, expansion: &str, description: &str) {
        let key = trigger.trim().to_lowercase();
        if key.is_empty() || expansion.is_empty() {
            return;
        }
        self.snippets.insert(
            key.clone(),
            SnippetEntry {
                trigger: key,
                expansion: expansion.to_string(),
                description: description.to_string(),
            },
        );
    }

    pub fn remove(&mut self, trigger: &str) -> bool {
        self.snippets.remove(&trigger.trim().to_lowercase()).is_some()
    }

    pub fn lookup(&self, token: &str) -> Option<&SnippetEntry> {
        self.snippets.get(&token.trim().to_lowercase())
    }

    pub fn list(&self) -> Vec<SnippetEntry> {
        let mut v: Vec<SnippetEntry> = self.snippets.values().cloned().collect();
        v.sort_by(|a, b| a.trigger.cmp(&b.trigger));
        v
    }
}
