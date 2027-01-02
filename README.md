<p align="center"><img src="docs/logo.webp" width="132" alt="1-key logo"></p>
<h1 align="center">1-key</h1>
<p align="center">A free, open source Android keyboard for English and Hinglish, and 49 more languages.<br>By <a href="https://github.com/xskysharma">Aakash Sharma</a></p>
<p align="center"><a href="https://github.com/xskysharma/1-key/releases/latest"><b>Download the latest APK</b></a> · Android 8 or later · No adverts, no account, no tracking</p>

## New in 1.0.11

[Download the signed APK](https://github.com/xskysharma/1-key/releases/download/v1.0.11/1-key-1.0.11.apk) to update directly from 1.0.9 or the 1.0.10 test build. Keep the existing app installed. This release includes the 1.0.10 improvements.

- **Swipe to delete.** Drag left from Delete to count words. Ease back to zero to cancel, or lift to delete. Swipe right on Delete within eight seconds to restore the last swipe in the same editor. Private fields keep ordinary backspace.
- **Make room for your thumb.** Choose a TrackPoint position above Shift, in the centre or above Delete. Use the arrows in Toolbar shortcuts to reorder each row. On narrow screens, put your favourites first.
- **Find a GIF.** Open GIFs, tap search, type a name and press the checkmark. Submitted searches use GifSnap. Try the GIPHY browser link if no compatible result loads. Twelve original reactions work offline. Android 9 or later is required for animated WebP previews. Attachment support varies by app.
- **Speak and edit.** Choose the microphone, then Translate to select a supported language pair. Download the models once on a compatible ARM64 device. Try Hindi or Bengali into English. Tap the waveform to finish, expand the draft, edit it and use the arrow to insert. Hinglish dictation writes Hindi in Latin letters.
- **Choose how long to keep copies.** Tap the time in Clipboard. Keep up to 40 unpinned copies for an hour, a day, a week, 1, 2 or 6 months, a year or 24 months. Pins stay until removed. Shortening the period can expire older copies.
- **Type with fewer unwanted changes.** Conservative autocorrect is on by default. Review suggestions with a tap. Press Delete to undo a correction after a space. The bin-shaped key still works like Backspace.
- **Format a selection.** Select text in a compatible editor to see bold, italic, strike, code and quote. Apps decide whether markup is rendered. Tap the arrow beside dictation to fold the shortcuts row.

Screenshots from earlier versions are for reference.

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

When you submit an online GIF search, the search term goes to GifSnap. Media is retrieved from its CDN and cached locally. Opening GIPHY sends the search term to that site. Turn off online search under Emoji & GIFs. Incognito and private fields disable online GIF search.

Other network access is used to check for updates, to download a language you ask for, to open a search, a dictionary or an AI chat in your browser, or to translate with an online service you turned on. All connections use HTTPS. Updates are installed only when the checksum matches and the file has the same signature as the app you have. Android then asks you to confirm.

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
