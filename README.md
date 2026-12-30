<p align="center"><img src="premium.webp" width="148" alt="1-key Premium"></p>
<p align="center">An offline Android keyboard for English and Hinglish, by <a href="https://github.com/xskysharma">Aakash Sharma</a>.</p>
[Download the latest stable APK](https://github.com/xskysharma/1-key/releases/latest)

# 1-key 1.0.10

* Layout → Touch response offers Balanced, Steady and Strict taps. Steady enlarges the rows and delays holds. Strict taps disables glides, letter holds, flicks and automatic corrections. Hold comma for settings.
* Theme offers eight additional surfaces and twenty independent accents. Save both together with Save current theme.
* English + Hinglish uses local phrase suggestions, including common short spellings. Try “aap kaise ” or “main ja raha ”.
* Tap the four squares → Updates → Check now. The updater contacts GitHub on request, checks the file size, digest, package name, newer version and matching signer, then offers the Android installer. Downloads can be paused. No notification service, background checks or typed text in update requests. This build adds internet and package installation request permissions. Older versions need one manual upgrade. The separate preview has a different app ID.

An Android keyboard by [Aakash Sharma](https://github.com/xskysharma). Install the single keyboard APK, enable it and choose it in Android settings. No account or tracking SDK. Android 8 or later.

* Hold the comma for settings or slide right while holding it for one-handed mode. Hold the tools icon to open settings directly. Hold Space for languages. Use the four squares and swipe between tool pages.
* Drag left on Delete to preview the words to erase. Move back before lifting to cancel. Use Undo immediately after deletion.
* Tap the magnifier and type a separate DuckDuckGo query. Only submitting opens your browser. The browser and DuckDuckGo receive the query and connection information.
* Open Translate and type a phrase, then press Enter to translate and insert it. Tap a language to cycle through choices. You can also select text before opening Translate. Translation uses the Android 12+ on-device service if installed and supported by your device. It cannot guarantee a particular provider. No cloud fallback, keys or sign-in.
* Emoji artwork is packaged locally from the Google Noto 3D release under the SIL Open Font Licence. New highlights Emoji 17. Sending inserts Unicode. The receiving app chooses its own appearance. GIF and sticker paste needs a compatible editor and an image on the system clipboard.
* Clipboard tools read plain text on opening the panel. Session history is optional, limited to ten items in memory and cleared on leaving the input view. Private mode disables search, translation, clipboard, predictions and glide.
* English and Hinglish support glide and correction. Other character sets vary in coverage. Split layout uses window width. Floating mode supports horizontal adjustment inside the keyboard area.
* About also opens the built-in updater. No separate translation APK is needed.

* The microphone switches to an enabled voice keyboard or opens the system picker. The selected provider handles audio under its own privacy policy. Turn off Voice typing to show the gear instead.

### Build
Use Android SDK 35, build tools 35.0.0, NDK r27+, JDK 17, Node.js, Python and Rust with aarch64-linux-android, armv7-linux-androideabi and x86_64-linux-android. Run python3 checks.py then python3 build.py. Build-time downloads include wordfreq, Unicode and Noto resources. Keep signing keys outside the repository.
