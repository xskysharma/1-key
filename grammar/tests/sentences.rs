//! Real sentences with the answer a careful person would give.
use onekey_grammar::Checker;
use std::time::Instant;

const FIX: &[(&str, &str)] = &[
    ("he go to school every day", "He goes to school every day"),
    ("she dont like me", "She doesn't like me"),
    ("i has a apple and an banana", "I have an apple and a banana"),
    ("Their going to there house over they're", "They're going to their house over there"),
    ("I could of done it better", "I could have done it better"),
    ("yesterday i go to the market and buy some vegetables", "Yesterday I went to the market and bought some vegetables"),
    ("the childs is playing outside", "The children are playing outside"),
    ("your the best person i know", "You're the best person I know"),
    ("me and him went to office", "He and I went to office"),
    ("I am agree with you", "I agree with you"),
    ("how many money do you have", "How much money do you have?"),
    ("he is more taller than me", "He is taller than me"),
    ("I have went there before", "I have gone there before"),
    ("does he knows about it", "Does he know about it?"),
    ("we was waiting for you since two hours", "We were waiting for you for two hours"),
    ("Please revert back to me by tomorrow", "Please reply to me by tomorrow"),
    ("its a nice day isnt it", "It's a nice day isn't it"),
    ("I didn't knew that", "I didn't know that"),
    ("we need to discuss about the plan", "We need to discuss the plan"),
    ("he gave me some good advices", "He gave me some good advice"),
    ("she is good in cooking", "She is good at cooking"),
    ("i recieved your mesage", "I received your message"),
    ("one of my friend is coming", "One of my friends is coming"),
    ("they was happy", "They were happy"),
];

/// Correct text, casual text and Hinglish that must come back exactly as it was.
const KEEP: &[&str] = &[
    "The report was finished on time and everyone was happy.",
    "Can you send me the file before 5 pm?",
    "Hey, are you free this weekend?",
    "I'll call you when I get home.",
    "Aakash is coming to Delhi on Friday.",
    "Visit https://example.com for more.",
    "The meeting is at 3.30 p.m. in the main hall.",
    "Kal main office nahi aaunga",
    "Aap kaise ho bhai, kya kar rahe ho?",
    "Yaar mujhe bahut neend aa rahi hai",
    "Main ghar pahunch gaya hoon.",
    "She has been working here for ten years.",
    "What a beautiful day",
    "If I go tomorrow, I will tell you.",
];

const TIDY: &[(&str, &str)] = &[
    ("aap kaise ho", "Aap kaise ho?"),
    ("kal milte hai , theek hai", "Kal milte hai, theek hai"),
    ("mera kaam ho gaya. he go home", "Mera kaam ho gaya. He goes home"),
];

#[test]
fn fixes_real_sentences() {
    let read = |n: &str| std::fs::read_to_string(format!("{}/../assets/dict/{n}.txt", env!("CARGO_MANIFEST_DIR")));
    let folder = std::env::var("DICT").ok();
    let word_list = |n: &str| folder.as_ref().map_or_else(|| read(n), |f| std::fs::read_to_string(format!("{f}/{n}.txt"))).expect("word list");
    let start = Instant::now();
    let mut checker = Checker::new(&word_list("en"), &word_list("en-hi"));
    println!("load {:?}", start.elapsed());
    let mut wrong = 0;
    let mut slowest = std::time::Duration::ZERO;
    let same = KEEP.iter().map(|k| (*k, *k));
    for (text, expected) in FIX.iter().copied().chain(same).chain(TIDY.iter().copied()) {
        let start = Instant::now();
        let got = checker.fix(text).text;
        slowest = slowest.max(start.elapsed());
        if got != expected {
            wrong += 1;
            println!("WRONG  {text}\n  got    {got}\n  wanted {expected}");
        }
    }
    println!("{wrong} wrong of {}, slowest {slowest:?}", FIX.len() + KEEP.len() + TIDY.len());
    assert_eq!(wrong, 0);
}
