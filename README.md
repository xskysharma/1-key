<p align="center"><img src="docs/logo.webp" width="132" alt="1-key logo"></p>
<h1 align="center">1-key</h1>
<p align="center">A free, open source Android keyboard for English and Hinglish, and 49 more languages.<br>By <a href="https://github.com/xskysharma">Aakash Sharma</a></p>
<p align="center"><a href="https://github.com/xskysharma/1-key/releases/latest"><b>Download the latest APK</b></a> · Android 8 or later · No adverts, no account, no tracking</p>

![1-key keyboard and settings](docs/screens.webp)

## What it does

**Typing**
- English and Hinglish together, with no switching. Suggestions, next words and corrections that know Hindi sounds, so "bhookh" stays "bhookh".
- [51 keyboards](#languages), from Hindi, Tamil and Korean to Greek and Icelandic, each with its own word list.
- Typing and glide typing read where your thumb landed and what the sentence says. "yoy" becomes "you", and "howare" becomes "how are".
- A small stick between G, H and B moves the cursor. Push further to go faster. You can also swipe on Space.
- Swipe on Delete to erase words, with a button that brings them back.
- English grammar fixes with a reason for each one.

**Tools**
- Translation on the phone, without internet. Proton, DeepL, Google and Microsoft can be added with your own key.
- Voice typing on the phone, without internet, that leaves out "um" and repeated words.
- Meanings: look up a word in Cambridge, Oxford, Merriam-Webster, Collins, Longman or American Heritage, in your browser.
- Clipboard with pins. After you copy a message, the code, number or link inside it has its own button.
- Text shortcuts, text editing keys, DuckDuckGo search, and a switch from Hinglish to Hindi script.
- Emoji with search, skin tones and text faces, and an optional row of your usual ones above the keys.

**Look**
- Royal blue by default, with nine more themes, your own colour, wallpaper colours, painted scenes or your own photo. Text contrast is checked in every theme.
- One-handed, floating and split layouts for foldables, tablets and landscape.
- TalkBack reads and presses every key.

## Privacy

What 1-key learns stays in its private storage on your phone. Nothing is learned from password fields or in incognito.

It goes online only to check for updates, to download a language you ask for, to open a search, a dictionary or an AI chat in your browser, or to translate with an online service you turned on. All connections use HTTPS. Updates are installed only when the checksum matches and the file has the same signature as the app you have. Android then asks you to confirm.

## Languages

| | Languages |
| --- | --- |
| Suggestions and automatic correction | English + Hinglish, English, Hindi, Bengali, Urdu, Arabic, Persian, Hebrew, Russian, Ukrainian, Bulgarian, Macedonian, Serbian, Greek, Spanish, French, German, Portuguese, Italian, Dutch, Catalan, Romanian, Polish, Czech, Slovak, Hungarian, Croatian, Slovenian, Lithuanian, Latvian, Swedish, Norwegian, Danish, Finnish, Icelandic, Turkish, Vietnamese (Telex), Indonesian, Malay, Filipino |
| Suggestions, and correction of clear slips in long words only | Korean, Marathi, Nepali, Gujarati, Punjabi, Tamil, Telugu, Kannada, Malayalam |
| Typed by sound | Chinese (pinyin), Japanese (romaji) |
| Private translation | 42 languages, to and from English and each other. The list with sizes is in Settings, Tools, Offline |
| Grammar fixes | English, and the English in Hinglish |

## Good to know

- Private translation needs a 64-bit ARM phone. Voice typing does not work on 32-bit phones. Everything else works on both.
- Accuracy is measured with simulated thumbs on sentences the engine has never seen (`engine/tests/human.rs`). At a normal pace, 95 of 100 English words are right after Space, and a swipe finds the right word first 97 times in 100. Real thumbs differ.
- Private translation uses small models. They are quick and private, but make more mistakes than the large online services.
- Emoji you send are drawn by the app that receives them.
- Some phones keep a strip at the screen edge for their Back gesture. Start a swipe on Delete from the middle of the key.

## Build

You need JDK 17 or later, the Android SDK, NDK 30.0.16248370, CMake with Ninja, Rust with the three Android targets, and PowerShell 7.

```
git clone --recurse-submodules https://github.com/xskysharma/1-key
cd 1-key
pwsh tools/build-native.ps1
./gradlew assembleDebug testDebugUnitTest
```

| Folder | What is in it |
| --- | --- |
| `app` | The Android app, in Kotlin |
| `engine` | Suggestions, corrections and glide typing, in Rust |
| `grammar` | English grammar: Harper with 1-key's own rules |
| `translate`, `voice` | Small bridges to the translation and speech engines |
| `assets` | Word lists, common word pairs, emoji and the pinned lists of downloadable models |
| `tools` | Scripts that make the word lists and test on a phone |

## Licence

1-key is free software under the [GPL-3.0](LICENSE). It is built on the work of many others, thanked in [NOTICE.md](NOTICE.md).
## Screenshots

The screens below were captured with version 1.0.2 installed, except the update sheet, which shows the update from 1.0.2 to 1.0.3.

**Keyboard**  
<img src="docs/872_6_zr7x.jpg" width="240" alt="1-key keyboard screenshot (captured with version 1.0.2 installed)">

**Keyboard**  
<img src="docs/873_5_o4ur.jpg" width="240" alt="1-key keyboard screenshot (captured with version 1.0.2 installed)">

**More tools**  
<img src="docs/877_1_ik74.jpg" width="240" alt="1-key more tools screenshot (captured with version 1.0.2 installed)">

**Translation**  
<img src="docs/876_2_uiqd.jpg" width="240" alt="1-key translation screenshot (captured with version 1.0.2 installed)">

**Settings**  
<img src="docs/874_3_8leo.jpg" width="240" alt="1-key settings screenshot (captured with version 1.0.2 installed)">

**About — version 1.0.2 installed**  
<img src="docs/875_4_1fhy.jpg" width="240" alt="1-key About screen showing version 1.0.2 installed">

**Update sheet — 1.0.2 to 1.0.3**  
<img src="docs/880_0_yzjr.jpg" width="240" alt="1-key update sheet showing the update from version 1.0.2 to 1.0.3">

