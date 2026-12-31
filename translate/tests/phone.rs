//! Needs real models, so it runs on a phone: set MODELS to a folder of downloaded directions.
use bergamot_sys::BlockingService;
use onekey_translate::{open, translate};
use std::time::Instant;

#[test]
fn translates_real_sentences() {
    let Ok(folder) = std::env::var("MODELS") else { return };
    let service = BlockingService::new(64);
    let mut load = |name: &str| {
        let start = Instant::now();
        let model = open(&format!("{folder}/{name}")).expect(name);
        println!("load {name} {:?}", start.elapsed());
        model
    };
    let (hi_en, en_hi, en_es, en_ja) = (load("hi-en"), load("en-hi"), load("en-es"), load("en-ja"));
    let show = |label: &str, text: &str, first, second| {
        let start = Instant::now();
        let out = translate(&service, first, second, text);
        println!("{label} {:?}  {text}  =>  {out}", start.elapsed());
        out
    };
    assert!(show("hi-en", "आप कैसे हैं?", &hi_en, None).to_lowercase().contains("how are you"));
    show("hi-en", "मैं कल दिल्ली जा रहा हूँ, क्या तुम साथ चलोगे?", &hi_en, None);
    show("hi-en", "मुझे भूख लगी है। चलो खाना खाते हैं।", &hi_en, None);
    show("en-hi", "I will reach home in ten minutes.", &en_hi, None);
    show("en-hi", "Happy birthday! I hope you have a wonderful day.", &en_hi, None);
    assert!(show("en-es", "Good morning, my friend.", &en_es, None).to_lowercase().contains("buenos días"));
    show("en-ja", "Where is the nearest station?", &en_ja, None);
    show("hi-es", "मुझे एक गिलास पानी चाहिए।", &hi_en, Some(&en_es));
    let lines = show("lines", "Hello.\n\nThank you.", &en_es, None);
    assert_eq!(lines.split('\n').count(), 3);
}
