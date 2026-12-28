use std::collections::HashMap;

use onekey_layout::LanguageId;

/// Embedded core frequency lexicon (top everyday English + Spanish + French + German words)
/// plus bigrams and local-only adaptive personal dictionary.
/// Designed so 1-Key delivers blazing predictions & swipe decoding immediately out of the box,
/// while supporting optional sideloaded offline `.1keydict` packs for 150+ languages.
pub struct MultiLangLexicon {
    /// language -> word -> frequency score (log-scaled 1.0 .. 10.0)
    dicts: HashMap<LanguageId, HashMap<String, f32>>,
    /// Personal learned words (100% local, zero cloud, blocked during Incognito)
    personal: HashMap<String, f32>,
    /// High-probability next-word bigrams: prev_word_lower -> Vec<(next_word, weight)>
    bigrams: HashMap<String, Vec<(&'static str, f32)>>,
}

impl Default for MultiLangLexicon {
    fn default() -> Self {
        let mut lex = Self {
            dicts: HashMap::new(),
            personal: HashMap::new(),
            bigrams: HashMap::new(),
        };
        lex.load_embedded_dictionaries();
        lex.load_embedded_bigrams();
        lex
    }
}

impl MultiLangLexicon {
    fn load_embedded_dictionaries(&mut self) {
        let en = self.dicts.entry(LanguageId::English).or_default();
        for (idx, word) in CORE_EN_WORDS.iter().enumerate() {
            // Zipfian log-frequency prior: top word ~ 9.8, tail ~ 3.2
            let prior = 9.8 - ((idx as f32 + 1.0).ln() * 1.15);
            en.insert((*word).to_string(), prior.max(2.0));
        }

        let es = self.dicts.entry(LanguageId::Spanish).or_default();
        for (idx, word) in CORE_ES_WORDS.iter().enumerate() {
            let prior = 9.4 - ((idx as f32 + 1.0).ln() * 1.1);
            es.insert((*word).to_string(), prior.max(2.0));
        }

        let fr = self.dicts.entry(LanguageId::French).or_default();
        for (idx, word) in CORE_FR_WORDS.iter().enumerate() {
            let prior = 9.4 - ((idx as f32 + 1.0).ln() * 1.1);
            fr.insert((*word).to_string(), prior.max(2.0));
        }

        let de = self.dicts.entry(LanguageId::German).or_default();
        for (idx, word) in CORE_DE_WORDS.iter().enumerate() {
            let prior = 9.4 - ((idx as f32 + 1.0).ln() * 1.1);
            de.insert((*word).to_string(), prior.max(2.0));
        }

        // Rich Hinglish (Romanized Hindi + everyday Indian English code-switching)
        let hg = self.dicts.entry(LanguageId::Hinglish).or_default();
        for (idx, word) in CORE_HINGLISH_WORDS.iter().enumerate() {
            let prior = 9.7 - ((idx as f32 + 1.0).ln() * 0.92);
            hg.insert((*word).to_string(), prior.max(2.8));
        }
        // Also merge core Hinglish words into Hindi dictionary so Romanized typing predicts seamlessly
        let hi = self.dicts.entry(LanguageId::Hindi).or_default();
        for (idx, word) in CORE_HINGLISH_WORDS.iter().take(120).enumerate() {
            let prior = 9.2 - ((idx as f32 + 1.0).ln() * 1.0);
            hi.entry((*word).to_string()).or_insert(prior.max(2.4));
        }
    }

    fn load_embedded_bigrams(&mut self) {
        let pairs: &[(&str, &[(&str, f32)])] = &[
            ("i", &[("am", 9.6), ("have", 9.1), ("think", 8.8), ("will", 8.6), ("can", 8.5), ("want", 8.3)]),
            ("i'm", &[("not", 9.2), ("going", 9.0), ("sorry", 8.8), ("sure", 8.7), ("here", 8.5), ("ready", 8.3)]),
            ("thank", &[("you", 9.9), ("goodness", 6.2)]),
            ("thanks", &[("so", 9.1), ("for", 9.5), ("a", 8.8), ("again", 8.4)]),
            ("how", &[("are", 9.6), ("about", 8.8), ("much", 8.7), ("do", 8.6), ("was", 8.3)]),
            ("are", &[("you", 9.7), ("we", 8.5), ("they", 8.3), ("not", 8.0)]),
            ("you", &[("are", 9.4), ("can", 9.1), ("know", 8.9), ("want", 8.7), ("have", 8.6), ("need", 8.4)]),
            ("good", &[("morning", 9.5), ("night", 9.3), ("news", 9.0), ("luck", 8.8), ("idea", 8.7), ("job", 8.6)]),
            ("see", &[("you", 9.7), ("what", 8.2), ("if", 8.0), ("that", 7.8)]),
            ("let", &[("me", 9.6), ("us", 8.8), ("you", 8.3), ("it", 8.0)]),
            ("let's", &[("go", 9.3), ("do", 8.8), ("meet", 8.7), ("talk", 8.6), ("see", 8.5)]),
            ("please", &[("let", 9.2), ("send", 8.9), ("check", 8.7), ("confirm", 8.5), ("find", 8.3)]),
            ("going", &[("to", 9.8), ("out", 8.0), ("home", 8.2)]),
            ("want", &[("to", 9.8), ("you", 8.1), ("it", 7.8)]),
            ("need", &[("to", 9.7), ("help", 8.5), ("more", 8.2), ("some", 8.0)]),
            ("looking", &[("forward", 9.6), ("for", 9.2), ("at", 8.8)]),
            ("forward", &[("to", 9.8)]),
            ("on", &[("my", 9.1), ("the", 9.5), ("time", 8.6), ("it", 8.4)]),
            ("my", &[("way", 9.5), ("phone", 8.7), ("friend", 8.5), ("best", 8.3)]),
            ("in", &[("the", 9.6), ("a", 8.9), ("touch", 8.4), ("time", 8.2)]),
            ("for", &[("the", 9.5), ("you", 9.1), ("your", 9.0), ("sure", 8.6)]),
            ("what", &[("is", 9.4), ("do", 9.0), ("about", 8.9), ("time", 8.8), ("are", 8.6)]),
            ("where", &[("are", 9.5), ("is", 9.3), ("do", 8.5), ("we", 8.2)]),
            ("when", &[("are", 9.0), ("will", 8.9), ("do", 8.8), ("you", 8.7)]),
            ("have", &[("a", 9.6), ("to", 9.2), ("you", 8.8), ("been", 8.6)]),
            ("a", &[("great", 9.2), ("good", 9.1), ("lot", 8.9), ("few", 8.7), ("little", 8.6)]),
            ("the", &[("best", 9.0), ("same", 8.8), ("new", 8.7), ("first", 8.6), ("next", 8.5)]),
            ("can", &[("you", 9.6), ("we", 9.1), ("i", 8.9), ("help", 8.4)]),
            ("could", &[("you", 9.6), ("be", 8.9), ("we", 8.7), ("have", 8.5)]),
            ("would", &[("like", 9.4), ("be", 9.1), ("you", 9.0), ("love", 8.8)]),
            ("sounds", &[("good", 9.7), ("great", 9.5), ("like", 9.0)]),
            ("no", &[("problem", 9.6), ("worries", 9.4), ("way", 8.8), ("thanks", 8.4)]),
            ("sorry", &[("for", 9.4), ("about", 9.2), ("to", 9.0), ("i", 8.8)]),
            ("happy", &[("birthday", 9.6), ("to", 9.2), ("new", 8.9)]),
            ("quick", &[("brown", 8.5), ("question", 9.3), ("update", 9.1), ("check", 8.7)]),
            ("brown", &[("fox", 9.2)]),
            ("fox", &[("jumps", 9.4), ("jumped", 9.1)]),
            // Natural Hinglish everyday code-switching bigrams
            ("kya", &[("haal", 9.8), ("kar", 9.5), ("baat", 9.4), ("hua", 9.3), ("scene", 9.1), ("bol", 8.8)]),
            ("haal", &[("hai", 9.9), ("chaal", 9.4)]),
            ("kaise", &[("ho", 9.9), ("hain", 9.5), ("karna", 9.0), ("lag", 8.7)]),
            ("kahan", &[("ho", 9.8), ("hai", 9.6), ("ja", 9.2), ("pahunche", 8.9)]),
            ("kab", &[("aa", 9.5), ("milte", 9.3), ("tak", 9.2), ("start", 8.8)]),
            ("theek", &[("hai", 9.9), ("hoon", 9.6), ("tha", 9.0), ("lag", 8.7)]),
            ("thik", &[("hai", 9.9), ("hoon", 9.5)]),
            ("accha", &[("hai", 9.7), ("laga", 9.5), ("bhai", 9.4), ("theek", 9.1)]),
            ("achha", &[("hai", 9.7), ("laga", 9.4), ("yaar", 9.2)]),
            ("bahut", &[("accha", 9.8), ("badhiya", 9.6), ("zyada", 9.3), ("der", 9.0), ("shukriya", 8.9)]),
            ("bohot", &[("accha", 9.7), ("mast", 9.5), ("zyada", 9.2)]),
            ("bhai", &[("kya", 9.6), ("sun", 9.4), ("kal", 9.2), ("abhi", 9.0), ("please", 8.8)]),
            ("yaar", &[("kya", 9.5), ("kal", 9.3), ("bahut", 9.1), ("abhi", 8.9)]),
            ("main", &[("abhi", 9.7), ("kal", 9.4), ("ghar", 9.3), ("aa", 9.1), ("theek", 9.0)]),
            ("mein", &[("hoon", 9.6), ("hu", 9.5), ("aa", 9.1), ("nahi", 9.0)]),
            ("aap", &[("kaise", 9.8), ("kahan", 9.4), ("theek", 9.2), ("batao", 9.0)]),
            ("tum", &[("kaise", 9.7), ("kahan", 9.4), ("kab", 9.1), ("kya", 9.0)]),
            ("chalo", &[("phir", 9.6), ("kal", 9.4), ("milte", 9.3), ("bhai", 9.1), ("chai", 8.8)]),
            ("kal", &[("milte", 9.8), ("subah", 9.5), ("shaam", 9.3), ("baat", 9.1), ("office", 8.9)]),
            ("aaj", &[("shaam", 9.6), ("raat", 9.4), ("office", 9.1), ("ghar", 8.9), ("meeting", 8.7)]),
            ("abhi", &[("ghar", 9.5), ("office", 9.3), ("free", 9.2), ("busy", 9.1), ("aa", 9.0)]),
            ("koi", &[("baat", 9.9), ("problem", 9.6), ("dikkat", 9.5), ("tension", 9.2)]),
            ("baat", &[("nahi", 9.7), ("hai", 9.5), ("karni", 9.3), ("suno", 9.0)]),
            ("ghar", &[("par", 9.7), ("pahunch", 9.5), ("ja", 9.3), ("mein", 9.1), ("aa", 9.0)]),
            ("pahunch", &[("gaya", 9.8), ("gayi", 9.6), ("raha", 9.2)]),
            ("raha", &[("hoon", 9.9), ("hu", 9.7), ("tha", 9.2), ("hai", 9.0)]),
            ("rahi", &[("hoon", 9.8), ("hu", 9.6), ("thi", 9.2), ("hai", 9.0)]),
            ("kar", &[("raha", 9.7), ("rahi", 9.5), ("do", 9.3), ("dunga", 9.2), ("lo", 9.0)]),
            ("nahi", &[("hai", 9.7), ("pata", 9.6), ("yaar", 9.3), ("bhai", 9.2), ("ho", 9.0)]),
            ("sab", &[("theek", 9.9), ("badhiya", 9.6), ("mast", 9.3), ("log", 9.1)]),
            ("mera", &[("naam", 9.5), ("ghar", 9.3), ("phone", 9.2), ("kaam", 9.0)]),
            ("meri", &[("baat", 9.6), ("family", 9.2), ("class", 9.0)]),
            ("jaldi", &[("aao", 9.6), ("karo", 9.4), ("milte", 9.2), ("batao", 9.1)]),
            ("thoda", &[("time", 9.6), ("ruk", 9.4), ("wait", 9.3), ("der", 9.1)]),
            ("batao", &[("kya", 9.5), ("bhai", 9.2), ("kab", 9.1), ("kahan", 9.0)]),
            ("tension", &[("mat", 9.8), ("nahi", 9.4)]),
            ("mat", &[("lo", 9.7), ("karo", 9.6), ("bhoolna", 9.2)]),
        ];
        for &(prev, nexts) in pairs {
            self.bigrams.insert(prev.to_string(), nexts.to_vec());
        }
    }

    /// Learns a word locally (called ONLY when incognito is false and user enabled local learning).
    pub fn learn_word(&mut self, word: &str) {
        let clean = word.trim();
        if clean.len() < 2 || clean.len() > 36 || clean.chars().any(|c| c.is_ascii_digit()) {
            return;
        }
        let lower = clean.to_lowercase();
        let entry = self.personal.entry(lower).or_insert(5.2);
        *entry = (*entry + 0.45).min(10.5);
    }

    pub fn forget_personal_word(&mut self, word: &str) -> bool {
        self.personal.remove(&word.to_lowercase()).is_some()
    }

    pub fn wipe_personal_dictionary(&mut self) {
        self.personal.clear();
    }

    pub fn personal_vocab_size(&self) -> usize {
        self.personal.len()
    }

    pub fn list_personal_words(&self) -> Vec<String> {
        let mut list: Vec<(&String, &f32)> = self.personal.iter().collect();
        list.sort_by(|a, b| b.1.partial_cmp(a.1).unwrap_or(std::cmp::Ordering::Equal));
        list.into_iter().map(|(w, _)| w.clone()).collect()
    }

    /// Checks whether a word exists in any active language or personal vocabulary.
    pub fn contains_word(&self, word: &str, active_langs: &[LanguageId]) -> bool {
        let lower = word.to_lowercase();
        if self.personal.contains_key(&lower) {
            return true;
        }
        active_langs
            .iter()
            .any(|lang| self.dicts.get(lang).map(|m| m.contains_key(&lower)).unwrap_or(false))
    }

    /// Zero-Mistake Space-Slip Auto-Splitter!
    /// Catches both missed spaces (`goodmorning` -> `good morning`) AND accidental `b`/`n`/`v` taps
    /// right above the spacebar (`thankbyou` -> `thank you`, `thevquick` -> `the quick`)!
    pub fn try_split_missed_space(
        &self,
        raw: &str,
        active_langs: &[LanguageId],
    ) -> Option<String> {
        let w = raw.to_lowercase();
        if w.len() < 4 || self.contains_word(&w, active_langs) {
            return None;
        }

        let score_word = |part: &str| -> Option<f32> {
            if let Some(&s) = self.personal.get(part) {
                return Some(s + 0.5);
            }
            active_langs
                .iter()
                .filter_map(|l| self.dicts.get(l).and_then(|m| m.get(part).copied()))
                .max_by(|a, b| a.partial_cmp(b).unwrap_or(std::cmp::Ordering::Equal))
        };

        let mut best: Option<(String, f32)> = None;
        let bytes = w.as_bytes();
        if !w.is_ascii() {
            return None;
        }

        // Case 1: Direct missed space ("helloworld" -> "hello world")
        for i in 2..(bytes.len() - 1) {
            let left = &w[..i];
            let right = &w[i..];
            if let (Some(sl), Some(sr)) = (score_word(left), score_word(right)) {
                let total = sl + sr + 1.0;
                if best.as_ref().map(|b| total > b.1).unwrap_or(true) {
                    best = Some((format!("{} {}", left, right), total));
                }
            }
        }

        // Case 2: Accidental v/b/n hit instead of spacebar ("thankbyou" -> "thank you")
        for i in 2..(bytes.len() - 2) {
            if matches!(bytes[i], b'v' | b'b' | b'n') {
                let left = &w[..i];
                let right = &w[(i + 1)..];
                if let (Some(sl), Some(sr)) = (score_word(left), score_word(right)) {
                    let total = sl + sr + 0.4;
                    if best.as_ref().map(|b| total > b.1).unwrap_or(true) {
                        best = Some((format!("{} {}", left, right), total));
                    }
                }
            }
        }

        best.map(|(s, _)| s)
    }

    /// Yields `(word, freq_prior)` across all simultaneously active languages + personal vocab (for SwipeDecoder).
    pub fn active_words<'a>(&'a self, active_langs: &[LanguageId]) -> Vec<(&'a str, f32)> {
        let mut out = Vec::with_capacity(600);
        for lang in active_langs {
            if let Some(map) = self.dicts.get(lang) {
                for (w, &score) in map {
                    out.push((w.as_str(), score));
                }
            }
        }
        for (w, &score) in &self.personal {
            out.push((w.as_str(), score + 0.8));
        }
        out
    }

    /// Computes normalized probability distribution over the next character given `prefix`,
    /// powering the Microsoft Lumia Bayesian Dynamic Hitbox expansion engine!
    pub fn next_char_probabilities(
        &self,
        prefix: &str,
        active_langs: &[LanguageId],
    ) -> HashMap<char, f32> {
        let mut weights: HashMap<char, f32> = HashMap::new();
        let p = prefix.to_lowercase();

        let mut accumulate = |word: &str, freq: f32| {
            if p.is_empty() {
                if let Some(ch) = word.chars().next() {
                    *weights.entry(ch).or_insert(0.0) += freq.exp().min(5000.0);
                }
            } else if let Some(rest) = word.strip_prefix(&p) {
                if let Some(next_ch) = rest.chars().next() {
                    *weights.entry(next_ch).or_insert(0.0) += freq.exp().min(5000.0);
                }
            }
        };

        for lang in active_langs {
            if let Some(map) = self.dicts.get(lang) {
                for (w, &score) in map {
                    accumulate(w, score);
                }
            }
        }
        for (w, &score) in &self.personal {
            accumulate(w, score + 0.6);
        }

        let total: f32 = weights.values().sum();
        if total > 0.0 {
            for v in weights.values_mut() {
                *v /= total;
            }
        }
        weights
    }

    /// Returns ranked prefix completions & edit-distance-1..2 autocorrections across simultaneous languages!
    pub fn predict_completions(
        &self,
        prefix: &str,
        active_langs: &[LanguageId],
        limit: usize,
    ) -> Vec<(String, f32, bool)> {
        let p = prefix.to_lowercase();
        if p.is_empty() {
            return Vec::new();
        }

        let mut scored: HashMap<String, (f32, bool)> = HashMap::new();
        let mut consider = |word: &str, prior: f32| {
            if word == p {
                scored.insert(word.to_string(), (prior + 4.0, false));
                return;
            }
            if word.starts_with(&p) {
                let len_penalty = (word.len() - p.len()) as f32 * 0.25;
                let s = prior + 2.4 - len_penalty;
                scored
                    .entry(word.to_string())
                    .and_modify(|e| {
                        if s > e.0 {
                            *e = (s, false);
                        }
                    })
                    .or_insert((s, false));
            } else if p.len() >= 2 && (word.len() as isize - p.len() as isize).abs() <= 2 {
                let d = damerau_levenshtein(&p, word);
                if d <= 2 && (d == 1 || p.len() >= 4) {
                    let s = prior - (d as f32 * 3.1);
                    scored
                        .entry(word.to_string())
                        .and_modify(|e| {
                            if s > e.0 {
                                *e = (s, true);
                            }
                        })
                        .or_insert((s, true));
                }
            }
        };

        for lang in active_langs {
            if let Some(map) = self.dicts.get(lang) {
                for (w, &freq) in map {
                    consider(w, freq);
                }
            }
        }
        for (w, &freq) in &self.personal {
            consider(w, freq + 1.0);
        }

        let mut ranked: Vec<(String, f32, bool)> = scored
            .into_iter()
            .map(|(w, (s, is_corr))| (w, s, is_corr))
            .collect();
        ranked.sort_by(|a, b| b.1.partial_cmp(&a.1).unwrap_or(std::cmp::Ordering::Equal));
        ranked.truncate(limit);
        ranked
    }

    /// Predicts the next word after a completed space using the local bigram language model.
    pub fn predict_next_words(&self, prev_word: &str, limit: usize) -> Vec<(String, f32)> {
        let key = prev_word.trim().to_lowercase();
        if let Some(list) = self.bigrams.get(&key) {
            return list
                .iter()
                .take(limit)
                .map(|&(w, s)| (w.to_string(), s))
                .collect();
        }
        vec![
            ("I".to_string(), 7.0),
            ("the".to_string(), 6.8),
            ("and".to_string(), 6.5),
            ("to".to_string(), 6.2),
        ]
        .into_iter()
        .take(limit)
        .collect()
    }
}

/// Optimal String Alignment / Damerau-Levenshtein edit distance (catches adjacent transpositions like "teh" -> "the" at cost 1!).
pub fn damerau_levenshtein(a: &str, b: &str) -> usize {
    let a: Vec<char> = a.chars().collect();
    let b: Vec<char> = b.chars().collect();
    let m = a.len();
    let n = b.len();
    if m == 0 {
        return n;
    }
    if n == 0 {
        return m;
    }

    let mut dp = vec![vec![0usize; n + 1]; m + 1];
    for i in 0..=m {
        dp[i][0] = i;
    }
    for j in 0..=n {
        dp[0][j] = j;
    }
    for i in 1..=m {
        for j in 1..=n {
            let cost = usize::from(a[i - 1] != b[j - 1]);
            let mut val = (dp[i - 1][j] + 1)
                .min(dp[i][j - 1] + 1)
                .min(dp[i - 1][j - 1] + cost);
            if i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1] {
                val = val.min(dp[i - 2][j - 2] + 1);
            }
            dp[i][j] = val;
        }
    }
    dp[m][n]
}

const CORE_EN_WORDS: &[&str] = &[
    "the", "be", "to", "of", "and", "a", "in", "that", "have", "i", "it", "for", "not", "on",
    "with", "he", "as", "you", "do", "at", "this", "but", "his", "by", "from", "they", "we",
    "say", "her", "she", "or", "an", "will", "my", "one", "all", "would", "there", "their",
    "what", "so", "up", "out", "if", "about", "who", "get", "which", "go", "me", "when", "make",
    "can", "like", "time", "no", "just", "him", "know", "take", "people", "into", "year", "your",
    "good", "some", "could", "them", "see", "other", "than", "then", "now", "look", "only",
    "come", "its", "over", "think", "also", "back", "after", "use", "two", "how", "our", "work",
    "first", "well", "way", "even", "new", "want", "because", "any", "these", "give", "day",
    "most", "us", "hello", "hey", "thanks", "thank", "please", "sorry", "yes", "okay", "great",
    "awesome", "perfect", "privacy", "secure", "keyboard", "android", "rust", "fast", "clean",
    "phone", "foldable", "passport", "screen", "glass", "design", "focus", "mode", "today",
    "tomorrow", "tonight", "morning", "evening", "night", "weekend", "meeting", "project",
    "schedule", "email", "message", "reply", "update", "review", "confirm", "share", "send",
    "received", "submitted", "results", "waiting", "sleep", "positive", "appreciate", "friend",
    "family", "home", "office", "coffee", "lunch", "dinner", "movie", "movies", "music", "book",
    "quick", "brown", "fox", "jumps", "jumped", "lazy", "dog", "human", "precision", "zero",
    "tracking", "offline", "encrypted", "clipboard", "grammar", "voice", "typing", "swipe",
    "glide", "language", "english", "spanish", "french", "german", "arabic", "hindi", "russian",
    "really", "actually", "definitely", "probably", "maybe", "always", "never", "sometimes",
    "everything", "nothing", "something", "someone", "everyone", "anyone", "somewhere", "anywhere",
    "before", "during", "between", "through", "without", "within", "around", "under", "above",
    "better", "best", "faster", "fastest", "smarter", "smart", "simple", "beautiful", "smooth",
    "fluid", "modern", "minimal", "apple", "lumia", "swift", "samsung", "google", "yandex",
    "build", "building", "built", "create", "created", "feature", "features", "settings", "theme",
    "light", "dark", "clear", "check", "checked", "help", "helping", "happy", "excited", "love",
    "ready", "done", "start", "starting", "finish", "finished", "working", "talking", "writing",
    "reading", "thinking", "going", "coming", "looking", "feeling", "trying", "making", "getting",
    "world", "free", "open", "local", "device", "native", "engine", "system", "studio", "overview",
    "don't", "can't", "won't", "i'm", "it's", "you're", "they're", "we're", "that's", "there's",
    "couldn't", "wouldn't", "shouldn't", "doesn't", "didn't", "isn't", "aren't", "haven't",
];

const CORE_ES_WORDS: &[&str] = &[
    "hola", "gracias", "por", "favor", "buenos", "días", "buenas", "noches", "tardes", "cómo",
    "estás", "bien", "todo", "mucho", "tiempo", "mañana", "hoy", "ahora", "siempre", "nunca",
    "amigo", "familia", "casa", "trabajo", "proyecto", "mensaje", "teléfono", "privacidad",
    "teclado", "rápido", "perfecto", "claro", "claro", "genial", "vamos", "quiero", "puedo",
    "tengo", "para", "con", "sin", "sobre", "entre", "hasta", "desde", "donde", "cuando", "porque",
];

const CORE_FR_WORDS: &[&str] = &[
    "bonjour", "merci", "salut", "bonsoir", "comment", "allez", "bien", "très", "beaucoup",
    "demain", "aujourd'hui", "maintenant", "toujours", "jamais", "ami", "famille", "maison",
    "travail", "projet", "message", "téléphone", "clavier", "rapide", "parfait", "super",
    "d'accord", "pourquoi", "quand", "avec", "sans", "pour", "dans", "mais", "aussi", "encore",
];

const CORE_DE_WORDS: &[&str] = &[
    "hallo", "danke", "bitte", "guten", "morgen", "abend", "nacht", "wie", "geht", "gut", "sehr",
    "heute", "morgen", "jetzt", "immer", "nie", "freund", "familie", "haus", "arbeit", "projekt",
    "nachricht", "telefon", "tastatur", "schnell", "perfekt", "klar", "super", "warum", "wann",
    "mit", "ohne", "für", "und", "oder", "aber", "auch", "noch", "schon", "wirklich", "einfach",
];

/// High-frequency Romanized Hindi / Hinglish dictionary for seamless code-switching typing & swiping.
const CORE_HINGLISH_WORDS: &[&str] = &[
    "kya", "hai", "hain", "nahi", "nahin", "haan", "hoon", "hu", "tha", "thi", "the", "ho",
    "aur", "bhi", "toh", "par", "mein", "main", "hum", "tum", "aap", "woh", "yeh", "ye", "wo",
    "ka", "ki", "ke", "ko", "se", "ne", "pe", "bhai", "yaar", "dost", "arre", "arey", "oye",
    "accha", "achha", "theek", "thik", "bahut", "bohot", "badhiya", "badiya", "mast", "zabardast",
    "bindaas", "pakka", "bilkul", "zaroor", "shayad", "sach", "asli", "sahi", "galat", "sab",
    "kuch", "koi", "kaise", "kaisa", "kaisi", "kahan", "kaha", "kab", "kaun", "kyun", "kyu",
    "kitna", "kitni", "kitne", "haal", "chaal", "scene", "baat", "kaam", "ghar", "kal", "aaj",
    "abhi", "baad", "pehle", "subah", "shaam", "raat", "dophar", "waqt", "der", "jaldi", "aaram",
    "dheere", "thoda", "thodi", "zyada", "jyada", "kam", "bada", "chhota", "chota", "naya", "purana",
    "mera", "meri", "mere", "tera", "teri", "tere", "tumhara", "tumhari", "apka", "aapka", "aapki",
    "hamara", "hamari", "uska", "uski", "unka", "unki", "apna", "apni", "kar", "karo", "karna",
    "karne", "karni", "kiya", "kiye", "karunga", "karungi", "karenge", "karta", "karti", "karte",
    "raha", "rahi", "rahe", "hoga", "hogi", "honge", "hona", "hone", "hota", "hoti", "hote",
    "gaya", "gayi", "gaye", "ja", "jao", "jana", "jaunga", "jaungi", "aaya", "aayi", "aaye",
    "aa", "aao", "aana", "aaunga", "aaungi", "mila", "mili", "mile", "milte", "milenge", "milega",
    "pahunch", "pahunche", "pahuncha", "chalo", "chal", "chalte", "chalega", "ruk", "ruko",
    "dekh", "dekho", "dekha", "sun", "suno", "suna", "bol", "bolo", "bola", "bata", "batao",
    "bataya", "samajh", "samjha", "samjhe", "lag", "lagta", "lagti", "laga", "chahiye", "sakta",
    "sakti", "sakte", "pata", "maloom", "dikkat", "pareshani", "tension", "mat", "bhool", "bhoolna",
    "yaad", "soch", "socha", "liya", "diya", "dena", "dunga", "lena", "lunga", "bhej", "bhejo",
    "bheja", "paani", "pani", "chai", "coffee", "khana", "nashta", "bhook", "neend", "paisa",
    "paise", "kharcha", "shukriya", "dhanyavaad", "namaste", "pranam", "maaf", "alvida", "pyaar",
    "pyar", "dil", "khushi", "khush", "gussa", "maza", "mazza", "masti", "jugaad", "timepass",
    "bakwaas", "faltu", "bewakoof", "pagal", "naam", "zindagi", "duniya", "sapna", "mehnat",
    "safar", "jagah", "raasta", "sadak", "gaadi", "train", "metro", "traffic", "baarish", "barish",
    "garmi", "sardi", "mausam", "hawa", "dhoop", "mummy", "papa", "bhaiya", "didi", "beta",
    "beti", "dada", "dadi", "nana", "nani", "family", "office", "college", "school", "class",
    "exam", "meeting", "project", "phone", "call", "message", "reply", "send", "photo", "video",
    "wait", "free", "busy", "ready", "done", "problem", "sorry", "please", "thanks", "okay",
    "haanji", "ji", "saath", "akela", "seedha", "upar", "neeche", "andar", "bahar", "paas",
    "door", "pehla", "dusra", "aakhri", "ek", "do", "teen", "chaar", "paanch", "chhah", "saat",
    "aath", "nau", "das", "sau", "hazaar", "lakh", "crore", "rupaye", "baje", "ghanta", "minute",
    "din", "mahina", "saal", "hafta", "somwar", "mangalwar", "budhwar", "shukrawar", "shanivar",
    "ravivar", "birthday", "party", "weekend", "plan", "trip", "movie", "gaana", "khayal",
];
