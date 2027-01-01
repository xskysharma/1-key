//! Rules for common slips that Harper does not cover, and for tidying Hinglish.
use regex::{Captures, Regex};

pub const HINDI_MARKERS: &[&str] = &[
    "hai", "hain", "ho", "hoon", "hu", "hun", "kya", "nahi", "nahin", "nhi", "mai", "mein", "aap", "tum", "kar", "karo",
    "raha", "rahe", "rahi", "bhai", "yaar", "kal", "aaj", "ka", "ki", "ke", "ko", "se", "bhi", "toh", "kab", "kaise",
    "kahan", "kyun", "kyu", "accha", "acha", "theek", "thik", "haan", "bahut", "bohot", "mera", "tera", "apna", "gaya", "tha", "thi",
];

/// Short forms that are never another English word, so they are always safe to fix.
const APOSTROPHE: &[(&str, &str)] = &[
    ("dont", "don't"), ("doesnt", "doesn't"), ("didnt", "didn't"), ("isnt", "isn't"), ("arent", "aren't"), ("wasnt", "wasn't"),
    ("werent", "weren't"), ("hasnt", "hasn't"), ("havent", "haven't"), ("hadnt", "hadn't"), ("cant", "can't"), ("couldnt", "couldn't"),
    ("wouldnt", "wouldn't"), ("shouldnt", "shouldn't"), ("wont", "won't"), ("im", "I'm"), ("ive", "I've"), ("youre", "you're"),
    ("youve", "you've"), ("theyre", "they're"), ("theyve", "they've"), ("thats", "that's"), ("whats", "what's"), ("hes", "he's"), ("shes", "she's"),
];

const PAST: &[(&str, &str)] = &[
    ("go", "went"), ("come", "came"), ("see", "saw"), ("eat", "ate"), ("buy", "bought"), ("get", "got"), ("take", "took"),
    ("give", "gave"), ("make", "made"), ("meet", "met"), ("tell", "told"), ("say", "said"), ("write", "wrote"), ("send", "sent"),
    ("call", "called"), ("talk", "talked"), ("play", "played"), ("watch", "watched"), ("visit", "visited"), ("ask", "asked"),
    ("start", "started"), ("finish", "finished"), ("work", "worked"), ("forget", "forgot"), ("lose", "lost"), ("find", "found"),
    ("feel", "felt"), ("leave", "left"), ("bring", "brought"), ("speak", "spoke"), ("sleep", "slept"), ("run", "ran"), ("drive", "drove"),
    ("have", "had"), ("do", "did"), ("is", "was"), ("are", "were"), ("am", "was"), ("receive", "received"), ("complete", "completed"), ("reach", "reached"), ("arrive", "arrived"), ("use", "used"), ("try", "tried"), ("break", "broke"), ("know", "knew"), ("think", "thought"), ("win", "won"), ("teach", "taught"), ("pay", "paid"),
];

/// Past forms that children and learners often make up.
pub fn irregular(word: &str) -> Option<&'static str> {
    const MADE_UP: &[(&str, &str)] = &[
        ("runned", "ran"), ("goed", "went"), ("eated", "ate"), ("buyed", "bought"), ("catched", "caught"), ("teached", "taught"), ("bringed", "brought"),
        ("thinked", "thought"), ("writed", "wrote"), ("speaked", "spoke"), ("sleeped", "slept"), ("maked", "made"), ("taked", "took"), ("gived", "gave"),
        ("comed", "came"), ("knowed", "knew"), ("feeled", "felt"), ("leaved", "left"), ("losed", "lost"), ("finded", "found"), ("payed", "paid"),
        ("drinked", "drank"), ("singed", "sang"), ("swimmed", "swam"), ("breaked", "broke"), ("choosed", "chose"), ("falled", "fell"), ("telled", "told"),
        ("sended", "sent"), ("meeted", "met"), ("drived", "drove"), ("keeped", "kept"), ("holded", "held"), ("builded", "built"), ("selled", "sold"),
    ];
    MADE_UP.iter().find(|m| m.0 == word).map(|m| m.1)
}

pub fn is_short_form(word: &str) -> bool {
    APOSTROPHE.iter().any(|a| a.0 == word)
}

/// Words ending in s that are not a verb with "he" or "she".
const NOT_VERBS: &[&str] = &[
    "this", "his", "its", "us", "yes", "always", "sometimes", "perhaps", "thus", "plus", "besides", "miss", "pass", "guess", "discuss",
    "press", "cross", "dress", "address", "access", "process", "express", "focus", "kiss", "toss", "stress", "progress", "confess", "possess",
    "harass", "impress", "bias", "canvas", "less", "across", "towards", "as", "is", "was", "has", "news", "kids", "guys", "things", "lens",
];

/// "knows" to "know", "goes" to "go", "tries" to "try".
fn base_verb(verb: &str) -> String {
    let lower = verb.to_lowercase();
    if NOT_VERBS.contains(&lower.as_str()) || !lower.ends_with('s') || lower.ends_with("ss") {
        return verb.to_owned();
    }
    if lower == "has" {
        return "have".to_owned();
    }
    if let Some(stem) = verb.strip_suffix("ies").filter(|s| s.len() > 1) {
        return format!("{stem}y");
    }
    for end in ["oes", "xes", "shes", "ches", "sses", "zzes"] {
        if lower.ends_with(end) {
            return verb[..verb.len() - 2].to_owned();
        }
    }
    verb[..verb.len() - 1].to_owned()
}

/// "meet" to "meeting", "come" to "coming", "get" to "getting".
fn with_ing(verb: &str) -> String {
    if ["get", "sit", "run", "put", "let", "cut", "win", "plan", "stop", "swim", "shop", "chat", "begin"].contains(&verb) {
        return format!("{verb}{}ing", &verb[verb.len() - 1..]);
    }
    match verb.strip_suffix('e') {
        Some(stem) if !verb.ends_with("ee") && verb != "be" => format!("{stem}ing"),
        _ => format!("{verb}ing"),
    }
}

pub fn latin(text: &str) -> bool {
    let (latin, other) = text.chars().filter(|c| c.is_alphabetic()).fold((0, 0), |(l, o), c| {
        if (c as u32) < 0x250 { (l + 1, o) } else { (l, o + 1) }
    });
    latin > other
}

/// Split after . ! ? and new lines, keeping every character. "3.5" and "a.m." stay whole.
pub fn sentences(text: &str) -> Vec<&str> {
    let mut out = Vec::new();
    let mut start = 0;
    let mut chars = text.char_indices().peekable();
    while let Some((i, c)) = chars.next() {
        let next = chars.peek().map(|n| n.1);
        let ends = c == '\n' || matches!(c, '.' | '!' | '?') && next.is_none_or(char::is_whitespace);
        if ends && !text[start..i].ends_with(".m") {
            let end = i + c.len_utf8();
            out.push(&text[start..end]);
            start = end;
        }
    }
    if start < text.len() {
        out.push(&text[start..]);
    }
    out
}

pub struct Rules {
    before: Vec<(Regex, &'static str)>,
    after: Vec<(Regex, &'static str)>,
    past_time: Regex,
    past_blocked: Regex,
    short_form: Regex,
    subject_verb: Regex,
    helper_verb: Regex,
    forward: Regex,
    one_subject: Regex,
    many_subject: Regex,
    of_subject: Regex,
    will_past: Regex,
    thinking: Regex,
    wants: Regex,
    question: Regex,
    hindi_question: Regex,
    wrapped: Regex,
}

fn list(rules: &[(&str, &'static str)]) -> Vec<(Regex, &'static str)> {
    rules.iter().map(|(p, r)| (Regex::new(&format!("(?i){p}")).expect("rule"), *r)).collect()
}

fn keep_case(original: &str, new: &str) -> String {
    if original.starts_with(char::is_uppercase) {
        let mut c = new.chars();
        c.next().map(|f| f.to_uppercase().collect::<String>() + c.as_str()).unwrap_or_default()
    } else {
        new.to_owned()
    }
}

impl Rules {
    pub fn new() -> Self {
        let verbs = PAST.iter().map(|p| p.0).collect::<Vec<_>>().join("|");
        Rules {
            before: list(&[
                (r"^why (?:u|you) not (tell|call|ask|inform|message|reply to) (me|us|him|her|them)\b", "why didn't you $1 $2"),
                (r"\b(tell|inform) (me|us|him|her|them) (?:the )?meeting (?:was )?cancel(?:led|ed)?([.!?]?)$", "$1 $2 the meeting was cancelled$3"),
                (r"^why (?:u|you) (?:didnt|didn't)\b", "why didn't you"),
                (r"^can u\b", "can you"),
                (r"^could u\b", "could you"),
                (r"^would u\b", "would you"),
                (r"\byour (the|a|an|so|very|not|welcome|going|right|wrong|late|early|amazing|awesome|joking|kidding)\b", "you're $1"),
                (r"\b(me and him|him and me)\b", "he and I"),
                (r"\b(me and her|her and me)\b", "she and I"),
                (r"\bme and my (\w+) (am|is|are|was|were|went|go|have|had|will|want|need|like)\b", "my $1 and I $2"),
                (r"\bhow many (money|water|time|work|food|information|homework|luggage|traffic|sugar|salt|milk|rice)\b", "how much $1"),
                (r"\brevert back\b", "reply"),
                (r"\b(there|here) is (many|some|several|few|a few|a lot of|lots of|two|three|four|five|\d+) (\w+s|people|children|men|women)\b", "$1 are $2 $3"),
                (r"\b(there|here) was (many|several|few|a few|two|three|four|five|\d+) (\w+s|people|children|men|women)\b", "$1 were $2 $3"),
                (r"^this are\b", "these are"),
                (r"\b(there (?:are|were|is)|have|has|had|with|got|too|eats?|ate|drinks?|spends?|spent) to (many|much)\b", "$1 too $2"),
                (r"^to (many|much)\b", "too $1"),
                (r"\bthis (\w+[^sui\W]s) (are|were|have|look)\b", "these $1 $2"),
                (r"\bloose (my|your|his|her|our|their|the|weight|money|time|it|hope|control)\b", "lose $1"),
                (r"\bsaid (me|him|her|us|them) (to|that|about)\b", "told $1 $2"),
                (r"^do (he|she|it) \b", "does $1 "),
                (r"\b(two|three|four|five|six|seven|eight|nine|ten|many|several|few|both) (brother|sister|friend|day|week|month|year|hour|minute|car|book|phone|ticket|student|teacher|cat|dog|time|thing|question|problem|kid|cousin|photo|picture|message|email|file|room|bag)\b", "$1 ${2}s"),
                (r"^(these|those) is\b", "$1 are"),
                (r"\b(everyone|everybody|someone|somebody|anyone|anybody|nobody|no one|each of them|everything|nothing) have\b", "$1 has"),
                (r"\b(everyone|everybody|someone|somebody|anyone|anybody|nobody|no one|everything|nothing) are\b", "$1 is"),
                (r"\b(everyone|everybody|someone|somebody|nobody|no one|everything) (?:don't|do not)\b", "$1 doesn't"),
                (r"\b(borrow) (me|us|him|her|them)\b", "lend $2"),
                (r"\b(learn|learned) (me|us|him|her|them) (how|to|english|hindi|maths?)\b", "teach $2 $3"),
                (r"\b(news|mathematics|physics|politics|economics) are\b", "$1 is"),
                (r"^whose (coming|going|there|that|this|here|been|ready|playing|calling|joining|driving|cooking)\b", "who's $1"),
                (r"\b(speaks?|spoke|sings?|sang|plays?|played|dances?|danced|cooks?|cooked|writes?|wrote|swims?|swam|drives?|drove|works?|worked|did|does)((?: \w+)?) (very|so|really|pretty) good\b", "$1$2 $3 well"),
                (r"^i (seen|done|been|gone|eaten|written|taken|given|forgotten)\b", "I've $1"),
                (r"\b(we|they|you) (seen|done|been|gone|eaten|written|taken|given|forgotten)\b", "$1 have $2"),
                (r"\b(an?|one)( \w+)? men\b", "$1$2 man"),
                (r"\b(an?|one)( \w+)? women\b", "$1$2 woman"),
                (r"\b(an?|one)( \w+)? children\b", "$1$2 child"),
                (r"\b(?:an?) (advice|information|furniture|luggage|equipment|homework)\b", "$1"),
                (r"\bmarried with\b", "married to"),
                (r"\bdepends? of\b", "depends on"),
                (r"\b(explain|describe|suggest) me ((?:this|that|the|your|a|an|some) (?:\w+ )?\w+)$", "$1 $2 to me"),
                (r"\b(explain|suggest|describe) me\b", "$1 to me"),
                (r"\b(go|goes|going|went|come|comes|coming|came|reach|reached|get|got|getting) to home\b", "$1 home"),
                (r"\b(he|she|they|i|we|you) told that\b", "$1 said that"),
                (r"\bwant that (you|they|it) (\w+)\b", "want $1 to $2"),
                (r"\bwant that he (\w+)\b", "want him to $1"),
                (r"\bwant that she (\w+)\b", "want her to $1"),
                (r"\b(i|we|they|you) are (living|working|staying|waiting|studying|learning|using|playing|teaching|doing)\b(.*) (since|for the last|for the past)\b", "$1 have been $2$3 $4"),
                (r"\bi am (living|working|staying|waiting|studying|learning|using|playing|teaching|doing)\b(.*) (since|for the last|for the past)\b", "I have been $1$2 $3"),
                (r"\b(he|she|it) is (living|working|staying|waiting|studying|learning|using|playing|teaching|doing)\b(.*) (since|for the last|for the past)\b", "$1 has been $2$3 $4"),
                (r"\bless (friends|people|students|books|cars|hours|days|mistakes|items|problems|children|calls|customers|chances|options)\b", "fewer $1"),
                (r"\bits (raining|snowing|going|getting|been|a|an|the|not|my|your|okay|ok|fine|just|really|too|so|hot|cold|late|time to|all|been)\b", "it's $1"),
                (r"^(where|what|why|how|when) you are (\w+ing)( now| today| tomorrow| here| there| tonight)?( ?\?)?$", "$1 are you $2$3$4"),
                (r"^(where|why|how|when) (he|she|it) is (\w+ing)( now| today| tomorrow| here| there| tonight)?( ?\?)?$", "$1 is $2 $3$4$5"),
                (r"\bmost (best|worst|biggest|smallest|easiest|fastest|cheapest|nicest|happiest)\b", "$1"),
                (r"\b(?:myself) (is|am) (\w+)$", "I am $2"),
                (r"\bi am having (a |an |two |three |some )?(car|bike|brother|sister|doubt|question|house|dog|cat|phone|laptop|job)(s?)\b", "I have $1$2$3"),
                (r"\b(good|great|better|best) in (english|maths?|cricket|football|chess|coding|drawing)\b", "$1 at $2"),
                (r"\bwaiting (you|him|her|them)\b", "waiting for $1"),
                (r"\b(listen|listening|listened) (music|songs|me|him|her|them)\b", "$1 to $2"),
                (r"\baccording to me\b", "in my opinion"),
                (r"\bout of station\b", "out of town"),
                (r"\breturn back\b", "return"),
                (r"\bcomprises? of\b", "comprises"),
                (r"\bprefer (\w+) than\b", "prefer $1 to"),
                (r"\b(arrived|reached) to\b", "$1"),
                (r"\benter(ed)? (?:into|in) (the|my|his|her) (room|house|office|class)\b", "enter$1 $2 $3"),
                (r"\bdiscuss about\b", "discuss"),
                (r"\b(cope|coping) up with\b", "$1 with"),
                (r"\bmarried with\b", "married to"),
                (r"\bgood in (english|maths?|cricket|hindi|science|sports|cooking|singing|dancing)\b", "good at $1"),
                (r"\bsince ((?:one|two|three|four|five|six|seven|eight|nine|ten|\d+|many|few|several) (?:minute|hour|day|week|month|year)s?)\b", "for $1"),
                (r"\b(informations|advices|furnitures|luggages|equipments|homeworks)\b", "$1"),
                (r"\bone of my friend\b", "one of my friends"),
                (r"\bone of the best (\w+[^s\W]) (i|in|of)\b", "one of the best ${1}s $2"),
            ]),
            after: list(&[
                (r"\b(children|people|men|women|they|we|you|these|those) is\b", "$1 are"),
                (r"\b(children|people|men|women|they|we|you|these|those) was\b", "$1 were"),
                (r"\b(children|people|men|women|they|we|you) has\b", "$1 have"),
                (r"\b(he|she|it) have\b", "$1 has"),
                (r"\b(he|she|it) (?:do not|don't)\b", "$1 doesn't"),
                (r"\binformations\b", "information"),
                (r"\badvices\b", "advice"),
                (r"\bfurnitures\b", "furniture"),
                (r"\bluggages\b", "luggage"),
                (r"\bequipments\b", "equipment"),
                (r"\bhomeworks\b", "homework"),
                (r" +([,.!?;:])", "$1"),
                (r"([a-z]),([a-z])", "$1, $2"),
                (r"  +", " "),
            ]),
            past_time: Regex::new(r"(?i)\b(yesterday|last (?:night|week|month|year|time)|(?:days?|weeks?|months?|years?|hours?) ago)\b").expect("rule"),
            past_blocked: Regex::new(r"(?i)\b(did|didn't|if|will|used to|every)\b").expect("rule"),
            short_form: Regex::new(&format!(r"(?i)\b({})\b", APOSTROPHE.iter().map(|a| a.0).collect::<Vec<_>>().join("|"))).expect("rule"),
            subject_verb: Regex::new(&format!(r"(?i)\b(i|we|they|he|she|you|and) ({verbs})(s|es)?\b")).expect("rule"),
            helper_verb: Regex::new(r"(?i)\b(does|did|doesn't|didn't|don't|do not|does not|did not|can|can't|cannot|could|couldn't|will|won't|would|wouldn't|should|shouldn't|must|may|might)( (?:he|she|it|they|we|you|i|anyone|everyone|not|also|never))? ([a-z]{3,})\b").expect("rule"),
            forward: Regex::new(r"(?i)\b(look(?:ing|s|ed)? forward to|used to|instead of|thank you for|thanks for) (meet|see|hear|work|come|visit|talk|join|get|have|be|help|send|call|go|watch|read|learn|start)\b").expect("rule"),
            one_subject: Regex::new(r"(?i)(^|[,.;] |\b(?:and|but|because|that|so|if|when|think|know|says?|said) )((?:my|his|her|our|your|their|the|this|that) (?:\w+ )??(\w+)) (don't|do not|have|are|were)\b").expect("rule"),
            many_subject: Regex::new(r"(?i)(^|[,.;] |\b(?:and|but|because|that|so|if|when) )((?:my|his|her|our|your|their|the) (?:\w+ )??(\w+)) (is|was|has|doesn't|does not)\b").expect("rule"),
            of_subject: Regex::new(r"(?i)^((?:the|my|his|her|our|your) (\w+) of (?:the|these|those|my|his|her|our|your|their|all) (?:\w+ )?\w+s) (are|were|have)\b").expect("rule"),
            will_past: Regex::new(&format!(r"(?i)\b(will|would|can|could|should|must|may|might|to|did not|didn't|don't|doesn't|won't|can't|couldn't|wouldn't|shouldn't) ({})\b", PAST.iter().map(|p| p.1).filter(|p| !["was", "were", "had", "found", "left", "felt", "saw", "used", "thought"].contains(p)).collect::<Vec<_>>().join("|"))).expect("rule"),
            wants: Regex::new(r"(?i)\b(want(?:s|ed)? (?:him|her|you|them|me|us|it) to) (\w{3,})\b").expect("rule"),
            thinking: Regex::new(r"(?i)\b(thinking|dreaming) to (\w+)\b").expect("rule"),
            question: Regex::new(r"(?i)^(who|what|when|where|why|how|which|whose|is|are|am|was|were|do|does|did|can|could|will|would|should|have|has|may)(?:'s|'re)? (?:\w+[' ]?)+$").expect("rule"),
            hindi_question: Regex::new(r"(?i)\b(kya|kab|kaise|kaisa|kaisi|kahan|kaha|kyun|kyu|kyon|kaun|kitna|kitne|kitni)\b").expect("rule"),
            wrapped: Regex::new(r"(?i)^(what|how) (?:a|an|nice|beautiful|sweet|lovely|amazing|cute)\b").expect("rule"),
        }
    }

    fn replace(&self, rules: &[(Regex, &'static str)], text: &str) -> String {
        let mut out = text.to_owned();
        for (find, with) in rules {
            out = find
                .replace_all(&out, |c: &Captures| {
                    let mut new = String::new();
                    c.expand(with, &mut new);
                    keep_case(&c[0], &new)
                })
                .into_owned();
        }
        out
    }

    pub fn before(&self, text: &str) -> String {
        let out = self.short_form.replace_all(text, |c: &Captures| {
            let word = c[0].to_lowercase();
            let full = APOSTROPHE.iter().find(|a| a.0 == word).map_or(word.as_str(), |a| a.1);
            keep_case(&c[0], full)
        });
        let out = self.replace(&self.before, &out);
        let out = self.helper_verb.replace_all(&out, |c: &Captures| {
            let middle = c.get(2).map_or("", |m| m.as_str());
            format!("{}{middle} {}", &c[1], base_verb(&c[3]))
        });
        let out = self.forward.replace_all(&out, |c: &Captures| {
            if c[1].eq_ignore_ascii_case("used to") { c[0].to_owned() } else { format!("{} {}", &c[1], with_ing(&c[2].to_lowercase())) }
        });
        // "want him to helps me" becomes "want him to help me".
        let out = self.wants.replace_all(&out, |c: &Captures| format!("{} {}", &c[1], base_verb(&c[2])));
        // "will went" becomes "will go". "To" is only used where a past form cannot follow it.
        let out = self.will_past.replace_all(&out, |c: &Captures| {
            let past = c[2].to_lowercase();
            let base = PAST.iter().find(|p| p.1 == past).map_or(past.as_str(), |p| p.0);
            format!("{} {base}", &c[1])
        });
        let out = self.thinking.replace_all(&out, |c: &Captures| format!("{} of {}", &c[1], with_ing(&c[2].to_lowercase())));
        let out = self.many_subject.replace_all(&out, |c: &Captures| {
            let noun = c[3].to_lowercase();
            // Only words that are clearly a plural: their singular must be a word we would expect.
            let plural = noun.len() > 3 && noun.ends_with('s') && !["ss", "us", "is", "as", "os"].iter().any(|e| noun.ends_with(e))
                && !["news", "maths", "physics", "politics", "economics", "series", "species", "lens", "always", "address", "sales", "sports", "needs", "wants", "says", "means", "looks", "makes", "works", "comes", "goes", "gets", "does", "times", "others"].contains(&noun.as_str())
                && !c[2].contains(" of ");
            if !plural {
                return c[0].to_owned();
            }
            let verb = match c[4].to_lowercase().as_str() {
                "is" => "are",
                "was" => "were",
                "has" => "have",
                "does not" => "do not",
                _ => "don't",
            };
            format!("{}{} {verb}", &c[1], &c[2])
        });
        let out = self.of_subject.replace_all(&out, |c: &Captures| {
            let head = c[2].to_lowercase();
            if head.ends_with('s') || ["majority", "rest", "lot", "number", "most", "couple", "people", "children", "men", "women", "half", "some", "bunch", "group", "team"].contains(&head.as_str()) {
                return c[0].to_owned();
            }
            let verb = match c[3].to_lowercase().as_str() { "are" => "is", "were" => "was", _ => "has" };
            format!("{} {verb}", &c[1])
        });
        // "my brother don't" becomes "my brother doesn't". Plural nouns are left alone.
        self.one_subject
            .replace_all(&out, |c: &Captures| {
                let noun = c[3].to_lowercase();
                let plural = noun.ends_with('s') && !noun.ends_with("ss") && !["boss", "bus", "class", "news", "maths"].contains(&noun.as_str())
                    || ["people", "children", "men", "women", "police", "staff", "team", "family", "data", "media", "feet", "teeth", "two", "three", "others", "rest", "both", "all", "you", "they", "we", "i", "not", "who", "that", "which"].contains(&noun.as_str())
                    || c[2].contains(" and ");
                if plural {
                    return c[0].to_owned();
                }
                let verb = match c[4].to_lowercase().as_str() {
                    "have" => "has",
                    "are" => "is",
                    "were" => "was",
                    "do not" => "does not",
                    _ => "doesn't",
                };
                format!("{}{} {verb}", &c[1], &c[2])
            })
            .into_owned()
    }

    pub fn after(&self, text: &str) -> String {
        let out = self.replace(&self.after, text);
        if !self.past_time.is_match(&out) || self.past_blocked.is_match(&out) {
            return out;
        }
        self.subject_verb
            .replace_all(&out, |c: &Captures| {
                let verb = c[2].to_lowercase();
                let past = PAST.iter().find(|p| p.0 == verb).map_or(verb.as_str(), |p| p.1);
                // "and they have been" and noun uses such as "and work" after a list are left alone.
                format!("{} {past}", &c[1])
            })
            .into_owned()
    }

    pub fn finish(&self, text: &str) -> String {
        let mut out = capital(text);
        if self.question.is_match(&out) && !self.wrapped.is_match(&out) {
            out.push('?');
        }
        out
    }

    pub fn tidy_hinglish(&self, text: &str) -> String {
        let mut out = text.to_owned();
        for (find, with) in &self.after[self.after.len() - 3..] {
            out = find.replace_all(&out, *with).into_owned();
        }
        let ends = out.ends_with(|c: char| c.is_alphanumeric());
        if ends && self.hindi_question.is_match(&out) {
            out.push('?');
        }
        capital(&out)
    }
}

fn capital(text: &str) -> String {
    // Links, tags and usernames keep their own case.
    let first = text.split_whitespace().next().unwrap_or("");
    if first.contains(['@', '#', '/', '_']) || first.contains('.') && !first.ends_with('.') || first.chars().skip(1).any(char::is_uppercase) {
        return text.to_owned();
    }
    let mut c = text.chars();
    c.next().map(|f| f.to_uppercase().collect::<String>() + c.as_str()).unwrap_or_default()
}
