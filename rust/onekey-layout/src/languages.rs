use serde::{Deserialize, Serialize};

/// Supported primary and simultaneous multilingual language codes.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize, Default)]
pub enum LanguageId {
    #[default]
    English,
    Spanish,
    French,
    German,
    Russian,
    Arabic,
    Hindi,
    Hinglish,
    Portuguese,
    Italian,
    Turkish,
}

impl LanguageId {
    pub fn short_code(self) -> &'static str {
        match self {
            LanguageId::English => "EN",
            LanguageId::Spanish => "ES",
            LanguageId::French => "FR",
            LanguageId::German => "DE",
            LanguageId::Russian => "RU",
            LanguageId::Arabic => "AR",
            LanguageId::Hindi => "HI",
            LanguageId::Hinglish => "HG",
            LanguageId::Portuguese => "PT",
            LanguageId::Italian => "IT",
            LanguageId::Turkish => "TR",
        }
    }

    pub fn display_name(self) -> &'static str {
        match self {
            LanguageId::English => "English",
            LanguageId::Spanish => "Español",
            LanguageId::French => "Français",
            LanguageId::German => "Deutsch",
            LanguageId::Russian => "Русский",
            LanguageId::Arabic => "العربية",
            LanguageId::Hindi => "हिन्दी",
            LanguageId::Hinglish => "Hinglish",
            LanguageId::Portuguese => "Português",
            LanguageId::Italian => "Italiano",
            LanguageId::Turkish => "Türkçe",
        }
    }

    pub fn is_rtl(self) -> bool {
        matches!(self, LanguageId::Arabic)
    }

    pub fn default_variant(self) -> LayoutVariant {
        match self {
            LanguageId::French => LayoutVariant::Azerty,
            LanguageId::German => LayoutVariant::Qwertz,
            LanguageId::Russian => LayoutVariant::CyrillicJcuken,
            LanguageId::Arabic => LayoutVariant::ArabicStandard,
            LanguageId::Hindi => LayoutVariant::HindiInscript,
            _ => LayoutVariant::Qwerty,
        }
    }
}

/// Physical key-arrangement variant.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize, Default)]
pub enum LayoutVariant {
    #[default]
    Qwerty,
    Azerty,
    Qwertz,
    Dvorak,
    Colemak,
    Workman,
    Programmer,
    CyrillicJcuken,
    ArabicStandard,
    HindiInscript,
}

/// Active keyboard character layer.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize, Default)]
pub enum LayoutLayer {
    #[default]
    AlphaLower,
    AlphaUpper,
    AlphaCapsLock,
    SymbolsPrimary,
    SymbolsSecondary,
    Numpad,
}

/// Logical key definition before screen geometry projection.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct PhysicalKeySpec {
    pub primary: String,
    pub secondary: Option<String>,
    pub flick_up: Option<String>,
    pub alternates: Vec<String>,
    pub weight: f32,
}

impl PhysicalKeySpec {
    pub fn letter(ch: &str, hint: Option<&str>, alts: &[&str]) -> Self {
        Self {
            primary: ch.to_string(),
            secondary: hint.map(|s| s.to_string()),
            flick_up: hint.map(|s| s.to_string()),
            alternates: alts.iter().map(|s| s.to_string()).collect(),
            weight: 1.0,
        }
    }

    pub fn sym(ch: &str, alts: &[&str]) -> Self {
        Self {
            primary: ch.to_string(),
            secondary: None,
            flick_up: alts.first().map(|s| s.to_string()),
            alternates: alts.iter().map(|s| s.to_string()).collect(),
            weight: 1.0,
        }
    }
}

fn alts_for_latin(ch: char) -> &'static [&'static str] {
    match ch {
        'a' => &["à", "á", "â", "ä", "æ", "ã", "å", "ā"],
        'c' => &["ç", "ć", "č"],
        'd' => &["ď", "đ"],
        'e' => &["è", "é", "ê", "ë", "ē", "ė", "ę"],
        'g' => &["ğ", "ġ"],
        'i' => &["ì", "í", "î", "ï", "ī", "į", "ı"],
        'l' => &["ł", "ĺ", "ľ"],
        'n' => &["ñ", "ń", "ň"],
        'o' => &["ò", "ó", "ô", "ö", "œ", "ø", "õ", "ō"],
        'r' => &["ř", "ŕ"],
        's' => &["ß", "ś", "š", "ş"],
        't' => &["ť", "ț"],
        'u' => &["ù", "ú", "û", "ü", "ū", "ů"],
        'y' => &["ÿ", "ý"],
        'z' => &["ž", "ź", "ż"],
        _ => &[],
    }
}

fn build_latin_rows(r1: &str, r2: &str, r3: &str) -> Vec<Vec<PhysicalKeySpec>> {
    let hints_r1 = ["1", "2", "3", "4", "5", "6", "7", "8", "9", "0"];
    let hints_r2 = ["@", "#", "$", "_", "&", "-", "+", "(", ")", "/"];
    let hints_r3 = ["*", "\"", "'", ":", ";", "!", "?", "~", "`"];

    let build_row = |chars: &str, hints: &[&str]| -> Vec<PhysicalKeySpec> {
        chars
            .chars()
            .enumerate()
            .map(|(i, c)| {
                let s = c.to_string();
                let hint = hints.get(i).copied();
                PhysicalKeySpec::letter(&s, hint, alts_for_latin(c))
            })
            .collect()
    };

    vec![
        build_row(r1, &hints_r1),
        build_row(r2, &hints_r2),
        build_row(r3, &hints_r3),
    ]
}

/// Returns the 3 core alpha/symbol rows for the requested variant and layer.
pub fn rows_for(variant: LayoutVariant, layer: LayoutLayer, language: LanguageId) -> Vec<Vec<PhysicalKeySpec>> {
    match layer {
        LayoutLayer::SymbolsPrimary => vec![
            vec![
                PhysicalKeySpec::sym("1", &["¹", "½", "⅓", "¼"]),
                PhysicalKeySpec::sym("2", &["²", "⅔"]),
                PhysicalKeySpec::sym("3", &["³", "¾"]),
                PhysicalKeySpec::sym("4", &["⁴"]),
                PhysicalKeySpec::sym("5", &["⁵"]),
                PhysicalKeySpec::sym("6", &["⁶"]),
                PhysicalKeySpec::sym("7", &["⁷"]),
                PhysicalKeySpec::sym("8", &["⁸"]),
                PhysicalKeySpec::sym("9", &["⁹"]),
                PhysicalKeySpec::sym("0", &["⁰", "°", "∅"]),
            ],
            vec![
                PhysicalKeySpec::sym("@", &[]),
                PhysicalKeySpec::sym("#", &["№"]),
                PhysicalKeySpec::sym("$", &["€", "£", "¥", "₹", "₩", "₿", "¢"]),
                PhysicalKeySpec::sym("_", &["—", "–"]),
                PhysicalKeySpec::sym("&", &["§"]),
                PhysicalKeySpec::sym("-", &["–", "—", "•", "±"]),
                PhysicalKeySpec::sym("+", &["±", "×", "÷", "≈", "≠"]),
                PhysicalKeySpec::sym("(", &["[", "{", "<", "«"]),
                PhysicalKeySpec::sym(")", &["]", "}", ">", "»"]),
                PhysicalKeySpec::sym("/", &["\\", "÷"]),
            ],
            vec![
                PhysicalKeySpec::sym("*", &["×", "•", "★", "†"]),
                PhysicalKeySpec::sym("\"", &["“", "”", "«", "»"]),
                PhysicalKeySpec::sym("'", &["‘", "’", "`"]),
                PhysicalKeySpec::sym(":", &["∶"]),
                PhysicalKeySpec::sym(";", &[]),
                PhysicalKeySpec::sym("!", &["¡", "‼"]),
                PhysicalKeySpec::sym("?", &["¿", "‽"]),
            ],
        ],
        LayoutLayer::SymbolsSecondary => vec![
            vec![
                PhysicalKeySpec::sym("~", &["≈"]),
                PhysicalKeySpec::sym("`", &[]),
                PhysicalKeySpec::sym("|", &["¦"]),
                PhysicalKeySpec::sym("•", &["◦", "▪", "▸"]),
                PhysicalKeySpec::sym("√", &["∛"]),
                PhysicalKeySpec::sym("π", &["τ", "θ", "λ", "μ", "Ω"]),
                PhysicalKeySpec::sym("÷", &[]),
                PhysicalKeySpec::sym("×", &[]),
                PhysicalKeySpec::sym("§", &["¶"]),
                PhysicalKeySpec::sym("Δ", &["∑", "∫", "∞"]),
            ],
            vec![
                PhysicalKeySpec::sym("£", &[]),
                PhysicalKeySpec::sym("€", &[]),
                PhysicalKeySpec::sym("¥", &[]),
                PhysicalKeySpec::sym("₹", &[]),
                PhysicalKeySpec::sym("^", &["↑", "↓", "←", "→"]),
                PhysicalKeySpec::sym("°", &["℃", "℉"]),
                PhysicalKeySpec::sym("=", &["≠", "≈", "≤", "≥", "≡"]),
                PhysicalKeySpec::sym("{", &[]),
                PhysicalKeySpec::sym("}", &[]),
                PhysicalKeySpec::sym("\\", &[]),
            ],
            vec![
                PhysicalKeySpec::sym("%", &["‰"]),
                PhysicalKeySpec::sym("©", &["®", "™"]),
                PhysicalKeySpec::sym("®", &[]),
                PhysicalKeySpec::sym("™", &[]),
                PhysicalKeySpec::sym("✓", &["✔", "✕", "✗"]),
                PhysicalKeySpec::sym("[", &["⟨"]),
                PhysicalKeySpec::sym("]", &["⟩"]),
            ],
        ],
        LayoutLayer::Numpad => vec![
            vec![
                PhysicalKeySpec::sym("1", &[]),
                PhysicalKeySpec::sym("2", &[]),
                PhysicalKeySpec::sym("3", &[]),
                PhysicalKeySpec::sym("+", &["±"]),
            ],
            vec![
                PhysicalKeySpec::sym("4", &[]),
                PhysicalKeySpec::sym("5", &[]),
                PhysicalKeySpec::sym("6", &[]),
                PhysicalKeySpec::sym("-", &["—"]),
            ],
            vec![
                PhysicalKeySpec::sym("7", &[]),
                PhysicalKeySpec::sym("8", &[]),
                PhysicalKeySpec::sym("9", &[]),
                PhysicalKeySpec::sym("*", &["×", "/"]),
            ],
        ],
        LayoutLayer::AlphaLower | LayoutLayer::AlphaUpper | LayoutLayer::AlphaCapsLock => {
            let mut rows = match variant {
                LayoutVariant::Qwerty => {
                    if language == LanguageId::Spanish {
                        build_latin_rows("qwertyuiop", "asdfghjklñ", "zxcvbnm")
                    } else {
                        build_latin_rows("qwertyuiop", "asdfghjkl", "zxcvbnm")
                    }
                }
                LayoutVariant::Azerty => build_latin_rows("azertyuiop", "qsdfghjklm", "wxcvbn"),
                LayoutVariant::Qwertz => build_latin_rows("qwertzuiop", "asdfghjkl", "yxcvbnm"),
                LayoutVariant::Dvorak => build_latin_rows("',.pyfgcrl", "aoeuidhtns", ";qjkxbmwvz"),
                LayoutVariant::Colemak => build_latin_rows("qwfpgjluy;", "arstdhneio", "zxcvbkm"),
                LayoutVariant::Workman => build_latin_rows("qdrwbjfup;", "ashtgyneoi", "zxmcvkl"),
                LayoutVariant::Programmer => {
                    // Dedicated developer hints: brackets, pipes, quotes, arrows on flick-up!
                    let r1 = [
                        ("q", "!"), ("w", "@"), ("e", "#"), ("r", "$"), ("t", "%"),
                        ("y", "^"), ("u", "&"), ("i", "*"), ("o", "("), ("p", ")"),
                    ];
                    let r2 = [
                        ("a", "~"), ("s", "`"), ("d", "{"), ("f", "}"), ("g", "["),
                        ("h", "]"), ("j", "-"), ("k", "_"), ("l", "="),
                    ];
                    let r3 = [
                        ("z", "<"), ("x", ">"), ("c", "/"), ("v", "\\"), ("b", "|"),
                        ("n", ":"), ("m", ";"),
                    ];
                    vec![
                        r1.iter().map(|(k, h)| PhysicalKeySpec::letter(k, Some(h), &[])).collect(),
                        r2.iter().map(|(k, h)| PhysicalKeySpec::letter(k, Some(h), &[])).collect(),
                        r3.iter().map(|(k, h)| PhysicalKeySpec::letter(k, Some(h), &[])).collect(),
                    ]
                }
                LayoutVariant::CyrillicJcuken => {
                    let mk = |s: &str| {
                        s.chars()
                            .map(|c| PhysicalKeySpec::letter(&c.to_string(), None, &[]))
                            .collect::<Vec<_>>()
                    };
                    vec![
                        mk("йцукенгшщзх"),
                        mk("фывапролджэ"),
                        mk("ячсмитьбю"),
                    ]
                }
                LayoutVariant::ArabicStandard => {
                    let mk = |s: &str| {
                        s.chars()
                            .map(|c| PhysicalKeySpec::letter(&c.to_string(), None, &[]))
                            .collect::<Vec<_>>()
                    };
                    vec![
                        mk("ضصثقفغعهخحج"),
                        mk("شسيبلاتنمكط"),
                        mk("ئءؤرلاىةوزظ"),
                    ]
                }
                LayoutVariant::HindiInscript => {
                    let mk = |items: &[&str]| {
                        items
                            .iter()
                            .map(|s| PhysicalKeySpec::letter(s, None, &[]))
                            .collect::<Vec<_>>()
                    };
                    vec![
                        mk(&["ौ", "ै", "ा", "ी", "ू", "ब", "ह", "ग", "द", "ज"]),
                        mk(&["ो", "े", "्", "ि", "ु", "प", "र", "क", "त", "च"]),
                        mk(&["म", "न", "व", "ल", "स", "य", "श"]),
                    ]
                }
            };

            if matches!(layer, LayoutLayer::AlphaUpper | LayoutLayer::AlphaCapsLock) {
                for row in &mut rows {
                    for key in row {
                        key.primary = key.primary.to_uppercase();
                    }
                }
            }
            rows
        }
    }
}
