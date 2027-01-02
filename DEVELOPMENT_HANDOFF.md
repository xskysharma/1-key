# 1.0.9 precision candidate (2 January 2027)

**Do not publish yet.** v1.0.7 remains stable; base main c3b0d1d6aa59f576e2a87cfa481e91a02af39092 (merged PR #2). Development branch feature/1.0.9-precision. VersionName 1.0.9, versionCode 10009 because the installed 1.0.7 updater enforces tag-derived codes; 10008 would be refused. Application ID is unchanged. Do not replace the signing key; the expected SHA-256 certificate is db4724ec1cf3a9f06310dbbc737dcf33e1ab58121bdefd3fda35eb647f82e80b.

## Changes in this candidate

- Latest-only queued prediction calculation; stale work discarded before JNI where possible, with fairness to glide and dictionary work. The space key uses an immediate conservative English spelling table (including maam → ma'am) without waiting for a worker. Undo and private-field rules remain in force.
- Cached opaque satin key deck; targeted press/trail feedback, final pointer samples and multi-thumb handling. Rust glide prunes expensive resampling until geometric/score filters pass; adds invalid-input/empty-candidate guards. No claim of Gboard parity or measured latency.
- Original satin finishes, more neutral OLED palette, own orbit/Markdown icons, redesigned emoji controls/toolbar/snippet offers, settings home organisation and calibration reset.
- Markdown insertion with caret between delimiters and selection wrapping; clipboard search revalidates the editor and entry on insertion.
- GIF/sticker panel now decodes the real local GIF/PNG payload in a background worker, animates the GIF preview and does not silently replace unsupported attachments with emoji. Still a small offline reaction catalogue, not a licensed internet GIF search engine.
- Vietnamese Telex repeat-w handling; added JVM regression coverage for queue behaviour, immediate spelling and Markdown.

## Validation and remaining work

No local Android SDK/Gradle/Rust/ADB or original production signing key is available in this session. This is source-level implementation, not a signed verified release. GitHub CI must run against this exact branch; resolve all failures. Verify actual Android native libraries, optimized APK, signing certificate, OTA metadata/checksum and a physical v1.0.7 upgrade. Run phone checklist and measure typing, glide, prediction, rendering, accessibility and memory; test English/Hinglish and the remaining languages, GIF attachments in host apps (including unsupported MIME types), and privacy. Original screenshots in README are historical and must be replaced by actual device captures, not mockups. Remaining: broader licensed GIF catalogue, larger multilingual context models, full settings backup/restore, speech accuracy improvements, device-specific tuning and release signing/publishing. Do not claim those are completed.

---

# 1-key v1.0.7 — Development handoff

Checkpoint: 2 January 2027. Continue from the latest HEAD of `feature/1.0.7-precision`, not from main or an older local checkout.

## Source of truth
- Repository: https://github.com/xskysharma/1-key
- Candidate branch: `feature/1.0.7-precision`
- Draft PR: https://github.com/xskysharma/1-key/pull/2
- Last code commit before this handoff: `5393bab39c5a699b37246b04e22aedba91343d79`
- Android application ID: `com.onewave.onekey`
- Public stable: v1.0.6 / 10006; candidate: v1.0.7 / 10007.
- Keep the existing app ID and original production signing certificate. Do not replace the key, commit a signing secret, or release a debug-signed APK.
- Main and the public release have not been updated by this handoff.

## User's product brief
Build an original, premium, Android-native keyboard with the compact familiarity of a modern mobile keyboard: tactile satin texture, elegant symbols, consistently filled smile icon across every theme, accurate spacing, an integrated prediction strip and writing toolbar, adjustable number row, swipe typing, autocorrection, thumb-specific touch adaptation, dictation, clipboard, emoji and GIF search, AI rewrite/polish/grammar/translation, snippets and quicklinks. References include Raycast iOS, FUTO and other keyboard screenshots; use them for quality/functionality, not to reproduce a proprietary interface exactly. Prioritise practical ergonomics, readability, stable performance, Android integration, accessibility, privacy, and safe OTA upgrades.

## Implemented and committed on candidate branch
- Satin material option and cached microtexture; theme-aware key faces and icons, filled smile glyph; retain selectable glass finish.
- Responsive keyboard toolbar/prediction rail, adaptive icon layout, insets, and narrower gesture exclusion around backspace.
- Settings groundwork replaced nested page gestures with stable scroll, category tabs, search index, responsive rail/dock, keyboard preview, dedicated emoji/snippet pages and responsive archive.
- Existing candidate work on swipe/touch profile, typing rules, emoji/snippets, multilingual/offline translation and grammar, voice, and keyboard panels; inspect the PR diff before modifying these areas.
- Android writing activity and system integrations for supported sharing/selected-text actions, launcher shortcut and quick tile; no new permission for these integrations.
- Regression tests and phone/device checklist. Candidate version bumped to 1.0.7.
- Android CI compile fixes (SettingsIndex regex and ToolsPage receiver) applied in last code commit.

## Verification at checkpoint
GitHub Actions: https://github.com/xskysharma/1-key/actions/runs/53203168849
- Android unit tests: PASSED (job 164754740027).
- Rust tests: running at checkpoint (job 164754739645); check terminal result before proceeding.
- The Android test job is not proof of production APK signing, installation, IME behaviour or device visual quality. Physical-device QA still required.
- The Linux chat workspace does not contain the original Windows production signing bundle or a local Android SDK/Gradle installation. CI has been used for compilation/unit tests.
- Existing public OTA asset: `1-key-1.0.6.apk` at https://github.com/xskysharma/1-key/releases/download/v1.0.6/1-key-1.0.6.apk (51,244,080 bytes; SHA-256 128cf218474e648200b456f105c8ee45c520061d08dc7f19236c5529f775af1c).

## Remaining work requested by the user (NOT completed)
1. **Premium all-theme rebuild:** inspect `keyboard/Theme.kt`, `keyboard/Satin.kt`, settings `Pages.kt`. Give every named theme a curated, distinct light/dark key/deck/special-key palette and appropriate texture; retain custom/wallpaper behaviour. Keep icons consistently legible, theme accents true to their identity, contrast suitable, and provide an accurate live preview. Replace cramped old colour orbs with responsive miniature keyboard tiles and clearly selected finish/theme. Test contrast on every built-in theme, light/dark/AMOLED/custom/wallpaper.
2. **Complete settings polish:** build on the already-committed settings architecture (`settings/SettingsActivity.kt`, `SettingsIndex.kt`, `Pages.kt`, `Glass.kt`, `Liquid.kt`, `Maker.kt`). Check navigation, back behaviour, search, long lists, category switching, state retention, expanded screens, screen reader labels and touch target sizes. Keep settings responsive, calm, original, and usable rather than cosmetic. Ensure all existing functionality remains reachable.
3. **OTA lifecycle and safety:** current update implementation exists in `net/Updater.kt`, `Net.kt`, settings `Pages.kt`, `Maker.kt`, `Prefs.kt`, `InstallActivity.kt`, `ime/OneKeyService.kt`. Inspect current source and preserve user-confirmed installation. Proposed improvement: application-scoped update state across tabs/rotation; check on settings startup, show meaningful release popup with current/new version, notes, APK size, download progress, cancel/retry and time-limited Later; no intrusive mid-typing overlays. Distinguish errors from up-to-date. Keep stable release channel, validate trusted asset URL/tag, SHA-256 and exact expected file size; enforce package ID, actual expected version code/name, minSdk and exact original installed certificate set, not merely a lineage fallback. Verify cached APK again before install; use Android's explicit install consent, handle unknown-source permission and cancellation, abandon failed PackageInstaller sessions. No silent updates or broadened permissions. Use cached valid metadata, throttle network failures, manual check bypasses snooze. Do not remove old release functionality until new path tested.
4. **Swipe / section audit:** inspect `keyboard/KeyboardView.kt`, `SwipeIntent.kt`, `TouchProfile.kt`, `ime/Deck.kt`, `OneKeyService.kt`, `panels/TopBar.kt`, `EmojiGrid.kt`, and `engine/src/glide.rs`. Check pointer cancellation, simultaneous thumb touches, glide/tap arbitration, backspace swipes, press/repeat, correction/undo, one-hand and landscape widths, number row, panel transitions, emoji search, snippets/quicklinks, clipboard privacy, voice permission errors, sensitive text/password editor, differing host apps, and portrait/landscape/split screen. Avoid invasive changes without regression tests. One plausible issue to inspect: one-handed rail uses physical display width rather than measured container width; verify before changing.
5. **Release gates:** finish candidate CI (Android + Rust), inspect PR diff and dependencies, build release artifact, execute `tools/precision-device-checklist.md` and `tools/phone-test.ps1` where applicable on actual Android devices. Check clean install, upgrade from v1.0.6 with retained data/preferences, OTA download/verification/cancel/retry, appearance in all themes, several host apps, landscape and gestures. Use the owner's original production signing bundle on their authorised machine, never ask for its password/private key in chat or commit it. Verify APK certificate matches v1.0.6, package/version and hash. Only when these gates pass and original signing is available, merge approved candidate and publish stable v1.0.7 with correctly named APK, clear changelog and release SHA-256. Do not publish a broken or differently signed update.

## Suggested prompt for the next ChatGPT session
"Continue my 1-key Android keyboard project from GitHub xskysharma/1-key, branch feature/1.0.7-precision, draft PR #2. Read DEVELOPMENT_HANDOFF.md first, check latest CI and PR changes, then finish all pending theme/settings/OTA/swipe audit work. Preserve my original package ID, signing certificate and existing features. Test thoroughly before publishing signed v1.0.7. Do not restart the project or overwrite the current safe v1.0.6 stable release."


## Additional final audit (2 January 2027)
The current candidate source was inspected again after the handoff. These are additional release gates and product gaps, not completed fixes.

### P0 — address before publication
- **Clipboard privacy and retention:** `data/Stores.kt` currently starts its clipboard listener for the unlocked service lifetime, and `ClipboardStore.keep()` checks the clipboard toggle, manual incognito, sensitive clip metadata and a code heuristic, but not the IME's current password/private/no-personalised-learning editor state. The suggestion UI already checks private mode; that alone does not establish private-field capture safety. Pass an explicit capture policy from `ime/OneKeyService.kt` or scope the listener to an eligible editor session; test transitions, keyboard hiding and locked mode. Treat clipboard contents as sensitive, do not log them, and ensure disabled/incognito capture is really disabled. Expiry currently occurs in `all()` when history is accessed, not proactively; enforce it on read/start/save and reasonable periodic maintenance, remove expired items from disk, add bounded pin storage and clear-all with confirmation. Consider atomic writes and keeping disk I/O off the UI thread while preserving ordering. Test copy of sensitive marked data, OTP-shaped text, pasted content, private editor switching, and pin/unpin/expiry/corrupt data.
- **Full release APK CI:** `.github/workflows/candidate-checks.yml` currently runs Kotlin/JVM unit tests and Rust host tests, but does not build/test the minified release APK with actual JNI engines and packaged assets. Add a dedicated release-candidate build/check, without uploading credentials, requiring native build, package/ABI/assets checks, minification/JNI smoke, 16 KB native page-size compatibility check, and debug/emulator or device instrumentation on an OS/device matrix. Confirm launch and use of typing, glide, grammar, voice and translation on applicable ABIs. Preserve the production signer and test a real v1.0.6 → v1.0.7 upgrade. Do not mark tests from an older commit as current.
- **Fresh-process/sensitive-editor safety:** exercise boot before unlock, app/IME process death, keyboard switching, stale async responses, permission denial/revocation, screen lock, editor changes and OEM background restrictions. Use explicit per-editor session guards for every delayed writing/translation/dictation/clipboard action. No unexpected text insertion or capture.
- **Performance and accessibility gates:** measure cold/warm keyboard opening, key response, frame stutter, memory over repeated emoji and theme/panel transitions, and low-memory behaviour on a real mid-range/low-end phone. Verify TalkBack, contrast, reduced animation, 200% text, left/right hand use and touch targets. Require measurable results; do not promise zero crashes or superior accuracy without evidence.
- **Release communication:** README currently shows screenshots from v1.0.2 and older update UI; refresh with real v1.0.7 screenshots after QA, update changelog and feature/limitations table. Re-run any published accuracy benchmarks before repeating exact rates. Verify licensing/attribution for bundled emoji, GIF/other media, models and dictionaries. Correct strong claims about hardware-backed key storage: Android Keystore usage does not by itself guarantee hardware-backed security on every device.

### P1 — premium product improvements
- Add user-initiated, versioned settings/snippet/dictionary export and restore, with validation, explicit opt-in and exclusions for clipboard history, API tokens, raw typing history and other sensitive material. Android automatic backup is currently disabled; keep it disabled unless deliberately reviewed.
- Enhance snippets with folders/tags, favourites, descriptive names, preview, variables/placeholders, date/time and undo; treat quicklinks as user-approved actions, with explicit open/insert controls and no automatic network request. Distinguish existing expansion from these proposed additions.
- Add keyboard toolbar customisation and a clear privacy dashboard: local learning, clipboard/history deletion, incognito, permissions, offline model storage, download/cancel/remove and troubleshooting. Provide an optional export/import/reset workflow; verify each control maps to the actual preference.
- Provide a real onboarding typing benchmark/tutorial for tap and glide, adaptive-touch opt-in/reset and calibration, language switches, and a settings search that reaches each feature. Compare touch/swipe quality using blind fixed prompts and diverse users.
- The existing candidate uses local rules for tone/grammar and browser shortcuts for Ask AI, not a full generative rewriting integration. If adding true AI rewrite/polish/chat, make it optional, provide clear on-device vs online labels, preview before apply, cancellation, undo, explicit consent for text sent to a remote provider and no hard-coded keys. Do not advertise a generative model if not implemented.
- The current GIF catalogue is limited to built-in items; online GIF search would need a licensed provider, opt-in network handling, safe content settings, compatibility with host editors, and correct attribution. Do not present it as unlimited. Preserve local search and emoji rendering, including skin-tone/ZWJ sequences, recents and categories.

### P2 — later, after a stable verified release
Optional encrypted sync across devices, additional layout languages and custom key layouts, context-aware optional AI, deeper multilingual predictions/glide, and benchmark-based refinement. Avoid extending the release indefinitely; prioritise safety and the promised premium core first.


## Latest implementation checkpoint (new code, awaiting CI)
This checkpoint follows the previous audit. Latest branch HEAD is the source of truth.
- All ten built-in satin themes now have individual light and dark key/deck/utility palettes in `keyboard/Theme.kt`; custom and wallpaper themes retain generated tones. Settings colour dots replaced with responsive 2–3-column keyboard preview tiles and a finish selector.
- Clipboard capture now requires an eligible visible editor session (not password, literal, numeric, no-personalised-learning, locked or incognito). History access and paste are also gated. Copying while the keyboard is hidden is intentionally not captured by this checkpoint; evaluate usability with the owner without compromising private fields. `data/Stores.kt` bounds recent items and pins to 40 each, expires unpinned items during the running service and read/save, uses AtomicFile, and adds clear-all in Settings with confirmation. Device privacy and disk I/O still need assessment.
- Updater now validates stable tag, exact official APK URL, SHA-256, size, exact installed certificate set, package, exact version code/name and minimum OS. Download uses expected byte count and verifies cached APKs before staging. Android installation requires explicit system consent and permission; failures abandon uncommitted install sessions. Added cached metadata and time-limited snooze. **OTA screen is still the old page-scoped flow** (application-scoped lifecycle, independent download/install actions, retry/cancel, progress dispatch, nonintrusive indicator and polished popup remain to implement). Existing UI adapted to the new API to preserve compilation. The previous stable release has not changed.
- Added pure regression tests in `ReleasePrivacyTest.kt` (retention, theme contrast, update metadata). These new changes have not yet passed CI; check the candidate jobs for this exact commit and resolve any compile/test failures.
- Continue the outstanding settings organisation, snippet/productivity improvements, input/gesture QA, release APK/native smoke tests, privacy/accessibility/performance/device verification, README and original signing requirements from above. Do not publish until the gates pass.

## 1.0.7 release work following 1879914

The update controller now lives at process scope. Downloads can be cancelled or retried, installation is a separate action and the IME does not poll while typing. Settings include theme previews, search and reorganised navigation. The keyboard adds a voice level indicator, local replacement pairs, gesture endpoint handling, new long-press variants and multilingual emoji aliases. Clipboard retention filters old sensitive records and delayed editor operations have additional session checks.

Run the Android and Rust suites on the final source. Run python tools/verify-candidate.py on the optimized APK, then verify the signing certificate, alignment, package and version independently with Android build tools. Static APK checks cannot test JNI execution or a real upgrade. Phone performance, accessibility, editor compatibility, dictation quality and a v1.0.6 upgrade remain unverified without hardware. Do not treat desktop speech benchmarks as Android measurements.
