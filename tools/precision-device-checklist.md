# 1-key 1.0.7 candidate acceptance checks

This is a source candidate, not a signed release.

- Test stock Android and an OEM keyboard window on a phone; test one-handed, landscape, foldable and tablet layouts with number row on and off.
- Repeat fast alternating-thumb typing, adjacent-letter slips, long-press accents, backspace and cursor gestures. Confirm adaptive touch is opt-in, initially identical to standard geometry, does not learn in private fields, and never changes the visible key labels. It learns only confident touches in memory; it is not a model of the user's true intent.
- Test glide against intended words in every supported script; compare error rate against v1.0.6 using fixed prompts and record latency. Test unknown words and fast transitions back to taps.
- Check that predictions stay visible while the standard quick tools are visible. Check the filled smile icon, key spacing, readable themes including custom colours/photo themes, and 200% system font size.
- In a rich-content editor, select a built-in GIF and verify the actual attachment arrives. In a text-only editor verify the text fallback. No online GIF catalogue is included.
- Select text in Gmail, Firefox, Instagram, messaging and notes apps. Test grammar, tone and translation review, cancel, apply, undo, and switching editors before results arrive. Test unsupported field types. Tone changes are local rules, not a generative AI model. Translation uses the configured service/model.
- Dictate questions, spoken punctuation, mid-sentence text, and Hindi/Hinglish. Verify final English punctuation and stopping/switching apps do not insert stale text.
- Test clipboard history expiry, command palette and snippets for saved text/URLs, natural-language emoji search and keyword GIF search while keys stay visible. Verify dictation keeps the keys visible, manual typing stops dictation, and a late callback cannot replace typed input. Test settings and incognito/private fields.
- Run project Android JVM and Rust tests. Build and test on actual devices. Use the original signing certificate exclusively; verify certificate against the v1.0.6 public APK before publishing or testing an in-place release upgrade. Never add signing material to the repository.

App-provided formatting controls for rich text (bold, links, attachments and checklists) depend on the host app's editing API; the keyboard must not fake them or replace host controls.

## Settings, emoji and snippets
- Navigate all settings sections and search by feature; verify phone dock, wide side rail, scrolling at 200% text size and the text entry fields with the keyboard open.
- Switch emoji artwork/device style and grid density; check skin tones, local recents, search, long presses and portrait, split and narrow widths. Verify personal recent emoji do not appear in incognito mode.
- Create, search, rename and delete a snippet, test duplicate triggers, multiline text, Unicode, saved URLs and changing a trigger while retaining its contents.
- Type !e to find !email and !example, then explicitly tap a match or press Space after an exact trigger; check undo chip and Backspace restore the original trigger. Confirm no expansion mid-word, in URLs/emails, selected text, password/literal/no-personalised-learning fields, internal search or incognito mode. Turn off each snippet toggle independently. Check stale chips cannot insert into a different editor.

## Android-native writing actions and finish
- On supported apps, select editable and read-only text; open 1-key writing tools, cancel, apply an explicitly reviewed replacement, and verify read-only text never receives a replacement action.
- Send plain text to 1-key through the sharesheet; open studio, run each local action, copy and share results. Verify selected/shared text is not saved, no network is used, oversized selections are rejected, and edits cancel stale results. Verify translation requires installed offline models and never falls back online.
- Long press the launcher icon; verify Writing tools, Snippets, Keycap design. Add the Quick Settings tile from settings and launch it while unlocked and locked, on API 26–32, 33 and 34+.
- Check Satin and Glass on every accent, light/dark/AMOLED, user photos, number row, folded/landscape and narrow widths. Validate glyphs, filled smile, visible labels, 4/5 action rail, deletion gesture exclusivity, system Back, navigation buttons and display cutout insets. Compare frame timings on real devices.
