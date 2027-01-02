# 1-key 1.0.11

This release supersedes the local 1.0.10 candidate and keeps com.onewave.onekey. Version code 10011 supports upgrades from 10009 and 10010. Prior handoff sections are historical. The developer chose to publish after automated verification without a physical-device run.

## Implementation and checks

- The keyboard only submits a GIF query after the checkmark or Enter. Search uses GifSnap's public endpoint and allowlisted HTTPS media. Source attribution stays with each selected result. WebP animation previews require Android 9+. If results are unavailable, the explicit GIPHY button opens the browser. Offline and private searches never invoke a provider. The 12 local scenes stay available. Verify Thor, Celebrate and unknown searches with and without network access.
- Voice uses the existing TinyASR models and offline translation engine. Choose Translate in the microphone panel for supported pairs on ARM64. Test Hindi and Bengali into English, English into Bengali and Hinglish transcription. Translation always goes to a review draft. Test an expanded 12-line draft, cursor edits, emoji, discard, switching apps, denied permissions and a single insertion into the original cursor context.
- Clipboard expiry uses UTC calendar months and inclusive expiry boundaries. Test January 31 and leap years. Retention changes only affect unpinned entries. History is local and capped, with up to 40 recent and 40 pinned copies. Expiry is enforced while running and when history is next loaded.
- Conservative autocorrection is the default. Check English and mixed-language chat, capitalised names, the optional full predictor, undo, short glide paths and narrow landscape layouts. Five Markdown actions require the editor to report a readable selection. Test private fields, GitHub, Telegram and WhatsApp.
- Test haptic feedback with the global switch off and on. Check rotation, tablets, foldables, one-handed mode, TalkBack, and OTA installs on hardware. Automated tests do not establish device latency or transcription accuracy. Never commit signing material.

---
# 1.0.10 Android test candidate

Based on main 53436edef1c3cbb7f3f6279cbeed38685ab963b1. The 1.0.9 notes below are historical. Keep v1.0.9 stable until the upgrade and IME checks pass. The package remains com.onewave.onekey. The candidate uses versionCode 10010. The local build reuses unchanged native libraries from the signed 1.0.9 APK. CI should rebuild them for independent verification.

## What to test on a phone

1. Install over 1.0.9 without uninstalling. Check selected keyboard, theme, snippets and user dictionary. Restart the phone and test before the first unlock.
2. In Telegram, use GIF, Hugs, Hi and Celebrate in airplane mode. Check animated previews, sending, playback and scrolling. Search locally while typing, then explicitly submit for Wikimedia Commons. Simulate timeouts, switch apps, and confirm the old panel cannot insert in another chat. Text-only apps use Android Share. The built-in pack contains 12 original scenes. Run java tools/PocketLoops.java from the project root to regenerate them only when changing the art.
3. Toggle the arrow next to dictation and verify the space is reclaimed after rotation. Test icon labels, narrow screens and keyboard height. Compare the setting in Toolbar shortcuts.
4. Select English + Hinglish. Type Whats, maam and so with autocorrect on and off. Check Space, punctuation, undo, case, language switching and typing during dictionary loading. Verify Hindi direct keys, Hindi transliteration candidates, Chinese Pinyin nihao and Japanese Romaji kana. Test fast two-thumb typing, upward swipes and downward symbol flicks.
5. On ARM64, allow the microphone, choose Hindi → English in dictation and download the offered files. With networking off say मैं घर जा रहा हूँ. Check an English preview and one insertion on stop. Cancel mid-sentence, switch apps, change cursor and revoke permission. Test a second speech language supported by the installed offline pair. Spoken text should never use the online translation service.
6. Test explicit grammar and Markdown on selected and empty text in GitHub, WhatsApp, Telegram and a plain notes editor. Check private, password, OTP, incognito, URL and email handling. Formatting rendering and GIF attachment support depend on each app.
7. Before release, run CI, lint, signing and APK checks and verify the update path with a real device. Do not commit keys or signed packages. A test install at 10010 will not receive another 10010 via OTA. Use a manual signed reinstall for the same build code.

---

# 1.0.9 precision candidate (2 January 2027)

**Do not publish yet.** v1.0.7 remains stable; base main c3b0d1d6aa59f576e2a87cfa481e91a02af39092 (merged PR #2). Development branch feature/1.0.9-precision. VersionName 1.0.9, versionCode 10009 because the installed 1.0.7 updater enforces tag-derived codes; 10008 would be refused. Application ID is unchanged. Do not replace the signing key; the expected SHA-256 certificate is db4724ec1cf3a9f06310dbbc737dcf33e1ab58121bdefd3fda35eb647f82e80b.

## Changes in this candidate

- Latest-only queued prediction calculation; stale work discarded before JNI where possible, with fairness to glide and dictionary work. The space key uses an immediate conservative English spelling table (including maam → ma'am) without waiting for a worker. Undo and private-field rules remain in force.
- Cached opaque satin key deck; targeted press/trail feedback, final pointer samples and multi-thumb handling. Rust glide prunes expensive resampling until geometric/score filters pass; adds invalid-input/empty-candidate guards. No claim of Gboard parity or measured latency.
- Original satin finishes, more neutral OLED palette, own orbit/Markdown icons, redesigned emoji controls/toolbar/snippet offers, settings home organisation and calibration reset.
- Markdown insertion with caret between delimiters and selection wrapping; clipboard search revalidates the editor and entry on insertion.
- GIF/sticker panel now decodes the real local GIF/PNG payload in a background worker, animates the GIF preview, and offers Android Share when the host cannot accept image MIME types. Explicit opt-in Wikimedia Commons search uses only the submitted term, restricts results to CC0/public-domain GIFs, validates HTTPS host, file size, frame count and dimensions, and includes a source link. No media search from private/literal fields. Live service/device validation still required.
- Automatic in-keyboard update banner checks the official stable release asynchronously every 15 minutes while in an eligible editor, defers to an idle moment, supports a one-day version-specific snooze, opens verified download/install UI only on user action, and never auto-installs. This works after installing v1.0.9; older versions cannot gain new code remotely.
- Fixed translation ownership (capture session after attaching the inner editor) and Done waits for the latest result before clearing text. Original locally synthesized keypress sounds are preloaded off the typing thread, with system fallback and silent-mode respect.
- Initial 1.0.9 commit compiled Kotlin and ran 68 JVM tests, with 67 passing and one OLED contrast test failure. The next commit fixes compositing of translucent key colours before applying OLED contrast. Re-run full suite on final commit; no results claimed in advance.
- Vietnamese Telex repeat-w handling; added JVM regression coverage for queue behaviour, immediate spelling and Markdown.

## Second precision pass (2 January 2027)

- One JNI prediction call produces both correction and strip choices, eliminating the duplicate weighted dictionary search on each keystroke. Existing suggestion/autocorrect entry points remain available.
- Context phrases and personal vocabulary now influence ranking before pruning; completion uses a bounded top-k buffer, and longer-context phrase order affects rankings. Glide retries narrowly missed endpoints only when the first pass has no credible result, retaining the shape constraint.
- Preserve valid touch coordinates even around replaced, long-pressed or restored characters, discard undefined coordinates individually, and avoid interpreting a rolling two-thumb tap as a new glide. Expanded conservative immediate English corrections.
- Added Rust regression cases for combined inference, partial taps, ambiguous glide shape, and Indic completions, plus JVM regression cases. These require a new CI run; results from earlier revision are not evidence for this revision.
- Original owner-provided PKCS12 backup now verified locally against the pinned production fingerprint. The old properties file's alias does not exist; the owner-specified alias 1 is valid. No key or password has been committed or uploaded by the release process. Sign only the exact new CI artifact after all tests pass; never copy signing material into GitHub. Physical testing and signed release remain outstanding.

## Translation compatibility pass

- Explicit translation works in normal text editors that request no keyboard suggestions, while passwords, numeric, address and OTP fields remain blocked. Incognito and no-personalised-learning editors use only the selected offline route, never online fallback.
- Translation drafts and results stay inside the keyboard; no provisional composing writes to the receiving editor. Insert uses one explicit commitText, retains the draft on rejection, and offers deliberate copy where privacy permits. Selection translation checks the original selection before replacing; selected-text model download and repair are now reachable without switching to Settings.
- Offline model downloads verify the pinned compressed size and SHA-256, serialize concurrently initiated downloads, check nonempty files, and expose repair for broken models. Native service binding failure and empty translator responses no longer clear a translation draft. Online providers require an explicit Translate action; settings keys/coverage and network availability still apply.
- JVM tests added for no-suggestions fields, sensitive field exclusion, stale language/draft/provider results and failed or duplicate insertion. Run all CI jobs for this new revision. Actual cross-host (WhatsApp, Messages, X, Discord, Telegram, browser/WebView and Notes), offline model, connected phone, and upgrade QA remain mandatory; no claim of success in every app yet.

## Validation and remaining work

No local Android SDK/Gradle/Rust/ADB is available. The owner-provided original signing backup was validated locally as noted above. This is source-level implementation, not a signed verified release. GitHub CI must run against this exact branch; resolve all failures. Verify actual Android native libraries, optimized APK, signing certificate, OTA metadata/checksum and a physical v1.0.7 upgrade. Run phone checklist and measure typing, glide, prediction, rendering, accessibility and memory; test English/Hinglish and the remaining languages, GIF attachments in host apps (including unsupported MIME types), and privacy. Original screenshots in README are historical and must be replaced by actual device captures, not mockups. Remaining: live open GIF library testing and optional broader media catalogues, larger multilingual context models, full settings backup/restore, speech accuracy improvements, device-specific tuning and release signing/publishing. Do not claim those are completed.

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
