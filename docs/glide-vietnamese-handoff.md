# Glide, Telex/VNI and settings: work in progress

This branch is a draft checkpoint for continuation elsewhere. The new implementation has not been compiled, tested, or validated on a device. A successful run for the parent prediction commit does not validate this work.

## Scope and accepted behavior

Repository: xcloudx12345/Keyline (upstream ScaryOrca/Keyline).
Continue on feat/glide-vietnamese-input, based on feat/vietnamese-prediction.
The user explicitly chose glide across the letters of ONE word, then lift to accept it and automatically add a space. No continuous multi-word gesture is requested.
Implement Vietnamese Telex and VNI selection and a settings button, preserving Vietnamese prediction.
Keep delivery, builds, tests and APK generation on GitHub/GitHub Actions. Do not merge without authorization. Reply to the user in Vietnamese.

## Existing prediction work

PR #1 is open and unmerged: https://github.com/xcloudx12345/Keyline/pull/1
Parent: 3339da3c05726a114384b34d8cc227593cf8015a1206dac31481b187861afb30
Parent tree: 0dc5b14df31f8b16153ddb4669236ab7169de1679c3e2e8bcb4f54fe0da97925
The prediction-only parent run passed: https://github.com/xcloudx12345/Keyline/actions/runs/53154828699
Prior APK: https://github.com/xcloudx12345/Keyline/actions/runs/53154828699/artifacts/18407402905
These results exclude the draft code in this checkpoint.

## Draft implementation

- VietnameseInput.kt: pure Kotlin raw-key replay composer with Telex/VNI tones, vowel shapes, escapes, normalization, tone relocation and case preservation.
- GlideDecoder.kt: dictionary templates over normalized keyboard centers, resampled gesture scoring, context/model prior, learned/forgotten-word handling and geometry caching. It runs synchronously; device latency and real-user accuracy are unknown.
- KeylineView.kt: single-pointer full-letter-keyboard glide capture, history points, trail, cancellation and service callback. Glide defaults OFF to preserve existing swipe behavior.
- KeylineService.kt: composer integration, raw backspace/reopen, VNI number row, glide commit plus space, suggestion replacements and settings launch.
- Prefs, typing/keyboard settings, gear action/layout/icon and English/Vietnamese strings updated; preference backup includes new options.
- Engine tests drafted for composition and synthetic glide paths. No new service/touch integration tests yet.
- Workflow filters target this feature branch; pushing triggers GitHub Actions.

## Known issues to inspect and fix first

1. VietnameseInput removal condition currently treats literal digits as diacritics. Detect actual tone or vowel shape (tone(it)>0 || base(it)!=lower(it)); preserve literal 120. Revisit the a660 test after correcting numeric behavior.
2. onGlide force-unwraps Decoder.Tap.key per character. Apostrophe words can crash: construct typing robustly including apostrophe positions.
3. pickGlide reuses the original typing even when an alternate has different letters/length. Rebuild exact typing for each selected alternate so undo/backspace/reopen agree with committed text. Preserve capitalization in suggestions and replacement.
4. Review VNI literal-digit placeholder taps and mixed-digit learning; exact/password/URI/email/no-suggestion fields; incognito learning; language/mode changes; multi-touch, cancel, timers, long press and letter-region exits.
5. Verify all Listener implementations and exhaustive Action handling compile with new callbacks/SETTINGS. Check settings key touch targets on full, standard and compact layouts.

## Remaining validation and delivery

Add meaningful service/Robolectric tests for raw modifier backspace/commit/reopen, tone movement, numeric/escape input, private/exact fields and preference backup. Add real touch sequences for glide accept+space, alternatives replacing rather than appending, undo, cancel, multi-touch and glide-off legacy gestures. Test settings button launch on each layout. Existing RunningKeyboard.kt and SettingsScreensTest.kt provide helpers; account for the view's top band in touch coordinates.

Update docs/vietnamese.md (currently says no Telex/VNI) and README with enabling instructions, examples, gesture interactions, references and experimental limits. Keep attribution; do not claim Gboard/Laban parity.

Run debug/release build, full unit/Robolectric tests, lint and existing data checks/benchmark through Actions; inspect/fix failures until the final exact commit is green. Git objects use 64-character SHA-256 IDs. checkout@v7 is the verified compatible version; checkout@v4 previously failed. Keep existing workflow action versions and reproducible assets unless evidence requires a change.

After fixes, create a stacked draft PR targeting feat/vietnamese-prediction while PR1 remains unmerged; mark ready only after verification. Final response should link the new PR, successful final-head run and APK, explain enabling glide/Telex/VNI, and state physical-device testing limits. Do not reuse the parent's green run as evidence for this code.

## Public research pointers

Recheck primary references before citing behavior. Gboard help describes sliding across letters then lifting, and choosing a suggestion to replace a word:
https://support.google.com/gboard/answer/2811346?hl=en&co=GENIE.Platform%3DAndroid

Laban Key's official listing describes Telex/VNI and suggestions:
https://play.google.com/store/apps/details?id=com.vng.inputmethod.labankey&hl=en

Existing prediction documentation references Google's on-device language-model work:
https://research.google/blog/advances-in-private-training-for-production-on-device-language-models/

Find an accessible primary Telex/VNI mapping reference. UniKey/Fcitx wiki requests previously returned403; guessed paper URLs returned404. No proprietary implementation was copied. fcitx/fcitx5-unikey repository tree was inspected only; do not copy its implementation without reviewing its license.
