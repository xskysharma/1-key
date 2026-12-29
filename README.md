<p align="center"><img src="premium.webp" width="168" alt="1-key Premium"></p>

# 1-key · 1.0.6

A free Android keyboard with English and Hinglish suggestions. The keyboard runs offline, has no advertising or tracking SDKs and requests no permissions. Designed for Android 8 and later.

Designed and developed by [Aakash Sharma](https://github.com/xskysharma). **1.0.6** is the first listed release. [Download the latest version](https://github.com/xskysharma/1-key/releases/latest).

### Updates

Open **About → Look for a new version**. With the matching optional 1-key Translate companion installed, use **Check now** or opt in to roughly twice-daily checks. Allow notifications for alerts. No typing data goes into these requests. GitHub receives standard connection information including your IP address. The companion downloads only after you tap Download. It checks the GitHub SHA-256 digest, package, version and signing certificate before handing the keyboard APK to Android for approval. Allow installs from this companion only if you trust it. Updates target the keyboard. Update the companion separately on GitHub.

Without the companion the keyboard provides a manual link to the release page. Automatic checks are off by default.

### Start typing

Install **1-key-1.0.6.apk**, open 1-key, enable it in Android settings and choose it from the input picker. If you installed an earlier debug package, switch keyboards before removing that old app.

* Type **kaise** and tap **कैसे**. Tap the four squares for more tools. Drag across the space bar to move the cursor horizontally or vertically.
* Hold a top-row letter for a digit. Double-tap Shift for capitals. Hold Delete to repeat. Swipe left from Delete to remove a word. Open Typing to configure the trail, cursor and clipboard shortcut. Tap **?123** for symbols.
* In **Layout**, choose Auto, Left, Right, Full or Split. Auto splits at 595 dp. Set height and letter size separately.
* Select text in an editor and open **Proofread** or **Translate**. Tap a proposed replacement to apply it. Proofreading uses a short list of English grammar and spelling rules. The offline phrasebook covers 20 everyday phrases.
* **Private mode** turns off predictions, glide and writing tools. The keyboard also suppresses them for password fields marked by the host app. Only preferences are saved.

Tap the smiley for the offline emoji grid. Choose **New** for Emoji 17 and 18, and hold an item for its name. Your device and the receiving app determine how it looks. Unsupported glyphs may appear as names or boxes.

### Optional online translator

**1-key-Translate-1.0.6.apk** is a separate app with internet permission. Install the matching signed build to open it from the keyboard. Review your selection and choose the target language, enter your own provider key and tap Send. You can also use Android’s text selection menu in compatible editors. Copying a result puts it on the system clipboard. The provider receives the submitted text, IP address and credentials and may charge or retain data under its own terms. No provider key is bundled. Provider accounts, languages and quotas vary.

[Proton](https://developer.proton.me/translate-api/reference/deepl) · [DeepL](https://developers.deepl.com/api-reference/translate/request-translation) · [Google](https://docs.cloud.google.com/translate/docs/reference/rest/v2/translate) · [Microsoft](https://learn.microsoft.com/azure/ai-services/translator/text-translation/reference/v3/translate)

### Build

Use Linux, Node.js with npm, JDK 17, Python 3.10+, SDK platform 35, build tools 35.0.0 and NDK r27 or newer. Set ANDROID_HOME and ANDROID_NDK_HOME. Install the Rust targets with `rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android`. Run `python3 checks.py` then `python3 build.py`. Unsigned APKs are in out/. For local signing set KEYSTORE, KEY_ALIAS, KEYSTORE_PASSWORD and KEY_PASSWORD outside the repository. Keep signing material private.

Rust handles suggestions, path matching, phrase lookup and grammar. Java implements the Android IME, settings and translator. Python drives builds and checks. The offline dictionaries are prepared from wordfreq data at build time. No third-party keyboard binaries are bundled.

### Limits

This first edition has a frequency-ranked vocabulary and experimental glide matching. It does not include speech recognition, GIFs, predictive language models or physical hinge detection. Split layout is based on window width. Online services require independent verification with credentials. Physical device testing is still needed, particularly for foldable postures, OEM insets, accessibility and rapid multi-touch input.

## Typing in 1.0.6

Use **Typing → Language** or hold Space to search the offline character sets. The arrow cycles through character pages. Latin alphabets use a QWERTY base. Other scripts use character pages, with dedicated ordering for Hindi, Russian and Arabic. Complex input methods such as Pinyin and Japanese conversion are not included. Character coverage depends on the Android fonts.

English and Hinglish provide glide suggestions and conservative correction on Space. Press Backspace immediately after a correction to undo it. Disable auto-correction separately under Typing. The keyboard never learns or uploads typed text.

Additional word lists provide prefix completion. See [data credits](NOTICE.md). Building downloads wordfreq and CLDR on the build machine. Installed keyboards work offline.
