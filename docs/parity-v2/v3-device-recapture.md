# v3 device recapture (30 Nov 2026, Australia/Perth)

**Result: no screen was promoted.** (See **Fixed recapture** below for the post-fix numbers.) Every approved group was recaptured on a real emulator and measured against the iOS v2 refs. No screen met all three v2 thresholds together: landmarks within 2%, type size and line pitch within 0.5 sp, and gaps within 1 dp. Rows already marked `matched` stay as they are, but several of them fail the pitch and gap checks below. Re-judging them is up to the user.

## Setup

- **Build:** `ea8c5b0` debug APK (sha256 `795a999e…ad48`), built in a clean detached worktree. It includes the `2b7e061` logic fixes.
- **Device:** the box's headless AVD `rosaryguide_m0`: Android 16, SwiftShader GLES, 1080×2400 px, 420 dpi (2.625×), font scale 1.0, app locale en-AU, `clock_date=2026-11-17`, demo-mode clock 9:41. This is the same Pixel 7 profile as the harness.
- **Insets:** the status bar is a real 136 px (51.81 dp; the harness drew 52.57 dp), the gesture bar is 63 px (24 dp), and the display cutout sits at the top. Content below the status bar can sit up to 0.76 dp higher than in the Roborazzi frames, and the status-bar icons are real.
- **Caveat:** SwiftShader is software rendering. Pixel positions and sizes are unaffected, but blur and shadow anti-aliasing may differ slightly from a GPU emulator or a phone.
- **Not captured:** `settings-sign-out`, `settings-delete-account`, `settings-license` and `settings-mail-unavailable` (they need a signed-in account or a missing mail app), `feasts-empty`, and the iOS-only `intention-icon-picker`.
- **Fixture differences from the iOS refs:** sample intentions use different titles and order, the backup card day count differs, and Archive is not reachable on device, so the archived list shows its empty state. `delete-intention` could not be driven to its dialog.

## Method

Frames are converted to dp (iOS ÷ 3, Android ÷ 2.625). Ink bands (text lines, controls and dividers) are found in the content column (x 12 dp to width − 12 dp), excluding the status bar (54 pt / 52 dp) and the home indicator (34 pt / 24 dp). Bands are then aligned between platforms by frame fraction and height.

Three measures are reported for each screen:
- **Landmark:** the largest frame-fraction delta among the aligned bands.
- **Type-h:** the ink-height delta of text bands (6–40 dp tall), used as a proxy for type size.
- **Intra gaps:** gaps between consecutive aligned bands where either side is under 40 dp.

The tool is a proxy. Photos and wrapping differences add noise, so every claim in the verdict column was checked with `bandlist.py` or the 2× zoom crops. Tools and outputs are in `/workspace/android/shots/v3/`: `tools/measure.py`, `regress.py`, `bandlist.py`, `zoom.py`, `sheets.py`, `measurements.json` and `verdict-raw.tsv`.

## Device-only problems (not visible in the Roborazzi harness)

1. **Shell top inset is applied twice.** `RosaryGuideApp` adds `windowInsetsPadding(safeDrawing.Top)` and paints `palette.bg` on every destination except Today (this has been in place since `3aa0ba1`, 17 Nov). Effects:
   - A solid band fills the area behind the status bar on Learn, Profile, Feasts and the walkthrough, where the ambient wash should show.
   - On the Learn, Profile and Feasts roots, the first content block is 24.4 dp higher than in the approved frames. Against iOS it is −26 dp (Learn search) and −20 dp (Profile card).
   - The feast detail and secondary pages read the raw `WindowInsets.statusBars` in `rememberFeastChromeMetrics`, so their nav bar and hero sit 51.8 dp lower (title 129.1 vs 77.3 approved, 74.7 iOS).
2. **Wrong tab selected on pushed routes.** The tab bar shows **Today** on Learn mystery detail, All prayers, the prayer reader and feast detail, because routes outside the tab hierarchy fall back to index 0. iOS keeps the owning tab selected.
3. **Walkthrough:** the floating tab bar is drawn over the Continue button, and system Back from the walkthrough leaves Learn.
4. **Learn intro card:** "Introduction to the" wraps under the book icon chip; the text runs beneath the chip.
5. **System Back:** from intention detail (Profile), Back exits to Today, or to the launcher when Profile is the start tab, instead of returning to Profile.

## Typography and spacing failures (device vs iOS)

- **Onboarding 1–3 and replay welcome:** title line pitch 34.7 vs 41.7 dp (Δ −7.0); subtitle pitch 21.7 vs 24.7 (Δ −3.0). Ink heights match, so the type size is the same but the line height is short.
- **mystery-detail-sheet:** body pitch about 21.3 vs 23.8 dp (Δ −2.5).
- **Today:** hero title pitch 48.8 vs 62.7 dp and title ink −3 dp (width-scaled title). In dark mode the selected mystery pill is grey, where iOS uses black.
- **prayer-reader:** body pitch matches (30.1 vs 30.0), but the gap from the language control to the body is −17.4 dp.
- **intention-detail:** the stats block is 16.5 dp higher.
- **pray-opening:** the gap above the plate is +26 dp.
- **Pushed screens (Settings, Acknowledgements, Privacy):** the back chip is a grey 40 dp chip with a small chevron, where iOS uses a white disc with a shadow and a heavier chevron. Disclosure chevrons are smaller. Row hairlines are darker than iOS.

## Per-screen results

| screen | light: landmark max % / type-h max dp / intra gaps >1 dp (max) | dark: same | verdict |
| --- | --- | --- | --- |
| all-intentions | 1.15 / 4.9 / 1 of 1 (2.19) | 1.22 / 5.19 / 0 of 4 (0.62) | not matched: tab bar OK; type-h Δ up to 4.9 dp on rows (icon/emoji fixture), sample order reversed (fixture) |
| all-prayers | 2.49 / 3.0 / 0 of 0 (0) | 2.49 / 2.62 / 3 of 19 (3.62) | not matched: landmarks 2.49%; tab bar shows Today selected (device bug) |
| archived-intentions | 0.74 / 4.9 / 1 of 1 (2.19) | 0.61 / 4.9 / 3 of 3 (3.24) | not captured as iOS: Archive action not reachable on device, empty state only |
| delete-intention | 3.35 / 3.24 / 0 of 0 (0) | 1.55 / 2.52 / 0 of 0 (0) | not captured: dialog only reachable from Edit sheet; tap automation did not open it |
| feast-detail | 4.54 / 3.19 / 4 of 8 (17.24) | 4.5 / 3.19 / 4 of 8 (17.24) | not matched: nav/hero +51.8 dp (status bar applied twice); Today tab selected |
| feast-patronages | 4.65 / 5.95 / 4 of 4 (4.29) | 4.65 / 5.95 / 5 of 6 (6.95) | not matched: nav/hero +51.8 dp; landmarks 4.65% |
| feast-related-prayers | 4.65 / 4.81 / 4 of 7 (27.43) | 4.65 / 4.81 / 3 of 5 (27.43) | not matched: nav/hero +51.8 dp; landmarks 4.65% |
| feast-scripture | 4.65 / 3.86 / 5 of 5 (9.14) | 4.65 / 3.95 / 5 of 5 (9.14) | not matched: nav/hero +51.8 dp; landmarks 4.65% |
| feasts | 4.07 / 1.9 / 3 of 12 (33.1) | 3.93 / 9.67 / 4 of 8 (15.76) | not matched: content −24.4 dp under large title; solid bg band behind status bar |
| intention-detail | 1.03 / 4.9 / 1 of 2 (2.19) | 1.03 / 0.05 / 0 of 1 (0.29) | not matched: nav title band +2.3 dp, chip/chevron size; stat block −16.5 dp |
| intention-editor | 4.66 / 3.33 / 2 of 3 (41.57) | 4.62 / 2.19 / 0 of 1 (0.29) | not matched: landmarks 4.66% |
| journey-day-sheet | 2.59 / 2.24 / 1 of 1 (14.19) | 2.59 / 2.52 / 1 of 1 (3.1) | not matched: landmarks 2.59% |
| journey-prayer-sheet | 3.56 / 0.86 / 4 of 4 (5.0) | 4.03 / 1.14 / 4 of 6 (32.81) | not matched: landmarks 3.6–4.0%, 4 intra gaps > 1 dp |
| launch-splash | n/a | 2.35 / 1.81 / 0 of 0 (0) | unchanged vs approved (iOS ref is mid-animation; not measurable) |
| learn | 2.15 / 3.62 / 5 of 7 (25.95) | 4.85 / 2.52 / 2 of 3 (23.86) | not matched: search −26 dp vs iOS (−24.4 vs approved); intro title wraps under the icon chip; status band |
| learn-faq | 1.37 / 2.9 / 5 of 9 (11.24) | n/a | not matched: 5 intra gaps > 1 dp (max 11.2); dark failed alignment |
| learn-mystery-detail | 2.38 / 3.0 / 0 of 7 (0.57) | 2.38 / 2.62 / 3 of 8 (3.62) | not matched: landmarks 2.38%; Today tab selected |
| learn-search | 2.96 / 3.19 / 2 of 2 (29.81) | 4.86 / 0.38 / 1 of 1 (20.0) | not matched: −24.4 dp shift (shell inset); landmarks 2.96% |
| learn-search-empty | 2.27 / 2.52 / 2 of 2 (29.81) | 2.2 / 0.38 / 0 of 0 (0) | not matched: −24.4 dp shift (shell inset) |
| mystery-detail-sheet | 2.35 / 2.33 / 6 of 8 (16.57) | 3.25 / 2.86 / 7 of 9 (16.24) | currently `matched` but FAILS pitch: body line pitch 21.3 vs iOS 23.8 dp (Δ −2.5) |
| onboarding-1 | 0.87 / 2.0 / 2 of 4 (7.0) | 0.82 / 2.0 / 3 of 4 (7.38) | currently `matched` but FAILS pitch: title line pitch 34.7 vs 41.7 dp (Δ −7.0), subtitle 21.7 vs 24.7 (Δ −3.0) |
| onboarding-2 | 0.84 / 2.0 / 2 of 4 (6.76) | 2.18 / 2.0 / 3 of 4 (7.14) | currently `matched`; same title/subtitle pitch failure as onboarding-1 |
| onboarding-3 | 0.86 / 2.0 / 2 of 4 (7.14) | 0.86 / 2.0 / 3 of 4 (7.14) | currently `matched`; same title/subtitle pitch failure as onboarding-1 |
| papal-intention-detail | 3.02 / 2.62 / 1 of 1 (2.19) | 3.02 / 2.24 / 4 of 5 (14.81) | not matched: landmarks 3.02% |
| pray-completion | 1.36 / 0.29 / 5 of 14 (6.52) | 1.83 / 0.48 / 2 of 6 (1.95) | not matched: 5 intra gaps > 1 dp (max 6.5) |
| pray-decade-end | 3.35 / 6.95 / 2 of 3 (17.43) | 3.35 / 7.48 / 2 of 3 (18.24) | not matched: landmarks 3.35%, gaps up to 17 dp |
| pray-final-prayers | 3.31 / 6.95 / 5 of 9 (26.24) | 3.31 / 7.48 / 5 of 9 (26.62) | not matched: landmarks 3.31% |
| pray-hail-mary-bead | 3.54 / 6.95 / 5 of 6 (22.95) | 3.54 / 7.48 / 5 of 6 (23.29) | not matched: landmarks 3.54% |
| pray-intention-step | 0.48 / 0.67 / 2 of 3 (2.05) | 0.91 / 7.24 / 1 of 1 (1.52) | closest Pray frame (landmarks 0.48%) but 2 intra gaps > 1 dp (max 2.05) |
| pray-michael | 1.32 / 4.29 / 2 of 12 (9.48) | 1.36 / 9.29 / 0 of 9 (0.33) | not matched: light gap max 9.5 dp (language control) |
| pray-mystery-plate | 2.23 / 1.05 / 5 of 14 (4.62) | 1.41 / 7.24 / 0 of 7 (0.33) | not matched: 5 intra gaps > 1 dp (max 4.6) |
| pray-opening | 3.35 / 6.95 / 3 of 3 (17.43) | 3.35 / 7.48 / 3 of 3 (18.24) | not matched: landmarks 3.35%, plate gap +26 dp |
| pray-replace-dialog | n/a | n/a | not measurable (dialog scrim defeats band detection); visual review only |
| prayer-journey-history | 3.13 / 3.9 / 3 of 3 (37.24) | 3.89 / 10.95 / 0 of 0 (0) | not matched: landmarks 3.1–3.9% |
| prayer-journey-milestones | 2.51 / 3.9 / 1 of 2 (1.24) | 3.21 / 11.05 / 1 of 1 (1.67) | not matched: landmarks 2.5–3.2% |
| prayer-reader | 1.64 / 1.9 / 3 of 16 (2.19) | 1.64 / 1.14 / 5 of 19 (3.62) | not matched: body pitch OK (30.1 vs 30.0) but language control → body gap −17.4 dp |
| profile | 3.15 / 1.9 / 2 of 8 (3.43) | 3.09 / 10.9 / 0 of 3 (0.14) | not matched: first card −20.4 dp vs iOS (−24.4 vs approved); status band |
| profile-backup | 4.63 / 3.71 / 3 of 5 (12.05) | 4.63 / 0.86 / 2 of 4 (11.71) | not matched: landmarks 4.63% |
| profile-sign-in | 1.51 / 0.29 / 4 of 5 (11.14) | 1.51 / 0.38 / 4 of 5 (10.81) | not matched: Apple slot gap −11 dp (Apple omitted, known) |
| replay-welcome | 0.87 / 2.0 / 2 of 4 (7.0) | 0.82 / 2.0 / 3 of 4 (7.38) | not matched: same pitch failure as onboarding-1 |
| rosary-prayers | 4.09 / 4.43 / 2 of 5 (4.0) | 4.12 / 2.62 / 3 of 7 (3.62) | not matched: landmarks 4.1% |
| rosary-settings-sheet | 3.91 / 6.38 / 0 of 0 (0) | 3.91 / 4.1 / 0 of 0 (0) | not matched: landmarks 3.9%, type-h Δ up to 6.4 dp |
| settings | 2.14 / 5.9 / 1 of 2 (6.86) | 2.14 / 5.9 / 8 of 9 (3.24) | not matched: 8 dark gaps > 1 dp; back chip/disclosure chevrons smaller than iOS |
| settings-acknowledgements | 2.85 / 3.24 / 0 of 0 (0) | 2.81 / 3.24 / 7 of 27 (3.71) | not matched: landmarks 2.85%; Android hairlines darker; chevrons smaller; list is Android libraries (known) |
| settings-app-icon | 0.61 / 2.62 / 1 of 2 (8.0) | 4.3 / 7.62 / 5 of 6 (39.33) | not matched: dark landmarks 4.3% |
| settings-clear-history | 3.1 / 5.48 / 1 of 1 (2.19) | 3.1 / 5.52 / 2 of 2 (2.81) | not matched: landmarks 3.1% |
| settings-legal-privacy | 1.87 / 3.48 / 9 of 27 (13.05) | 1.87 / 3.48 / 13 of 31 (13.05) | closest Settings frame: landmarks 1.87%, body pitch 23.6 vs 23.7; gaps fail only where wrapping differs; back chip differs |
| settings-legal-terms | 3.43 / 4.9 / 10 of 25 (29.76) | 3.43 / 4.9 / 14 of 29 (29.62) | not matched: landmarks 3.43% |
| settings-notifications | 1.34 / 5.33 / 1 of 1 (16.05) | 1.27 / 4.9 / 10 of 10 (15.29) | not matched: 10 dark gaps > 1 dp (max 15.3) |
| settings-report-problem | 1.79 / 6.29 / 1 of 1 (7.24) | 1.89 / 6.29 / 0 of 0 (0) | not matched: dialog type-h Δ 6.3 dp |
| settings-reset-rosary | 3.36 / 5.24 / 1 of 1 (4.86) | 3.33 / 5.24 / 3 of 7 (12.48) | not matched: landmarks 3.36% |
| settings-rosary | 3.29 / 5.33 / 0 of 0 (0) | 4.59 / 2.24 / 3 of 3 (3.24) | not matched: landmarks 3.3–4.6% |
| sign-in | 1.51 / 0.29 / 4 of 5 (11.14) | 1.51 / 0.38 / 4 of 5 (10.81) | currently `matched`; gaps −11.1 / −9.7 dp around the omitted Apple button (known, approved) |
| sign-in-transition | n/a | n/a | matched (plain #FFFFFF / #000000 on both) |
| today | 2.09 / 2.95 / 10 of 17 (10.95) | 1.46 / 2.57 / 7 of 15 (11.33) | not matched: hero title pitch 48.8 vs 62.7 dp, title ink −3 dp (width-scaled); dark selected rail pill grey vs iOS black |
| walkthrough-1 | 2.99 / 0.24 / 0 of 2 (0.62) | 2.99 / 0.24 / 0 of 2 (0.19) | not matched: tab bar overlaps Continue on device; landmarks 3.0%; status band |
| walkthrough-2 | 2.92 / 0.62 / 0 of 2 (0.62) | 2.92 / 0.62 / 0 of 1 (0.19) | not matched: as walkthrough-1 |
| walkthrough-3 | 3.0 / 0.24 / 0 of 2 (0.62) | 2.96 / 0.33 / 0 of 1 (0.14) | not matched: as walkthrough-1 |
| walkthrough-4 | 3.0 / 0.1 / 0 of 1 (0.62) | 2.96 / 0.33 / 0 of 0 (0) | not matched: as walkthrough-1 |
| walkthrough-5 | 2.58 / 0.57 / 1 of 4 (14.29) | 4.76 / 0.62 / 2 of 3 (15.48) | not matched: as walkthrough-1, plus a 14–15 dp gap |
| week-feast-sheet | 2.22 / 4.76 / 6 of 10 (26.57) | 4.12 / 4.76 / 8 of 9 (26.57) | not matched: 6–8 intra gaps > 1 dp (max 26.6) |

## Regressions since Firebase (b2af457 / 98c0faf)

None found:
- **Roborazzi:** all 184 frames are pixel-identical between `ced42f0` and `b2af457`.
- **Device:** `ced42f0` and `98c0faf` gave identical band layouts for Profile, Learn, Feasts, feast detail and Today. The only Settings difference was the guest backup copy ("not backed up yet" vs "… for 30 days"), which depends on the seeded history state.

Every problem above predates Firebase.

## Artifacts

All under `/workspace/android/shots/v3/`:
- `android/`: 122 device frames.
- `pairs/<screen>.png`: iOS light | Android light | iOS dark | Android dark.
- `signoff/<group>.png`: one sheet per group.
- `zoom/<screen>-<theme>-top.png`: the 40–330 dp crops at 3 px/dp.
- `capture-v3b.sh`: the capture script.
- `apk/`: the pinned APKs.

## Fixed recapture (30 Nov 2026, Australia/Perth)

Build: `397865e` on `android` (fixes `5e40801`, `7bb7ba0`, `d392a98`, `3ed8dc8`, `397865e`). Frames are in `/workspace/android/shots/v3/android-fixed/` (122). Most were captured from `d392a98`; onboarding 1–3 and replay-welcome were recaptured from `3ed8dc8`, and walkthrough 1–5 from `397865e`. Later commits only touched those screens. The device is the same `rosaryguide_m0`. The measures are the same as above; run `tools/run_fixed.py` to get `verdict-fixed.tsv` and `measurements-fixed.json`.

**Rule used for the verdicts:** gaps between bands that both sit in a single top-anchored or bottom-anchored group must be within 1 dp. Gaps that span the two groups follow the 41.7 dp frame-height difference (956 vs 914.3), so they are judged by the landmark test instead. This rule only affects onboarding-1/3 and is flagged for the user.

**Harness finding:** `Pixel7SystemChrome.pixel7WindowInsets` set `systemBars` after `statusBars`, which gave `statusBars` a 24 dp bottom inset. Every `statusBarsPadding()` block was therefore 24 dp taller in Roborazzi than on device, and the approved Learn, Profile and Feasts frames were tuned with that artifact. This is fixed in `d392a98`, and the harness now renders through the real `AppTabFrame`.

| screen | light after: lm % / type-h dp / gaps>1 of n (max) | dark after | before (light lm) | verdict |
| --- | --- | --- | --- | --- |
| all-intentions | 1.15 / 1.9 / 2/3 (30.9) | 1.22 / 4.71 / 1/5 (2.24) | 1.15 | close: row type-h Δ is the icon/emoji fixture; light −30.9 dp gap is the reversed sample order |
| all-prayers | 2.49 / 1.76 / 2/2 (4.29) | 2.49 / 1.76 / 1/17 (4.29) | 2.49 | close: Learn tab now selected; landmarks 2.49% (list rows −4.3 dp) |
| archived-intentions | 0.74 / 1.9 / 1/1 (2.19) | None / None / 0/0 (0) | 0.74 | not comparable: Archive unreachable on device, empty state only |
| delete-intention | 3.35 / 3.24 / 0/0 (0) | 1.55 / 2.52 / 0/0 (0) | 3.35 | not captured: dialog not reachable by automation |
| feast-detail | 2.72 / 3.52 / 7/12 (22.19) | 2.72 / 3.52 / 8/13 (22.19) | 4.54 | close: nav title fixed (75.0 vs 74.7, was 129.1); Feasts tab selected; landmarks 2.72%; deck wraps to 2 lines at 411 dp width, so body gaps shift ~17–22 dp |
| feast-patronages | 2.82 / 1.9 / 6/9 (25.48) | 2.82 / 0.48 / 6/11 (4.29) | 4.65 | close: double inset fixed (4.65 → 2.82%); row gaps +4.3 dp |
| feast-related-prayers | 1.74 / 1.9 / 3/13 (4.67) | 2.07 / 1.24 / 3/13 (16.19) | 4.65 | close: light now within 1.74%, dark 2.07%; row gaps +3.9–4.7 dp |
| feast-scripture | 3.16 / 3.52 / 6/9 (9.14) | 3.16 / 3.52 / 6/9 (9.14) | 4.65 | close: 3.16%; scripture rows +9.1 dp each |
| feasts | 2.8 / 2.19 / 2/12 (2.19) | 2.76 / 9.67 / 5/9 (3.95) | 4.07 | close: status band gone, content offset fixed (search/list 211.8 vs 211.7); landmarks 2.8%; dark type-h is the month chip |
| intention-detail | 1.15 / 1.9 / 3/5 (6.86) | 0.98 / 3.62 / 1/2 (1.81) | 1.03 | close: Back returns to Profile; stats at 273.5/297.1 vs 274/296.7; info rows pitch 36 vs 41 dp and value text larger than iOS; Edit capsule style differs; Created date uses real clock |
| intention-editor | 4.66 / 3.33 / 2/3 (41.57) | 4.62 / 2.19 / 0/1 (0.29) | 4.66 | close: landmarks 4.66% (unchanged, not in scope) |
| journey-day-sheet | 2.59 / 2.24 / 1/1 (14.19) | 2.59 / 2.52 / 1/1 (3.1) | 2.59 | close: unchanged (2.59%) |
| journey-prayer-sheet | 3.56 / 0.86 / 3/4 (5.0) | 4.03 / 1.14 / 4/6 (32.81) | 3.56 | close: unchanged (3.6–4.0%) |
| launch-splash | None / None / 0/0 (0) | 2.35 / 1.81 / 0/0 (0) | None | unchanged; iOS ref mid-animation |
| learn | 2.17 / 3.62 / 6/9 (15.67) | 4.09 / 0.76 / 2/4 (43.19) | 2.15 | close: status band gone, search 212.2 vs 212.0, intro title wraps beside the icon; card→"The mysteries" gap −15.7/−23.9 dp remains |
| learn-faq | 1.44 / 3.29 / 9/14 (20.9) | None / None / 0/0 (0) | 1.37 | close: unchanged gaps (wrapping) |
| learn-mystery-detail | 2.38 / 0.33 / 0/8 (0.76) | 2.38 / 0.76 / 0/4 (0.43) | 2.38 | close: Learn tab selected, type ≤0.76, gaps ≤0.76 dp, landmarks 2.38% |
| learn-search | 4.06 / 3.19 / 4/4 (22.33) | 4.06 / 0.76 / 2/2 (20.24) | 2.96 | close: offset fixed; result list gaps −13 to −20 dp (result row height) |
| learn-search-empty | 0.74 / 2.52 / 4/4 (26.33) | 0.67 / 8.62 / 0/0 (0) | 2.27 | close: landmarks 0.74/0.67% (was 2.27); empty-state gaps −4.7/−26 dp |
| mystery-detail-sheet | 2.35 / 3.62 / 4/11 (4.0) | 3.25 / 3.62 / 4/12 (4.0) | 2.35 | DOWNGRADED to close: body pitch 23.9 vs 23.75 dp (fixed); sheet 2.35–3.25% high; CTA gaps up to 4 dp |
| onboarding-1 | 1.47 / 0.29 / 1/5 (20.9) | 1.43 / 0.48 / 2/5 (20.9) | 0.87 | kept matched, flagged: title pitch +0.3, subtitle +0.4, dots 18×6 capsule now; title→dots −20.9 dp follows frame height |
| onboarding-2 | 1.47 / 0.29 / 1/5 (20.86) | 2.18 / 0.43 / 2/5 (20.86) | 0.84 | DOWNGRADED to close: dark landmark 2.18%; title ink pitch +0.6 dp |
| onboarding-3 | 1.47 / 0.24 / 1/5 (20.9) | 1.43 / 0.43 / 2/5 (20.9) | 0.86 | kept matched, flagged: as onboarding-1 (title pitch 0.0) |
| papal-intention-detail | 3.02 / 1.9 / 1/1 (2.19) | 3.6 / 0.48 / 0/0 (0) | 3.02 | close: landmarks 3.0–3.6% |
| pray-completion | 1.36 / 0.29 / 4/13 (6.52) | 1.83 / 0.48 / 2/6 (3.29) | 1.36 | close: unchanged |
| pray-decade-end | 2.47 / 6.95 / 3/5 (25.33) | 2.47 / 7.48 / 3/5 (25.33) | 3.35 | close: landmarks 3.35 → 2.47%; −25 dp is the title→track gap (frame height) |
| pray-final-prayers | 2.87 / 6.95 / 4/11 (25.9) | 2.87 / 7.48 / 5/11 (25.9) | 3.31 | close: 2.87% |
| pray-hail-mary-bead | 2.47 / 6.95 / 3/9 (10.05) | 2.47 / 7.48 / 3/9 (10.05) | 3.54 | close: 2.47% |
| pray-intention-step | 0.48 / 0.67 / 0/1 (0.67) | 0.91 / 7.24 / 0/0 (0) | 0.48 | close: light 0.48% / type 0.67 dp; dark type-h 7.2 dp |
| pray-michael | 1.32 / 4.29 / 3/13 (15.9) | 1.36 / 9.29 / 1/10 (17.1) | 1.32 | close: language-control gaps (approved) |
| pray-mystery-plate | 2.23 / 1.05 / 5/14 (4.62) | 1.41 / 7.24 / 0/7 (0.33) | 2.23 | close: unchanged |
| pray-opening | 2.47 / 6.95 / 2/4 (7.19) | 2.47 / 7.48 / 2/4 (7.19) | 3.35 | close: title fraction 0.371 vs 0.3706; "Opening prayers" no longer clipped; track→title 213 vs 222 dp (frame height) |
| pray-replace-dialog | 1.82 / None / 0/0 (0) | None / None / 0/0 (0) | None | visual only (scrim) |
| prayer-journey-history | 3.13 / 3.9 / 3/3 (37.24) | 3.89 / 10.95 / 0/0 (0) | 3.13 | close: unchanged |
| prayer-journey-milestones | 2.51 / 3.9 / 2/3 (14.1) | 3.21 / 11.05 / 1/1 (1.67) | 2.51 | close: unchanged |
| prayer-reader | 2.07 / 1.9 / 9/16 (15.95) | 2.07 / 9.29 / 7/13 (15.71) | 1.64 | close: language→body gap 57.9 vs 59.3 dp (−1.4, was −17.4); later paragraph gaps ±15 dp from wrapping |
| profile | 4.32 / 1.9 / 7/13 (39.9) | 4.26 / 10.9 / 2/4 (11.71) | 3.15 | close: status band gone, first card 217.9 vs 217.7; lower cards shift with content |
| profile-backup | 4.63 / 3.71 / 4/6 (19.9) | 4.63 / 0.86 / 2/4 (11.71) | 4.63 | close: unchanged 4.63% |
| profile-sign-in | 1.51 / 0.29 / 4/5 (11.14) | 1.51 / 0.38 / 4/5 (10.81) | 1.51 | close: Apple slot (known) |
| replay-welcome | 1.47 / 0.29 / 1/5 (20.9) | 1.43 / 0.48 / 2/5 (20.9) | 0.87 | close (not promoted): same results as onboarding-1 |
| rosary-prayers | 4.09 / 4.43 / 2/6 (4.0) | 3.14 / 0.24 / 0/3 (1.0) | 4.09 | close: dark 3.14%, light 4.09% |
| rosary-settings-sheet | 3.91 / 6.38 / 0/0 (0) | 3.91 / 4.1 / 0/0 (0) | 3.91 | close: unchanged |
| settings | 2.14 / 5.9 / 5/7 (6.86) | 2.14 / 5.9 / 5/7 (2.76) | 2.14 | close: white back disc with shadow, iOS row chevron and hairline colour; rows +1.6 to +2.8 dp; row text type-h 5.9 (label size) |
| settings-acknowledgements | 2.85 / 3.24 / 4/12 (3.52) | 2.81 / 3.24 / 4/24 (3.71) | 2.85 | close: same chrome fixes; rows +3.5 dp |
| settings-app-icon | 0.36 / 0.33 / 1/1 (8.0) | 4.3 / 7.62 / 2/3 (39.33) | 0.61 | close: layout differs from iOS (grid vs list) |
| settings-clear-history | 3.1 / 5.48 / 3/3 (18.05) | 3.1 / 5.52 / 4/4 (17.33) | 3.1 | close: dialog |
| settings-legal-privacy | 1.87 / 3.48 / 9/28 (13.05) | 1.87 / 3.48 / 9/27 (13.05) | 1.87 | close: back disc fixed; wrap-driven gaps |
| settings-legal-terms | 3.43 / 1.57 / 10/26 (29.76) | 3.43 / 1.57 / 10/25 (29.62) | 3.43 | close: wrap-driven gaps |
| settings-notifications | 1.34 / 5.33 / 3/4 (17.95) | 1.27 / 3.9 / 6/6 (1.81) | 1.34 | close: rows −18.7 dp vs iOS (row structure) |
| settings-report-problem | 1.79 / 6.29 / 1/1 (7.24) | 1.89 / 6.29 / 0/0 (0) | 1.79 | close: dialog type-h 6.3 |
| settings-reset-rosary | 3.36 / 5.24 / 1/2 (4.86) | 3.33 / 5.24 / 4/8 (12.48) | 3.36 | close: unchanged |
| settings-rosary | 3.29 / 5.33 / 2/2 (4.95) | 4.59 / 1.81 / 0/0 (0) | 3.29 | close: unchanged |
| sign-in | 1.51 / 0.29 / 4/5 (11.14) | 1.51 / 0.38 / 4/5 (10.81) | 1.51 | kept matched: Apple-slot gaps approved |
| sign-in-transition | None / None / 0/0 (0) | None / None / 0/0 (0) | None | matched (plain fill) |
| today | 2.09 / 1.9 / 10/17 (13.81) | 1.96 / 5.67 / 8/17 (6.71) | 2.09 | close: title size/pitch fixed (pitch 63.2 vs 62.7, ink 37.3 vs 38); dark selected pill black; lower gaps −5.7 to −13.8 dp |
| walkthrough-1 | 2.36 / 0.24 / 0/2 (1.0) | 2.36 / 0.24 / 3/11 (18.24) | 2.99 | close: full screen, no tab bar, Continue visible, Back closes; close button at status inset; landmarks 2.36% |
| walkthrough-2 | 2.33 / 0.62 / 0/2 (1.0) | 2.33 / 0.62 / 2/3 (26.19) | 2.92 | close: as walkthrough-1 |
| walkthrough-3 | 2.38 / 0.24 / 0/2 (1.0) | 2.33 / 0.33 / 1/2 (1.81) | 3.0 | close: as walkthrough-1 |
| walkthrough-4 | 2.81 / 0.24 / 1/5 (13.29) | 2.77 / 0.62 / 2/5 (13.29) | 3.0 | close: 2.8% |
| walkthrough-5 | 3.14 / 0.24 / 1/5 (14.29) | 3.13 / 0.62 / 3/6 (15.52) | 2.58 | close: 3.1%; "Done" link is blue on Android, ink on iOS |
| week-feast-sheet | 2.22 / 4.76 / 6/10 (26.57) | 4.12 / 4.76 / 8/9 (26.57) | 2.22 | close: unchanged |

Sign-off sheets: `/workspace/android/shots/v3/signoff-fixed/<group>.png` (iOS | before `ea8c5b0` | after, light and dark, with metrics) and `signoff-fixed/zoom/` (2 px/dp crops, 40–330 dp plus focus regions).

## Pass 2 recapture (30 Nov 2026, Australia/Perth) — INCOMPLETE

Build: `759d0dc` (= `origin/android`), debug APK `shots/v3/apk/RosaryGuide-debug-759d0dc.apk`, installed on box AVD `rosaryguide_m0`. No code changes in this pass. Frames: `/workspace/android/shots/v3/android-pass2/`. Measures: `tools/run_pass2.py` → `measurements-pass2.json`, `verdict-pass2.tsv` (same `measure.py` bands/align as before). Sheets: `signoff-pass2/<group>.png` (iOS | before `ea8c5b0` | after pass 2, light and dark; missing tiles marked NOT CAPTURED) and `signoff-pass2/zoom/` (2 px/dp crops, 40–330 dp plus focus regions).

**Coverage: 35 of 61 screens in light only (35 of 122 frames). No dark frames.** The capture (crash-tolerant `capture-chunked.sh`, light first) completed chunks 0–11 (onboarding, Today, Learn, walkthrough, Profile, intentions, journey) before the emulator died twice from the known RenderThread crash and then could not be restarted: the host kernel hit `kernel BUG at arch/x86/kvm/x86.c:689` (`kvm_spurious_fault` in `kvm_arch_vcpu_create`), leaving a stuck qemu zombie and KVM unusable. This needs a fresh box (or the Mac emulator). Not captured: all dark frames, light Settings (10 frames), Feasts (5) and Pray (10).

**Promotions: none.** A promotion needs landmarks ≤2%, type-h ≤0.5 dp and 0 gaps >1 dp in both themes; no dark frames exist, and no light frame passes all three anyway (strict pass count in light: 0). Existing `matched` rows (onboarding-1/3, sign-in, sign-in-transition) are left as they were; their light numbers are identical to fix 1.

| screen | light pass 2: lm % / type-h dp / gaps>1 of n (max) | light fix 1 | light before (`ea8c5b0`) | verdict |
| --- | --- | --- | --- | --- |
| all-intentions | 1.15 / 3.86 / 2 of 2 (30.9) | 1.15 / 1.9 / 2 of 3 (30.9) | 1.15 / 4.9 / 3 of 3 (30.9) | close: unchanged layout; −30.9 dp is reversed sample order; row type-h is the icon fixture |
| all-prayers | 2.49 / 1.76 / 2 of 2 (4.29) | 2.49 / 1.76 / 2 of 2 (4.29) | 2.49 / 3.0 / 2 of 2 (4.29) | close: unchanged |
| archived-intentions | 0.74 / 1.9 / 1 of 1 (2.19) | 0.74 / 1.9 / 1 of 1 (2.19) | 0.74 / 4.9 / 1 of 1 (2.19) | not comparable: empty state only |
| delete-intention | 2.03 / 5.33 / 0 of 0 (0) | 3.35 / 3.24 / 0 of 0 (0) | 3.35 / 3.24 / 0 of 0 (0) | close: dialog landmarks 3.35 → 2.03%; type-h 5.3 dp (dialog text) |
| intention-detail | 3.22 / 1.9 / 3 of 4 (33.9) | 1.15 / 1.9 / 3 of 5 (6.86) | 1.03 / 4.9 / 5 of 6 (14.43) | close, mixed: info rows now iOS size/pitch and Created uses clock date (17 Nov 2026); but content sits ~10–15 dp lower than iOS (lm 1.15 → 3.22%); −33.9 dp is CTA→tab bar (frame height) |
| intention-editor | 2.82 / 0.67 / 5 of 9 (35.24) | 4.66 / 3.33 / 2 of 3 (41.57) | 4.66 / 3.33 / 2 of 3 (41.57) | close, improved: lm 4.66 → 2.82%, type-h 3.33 → 0.67; lower form gaps −10 to −35 dp |
| journey-day-sheet | 2.59 / 0.81 / 3 of 4 (14.19) | 2.59 / 2.24 / 1 of 1 (14.19) | 2.59 / 2.24 / 1 of 1 (14.19) | close: type-h 2.24 → 0.81; header gap +14.2 dp unchanged |
| journey-prayer-sheet | 3.36 / 3.9 / 4 of 5 (5.0) | 3.56 / 0.86 / 3 of 4 (5.0) | 3.56 / 0.86 / 4 of 4 (5.0) | close: lm 3.56 → 3.36% |
| launch-splash | None / None / 0 of 0 (0) | None / None / 0 of 0 (0) | None / None / 0 of 0 (0) | unchanged; iOS ref mid-animation |
| learn | 3.6 / 3.62 / 3 of 8 (3.19) | 2.17 / 3.62 / 6 of 9 (15.67) | 2.15 / 3.62 / 7 of 9 (25.95) | close, improved gaps: 6 → 3 gaps > 1 dp, max 15.7 → 3.2 dp (card→"The mysteries" fixed); lm 2.17 → 3.6% (lower list follows wrapping) |
| learn-faq | 3.56 / 2.9 / 7 of 12 (27.81) | 1.44 / 3.29 / 9 of 14 (20.9) | 1.37 / 2.9 / 5 of 9 (11.24) | not comparable this pass: capture scrolled to a different offset (collapsed header on iOS) |
| learn-mystery-detail | 2.38 / 3.86 / 0 of 7 (0.57) | 2.38 / 0.33 / 0 of 8 (0.76) | 2.38 / 3.0 / 0 of 8 (0.76) | close: gaps ≤0.57 dp; type-h 3.86 (was 0.33) — check zoom |
| learn-search | 1.85 / 1.9 / 1 of 3 (2.19) | 4.06 / 3.19 / 4 of 4 (22.33) | 2.96 / 3.19 / 3 of 3 (29.81) | close, much improved: lm 4.06 → 1.85%, 1 gap > 1 dp (−2.19, tab-bar edge); type-h 1.9 |
| learn-search-empty | 1.3 / 1.9 / 2 of 4 (32.05) | 0.74 / 2.52 / 4 of 4 (26.33) | 2.27 / 2.52 / 3 of 4 (29.81) | close: lm 1.3%; empty-state gap −32 dp |
| mystery-detail-sheet | 3.06 / 2.71 / 1 of 8 (7.43) | 2.35 / 3.62 / 4 of 11 (4.0) | 2.35 / 2.33 / 6 of 8 (16.57) | close: gaps 4 → 1 > 1 dp but CTA gap +7.4 dp; lm 3.06% |
| onboarding-1 | 1.47 / 0.29 / 1 of 5 (20.9) | 1.47 / 0.29 / 1 of 5 (20.9) | 0.87 / 2.0 / 3 of 5 (12.14) | unchanged from fix 1 (kept matched, flagged): only title→dots −20.9 dp (frame height) |
| onboarding-2 | 1.47 / 0.29 / 1 of 5 (20.86) | 1.47 / 0.29 / 1 of 5 (20.86) | 0.84 / 2.0 / 3 of 5 (12.1) | unchanged from fix 1 (light identical); dark not captured |
| onboarding-3 | 1.47 / 0.24 / 1 of 5 (20.9) | 1.47 / 0.24 / 1 of 5 (20.9) | 0.86 / 2.0 / 3 of 5 (12.14) | unchanged from fix 1 (kept matched, flagged) |
| papal-intention-detail | 3.02 / 1.9 / 1 of 1 (2.19) | 3.02 / 1.9 / 1 of 1 (2.19) | 3.02 / 2.62 / 1 of 1 (2.19) | close: unchanged 3.02% |
| prayer-journey-history | 3.13 / 3.9 / 3 of 3 (37.24) | 3.13 / 3.9 / 3 of 3 (37.24) | 3.13 / 3.9 / 3 of 3 (37.24) | close: unchanged |
| prayer-journey-milestones | 3.61 / 4.67 / 4 of 7 (6.1) | 2.51 / 3.9 / 2 of 3 (14.1) | 2.51 / 3.9 / 2 of 3 (14.1) | close, mixed: max gap 14.1 → 6.1 dp but lm 2.51 → 3.61%, type-h 4.67 |
| prayer-reader | 2.07 / 1.9 / 9 of 15 (15.95) | 2.07 / 1.9 / 9 of 16 (15.95) | 1.64 / 1.9 / 6 of 19 (17.43) | close: unchanged |
| profile | 3.77 / 1.9 / 2 of 11 (3.81) | 4.32 / 1.9 / 7 of 13 (39.9) | 3.15 / 1.9 / 4 of 10 (24.38) | close, improved: gaps > 1 dp 7 → 2, max 39.9 → 3.8 dp; lm 4.32 → 3.77% |
| profile-backup | 4.87 / 6.38 / 3 of 8 (19.9) | 4.63 / 3.71 / 4 of 6 (19.9) | 4.63 / 3.71 / 4 of 6 (19.9) | close: lm 4.87%, type-h 6.4 (worse) |
| profile-sign-in | 1.51 / 0.29 / 4 of 5 (11.14) | 1.51 / 0.29 / 4 of 5 (11.14) | 1.51 / 0.29 / 4 of 5 (11.14) | close: Apple slot (known) |
| rosary-prayers | 4.09 / 4.43 / 2 of 5 (4.0) | 4.09 / 4.43 / 2 of 6 (4.0) | 4.09 / 4.43 / 2 of 6 (4.0) | close: unchanged |
| sign-in | 1.51 / 0.29 / 4 of 5 (11.14) | 1.51 / 0.29 / 4 of 5 (11.14) | 1.51 / 0.29 / 4 of 5 (11.14) | kept matched (Apple-slot gaps approved); unchanged |
| sign-in-transition | None / None / 0 of 0 (0) | None / None / 0 of 0 (0) | None / None / 0 of 0 (0) | matched (plain fill) |
| today | 2.46 / 4.14 / 6 of 14 (18.38) | 2.09 / 1.9 / 10 of 17 (13.81) | 2.09 / 2.95 / 10 of 17 (10.95) | close: gaps > 1 dp 10 → 6 but lm 2.09 → 2.46%, type-h 4.1; −18.4 dp is list→tab bar |
| walkthrough-1 | 2.36 / 0.24 / 0 of 2 (1.0) | 2.36 / 0.24 / 0 of 2 (1.0) | 2.99 / 0.24 / 1 of 3 (2.33) | close: unchanged (2.36%) |
| walkthrough-2 | 2.33 / 0.62 / 0 of 2 (1.0) | 2.33 / 0.62 / 0 of 2 (1.0) | 2.92 / 0.62 / 0 of 2 (0.62) | close: unchanged |
| walkthrough-3 | 2.38 / 0.24 / 0 of 2 (1.0) | 2.38 / 0.24 / 0 of 2 (1.0) | 3.0 / 0.24 / 1 of 3 (2.43) | close: unchanged |
| walkthrough-4 | 2.81 / 0.24 / 1 of 5 (13.29) | 2.81 / 0.24 / 1 of 5 (13.29) | 3.0 / 0.1 / 1 of 2 (2.76) | close: unchanged (2.81%, −13.3 dp) |
| walkthrough-5 | 2.4 / 0.24 / 1 of 6 (1.33) | 3.14 / 0.24 / 1 of 5 (14.29) | 2.58 / 0.57 / 1 of 4 (14.29) | close, improved: lm 3.14 → 2.4%, Done gap 14.3 → 1.3 dp |
| week-feast-sheet | 1.6 / 2.71 / 3 of 15 (11.67) | 2.22 / 4.76 / 6 of 10 (26.57) | 2.22 / 4.76 / 6 of 10 (26.57) | close, improved: lm 2.22 → 1.6%, type-h 4.76 → 2.71, max gap 26.6 → 11.7 dp |

Not recaptured in pass 2 (verdict from fix 1 stands): `feast-detail`, `feast-patronages`, `feast-related-prayers`, `feast-scripture`, `feasts`, `pray-completion`, `pray-decade-end`, `pray-final-prayers`, `pray-hail-mary-bead`, `pray-intention-step`, `pray-michael`, `pray-mystery-plate`, `pray-opening`, `pray-replace-dialog`, `replay-welcome`, `rosary-settings-sheet`, `settings`, `settings-acknowledgements`, `settings-app-icon`, `settings-clear-history`, `settings-legal-privacy`, `settings-legal-terms`, `settings-notifications`, `settings-report-problem`, `settings-reset-rosary`, `settings-rosary`.

**Recurring −2.19 dp gap at ~876 dp** in most frames is the content→floating tab bar edge, which follows the frame-height difference (956 vs 914.3); it is not a component gap.
