use serde::{Deserialize, Serialize};

/// Supported languages across 1-Key Offline, Proton Privacy, DeepL, Google Translate, and Microsoft Bing.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize, Default)]
pub enum TranslateLang {
    #[default]
    Auto,
    English,
    Spanish,
    French,
    German,
    Portuguese,
    Italian,
    Russian,
    Arabic,
    Hindi,
    Hinglish,
    Japanese,
    ChineseSimplified,
    Korean,
    Turkish,
    Dutch,
}

impl TranslateLang {
    /// ISO 639-1 / BCP-47 code used by Google Translate, Microsoft Bing, and Proton.
    pub fn iso_code(self) -> &'static str {
        match self {
            Self::Auto => "auto",
            Self::English => "en",
            Self::Spanish => "es",
            Self::French => "fr",
            Self::German => "de",
            Self::Portuguese => "pt",
            Self::Italian => "it",
            Self::Russian => "ru",
            Self::Arabic => "ar",
            Self::Hindi => "hi",
            Self::Hinglish => "hi-Latn",
            Self::Japanese => "ja",
            Self::ChineseSimplified => "zh-Hans",
            Self::Korean => "ko",
            Self::Turkish => "tr",
            Self::Dutch => "nl",
        }
    }

    /// DeepL API v2 target language code.
    pub fn deepl_code(self) -> &'static str {
        match self {
            Self::Auto => "AUTO",
            Self::English => "EN-US",
            Self::Spanish => "ES",
            Self::French => "FR",
            Self::German => "DE",
            Self::Portuguese => "PT-BR",
            Self::Italian => "IT",
            Self::Russian => "RU",
            Self::Arabic => "AR",
            Self::Hindi => "HI",
            Self::Hinglish => "HI",
            Self::Japanese => "JA",
            Self::ChineseSimplified => "ZH-HANS",
            Self::Korean => "KO",
            Self::Turkish => "TR",
            Self::Dutch => "NL",
        }
    }

    pub fn display_name(self) -> &'static str {
        match self {
            Self::Auto => "Auto Detect",
            Self::English => "English",
            Self::Spanish => "Español",
            Self::French => "Français",
            Self::German => "Deutsch",
            Self::Portuguese => "Português",
            Self::Italian => "Italiano",
            Self::Russian => "Русский",
            Self::Arabic => "العربية",
            Self::Hindi => "हिन्दी",
            Self::Hinglish => "Hinglish",
            Self::Japanese => "日本語",
            Self::ChineseSimplified => "中文",
            Self::Korean => "한국어",
            Self::Turkish => "Türkçe",
            Self::Dutch => "Nederlands",
        }
    }

    pub fn is_rtl(self) -> bool {
        matches!(self, Self::Arabic)
    }

    pub fn supports_formality(self) -> bool {
        matches!(
            self,
            Self::German
                | Self::French
                | Self::Italian
                | Self::Spanish
                | Self::Dutch
                | Self::Portuguese
                | Self::Russian
                | Self::Japanese
                | Self::Hindi
                | Self::Hinglish
        )
    }
}

/// Instant 100% offline Unicode script + function-word language detector.
pub fn detect_language(text: &str) -> TranslateLang {
    let trimmed = text.trim();
    if trimmed.is_empty() {
        return TranslateLang::English;
    }

    let mut cyrillic = 0usize;
    let mut arabic = 0usize;
    let mut devanagari = 0usize;
    let mut kana = 0usize;
    let mut hangul = 0usize;
    let mut han = 0usize;

    for ch in trimmed.chars() {
        let cp = ch as u32;
        match cp {
            0x0400..=0x04FF => cyrillic += 1,
            0x0600..=0x06FF => arabic += 1,
            0x0900..=0x097F => devanagari += 1,
            0x3040..=0x30FF => kana += 1,
            0xAC00..=0xD7AF => hangul += 1,
            0x4E00..=0x9FFF => han += 1,
            _ => {}
        }
    }

    if devanagari > 0 {
        return TranslateLang::Hindi;
    }
    if arabic > 0 {
        return TranslateLang::Arabic;
    }
    if cyrillic > 0 {
        return TranslateLang::Russian;
    }
    if kana > 0 {
        return TranslateLang::Japanese;
    }
    if hangul > 0 {
        return TranslateLang::Korean;
    }
    if han > 0 {
        return TranslateLang::ChineseSimplified;
    }

    // Latin-script language disambiguation via diacritics + stopword density
    let lower = trimmed.to_lowercase();
    let tokens: Vec<&str> = lower
        .split(|c: char| !c.is_alphabetic() && c != '\'')
        .filter(|s| !s.is_empty())
        .collect();

    let score_for = |markers: &[&str]| -> usize {
        tokens.iter().filter(|t| markers.contains(t)).count()
    };

    let mut scores = [
        (
            TranslateLang::Spanish,
            score_for(&["hola", "gracias", "por", "favor", "que", "como", "estas", "estás", "buenos", "días", "mañana", "para", "con", "pero", "donde", "quiero", "muy"])
                + usize::from(lower.contains('ñ') || lower.contains('¿') || lower.contains('¡')) * 3,
        ),
        (
            TranslateLang::French,
            score_for(&["bonjour", "merci", "salut", "comment", "vous", "avec", "pour", "très", "demain", "je", "suis", "est", "une", "les", "des", "bonsoir"])
                + usize::from(lower.contains('ç') || lower.contains('œ')) * 3,
        ),
        (
            TranslateLang::German,
            score_for(&["hallo", "danke", "bitte", "guten", "morgen", "wie", "geht", "ich", "und", "nicht", "das", "ist", "sie", "wir", "sehr", "heute"])
                + usize::from(lower.contains('ß') || lower.contains('ü') || lower.contains('ä') || lower.contains('ö')) * 2,
        ),
        (
            TranslateLang::Portuguese,
            score_for(&["olá", "ola", "obrigado", "obrigada", "você", "voce", "tudo", "bem", "bom", "dia", "não", "nao", "para", "com", "muito"])
                + usize::from(lower.contains('ã') || lower.contains('õ')) * 3,
        ),
        (
            TranslateLang::Italian,
            score_for(&["ciao", "grazie", "prego", "buongiorno", "come", "stai", "molto", "bene", "sono", "che", "non", "per", "con", "domani"]),
        ),
        (
            TranslateLang::Turkish,
            score_for(&["merhaba", "teşekkürler", "nasılsın", "evet", "hayır", "lütfen", "günaydın", "iyi", "çok", "bir", "ve"])
                + usize::from(lower.contains('ğ') || lower.contains('ş') || lower.contains('ı')) * 3,
        ),
        (
            TranslateLang::Hinglish,
            score_for(&[
                "kya", "hai", "hain", "nahi", "nahin", "haan", "hoon", "hu", "bhai", "yaar",
                "accha", "achha", "theek", "thik", "bahut", "bohot", "kal", "aaj", "abhi",
                "ghar", "kaam", "mera", "meri", "mere", "tera", "teri", "aap", "tum", "hum",
                "mein", "aur", "bhi", "toh", "kaise", "kahan", "kab", "kyu", "kyun", "raha",
                "rahi", "gaya", "gayi", "chalo", "milte", "baat", "batao", "karo", "kar",
                "haanji", "shukriya", "namaste", "mast", "pakka", "bilkul", "dikkat", "paani",
                "chai", "khana", "jaldi", "thoda", "zyada", "sab", "kuch", "koi", "haal",
            ]) * 2,
        ),
        (
            TranslateLang::English,
            score_for(&["the", "and", "you", "that", "for", "with", "this", "have", "hello", "thanks", "please", "how", "are", "what", "good", "morning", "my", "is"]),
        ),
    ];

    scores.sort_by(|a, b| b.1.cmp(&a.1));
    if scores[0].1 > 0 {
        scores[0].0
    } else {
        TranslateLang::English
    }
}
