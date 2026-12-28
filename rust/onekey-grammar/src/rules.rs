use once_cell::sync::Lazy;
use std::collections::HashMap;

/// Smart contraction & common orthography repair table (100% offline, instant O(1) lookup).
pub static CONTRACTIONS_AND_TYPOS: Lazy<HashMap<&'static str, &'static str>> = Lazy::new(|| {
    HashMap::from([
        // Contractions
        ("im", "I'm"),
        ("ive", "I've"),
        ("id", "I'd"),
        ("ill", "I'll"),
        ("dont", "don't"),
        ("doesnt", "doesn't"),
        ("didnt", "didn't"),
        ("cant", "can't"),
        ("wont", "won't"),
        ("wouldnt", "wouldn't"),
        ("couldnt", "couldn't"),
        ("shouldnt", "shouldn't"),
        ("isnt", "isn't"),
        ("arent", "aren't"),
        ("wasnt", "wasn't"),
        ("werent", "weren't"),
        ("havent", "haven't"),
        ("hasnt", "hasn't"),
        ("hadnt", "hadn't"),
        ("youre", "you're"),
        ("youve", "you've"),
        ("youll", "you'll"),
        ("youd", "you'd"),
        ("theyre", "they're"),
        ("theyve", "they've"),
        ("theyll", "they'll"),
        ("weve", "we've"),
        ("well", "well"), // kept safe — handled contextually
        ("hes", "he's"),
        ("shes", "she's"),
        ("thats", "that's"),
        ("whats", "what's"),
        ("whos", "who's"),
        ("wheres", "where's"),
        ("theres", "there's"),
        ("heres", "here's"),
        ("lets", "let's"),
        ("aint", "ain't"),
        ("mustnt", "mustn't"),
        // High-frequency human typos
        ("teh", "the"),
        ("hte", "the"),
        ("adn", "and"),
        ("nad", "and"),
        ("taht", "that"),
        ("thta", "that"),
        ("wiht", "with"),
        ("wtih", "with"),
        ("waht", "what"),
        ("whta", "what"),
        ("recieve", "receive"),
        ("recieved", "received"),
        ("acheive", "achieve"),
        ("beleive", "believe"),
        ("definately", "definitely"),
        ("definitly", "definitely"),
        ("seperate", "separate"),
        ("seperately", "separately"),
        ("occured", "occurred"),
        ("occurence", "occurrence"),
        ("untill", "until"),
        ("tommorow", "tomorrow"),
        ("tomorow", "tomorrow"),
        ("bussiness", "business"),
        ("buisness", "business"),
        ("accomodate", "accommodate"),
        ("wierd", "weird"),
        ("freind", "friend"),
        ("thier", "their"),
        ("becuase", "because"),
        ("beacuse", "because"),
        ("becasue", "because"),
        ("goverment", "government"),
        ("enviroment", "environment"),
        ("independant", "independent"),
        ("neccessary", "necessary"),
        ("necesary", "necessary"),
        ("priviledge", "privilege"),
        ("pubicly", "publicly"),
        ("recomend", "recommend"),
        ("realy", "really"),
        ("alot", "a lot"),
        ("infront", "in front"),
        ("thankyou", "thank you"),
        ("everytime", "every time"),
        ("alright", "all right"),
        ("knowlege", "knowledge"),
        ("calender", "calendar"),
        ("grammer", "grammar"),
        ("mispell", "misspell"),
        ("maintainance", "maintenance"),
        ("noticable", "noticeable"),
        ("persistant", "persistent"),
        ("posession", "possession"),
        ("rythm", "rhythm"),
        ("suprise", "surprise"),
        ("truely", "truly"),
        ("usefull", "useful"),
        ("wether", "whether"),
        ("adress", "address"),
        ("aparent", "apparent"),
        ("begining", "beginning"),
        ("comming", "coming"),
        ("commitee", "committee"),
        ("completly", "completely"),
        ("concious", "conscious"),
        ("embarass", "embarrass"),
        ("existance", "existence"),
        ("foriegn", "foreign"),
        ("gaurantee", "guarantee"),
        ("happend", "happened"),
        ("immediatly", "immediately"),
        ("intresting", "interesting"),
        ("liscense", "license"),
        ("millenium", "millennium"),
        ("occassion", "occasion"),
        ("paralel", "parallel"),
        ("playwrite", "playwright"),
        ("prefered", "preferred"),
        ("questionaire", "questionnaire"),
        ("refered", "referred"),
        ("restaraunt", "restaurant"),
        ("succesful", "successful"),
        ("tendancy", "tendency"),
        ("vaccuum", "vacuum"),
        ("writting", "writing"),
    ])
});

/// Phrase-level grammar & subject-verb agreement fixes: (wrong_phrase, right_phrase, explanation).
pub const GRAMMAR_PHRASE_RULES: &[(&str, &str, &str)] = &[
    ("could of", "could have", "Use 'could have' instead of 'could of'."),
    ("should of", "should have", "Use 'should have' instead of 'should of'."),
    ("would of", "would have", "Use 'would have' instead of 'would of'."),
    ("might of", "might have", "Use 'might have' instead of 'might of'."),
    ("must of", "must have", "Use 'must have' instead of 'must of'."),
    ("he don't", "he doesn't", "Third-person singular subject takes 'doesn't'."),
    ("she don't", "she doesn't", "Third-person singular subject takes 'doesn't'."),
    ("it don't", "it doesn't", "Third-person singular subject takes 'doesn't'."),
    ("he dont", "he doesn't", "Third-person singular subject takes 'doesn't'."),
    ("she dont", "she doesn't", "Third-person singular subject takes 'doesn't'."),
    ("it dont", "it doesn't", "Third-person singular subject takes 'doesn't'."),
    ("they was", "they were", "Plural subject 'they' takes 'were'."),
    ("we was", "we were", "Plural subject 'we' takes 'were'."),
    ("you was", "you were", "Subject 'you' takes 'were'."),
    ("i is", "I am", "First-person singular 'I' takes 'am'."),
    ("there is many", "there are many", "Plural noun phrase takes 'there are'."),
    ("there is several", "there are several", "Plural noun phrase takes 'there are'."),
    ("there's many", "there are many", "Plural noun phrase takes 'there are'."),
    ("more better", "better", "'Better' is already comparative; remove 'more'."),
    ("most best", "best", "'Best' is already superlative; remove 'most'."),
    ("more faster", "faster", "'Faster' is already comparative."),
    ("more easier", "easier", "'Easier' is already comparative."),
    ("didn't went", "didn't go", "Use base verb 'go' after 'didn't'."),
    ("didn't saw", "didn't see", "Use base verb 'see' after 'didn't'."),
    ("didn't knew", "didn't know", "Use base verb 'know' after 'didn't'."),
    ("didn't came", "didn't come", "Use base verb 'come' after 'didn't'."),
    ("didn't took", "didn't take", "Use base verb 'take' after 'didn't'."),
    ("didn't made", "didn't make", "Use base verb 'make' after 'didn't'."),
    ("didn't did", "didn't do", "Use base verb 'do' after 'didn't'."),
    ("your welcome", "you're welcome", "Contraction of 'you are welcome'."),
    ("your right", "you're right", "Contraction of 'you are right'."),
    ("your wrong", "you're wrong", "Contraction of 'you are wrong'."),
    ("your awesome", "you're awesome", "Contraction of 'you are awesome'."),
    ("your amazing", "you're amazing", "Contraction of 'you are amazing'."),
    ("your going", "you're going", "Contraction of 'you are going'."),
    ("your doing", "you're doing", "Contraction of 'you are doing'."),
    ("their going", "they're going", "Contraction of 'they are going'."),
    ("their coming", "they're coming", "Contraction of 'they are coming'."),
    ("there going", "they're going", "Contraction of 'they are going'."),
    ("its been", "it's been", "Contraction of 'it has been'."),
    ("its going", "it's going", "Contraction of 'it is going'."),
    ("its okay", "it's okay", "Contraction of 'it is okay'."),
    ("its fine", "it's fine", "Contraction of 'it is fine'."),
    ("its great", "it's great", "Contraction of 'it is great'."),
    ("its time", "it's time", "Contraction of 'it is time'."),
    ("better then", "better than", "Use 'than' for comparisons."),
    ("more then", "more than", "Use 'than' for comparisons."),
    ("less then", "less than", "Use 'than' for comparisons."),
    ("rather then", "rather than", "Use 'than' for comparisons."),
    ("other then", "other than", "Use 'than' for comparisons."),
    ("faster then", "faster than", "Use 'than' for comparisons."),
    ("bigger then", "bigger than", "Use 'than' for comparisons."),
    ("smaller then", "smaller than", "Use 'than' for comparisons."),
    ("suppose to", "supposed to", "Use 'supposed to'."),
    ("use to be", "used to be", "Use 'used to be'."),
    ("for all intensive purposes", "for all intents and purposes", "Standard idiom is 'for all intents and purposes'."),
    ("irregardless", "regardless", "Use 'regardless'."),
    ("could care less", "couldn't care less", "Standard idiom is 'couldn't care less'."),
    ("on accident", "by accident", "Prefer 'by accident'."),
    ("loose weight", "lose weight", "Use verb 'lose' instead of adjective 'loose'."),
    ("loose track", "lose track", "Use verb 'lose' instead of adjective 'loose'."),
    ("loose focus", "lose focus", "Use verb 'lose' instead of adjective 'loose'."),
    ("has went", "has gone", "Past participle of 'go' is 'gone'."),
    ("have went", "have gone", "Past participle of 'go' is 'gone'."),
    ("has saw", "has seen", "Past participle of 'see' is 'seen'."),
    ("have saw", "have seen", "Past participle of 'see' is 'seen'."),
    ("has wrote", "has written", "Past participle of 'write' is 'written'."),
    ("have wrote", "have written", "Past participle of 'write' is 'written'."),
    ("can able to", "can", "Redundant: use either 'can' or 'is able to'."),
    ("revert back", "revert", "'Revert' already means return back."),
    ("return back", "return", "'Return' already implies back."),
    ("repeat again", "repeat", "'Repeat' already means do again."),
];

/// Clarity & conciseness suggestions: (wordy, concise, explanation).
pub const CLARITY_RULES: &[(&str, &str, &str)] = &[
    ("in order to", "to", "More concise phrasing."),
    ("due to the fact that", "because", "More direct phrasing."),
    ("at this point in time", "now", "Simpler and clearer."),
    ("for the purpose of", "for", "Tighter phrasing."),
    ("has the ability to", "can", "Stronger active phrasing."),
    ("in the event that", "if", "More concise conditional."),
    ("prior to", "before", "Plain, clearer language."),
    ("subsequent to", "after", "Plain, clearer language."),
    ("with regard to", "about", "More direct wording."),
    ("a large number of", "many", "More concise quantifier."),
    ("on a daily basis", "daily", "More concise adverb."),
    ("at the present time", "currently", "More concise."),
    ("make a decision", "decide", "Stronger direct verb."),
    ("take into consideration", "consider", "Stronger direct verb."),
];

/// Phonetic `a` vs `an` exception check (handles silent-h like "hour", "honest", and /ju:/ like "university", "one").
pub fn requires_an_article(next_word: &str) -> bool {
    let w = next_word.trim_matches(|c: char| !c.is_alphanumeric()).to_lowercase();
    if w.is_empty() {
        return false;
    }

    // Silent-h words take "an"
    const SILENT_H: &[&str] = &[
        "hour", "hours", "hourly", "honest", "honestly", "honesty", "honor", "honour",
        "honorable", "honourable", "heir", "heiress", "herb", "herbal",
    ];
    if SILENT_H.iter().any(|&s| w == s) {
        return true;
    }

    // Acronyms spoken with vowel sound (e.g., "an FAQ", "an HTML", "an MRI", "an NDA", "an SOS", "an XML")
    if next_word.len() >= 2 && next_word.chars().all(|c| c.is_ascii_uppercase()) {
        if let Some(first) = next_word.chars().next() {
            return matches!(first, 'A' | 'E' | 'F' | 'H' | 'I' | 'L' | 'M' | 'N' | 'O' | 'R' | 'S' | 'X');
        }
    }

    // Consonant-glide vowel-spelled prefixes take "a" ("a university", "a user", "a European", "a one-time")
    const CONSONANT_SOUND_PREFIXES: &[&str] = &[
        "uni", "use", "usu", "uti", "eu", "ew", "one", "once", "ouija", "ukulele", "uranium", "utopia",
    ];
    if CONSONANT_SOUND_PREFIXES.iter().any(|&p| w.starts_with(p)) && !w.starts_with("unid") && !w.starts_with("unim") && !w.starts_with("unin") {
        // Exception: "unimportant", "unintended" start with /ʌn/ -> "an"!
        if w == "uni" || w.starts_with("univers") || w.starts_with("unifor") || w.starts_with("union") || w.starts_with("uniqu") || w.starts_with("unit") || !w.starts_with("uni") {
            return false;
        }
    }

    matches!(w.chars().next(), Some('a' | 'e' | 'i' | 'o' | 'u'))
}
