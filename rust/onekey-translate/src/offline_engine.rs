use std::collections::HashMap;

use once_cell::sync::Lazy;

use crate::languages::{detect_language, TranslateLang};
use crate::providers::TranslateFormality;

/// High-craft multi-pass 100% offline phrase + idiom + bilingual glossary translator with
/// DeepL-inspired Formal/Informal register adaptation and Microsoft-Bing-inspired Latin transliteration!
pub struct OfflineTranslator;

#[derive(Debug, Clone)]
pub struct OfflineTranslationOutput {
    pub detected_source: TranslateLang,
    pub translated_text: String,
    pub transliteration: Option<String>,
    pub confidence: f32,
    pub matched_phrases: usize,
}

/// Core multi-language phrase bank: English canonical -> target language translations (formal, informal, optional transliteration).
struct PhraseEntry {
    en: &'static str,
    es: (&'static str, &'static str),
    fr: (&'static str, &'static str),
    de: (&'static str, &'static str),
    pt: (&'static str, &'static str),
    it: (&'static str, &'static str),
    ru: (&'static str, &'static str, &'static str),
    ar: (&'static str, &'static str, &'static str),
    hi: (&'static str, &'static str, &'static str),
    ja: (&'static str, &'static str, &'static str),
}

const PHRASE_BANK: &[PhraseEntry] = &[
    PhraseEntry {
        en: "good morning",
        es: ("Buenos días", "Buenos días"),
        fr: ("Bonjour", "Bonjour"),
        de: ("Guten Morgen", "Guten Morgen"),
        pt: ("Bom dia", "Bom dia"),
        it: ("Buongiorno", "Buongiorno"),
        ru: ("Доброе утро", "Доброе утро", "Dobroye utro"),
        ar: ("صباح الخير", "صباح الخير", "Sabah al-khayr"),
        hi: ("सुप्रभात", "गुड मॉर्निंग", "Suprabhat"),
        ja: ("おはようございます", "おはよう", "Ohayou gozaimasu"),
    },
    PhraseEntry {
        en: "good night",
        es: ("Buenas noches", "Buenas noches"),
        fr: ("Bonne nuit", "Bonne nuit"),
        de: ("Gute Nacht", "Gute Nacht"),
        pt: ("Boa noite", "Boa noite"),
        it: ("Buonanotte", "Buonanotte"),
        ru: ("Спокойной ночи", "Спокойной ночи", "Spokoynoy nochi"),
        ar: ("تصبح على خير", "تصبح على خير", "Tusbih ala khayr"),
        hi: ("शुभ रात्रि", "शुभ रात्रि", "Shubh ratri"),
        ja: ("おやすみなさい", "おやすみ", "Oyasuminasai"),
    },
    PhraseEntry {
        en: "how are you",
        es: ("¿Cómo está usted?", "¿Cómo estás?"),
        fr: ("Comment allez-vous ?", "Comment ça va ?"),
        de: ("Wie geht es Ihnen?", "Wie geht's dir?"),
        pt: ("Como o senhor está?", "Tudo bem?"),
        it: ("Come sta?", "Come stai?"),
        ru: ("Как ваши дела?", "Как дела?", "Kak dela?"),
        ar: ("كيف حالك؟", "كيفك؟", "Kayfa haluk?"),
        hi: ("आप कैसे हैं?", "तुम कैसे हो?", "Aap kaise hain?"),
        ja: ("お元気ですか？", "元気？", "Ogenki desu ka?"),
    },
    PhraseEntry {
        en: "thank you very much",
        es: ("Muchas gracias", "Muchas gracias"),
        fr: ("Merci beaucoup", "Merci beaucoup"),
        de: ("Vielen herzlichen Dank", "Vielen Dank"),
        pt: ("Muito obrigado", "Valeu demais"),
        it: ("Grazie mille", "Grazie mille"),
        ru: ("Большое спасибо", "Огромное спасибо", "Bolshoye spasibo"),
        ar: ("شكراً جزيلاً", "شكراً كثير", "Shukran jazilan"),
        hi: ("आपका बहुत-बहुत धन्यवाद", "बहुत धन्यवाद", "Aapka bahut dhanyavaad"),
        ja: ("本当にありがとうございます", "本当にありがとう", "Hontou ni arigatou gozaimasu"),
    },
    PhraseEntry {
        en: "thank you",
        es: ("Muchas gracias", "Gracias"),
        fr: ("Je vous remercie", "Merci"),
        de: ("Vielen Dank", "Danke"),
        pt: ("Obrigado", "Obrigado"),
        it: ("La ringrazio", "Grazie"),
        ru: ("Благодарю вас", "Спасибо", "Spasibo"),
        ar: ("شكراً لك", "شكراً", "Shukran"),
        hi: ("धन्यवाद", "शुक्रिया", "Dhanyavaad"),
        ja: ("ありがとうございます", "ありがとう", "Arigatou gozaimasu"),
    },
    PhraseEntry {
        en: "please let me know",
        es: ("Por favor, hágame saber", "Por favor, avísame"),
        fr: ("Veuillez me le faire savoir", "Tiens-moi au courant"),
        de: ("Bitte geben Sie mir Bescheid", "Bitte sag mir Bescheid"),
        pt: ("Por favor, informe-me", "Por favor, me avisa"),
        it: ("La prego di farmelo sapere", "Fammi sapere"),
        ru: ("Пожалуйста, сообщите мне", "Дай мне знать", "Pozhaluysta, soobshchite mne"),
        ar: ("يرجى إعلامي", "خبرني من فضلك", "Yurja i'lami"),
        hi: ("कृपया मुझे बताएं", "मुझे बता देना", "Kripaya mujhe batayein"),
        ja: ("お知らせください", "教えてね", "Oshirase kudasai"),
    },
    PhraseEntry {
        en: "on my way",
        es: ("Estoy en camino", "Ya voy en camino"),
        fr: ("Je suis en route", "J'arrive"),
        de: ("Ich bin auf dem Weg", "Bin unterwegs"),
        pt: ("Estou a caminho", "Tô chegando"),
        it: ("Sto arrivando", "Arrivo"),
        ru: ("Я уже в пути", "Уже еду", "Ya uzhe v puti"),
        ar: ("أنا في الطريق", "جاي بالطريق", "Ana fi al-tariq"),
        hi: ("मैं रास्ते में हूँ", "रास्ते में हूँ", "Main raaste mein hoon"),
        ja: ("今向かっています", "今向かってる", "Ima mukatte imasu"),
    },
    PhraseEntry {
        en: "no problem",
        es: ("No hay problema", "Sin problema"),
        fr: ("Aucun problème", "Pas de souci"),
        de: ("Kein Problem", "Kein Ding"),
        pt: ("Sem problemas", "Tranquilo"),
        it: ("Nessun problema", "Tranquillo"),
        ru: ("Без проблем", "Не за что", "Bez problem"),
        ar: ("لا مشكلة", "ولا يهمك", "La mushkila"),
        hi: ("कोई बात नहीं", "कोई दिक्कत नहीं", "Koi baat nahin"),
        ja: ("問題ありません", "大丈夫だよ", "Mondai arimasen"),
    },
    PhraseEntry {
        en: "see you tomorrow",
        es: ("Hasta mañana", "Nos vemos mañana"),
        fr: ("À demain", "À demain"),
        de: ("Bis morgen", "Bis morgen"),
        pt: ("Até amanhã", "Te vejo amanhã"),
        it: ("A domani", "Ci vediamo domani"),
        ru: ("До завтра", "Увидимся завтра", "Do zavtra"),
        ar: ("أراك غداً", "نشوفك بكرة", "Araka ghadan"),
        hi: ("कल मिलते हैं", "कल मिलेंगे", "Kal milte hain"),
        ja: ("また明日お会いしましょう", "また明日ね", "Mata ashita"),
    },
    PhraseEntry {
        en: "can you help me",
        es: ("¿Podría ayudarme?", "¿Me puedes ayudar?"),
        fr: ("Pourriez-vous m'aider ?", "Tu peux m'aider ?"),
        de: ("Könnten Sie mir helfen?", "Kannst du mir helfen?"),
        pt: ("Poderia me ajudar?", "Pode me ajudar?"),
        it: ("Potrebbe aiutarmi?", "Mi puoi aiutare?"),
        ru: ("Не могли бы вы мне помочь?", "Можешь помочь?", "Mozhesh pomoch?"),
        ar: ("هل يمكنك مساعدتي؟", "تقدر تساعدني؟", "Hal yumkinuka musa'adati?"),
        hi: ("क्या आप मेरी मदद कर सकते हैं?", "क्या मेरी मदद करोगे?", "Kya aap meri madad kar sakte hain?"),
        ja: ("手伝っていただけますか？", "手伝ってくれる？", "Tetsudatte itadakemasu ka?"),
    },
    PhraseEntry {
        en: "i love you",
        es: ("Te quiero mucho", "Te amo"),
        fr: ("Je vous aime", "Je t'aime"),
        de: ("Ich liebe dich", "Ich hab dich lieb"),
        pt: ("Eu te amo", "Te amo"),
        it: ("Ti amo", "Ti voglio bene"),
        ru: ("Я тебя люблю", "Люблю тебя", "Ya tebya lyublyu"),
        ar: ("أحبك", "أحبك", "Uhibbuk"),
        hi: ("मैं तुमसे प्यार करता हूँ", "मैं तुमसे प्यार करता हूँ", "Main tumse pyaar karta hoon"),
        ja: ("愛しています", "大好きだよ", "Aishite imasu"),
    },
    PhraseEntry {
        en: "where are you",
        es: ("¿Dónde se encuentra?", "¿Dónde estás?"),
        fr: ("Où êtes-vous ?", "Tu es où ?"),
        de: ("Wo befinden Sie sich?", "Wo bist du?"),
        pt: ("Onde o senhor está?", "Cadê você?"),
        it: ("Dove si trova?", "Dove sei?"),
        ru: ("Где вы находитесь?", "Ты где?", "Gde ty?"),
        ar: ("أين أنت؟", "وينك؟", "Ayna anta?"),
        hi: ("आप कहाँ हैं?", "तुम कहाँ हो?", "Aap kahan hain?"),
        ja: ("どちらにいらっしゃいますか？", "今どこ？", "Ima doko?"),
    },
    PhraseEntry {
        en: "nice to meet you",
        es: ("Mucho gusto en conocerle", "Mucho gusto"),
        fr: ("Enchanté de faire votre connaissance", "Enchanté"),
        de: ("Sehr erfreut, Sie kennenzulernen", "Freut mich"),
        pt: ("Prazer em conhecê-lo", "Prazer em conhecer"),
        it: ("Piacere di conoscerla", "Piacere"),
        ru: ("Очень приятно познакомиться", "Приятно познакомиться", "Ochen priyatno"),
        ar: ("تشرفت بلقائك", "فرصة سعيدة", "Tasharraftu biliqa'ik"),
        hi: ("आपसे मिलकर खुशी हुई", "मिलकर अच्छा लगा", "Aapse milkar khushi hui"),
        ja: ("はじめまして、よろしくお願いします", "はじめまして", "Hajimemashite"),
    },
    PhraseEntry {
        en: "what time is it",
        es: ("¿Qué hora es?", "¿Qué hora es?"),
        fr: ("Quelle heure est-il ?", "Il est quelle heure ?"),
        de: ("Wie spät ist es?", "Wie spät ist es?"),
        pt: ("Que horas são?", "Que horas são?"),
        it: ("Che ore sono?", "Che ora è?"),
        ru: ("Который час?", "Сколько времени?", "Skolko vremeni?"),
        ar: ("كم الساعة؟", "قديش الساعة؟", "Kam al-sa'a?"),
        hi: ("कितना बजा है?", "क्या समय हुआ है?", "Kitna baja hai?"),
        ja: ("今何時ですか？", "今何時？", "Ima nanji desu ka?"),
    },
    PhraseEntry {
        en: "have a great day",
        es: ("Que tenga un excelente día", "Que tengas un gran día"),
        fr: ("Passez une excellente journée", "Passe une super journée"),
        de: ("Ich wünsche Ihnen einen schönen Tag", "Hab einen tollen Tag"),
        pt: ("Tenha um excelente dia", "Tenha um ótimo dia"),
        it: ("Le auguro una buona giornata", "Buona giornata"),
        ru: ("Хорошего вам дня", "Отличного дня", "Khoroshego dnya"),
        ar: ("أتمنى لك يوماً سعيداً", "يومك سعيد", "Yawmuka sa'id"),
        hi: ("आपका दिन शुभ हो", "दिन अच्छा जाए", "Aapka din shubh ho"),
        ja: ("良い一日をお過ごしください", "良い一日を！", "Yoi ichinichi wo"),
    },
];

static WORD_GLOSSARY: Lazy<HashMap<(&'static str, TranslateLang), &'static str>> = Lazy::new(|| {
    use TranslateLang::*;
    let rows: &[(&str, &str, &str, &str, &str, &str, &str, &str)] = &[
        // (en, es, fr, de, ru, ar, hi, ja)
        ("hello", "hola", "bonjour", "hallo", "привет", "مرحباً", "नमस्ते", "こんにちは"),
        ("hi", "hola", "salut", "hallo", "привет", "أهلاً", "हाय", "やあ"),
        ("yes", "sí", "oui", "ja", "да", "نعم", "हाँ", "はい"),
        ("no", "no", "non", "nein", "нет", "لا", "नहीं", "いいえ"),
        ("please", "por favor", "s'il vous plaît", "bitte", "пожалуйста", "من فضلك", "कृपया", "お願いします"),
        ("thanks", "gracias", "merci", "danke", "спасибо", "شكراً", "धन्यवाद", "ありがとう"),
        ("sorry", "lo siento", "désolé", "entschuldigung", "извините", "آسف", "माफ़ कीजिए", "すみません"),
        ("welcome", "bienvenido", "bienvenue", "willkommen", "добро пожаловать", "أهلاً وسهلاً", "स्वागत है", "ようこそ"),
        ("goodbye", "adiós", "au revoir", "auf wiedersehen", "до свидания", "مع السلامة", "अलविदा", "さようなら"),
        ("friend", "amigo", "ami", "freund", "друг", "صديق", "दोस्त", "友達"),
        ("family", "familia", "famille", "familie", "семья", "عائلة", "परिवार", "家族"),
        ("today", "hoy", "aujourd'hui", "heute", "сегодня", "اليوم", "आज", "今日"),
        ("tomorrow", "mañana", "demain", "morgen", "завтра", "غداً", "कल", "明日"),
        ("now", "ahora", "maintenant", "jetzt", "сейчас", "الآن", "अभी", "今"),
        ("time", "tiempo", "temps", "zeit", "время", "وقت", "समय", "時間"),
        ("work", "trabajo", "travail", "arbeit", "работа", "عمل", "काम", "仕事"),
        ("meeting", "reunión", "réunion", "besprechung", "встреча", "اجتماع", "बैठक", "会議"),
        ("project", "proyecto", "projet", "projekt", "проект", "مشروع", "प्रोजेक्ट", "プロジェクト"),
        ("message", "mensaje", "message", "nachricht", "сообщение", "رسالة", "संदेश", "メッセージ"),
        ("privacy", "privacidad", "confidentialité", "datenschutz", "приватность", "الخصوصية", "गोपनीयता", "プライバシー"),
        ("security", "seguridad", "sécurité", "sicherheit", "безопасность", "الأمان", "सुरक्षा", "セキュリティ"),
        ("keyboard", "teclado", "clavier", "tastatur", "клавиатура", "لوحة المفاتيح", "कीबोर्ड", "キーボード"),
        ("phone", "teléfono", "téléphone", "telefon", "телефон", "هاتف", "फ़ोन", "電話"),
        ("fast", "rápido", "rapide", "schnell", "быстрый", "سريع", "तेज़", "速い"),
        ("good", "bueno", "bon", "gut", "хороший", "جيد", "अच्छा", "良い"),
        ("great", "genial", "super", "großartig", "отличный", "رائع", "बढ़िया", "素晴らしい"),
        ("perfect", "perfecto", "parfait", "perfekt", "идеально", "مثالي", "बिल्कुल सही", "完璧"),
        ("love", "amor", "amour", "liebe", "любовь", "حب", "प्यार", "愛"),
        ("happy", "feliz", "heureux", "glücklich", "счастливый", "سعيد", "खुश", "嬉しい"),
        ("ready", "listo", "prêt", "bereit", "готов", "جاهز", "तैयार", "準備完了"),
        ("send", "enviar", "envoyer", "senden", "отправить", "إرسال", "भेजें", "送信"),
        ("help", "ayuda", "aide", "hilfe", "помощь", "مساعدة", "मदद", "助け"),
        ("water", "agua", "eau", "wasser", "вода", "ماء", "पानी", "水"),
        ("coffee", "café", "café", "kaffee", "кофе", "قهوة", "कॉफ़ी", "コーヒー"),
        ("food", "comida", "nourriture", "essen", "еда", "طعام", "खाना", "食べ物"),
        ("home", "casa", "maison", "zuhause", "дом", "منزل", "घर", "家"),
        ("world", "mundo", "monde", "welt", "мир", "عالم", "दुनिया", "世界"),
        ("free", "gratis", "gratuit", "kostenlos", "бесплатно", "مجاني", "मुफ़्त", "無料"),
        ("i", "yo", "je", "ich", "я", "أنا", "मैं", "私"),
        ("you", "tú", "vous", "du", "ты", "أنت", "आप", "あなた"),
        ("we", "nosotros", "nous", "wir", "мы", "نحن", "हम", "私たち"),
        ("is", "es", "est", "ist", "это", "هو", "है", "です"),
        ("and", "y", "et", "und", "и", "و", "और", "と"),
        ("for", "para", "pour", "für", "для", "لـ", "के लिए", "のために"),
        ("with", "con", "avec", "mit", "с", "مع", "के साथ", "と一緒に"),
    ];

    let mut m = HashMap::with_capacity(rows.len() * 8);
    for &(en, es, fr, de, ru, ar, hi, ja) in rows {
        m.insert((en, Spanish), es);
        m.insert((en, French), fr);
        m.insert((en, German), de);
        m.insert((en, Russian), ru);
        m.insert((en, Arabic), ar);
        m.insert((en, Hindi), hi);
        m.insert((en, Japanese), ja);
        // Reverse lookup into English for bidirectional offline translation!
        m.insert((es, English), en);
        m.insert((fr, English), en);
        m.insert((de, English), en);
        m.insert((ru, English), en);
        m.insert((ar, English), en);
        m.insert((hi, English), en);
        m.insert((ja, English), en);
    }
    m
});

impl OfflineTranslator {
    pub fn translate(
        input: &str,
        source: TranslateLang,
        target: TranslateLang,
        formality: TranslateFormality,
    ) -> OfflineTranslationOutput {
        let detected = if source == TranslateLang::Auto {
            detect_language(input)
        } else {
            source
        };

        let trimmed = input.trim();
        if trimmed.is_empty() || detected == target || target == TranslateLang::Auto {
            return OfflineTranslationOutput {
                detected_source: detected,
                translated_text: input.to_string(),
                transliteration: None,
                confidence: 1.0,
                matched_phrases: 0,
            };
        }

        let lower = trimmed.to_lowercase();
        let clean_key = lower.trim_matches(|c: char| matches!(c, '.' | '!' | '?' | ',' | ' '));

        // Pass 1: Exact or sub-phrase idiom match with Formal/Informal register selection!
        let mut working = trimmed.to_string();
        let mut matched_phrases = 0usize;
        let mut translit: Option<String> = None;

        // 1a. English -> Target phrase match
        if detected == TranslateLang::English {
            for entry in PHRASE_BANK {
                if clean_key == entry.en {
                    let (text, rom) = select_target_phrase(entry, target, formality);
                    return OfflineTranslationOutput {
                        detected_source: detected,
                        translated_text: text.to_string(),
                        transliteration: rom.map(|s| s.to_string()),
                        confidence: 0.96,
                        matched_phrases: 1,
                    };
                }
                // Substring phrase replacement inside longer messages
                let wl = working.to_lowercase();
                if let Some(pos) = wl.find(entry.en) {
                    let end = pos + entry.en.len();
                    if working.is_char_boundary(pos) && working.is_char_boundary(end) {
                        let (rep, rom) = select_target_phrase(entry, target, formality);
                        working.replace_range(pos..end, rep);
                        matched_phrases += 1;
                        if translit.is_none() {
                            translit = rom.map(|s| s.to_string());
                        }
                    }
                }
            }
        } else if target == TranslateLang::English {
            // 1b. Non-English -> English exact phrase lookup
            for entry in PHRASE_BANK {
                let candidates = [
                    entry.es.0, entry.es.1, entry.fr.0, entry.fr.1, entry.de.0, entry.de.1,
                    entry.pt.0, entry.pt.1, entry.it.0, entry.it.1, entry.ru.0, entry.ru.1,
                    entry.ar.0, entry.ar.1, entry.hi.0, entry.hi.1, entry.ja.0, entry.ja.1,
                ];
                if candidates.iter().any(|c| c.to_lowercase().trim_matches(|ch: char| matches!(ch, '?' | '!' | '.' | '¿' | '؟' | ' ')) == clean_key) {
                    return OfflineTranslationOutput {
                        detected_source: detected,
                        translated_text: capitalize_first(entry.en),
                        transliteration: None,
                        confidence: 0.95,
                        matched_phrases: 1,
                    };
                }
            }
        }

        // Pass 2: Token-level bilingual transfer preserving PII placeholders (`⟦...⟧`) & punctuation!
        let mut translated_tokens = Vec::new();
        let mut hits = matched_phrases;
        let mut total_words = 0usize;

        for raw in working.split_whitespace() {
            // Never alter PII scrubber placeholders!
            if raw.contains('⟦') && raw.contains('⟧') {
                translated_tokens.push(raw.to_string());
                continue;
            }
            total_words += 1;
            let stripped = raw.trim_matches(|c: char| matches!(c, ',' | '.' | '!' | '?' | ';' | ':' | '"' | '\''));
            let lead_idx = raw.find(stripped).unwrap_or(0);
            let trail_idx = lead_idx + stripped.len();
            let lead = &raw[..lead_idx];
            let trail = &raw[trail_idx..];

            let lookup_key = stripped.to_lowercase();
            if let Some(&mapped) = WORD_GLOSSARY.get(&(lookup_key.as_str(), target)) {
                hits += 1;
                let cased = if stripped.chars().next().map(|c| c.is_uppercase()).unwrap_or(false) {
                    capitalize_first(mapped)
                } else {
                    mapped.to_string()
                };
                translated_tokens.push(format!("{}{}{}", lead, cased, trail));
            } else {
                translated_tokens.push(raw.to_string());
            }
        }

        let joined = translated_tokens.join(" ");
        let confidence = if total_words == 0 {
            0.9
        } else {
            (0.45 + 0.50 * (hits as f32 / total_words as f32)).min(0.95)
        };

        OfflineTranslationOutput {
            detected_source: detected,
            translated_text: joined,
            transliteration: translit,
            confidence,
            matched_phrases,
        }
    }
}

fn select_target_phrase(
    entry: &PhraseEntry,
    target: TranslateLang,
    formality: TranslateFormality,
) -> (&'static str, Option<&'static str>) {
    let formal = formality != TranslateFormality::Informal;
    match target {
        TranslateLang::Spanish => (if formal { entry.es.0 } else { entry.es.1 }, None),
        TranslateLang::French => (if formal { entry.fr.0 } else { entry.fr.1 }, None),
        TranslateLang::German => (if formal { entry.de.0 } else { entry.de.1 }, None),
        TranslateLang::Portuguese => (if formal { entry.pt.0 } else { entry.pt.1 }, None),
        TranslateLang::Italian => (if formal { entry.it.0 } else { entry.it.1 }, None),
        TranslateLang::Russian => (if formal { entry.ru.0 } else { entry.ru.1 }, Some(entry.ru.2)),
        TranslateLang::Arabic => (if formal { entry.ar.0 } else { entry.ar.1 }, Some(entry.ar.2)),
        TranslateLang::Hindi => (if formal { entry.hi.0 } else { entry.hi.1 }, Some(entry.hi.2)),
        TranslateLang::Japanese => (if formal { entry.ja.0 } else { entry.ja.1 }, Some(entry.ja.2)),
        _ => (entry.en, None),
    }
}

fn capitalize_first(s: &str) -> String {
    let mut chars = s.chars();
    match chars.next() {
        Some(f) => format!("{}{}", f.to_uppercase(), chars.as_str()),
        None => String::new(),
    }
}
