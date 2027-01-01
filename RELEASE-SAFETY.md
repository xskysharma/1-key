# 1-key stable release gate

The production application ID is `com.onewave.onekey`. The released v1.0.6 APK (version code 10006) is the permanent signing-certificate reference. Never create a new production key, upload a private key or password to GitHub, or sign an upgrade with a debug/preview certificate.

## Before release

1. Start from the current stable `main`, not a separate preview branch. Check the current stable version on GitHub.
2. Keep the application ID and Android 8 (API 26) compatibility. Choose a strictly newer version and code using the existing scheme: major × 10000 + minor × 100 + patch.
3. Build the native libraries and release APK using the instructions in README.md. Run JVM, Rust and physical-device tests. Verify that private text fields do not learn input and that taps, glides, suggestions, grammar review, clipboard and OTA work. Do not publish a preview APK as stable.
4. Sign the aligned release APK **locally** with the original production keystore; keep it and its credentials outside the repository. Use Android SDK Build Tools. Never put passwords on a command line or in committed files. Rename the final signed APK `1-key-<version>.apk`.
5. Download and retain the original [v1.0.6 production APK](https://github.com/xskysharma/1-key/releases/tag/v1.0.6) as a reference. Verify the candidate against it.

Example in PowerShell (adjust local paths and version values):

```powershell
python tools/verify-release.py --reference "C:\path\1-key-1.0.6.apk" --candidate "C:\path\1-key-1.0.7.apk" --version 1.0.7 --previous-version 1.0.6 --build-tools "$env:ANDROID_HOME\build-tools\<installed-version>"
```

The verifier uses Java and Android Build Tools (`aapt2`, `lib/apksigner.jar`), plus Python 3.10 or later. It does not need the private key, any credentials, or network access. It checks the pinned GitHub SHA-256 of the original release, both APK signatures, exactly matching certificate digests, package name, minimum SDK, non-debuggable APKs, version codes and the OTA filename.

**Stop if verification fails.** Do not bypass it. A successful gate confirms release identity, not app correctness.

6. Install the candidate over a copy of the current stable app on a test Android device. Confirm settings and personal data remain, the IME is still enabled, and the app works in multiple input fields. Test on a range of Android versions before release.
7. Only after tests and approval, publish the signed APK as a stable GitHub release tagged `v<version>`. Include honest release notes and the final APK SHA-256 printed by the verifier. Check that the GitHub release asset name and digest are available to the built-in updater.

Run verifier logic tests with `python tools/test-verify-release.py`. These tests do not replace actual APK verification.
