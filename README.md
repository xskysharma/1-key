<p align="center"><img src="premium.webp" width="148" alt="1-key Premium"></p>
<p align="center">An offline Android keyboard for English and Hinglish, by <a href="https://github.com/xskysharma">Aakash Sharma</a>.</p>
<p align="center"><a href="https://github.com/xskysharma/1-key/releases/latest"><strong>Download 1.0.9 stable</strong></a> &nbsp; · &nbsp; <a href="https://github.com/xskysharma/1-key/tree/preview/1.0.10"><strong>Explore 1.0.10 Preview</strong></a></p>

## About 1-key 1.0.10 Preview

When two fingers overlap, 1-key now types the letters in the order you touched them. Use **Tap check** to test your keyboard or **Strict taps** to keep the exact letters you press. The new **About** screen shows the installed version, offline release notes and controls for the optional updater.

[Read the changes](https://github.com/xskysharma/1-key/blob/preview/1.0.10/notes/1.0.10.txt) · [View the Android build](https://github.com/xskysharma/1-key/actions/runs/52672151126)

The preview installs alongside the stable keyboard. Keep 1.0.9 installed for production updates.

# 1-key 1.0.9

An Android keyboard by [Aakash Sharma](https://github.com/xskysharma). Install the single keyboard APK, enable it and choose it in Android settings. No account, tracking SDK or internet permission. Android 8 or later.

* Hold the comma for settings or slide right while holding it for one-handed mode. Hold the tools icon to open settings directly. Hold Space for languages. Use the four squares and swipe between tool pages.
* Drag left on Delete to preview the words to erase. Move back before lifting to cancel. Use Undo immediately after deletion.
* Tap the magnifier and type a separate DuckDuckGo query. Only submitting opens your browser. The browser and DuckDuckGo receive the query and connection information.
* Open Translate and type a phrase, then press Enter to translate and insert it. Tap a language to cycle through choices. You can also select text before opening Translate. Translation uses the Android 12+ on-device service if installed and supported by your device. It cannot guarantee a particular provider. No cloud fallback, keys or sign-in.
* Emoji artwork is packaged locally from the Google Noto 3D release under the SIL Open Font Licence. New highlights Emoji 17. Sending inserts Unicode. The receiving app chooses its own appearance. GIF and sticker paste needs a compatible editor and an image on the system clipboard.
* Clipboard tools read plain text on opening the panel. Session history is optional, limited to ten items in memory and cleared on leaving the input view. Private mode disables search, translation, clipboard, predictions and glide.
* English and Hinglish support glide and correction. Other character sets vary in coverage. Split layout uses window width. Floating mode supports horizontal adjustment inside the keyboard area.
* About links to GitHub for manual updates. No separate translation APK is needed.

* The microphone switches to an enabled voice keyboard or opens the system picker. The selected provider handles audio under its own privacy policy. Turn off Voice typing to show the gear instead.

### Build
Use Android SDK 35, build tools 35.0.0, NDK r27+, JDK 17, Node.js, Python and Rust with aarch64-linux-android, armv7-linux-androideabi and x86_64-linux-android. Run python3 checks.py then python3 build.py. Build-time downloads include wordfreq, Unicode and Noto resources. Keep signing keys outside the repository.
