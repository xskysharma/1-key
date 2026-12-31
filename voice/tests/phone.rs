//! Needs a model and recordings, so it runs on a phone. VOICE is a folder with
//! `<model>.tzf`, `vad` and 16 kHz recordings named `<model>_<language>_<n>.wav`.
use onekey_voice::Dictation;
use std::time::Instant;

#[test]
fn writes_what_was_said() {
    let Ok(folder) = std::env::var("VOICE") else { return };
    let mut files: Vec<_> = std::fs::read_dir(&folder).unwrap().filter_map(|f| f.unwrap().file_name().into_string().ok()).filter(|f| f.ends_with(".wav")).collect();
    files.sort();
    assert!(!files.is_empty());
    for file in files {
        let mut name = file.split('_');
        let (model, language) = (name.next().unwrap(), name.next().unwrap());
        let bytes = std::fs::read(format!("{folder}/{file}")).unwrap();
        let sound: Vec<f32> = bytes[44..].chunks_exact(2).map(|b| i16::from_le_bytes([b[0], b[1]]) as f32 / 32768.0).collect();
        let load = Instant::now();
        let mut d = Dictation::new(&format!("{folder}/{model}.tzf"), &format!("{folder}/vad"), language, 2).unwrap();
        let load = load.elapsed();
        let start = Instant::now();
        let mut slowest = std::time::Duration::ZERO;
        for part in sound.chunks(1600) {
            let one = Instant::now();
            d.push(part);
            slowest = slowest.max(one.elapsed());
        }
        d.finish();
        println!("{file}: {:.1} s of speech, load {load:?}, work {:?}, slowest step {slowest:?}\n  {}", sound.len() as f32 / 16000.0, start.elapsed(), d.settled);
        assert!(!d.settled.is_empty());
    }
}
