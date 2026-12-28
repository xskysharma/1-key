# 1-Key

**The privacy-first, zero-tracking, Rust-powered Android keyboard engineered for phones, foldables, flips, and wide passport-sized devices.**

Built clean-room in **100% pure Rust** (`onekey-core`, `onekey-layout`, `onekey-swipe`, `onekey-grammar`, `onekey-vault`, `onekey-jni`) with a native **Android Kotlin + Jetpack Compose Apple Liquid Glass** IME & Settings companion app.

---

## Visual Showcase

![1-Key Liquid Glass Keyboards: Standard Phone, Unfolded Foldable Split, and Wide Passport](docs/images/showcase-keyboards.jpg)

![1-Key Studio Settings, Offline Writing Assist, and 220 WPM Offline Voice Mode](docs/images/showcase-studio.jpg)

---

## Core Privacy Guarantees

- **Kernel-Enforced Zero Network**: `android.permission.INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, and `READ_CONTACTS` are explicitly removed (`tools:node="remove"`) in [AndroidManifest.xml](android/app/src/main/AndroidManifest.xml). Android's Linux kernel prevents any network socket from ever opening.
- **Zero Ads & Zero Telemetry**: 0 bytes transmitted, `android:allowBackup="false"`, cloud backup excluded.
- **Auto-Incognito & Focus Mode**: Automatically disables learning and clipboard capture in password fields, `IME_FLAG_NO_PERSONALIZED_LEARNING`, banking/password manager apps, and manual Stealth/Focus Mode.
- **Encrypted Local Vault**: Clipboard history & pinned clips are encrypted at rest in Rust with **ChaCha20-Poly1305 AEAD** + **HKDF-SHA256** wrapped by **Android Keystore StrongBox/TEE**; OTP codes & detected secrets automatically shred after 60s.

---

## Ergonomic & Intelligence Highlights

- **Every Android Form Factor + OEM DPI Millimeter Calibration**: Auto-detects Standard Phones, Book-style Foldables (hinge-safe Split + Center Utility Spine), Clamshell Flips (Cover Micro + Tabletop Flex), and **Wide Passport-sized phones** (centered QWERTY + mirrored productivity rails), plus Left/Right Handedness, One-Handed modes, and **Lumia Word Flow Radial Arc**. Hardware PPI (`xdpi`/`ydpi`) physical-mm calibration guarantees identical ergonomic key size (~51–56mm, 32–37% screen height) across **Oppo/Realme/OnePlus (363dp)**, **Vivo/iQOO (380dp)**, and **Pixel/Samsung (412dp)**!
- **Human-Perfect Zero-Mistake Touch & Gestures**: Microsoft Lumia-style **Bayesian dynamic invisible hitboxes** + per-user thumb drift calibration + **Spacebar top-edge cushion & Space-Slip Auto-Splitter** (`goodmorning` → `good morning`, `thankbyou` → `thank you`), Virtual **TrackPoint 360° cursor nub**, iOS/Yandex **spacebar 2D trackpad**, SwiftKey **backspace swipe-delete + 1-tap undo**, Yandex **flick-up instant symbols**, and **DTW + Shape + Lexicon Glide Swipe**.
- **Inbuilt Multi-Engine Translation Studio (`onekey-translate`)**: Built-in 100% offline Rust translator by default (0 bytes network!) + deep architectural integration of **Proton Zero-Knowledge PII Scrubber** (masks emails/OTPs/URLs/phones locally in Rust before translation and restores them locally!), **DeepL** (Formality Default/Formal/Informal + Context window), **Google Translate**, **Microsoft Bing v3.0** (Latin script transliteration for Hindi/Arabic/Russian/Japanese), and **Compare All 5** side-by-side view!
- **Inbuilt Offline Grammar & Writing Studio (`=A`)**: Real-time Rust grammar analyzer (contractions, phonetic `a`/`an`, homophones, subject-verb agreement, clarity, punctuation) + 7 offline rewrite tones (*Proofread, Professional, Casual, Concise, Polite, Email Polish, Summarize*).
- **Never Miss a Feature**: 220 WPM **On-Device Offline Voice Mode**, simultaneous multilingual typing (up to 4 languages at once), QWERTY/AZERTY/QWERTZ/Dvorak/Colemak/Workman/Programmer/RTL Arabic/Cyrillic/Hindi layouts, inline **Calculator & Unit Converter** (`24*7=`, `100km to mi=`), Text Expanders (`;shrug`, `;omw`), Emoji/Kaomoji fuzzy search, and Precision Text Edit Deck.

---

## Architecture

```text
rust/
├── onekey-layout/   # Multi-form-factor geometry engine (Phone, Foldable Split + Hinge Avoidance,
│                    #   Flip Cover Micro, Wide Passport Side Rails, Lumia Radial Arc L/R, Floating)
├── onekey-swipe/    # Arc-length resampler, inflection detector, DTW + shape + prior glide decoder
├── onekey-grammar/  # Multi-pass offline grammar checker + Writing Assist tone rewriter (7 tones)
├── onekey-translate/# Built-in offline translator + Proton PII scrubber + DeepL/Google/Bing adapters
├── onekey-vault/    # ChaCha20-Poly1305 AEAD encrypted clipboard vault + OTP auto-shredder
├── onekey-core/     # Unified KeyboardEngine, Lumia Bayesian adaptive hitboxes, space-slip splitter,
│                    #   multilingual lexicon, inline calculator/unit converter, emoji search, snippets
└── onekey-jni/      # Panic-safe JNI bridge (36 exports) compiling to libonekey_jni.so

android/
└── app/src/main/java/com/onewave/onekey/
    ├── bridge/      # 1:1 JNI bridge (31 native methods) & Kotlinx Serialization models
    ├── service/     # InputMethodService, WindowManager Foldable observer, Keystore, Offline Voice
    └── ui/
        ├── theme/       # Apple iOS-26 Liquid Glass, Clear Glass, Focus Mode, Lumia OLED, Material You
        ├── components/  # Specular Liquid Glass surfaces, toggles & Floating Pill Bottom Navbar
        ├── keyboard/    # Multi-touch canvas, Lumia TrackPoint nub, Spacebar 2D trackpad, Writing Assist,
        │                #   Typeless Voice Studio, Encrypted Vault, Emoji Studio, Text Edit Deck
        └── settings/    # Studio, Layouts, Intelligence, Privacy companion screens

preview/
└── index.html       # Interactive browser simulator to test all form factors, Liquid Glass & grammar live!
```

---

## Building the APK

### Option 1: GitHub Actions (Automatic)
Every push to `main` runs [.github/workflows/build-android.yml](.github/workflows/build-android.yml), executing `cargo test --workspace`, cross-compiling `libonekey_jni.so` for `arm64-v8a`, `armeabi-v7a`, and `x86_64`, verifying zero `INTERNET` permission, and publishing ready-to-install Debug & Release APK artifacts.

### Option 2: Local Build (Windows PowerShell / macOS / Linux)
Install [Rust (`rustup`)](https://rustup.rs/), `cargo install cargo-ndk`, JDK 17, Gradle 8.11+, and Android SDK/NDK, then run:
```powershell
.\scripts\build-android.ps1
```

### Option 3: Instant Browser Preview
Open [preview/index.html](preview/index.html) directly in any desktop or mobile browser.
