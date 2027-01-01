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
