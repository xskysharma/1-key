use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct EmojiEntry {
    pub symbol: String,
    pub name: String,
    pub category: String,
    pub keywords: Vec<String>,
}

/// Instant offline emoji, kaomoji & symbol fuzzy search engine.
pub struct EmojiEngine {
    entries: Vec<EmojiEntry>,
    recents: Vec<String>,
}

impl Default for EmojiEngine {
    fn default() -> Self {
        let entries = EMOJI_DATA
            .iter()
            .map(|&(sym, name, cat, kws)| EmojiEntry {
                symbol: sym.to_string(),
                name: name.to_string(),
                category: cat.to_string(),
                keywords: kws.split(' ').map(|s| s.to_string()).collect(),
            })
            .collect();
        Self {
            entries,
            recents: vec![
                "😂".into(),
                "❤️".into(),
                "🔥".into(),
                "👍".into(),
                "✨".into(),
                "🙏".into(),
                "🎉".into(),
                "🚀".into(),
            ],
        }
    }
}

impl EmojiEngine {
    pub fn record_use(&mut self, sym: &str) {
        self.recents.retain(|s| s != sym);
        self.recents.insert(0, sym.to_string());
        self.recents.truncate(24);
    }

    pub fn recents(&self) -> &[String] {
        &self.recents
    }

    /// Instant inline emoji prediction while typing a word (e.g., "fire" -> 🔥).
    pub fn predict_for_word(&self, word: &str) -> Option<&EmojiEntry> {
        let w = word.trim().to_lowercase();
        if w.len() < 2 {
            return None;
        }
        self.entries
            .iter()
            .find(|e| e.keywords.iter().any(|k| k == &w) || e.name == w)
    }

    /// Fuzzy search for the Emoji & Kaomoji Studio panel.
    pub fn search(&self, query: &str, category: Option<&str>) -> Vec<EmojiEntry> {
        let q = query.trim().to_lowercase();
        self.entries
            .iter()
            .filter(|e| {
                let cat_ok = category
                    .map(|c| c.eq_ignore_ascii_case("all") || e.category.eq_ignore_ascii_case(c))
                    .unwrap_or(true);
                if !cat_ok {
                    return false;
                }
                if q.is_empty() {
                    return true;
                }
                e.name.contains(&q) || e.keywords.iter().any(|k| k.contains(&q))
            })
            .cloned()
            .collect()
    }
}

const EMOJI_DATA: &[(&str, &str, &str, &str)] = &[
    // Smileys
    ("😀", "grinning", "smileys", "smile happy joy grin"),
    ("😂", "joy", "smileys", "laugh lol haha funny tears"),
    ("🤣", "rofl", "smileys", "lmao hilarious laugh floor"),
    ("😊", "blush", "smileys", "smile happy warm sweet"),
    ("😍", "heart eyes", "smileys", "love crush adore"),
    ("🥰", "smiling hearts", "smileys", "love adore cute affection"),
    ("😎", "sunglasses", "smileys", "cool awesome chill boss"),
    ("🤔", "thinking", "smileys", "think hmm wonder curious"),
    ("🤩", "star struck", "smileys", "wow amazing star"),
    ("🥳", "party", "smileys", "celebrate birthday congrats"),
    ("😅", "sweat smile", "smileys", "phew relief nervous"),
    ("😭", "crying", "smileys", "sad sob tears"),
    ("🤯", "mind blown", "smileys", "woah shocked amazed"),
    ("😴", "sleeping", "smileys", "sleep tired night zzz"),
    ("🤗", "hug", "smileys", "hugs warm care"),
    ("😉", "wink", "smileys", "wink playful"),
    ("😌", "relieved", "smileys", "calm peace relax zen"),
    ("🫡", "salute", "smileys", "respect sir yes ok"),
    // Gestures & Hearts
    ("👍", "thumbs up", "gestures", "ok yes good agree like"),
    ("👎", "thumbs down", "gestures", "no bad disagree"),
    ("👏", "clap", "gestures", "bravo applause congrats"),
    ("🙏", "folded hands", "gestures", "please thanks thank pray namaste"),
    ("🤝", "handshake", "gestures", "deal agree partner"),
    ("👌", "ok hand", "gestures", "ok perfect nice"),
    ("✌️", "peace", "gestures", "peace victory hi bye"),
    ("💪", "flex", "gestures", "strong gym power workout"),
    ("❤️", "red heart", "hearts", "love heart romance"),
    ("🖤", "black heart", "hearts", "dark love aesthetic"),
    ("🤍", "white heart", "hearts", "pure love clean"),
    ("💙", "blue heart", "hearts", "trust calm love"),
    ("💚", "green heart", "hearts", "nature love"),
    // Objects, Tech & Nature
    ("🔥", "fire", "objects", "lit hot flame fire awesome"),
    ("✨", "sparkles", "objects", "magic clean shine star ai"),
    ("🚀", "rocket", "objects", "launch fast space ship startup"),
    ("⚡", "lightning", "objects", "fast speed power electric bolt"),
    ("🔒", "lock", "objects", "privacy secure private encrypted safe"),
    ("🛡️", "shield", "objects", "security protect privacy guard"),
    ("📱", "phone", "objects", "mobile android smartphone"),
    ("💻", "laptop", "objects", "code computer dev work"),
    ("☕", "coffee", "objects", "morning tea cafe caffeine"),
    ("🎉", "tada", "objects", "party congrats celebrate yay"),
    ("🏆", "trophy", "objects", "win winner champion best"),
    ("💡", "bulb", "objects", "idea smart tip"),
    ("📌", "pin", "objects", "pinned note remember"),
    ("📅", "calendar", "objects", "date schedule meeting"),
    ("⏰", "alarm", "objects", "time clock wake"),
    ("🌍", "earth", "objects", "world global planet"),
    ("🌙", "moon", "objects", "night dark sleep"),
    ("☀️", "sun", "objects", "morning sunny day bright"),
    // Symbols
    ("✅", "check", "symbols", "done yes verified complete"),
    ("❌", "cross", "symbols", "no cancel wrong delete"),
    ("⚠️", "warning", "symbols", "alert caution danger"),
    ("➡️", "right arrow", "symbols", "next arrow right"),
    ("💯", "100", "symbols", "perfect hundred agree real"),
    ("∞", "infinity", "symbols", "forever math infinite"),
    ("±", "plus minus", "symbols", "math approx"),
    ("≈", "approx", "symbols", "math roughly equal"),
    ("≠", "not equal", "symbols", "math different"),
    // Kaomoji
    ("¯\\_(ツ)_/¯", "shrug", "kaomoji", "shrug idk dunno whatever"),
    ("(╯°□°)╯︵ ┻━┻", "table flip", "kaomoji", "flip angry rage table"),
    ("┬─┬ノ( º _ ºノ)", "unflip table", "kaomoji", "calm fix table"),
    ("(づ｡◕‿‿◕｡)づ", "hug kaomoji", "kaomoji", "hug cute love"),
    ("( •_•)>⌐■-■", "deal with it", "kaomoji", "cool sunglasses"),
    ("(ﾉ◕ヮ◕)ﾉ*:･ﾟ✧", "sparkle joy", "kaomoji", "happy magic yay"),
    ("(¬‿¬)", "smirk", "kaomoji", "smirk sly"),
    ("(☞ﾟヮﾟ)☞", "finger guns", "kaomoji", "yes nice cool"),
];
