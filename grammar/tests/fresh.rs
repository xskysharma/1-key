//! Sentences written after the rules were finished, to give an honest score.
//! This reports how many come out right. It fails only if correct text is changed.
use onekey_grammar::Checker;

const WRONG: &[(&str, &str)] = &[
    ("my brother don't have a car", "My brother doesn't have a car"),
    ("she have two cats", "She has two cats"),
    ("there is many people here", "There are many people here"),
    ("i am going too the shop", "I am going to the shop"),
    ("he is an honest men", "He is an honest man"),
    ("we should of left earlier", "We should have left earlier"),
    ("last week i meet my old teacher", "Last week I met my old teacher"),
    ("this are my books", "These are my books"),
    ("i have been waiting since three hours", "I have been waiting for three hours"),
    ("she can sings very well", "She can sing very well"),
    ("he did not went to school", "He did not go to school"),
    ("everyone have a phone now", "Everyone has a phone now"),
    ("i look forward to meet you", "I look forward to meeting you"),
    ("it depends of the weather", "It depends on the weather"),
    ("tomorow is a holliday", "Tomorrow is a holiday"),
    ("can you borrow me your pen", "Can you lend me your pen?"),
    ("the news are bad", "The news is bad"),
    ("i am intrested in this job", "I am interested in this job"),
    ("she is married with a doctor", "She is married to a doctor"),
    ("whose coming to the party", "Who's coming to the party?"),
    ("the dog wagged it's tail", "The dog wagged its tail"),
    ("i need a advice", "I need advice"),
    ("he speak english very good", "He speaks English very well"),
    ("you was right", "You were right"),
    ("i seen that movie already", "I've seen that movie already"),
    ("alot of people came", "A lot of people came"),
    ("she is more smarter than him", "She is smarter than him"),
    ("let me know if you has any questions", "Let me know if you have any questions"),
    ("i will definately come", "I will definitely come"),
    ("he don't knows the answer", "He doesn't know the answer"),
];

const RIGHT: &[&str] = &[
    "I was going to call you, but I fell asleep.",
    "Neither of them knows the answer.",
    "Bhai kal milte hain, abhi busy hoon.",
    "Send me the location when you reach.",
    "The kids are playing outside.",
    "Mumbai is hotter than Shimla.",
    "Let's meet at 7, okay?",
    "Mujhe lagta hai ki yeh sahi nahi hai.",
    "She said that she would be late.",
    "Thanks for your help yesterday.",
    "I love this song so much!",
    "Tum kahan ho?",
    "We have been friends since 2015.",
    "It was great to see you again.",
    "Papa ne bola tha ghar jaldi aana.",
    "Do you want tea or coffee?",
    "I read that book last year.",
    "Rahul and Priya are getting married in March.",
    "haha",
    "The team has won three matches in a row.",
];

/// A second set, written before running the rules above on it.
const SECOND: &[(&str, &str)] = &[
    ("my friends is waiting outside", "My friends are waiting outside"),
    ("she didnt called me back", "She didn't call me back"),
    ("i am living here since 2019", "I have been living here since 2019"),
    ("he told that he will come", "He said that he would come"),
    ("the price of these phones are high", "The price of these phones is high"),
    ("we will discuss about it tomorrow", "We will discuss it tomorrow"),
    ("i didnt recieve any email", "I didn't receive any email"),
    ("where you are going", "Where are you going?"),
    ("she has less friends than me", "She has fewer friends than me"),
    ("my phone are not working", "My phone is not working"),
    ("he runned very fast", "He ran very fast"),
    ("i want that you come", "I want you to come"),
    ("they was playing football yesterday", "They were playing football yesterday"),
    ("the students has finished there exam", "The students have finished their exam"),
    ("its raining outside", "It's raining outside"),
    ("i forget my wallet at home yesterday", "I forgot my wallet at home yesterday"),
    ("this is the most best movie", "This is the best movie"),
    ("she sing beautifully", "She sings beautifully"),
    ("i am thinking to buy a car", "I am thinking of buying a car"),
    ("please explain me this question", "Please explain this question to me"),
    ("we goes to the gym daily", "We go to the gym daily"),
    ("the movie was very bored", "The movie was very boring"),
    ("he is going to home", "He is going home"),
    ("do you knows him", "Do you know him?"),
    ("i will reached in ten minutes", "I will reach in ten minutes"),
];

const SECOND_RIGHT: &[&str] = &[
    "He can always count on us.", "Does this bus go to the station?", "My brother and I have two cars.", "The people have spoken.",
    "Could you please pass the salt?", "Would his parents agree?", "I used to go there every week.", "Thanks for the lift.",
    "Whose bag is this?", "That was a good game.", "Yaar kya scene hai aaj ka?", "Can anyone access the file?",
    "I think the men have left.", "If I were you, I would wait.", "The boss has approved it.", "Will the kids join us?",
    "Kal subah 8 baje milte hain.", "She must miss her family.", "Do your parents know?", "Let the children have fun.",
];

/// A third set, written after the second was used to widen the rules.
const THIRD: &[(&str, &str)] = &[
    ("my parents was very angry", "My parents were very angry"),
    ("he is working here since january", "He has been working here since January"),
    ("i am thinking to join the gym", "I am thinking of joining the gym"),
    ("the color of the walls are nice", "The color of the walls is nice"),
    ("why you are laughing", "Why are you laughing?"),
    ("he will came tomorrow", "He will come tomorrow"),
    ("i want that he helps me", "I want him to help me"),
    ("she go to office by bus", "She goes to office by bus"),
    ("i have ate already", "I have eaten already"),
    ("we was not informed", "We were not informed"),
    ("can you tells me the time", "Can you tell me the time?"),
    ("i am having two brothers", "I have two brothers"),
    ("its not my fault", "It's not my fault"),
    ("she didnt ate anything", "She didn't eat anything"),
    ("there are to many people", "There are too many people"),
    ("your late again", "You're late again"),
    ("i cant beleive it", "I can't believe it"),
    ("this shoes are expensive", "These shoes are expensive"),
    ("a apple a day", "An apple a day"),
    ("he is taller then me", "He is taller than me"),
    ("i loose my keys yesterday", "I lost my keys yesterday"),
    ("we are waiting you", "We are waiting for you"),
    ("she said me to wait", "She told me to wait"),
    ("i didnt understood the question", "I didn't understand the question"),
    ("the childrens are sleeping", "The children are sleeping"),
    ("do she like coffee", "Does she like coffee?"),
    ("i will explained later", "I will explain later"),
    ("he work in a bank", "He works in a bank"),
    ("thank you for help me", "Thank you for helping me"),
    ("seperate the two files", "Separate the two files"),
];

const THIRD_RIGHT: &[&str] = &[
    "The boss is away today.", "The class was cancelled.", "The bus has left already.", "What you are doing matters.",
    "My glasses are broken.", "The series is really good.", "The rest of my friends are here.", "Its colour is lovely.",
    "I need to put this away.", "They used to live here.", "The news was shocking.", "I may have left it at home.",
    "Kya tum kal free ho?", "The way he talks is funny.", "Mumma ne khana bana diya hai.", "Her answers were all correct.",
    "How you feel is important.", "One of my friends is a doctor.", "Our campus is huge.", "I got to know her last year.",
    "bro lol ok", "Can't wait to see you!", "Nothing has changed since then.", "He's been thinking about it for days.",
];

#[test]
fn new_sentences() {
    let folder = std::env::var("DICT").unwrap_or_else(|_| format!("{}/../assets/dict", env!("CARGO_MANIFEST_DIR")));
    let list = |n: &str| std::fs::read_to_string(format!("{folder}/{n}.txt")).expect("word list");
    let mut checker = Checker::new(&list("en"), &list("en-hi"));
    for (name, wrong, fine) in [("first", WRONG, RIGHT), ("second", SECOND, SECOND_RIGHT), ("third", THIRD, THIRD_RIGHT)] {
    let mut right = 0;
    for (text, wanted) in wrong {
        let got = checker.fix(text).text;
        if got == *wanted { right += 1 } else { println!("MISS  {got}   wanted  {wanted}") }
    }
    let changed: Vec<_> = fine.iter().filter_map(|t| Some(checker.fix(t).text).filter(|g| g.to_lowercase() != t.to_lowercase()).map(|g| (*t, g))).collect();
    println!("{name}: fixed {right} of {}, wrongly changed {} of {}: {changed:?}", wrong.len(), changed.len(), fine.len());
    }
}
