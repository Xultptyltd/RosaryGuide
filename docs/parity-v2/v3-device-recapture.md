# v3 device recapture (30 Nov 2026, Australia/Perth)

**Result: no screen was promoted.** Every approved group was recaptured on a real emulator and measured against the iOS v2 refs. No screen met all three v2 thresholds together: landmarks within 2%, type size and line pitch within 0.5 sp, and gaps within 1 dp. Rows already marked `matched` stay as they are, but several of them fail the pitch and gap checks below. Re-judging them is up to the user.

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
