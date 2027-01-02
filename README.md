<p align="center"><img src="docs/logo.webp" width="132" alt="1-key logo"></p>
<h1 align="center">1-key</h1>
<p align="center">A free, open source Android keyboard for English and Hinglish, and 49 more languages.<br>By <a href="https://github.com/xskysharma">Aakash Sharma</a></p>
<p align="center"><a href="https://github.com/xskysharma/1-key/releases/latest"><b>Download the latest APK</b></a> · Android 8 or later · No adverts, no account, no tracking</p>

## 1.0.9 development candidate
 
Additional precision work combines correction and contextual suggestions into one native scan, applies context and learned-word preferences before pruning, preserves partial tap geometry, and improves recovery from missed glide endpoints. This is a candidate, not a claim of Gboard-level accuracy; new CI and physical-device verification are required.


The latest **stable** download remains v1.0.7. This candidate improves queued predictions, explicit common English spelling corrections, glide filtering and satin key rendering; adds Markdown editing, clipboard search, additional finishes, refreshed settings navigation, and animated local GIF previews. GIF delivery uses actual animated files; incompatible receiving apps can use Android Share. The offline catalogue is supplemented by opt-in public-domain/CC0 GIF search from Wikimedia Commons. Only a deliberately submitted search term is sent; private fields cannot access online search. An automatic banner checks for the official stable update while using the keyboard, postpones while typing and never auto-installs. Translation now previews locally and inserts only on explicit action, preserves drafts when an editor rejects the write, and offers model download/repair and manual copy where privacy permits. Ordinary no-suggestions chat fields can use the explicit translation tool. Online translation requires an explicit request; private fields remain protected. Local keyclick sound paths are also repaired. Performance, native APK contents, device compatibility, signing and upgrade checks must pass before publishing. Older screenshots below are historical.

## New in 1.0.7

- Preview satin, custom and deep black themes. Keep predictions visible above a separate row of shortcuts.
- Search emoji without leaving the keyboard. GIFs and stickers come from a built-in collection. Insertion depends on the app.
- Tap the microphone to dictate offline after downloading a supported model. Tap the waveform to finish. Add personal spellings in Voice typing, for example `one key=1-key`.
- Review writing suggestions before applying them. English grammar and tone tools use local rules. Browser-based AI tools are separate.
- Insert the current date and time with `{{date}}` and `{{time}}` in snippets.
- Download an update in Settings, then install it when ready. Android asks for confirmation.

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
- Clipboard history with pins and expiry. Capture requires an eligible editor. Sensitive flags and common code patterns are filtered, but detection can miss unusual formats.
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
- Simulated typing tests live in `engine/tests/human.rs`. Results on physical devices vary.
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
