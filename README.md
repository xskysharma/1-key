<p align="center"><img src="premium.webp" width="148" alt="1-key Premium"></p>

# 1-key 1.0.10

An Android keyboard by [Aakash Sharma](https://github.com/xskysharma). The keyboard works offline on Android 8 and later. It needs no account, internet permission or tracking SDK.

## About 1-key

**[What’s new in 1.0.10](notes/1.0.10.txt)** · [Stable downloads](https://github.com/xskysharma/1-key/releases/latest) · [Report a problem](https://github.com/xskysharma/1-key/issues)

Open **About** to see your installed version, read the changes offline and manage OTA checks. A **Preview** label identifies a separate test installation. Preview builds can alert you to stable releases. Production upgrades require the stable keyboard and matching updater.

## Try the keyboard

Install **1-key**, enable it under Android’s on-screen keyboards and choose it as your input method. In **1-key settings → Tap check**, follow the letters to check individual presses and repeated letters on your own device. The score belongs to the current screen only.

* The default layout uses the available width, display density, insets and screen height. Short and tall presets, one-handed, split and floating layouts are available in Preferences.
* Each finger has a separate press. The keyboard resolves overlapping taps in contact order. A short drift from the face of a visible letter keeps that letter. A tap in the narrow gutter can settle onto a neighbouring key. Glide typing and deliberate long presses have separate rules.
* **Corrections and suggestions → Strict taps** pauses letter glides, flicks, gutter retargeting and automatic word correction. You can still select suggestions and use long presses. Turn on key pop-ups under Preferences.
* English and Hinglish support glide typing and correction. The first suggestion keeps your own spelling. Hold it to add a word to your personal dictionary. Choose a second dictionary for completions in another language that uses your layout. Dictionary coverage varies by language.
* Hold the comma for settings or slide right while holding it for one-handed mode. Hold Space for languages. Drag Space to move the cursor. Drag left on Delete to preview words. Slide back to cancel. Tap Delete to undo automatic correction.

## Tools

* Tap the four squares and swipe between tool pages. Use the pencil for handwriting, search, language controls and **Edit toolbar**. Choose one of the three positions and a shortcut. Choosing an existing shortcut swaps positions.
* Handwriting recognises one printed Latin letter at a time. Draw a letter with a finger or stylus, then tap one of the four matches. Use **Aa** for capitals.
* Select text, then open the wand for local proofreading, common rephrasings, tone changes, case and emoji. These edits use rules and show a preview before replacing text. Drag the selection controls in **Editing** to adjust a selection.
* Translate accepts a typed phrase or selected text. It checks a 40-entry English, Hindi and Romanised Hindi phrasebook first. Other translations require a compatible Android 12+ on-device translation service. Language support depends on the installed provider.
* Search emoji by name and hold a favourite to save it. The GIF tool animates a local emoji. Stickers combine two emoji and let you save a pair. Compatible apps can receive GIF or PNG images. **As text** inserts Unicode instead. Generated images use temporary, item-specific read grants. The cache is limited to 32 items and pruned on the next creation.
* Voice input can switch to an enabled voice keyboard or open Android’s speech dialogue. In dialogue mode tap the result to insert it. The system provider may use a network. No microphone or camera permission is requested by 1-key. Camera-based sign recognition is not included.
* Web search opens DuckDuckGo in your browser only when submitted. Emoji search runs locally.

## Privacy and updates

Clipboard suggestions are off by default. When enabled, the keyboard can offer a recently copied plain-text clip when a field opens. Marked sensitive clips are excluded. Optional session history retains at most ten clips in memory until you leave the input view. Private fields disable prediction, previews, handwriting, clipboard, search, voice, translation and glide input.

For stable releases, install **1-key Updates** from the [same release](https://github.com/xskysharma/1-key/releases/latest) as the keyboard. Both packages must have the same signing certificate. Open **About → OTA updates** and choose **Enable** for periodic checks, or choose **Manual only**. Android can delay scheduled checks. Allow notifications for alerts.

The updater is a separate app. It checks GitHub for a stable release about every 12 hours when enabled. It checks the release URL, file size, SHA-256 digest, package ID, signing certificate and version before offering installation. You choose whether to download and approve each installation in Android. No typing data is sent to the updater. You can disable automatic checks or uninstall the updater independently.

## Builds and previews

The active build uses the Java sources in this directory, the JNI bridge and the Rust engine. Use SDK 35, build tools 35.0.0, NDK r27+, JDK 17, Node.js, Python and Rust with aarch64-linux-android, armv7-linux-androideabi and x86_64-linux-android. Set ANDROID_HOME and ANDROID_NDK_HOME. The build downloads wordfreq, Unicode and Noto resources.

```sh
python3 checks.py
sh tests/run.sh
python3 build.py
```

The Android workflow builds the keyboard and updater, then runs emulator checks. **Preview** APKs have separate application IDs, share a disposable test certificate and can coexist with stable installs. They can check for releases but cannot install a production upgrade over a preview. Previews from different runs may require removing the earlier preview first.

For a stable release, sign both production APKs with the existing release key outside the repository. Verify both certificates and the emitted APKs. Publish the signed assets as `1-key-1.0.10.apk` and `1-key-Updates-1.0.10.apk` under `v1.0.10` only after validation. The unsigned build and test certificates are unsuitable for production updates.

Emoji artwork comes from the Google Noto 3D release under the SIL Open Font Licence. See [data and artwork notices](NOTICE.md).
