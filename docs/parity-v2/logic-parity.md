# Logic parity: iOS → Android

iOS reference: `ios-src` at 37056a8. Android: branch `android`.
Paths: iOS relative to `RosaryGuide/`; Android relative to the repo root
(`S` = `core/data/src/main/java/app/rosaryguide/core/data/session/SessionStore.kt`,
`P` = `feature/pray/src/main/java/app/rosaryguide/feature/pray/PrayScreen.kt`).
Line numbers are as of this commit.

## How it is checked

* **Golden oracle.** The iOS logic files are compiled on Linux (`tools/ios-golden`, Swift 6.0.3) and its
  `Golden` executable writes 15 TSV tables (2.8 MB) into
  `core/data/src/test/resources/ios-golden/`. `IosGoldenParityTest` (14 tests) compares Android
  output to those tables line by line.
* **Scenario tests.** `RosaryTimingScenarioTest` ports the iOS timing scenarios (20) plus pending-time
  and midnight cases. `LogicEdgeCaseTest` covers Easter 2025–2035, DST spring-forward (Sydney) and
  fall-back (New York), a Rosary across midnight, locale week start and the papal "already added" rule.
* All JVM unit tests and the 8 instrumented key-flow tests pass (emulator `rosaryguide_m0`, API 36).

Status: **matched** = same result, verified; **fixed** = differed, fixed in this pass; **open** = not changed.

## Calendar, feasts, notifications

| Rule | iOS | Android | Status |
|---|---|---|---|
| Easter (Computus) and the movable feasts, 2015–2045 | Services/LiturgicalCalendar.swift:28 | core/data/.../calendar/LiturgicalCalendar.kt:24 | matched (golden + Easter 2025–2035 table) |
| Daily mystery set (weekday, liturgical seasons), 2024–2037 | Services/MysteryCalendar.swift:116 | core/data/.../calendar/MysteryCalendar.kt:11 | matched (golden) |
| Feasts on a date, upcoming list, search | Data/FeastCatalog.swift:11, :380 | core/data/.../catalog/FeastCatalog.kt:549, :575 | matched (golden) |
| Week strip, feast agenda, month layout | Views/Feasts/FeastsView.swift:4, :61; MysteryCalendar.swift:154 | FeastAgenda / FeastMonthLayout, MysteryCalendar.week | matched (golden) |
| Week starts on the device locale's first weekday | FeastsView.swift:72 (`Calendar.current`) | feature/feasts/.../FeastsScreen.kt:81 | **fixed**: Feasts was fixed to Monday; now `WeekStart.firstWeekday()` (US = Sunday, AU = Monday). Today and Profile already did this |
| Daily reminder phrases and schedule | Services/NotificationService.swift | core/data/.../notify/NotificationPlan.kt | matched (golden) |
| Feast alerts: up to 30 feast days, from `upcoming(limit: 60)`, grouped by day, days whose alert time has passed skipped | NotificationService.swift:173 | NotificationPlan.kt:87 | **fixed**: Android asked for 80 feasts and dropped to 29 days when today's alert had passed |

## Rosary sequence and prayer copy

| Rule | iOS | Android | Status |
|---|---|---|---|
| Step sequence for every config (4 sets × 32 configs) | Services/RosarySequenceBuilder.swift:18 | core/data/.../sequence/RosarySequenceBuilder.kt:17 | matched (golden) |
| Step remap when the config changes mid-prayer | RosarySequenceBuilder.swift:23 | RosarySequenceBuilder.kt:23 | matched (golden) |
| Arrival haptics map | Models/Models.swift:531 | core/data/.../sequence/RosaryHaptics.kt:13 | matched (golden) |
| Step button labels | RosaryStep | RosaryStep | matched (golden; iOS "Continue" on plates = Android "Next") |
| Prayer texts (English, Latin, Spanish) | Data/PrayerCatalog.swift | core/data/.../catalog/PrayerCatalog.kt | **fixed**: 14 texts had a trailing newline (Swift multiline strings drop it) – removes one blank line under those prayers |

## Timing (PrayView → `PrayerTiming`)

| Rule | iOS | Android | Status |
|---|---|---|---|
| Active clock with 10-minute idle cap; anchors saved on the session | Services/SessionStore.swift:747 | core/data/.../journey/ActivePrayerClock.kt:8 | matched |
| Duration text rounds half away from zero | SessionStore.swift:820 | ActivePrayerClock.kt:80 | **fixed** (rounded differently; golden mismatch) |
| Timer runs only on a prayer step, app in foreground, not on the finish screen | Views/Pray/PrayView.swift:1798 | journey/PrayerTiming.kt; P:151 | **fixed** |
| Every step change banks time | PrayView.swift:1818 | P:395 (`move`) | **fixed** |
| Autosave every 10 s | PrayView.swift:1836 | P:330 | **fixed** (was none) |
| Background / lock banks time and keeps the clock running; return counts as a step | PrayView.swift:242 | P:307 | **fixed** (was none) |
| Close / leaving the screen pauses | PrayView.swift:1789, 1811 | P:255, P:307 onDispose | **fixed** |
| Resumed Rosary adopts its saved clock and keeps timing | PrayView.swift:1860 | P:200 (`configureResume`) | **fixed**: a resumed Rosary did not time at all |
| Time before the session exists is held and credited once it does | PrayView.swift:1826, 1854 | PrayerTiming.kt | **fixed** |
| Prayer time is keyed by the day it was prayed (midnight split) | SessionStore.swift:295 | S:230 | **fixed** |

## Completion, decades, history

| Rule | iOS | Android | Status |
|---|---|---|---|
| Rosary credits the day it started; "completed today" is per set | SessionStore.swift:330, :189 | S:364, S:252 | **fixed** |
| Completed duration = active prayer time only (no wall-clock fallback) | SessionStore.swift:330 | S:364 | **fixed** |
| Decade recorded when leaving its closing prayer going forward; duration = time since the previous decade | PrayView.swift:1995; SessionStore.swift:304 | P:407; S:309 | **fixed**: Android also recorded on Back/jump and from the celebration haptic, which broke decade times |
| "Complete decade" goes to that decade's Glory Be | PrayView.swift:1930 | P:472 | **fixed** (went to the closing step) |
| No success haptic on the last prayer | PrayView.swift:1930 | P:415 | **fixed** |
| Done on the finish screen keeps the Rosary as completed | PrayView.swift:1764, 1782 | P:240, P:249 | **fixed**: Done *discarded* the Rosary |
| Offered intentions: times carried +1 and last carried date | OfferStore.swift:369 | S:439 | **fixed** (never incremented) |
| Resume rebuilds from the saved config, remaps to current settings, records a decade the remap removed | PrayView.swift:1860, :201 | P:200, P:346 | **fixed** |
| Live settings change while praying rebuilds the steps | PrayView.swift:201 | P:346 | **fixed** |
| Celebrated decades start empty on resume | PrayView.swift:1860 | P:200 | **fixed** |
| Replace prompt only when the saved Rosary has actually begun | PrayView.swift:215; SessionStore.swift:153 | P (LaunchedEffect(launch)); S:244 | **fixed** |
| Milestones: dates from records, papal via `pope-` source, categories from the record; awards keep their earliest date | SessionStore.swift:519, :550 | S:498, S:528 | **fixed** |
| History pruned to 366 days | Services/AccountSyncStore.swift:218 | sync/SyncedProgress.kt:30; S:546 | **fixed** (cutoff matched; pruning now runs on load and after records) |
| Account sync clears today's "completed" sets when the synced days drop that day | SessionStore.swift:636 | S:614 | **fixed** |
| Session window (`isResumable`) | Models/Models.swift:508 | session/PrayerSession.kt:54 | matched |

## Home / Learn / intentions / settings

| Rule | iOS | Android | Status |
|---|---|---|---|
| Today CTA: Continue only for the shown set, else "Pray again" if that set was finished today, else today's/set title | Views/Home/HomeView.swift:457–480 | feature/today/.../TodayScreen.kt:196 | **fixed** (Continue showed for any set; "Pray again" used any prayed day) |
| Learn resume opens the saved Rosary's set | Views/Pray/PrayHubView.swift:354 | app/.../RosaryGuideApp.kt (onResumeRosary) | **fixed** |
| "Pray this decade" opens at that decade without discarding a saved Rosary | `.fresh(set, startingDecade:)` | PrayLaunch.startingDecade | **fixed** |
| Praying an intention preselects it and opens its own set (else today's) | Models/OfferIntention.swift:226 | RosaryGuideApp.kt onPrayWith | **fixed** |
| Prayer language is a setting (`settings.language`), synced, and follows into `rosaryLanguage` | Services/SettingsStore.swift:28 | prefs/SettingsStore.kt:82; sync/AccountSync.kt | **fixed** (was screen-local, reset to English each time) |
| Intention "last prayed" relative / exact text | Views/Offer/OfferView.swift:1838, :1896 | session/OfferIntention.kt:104 | **fixed** |
| Holy Father card hidden when added: same `pope-<month>` id, or an untagged intention with the same title (case/diacritics ignored) | Services/IntentionSuggestions.swift:28 | journey/PopeIntentionCatalog.kt (PapalIntention) | **fixed** (title rule was missing) |
| Pope intentions data | Data/PopeIntentions.json | core/data/src/main/resources/pope_intentions.json | matched (identical file) |
| Review prompt: from the 3rd Rosary, once per version, 2 s after the finish screen settles | Services/AppStoreReview.swift:23 | notify/ReviewPromptGate.kt:7 | matched |
| …never over Saint Michael | PrayView.swift:1345 | P (CompletionScreen onReadyForReview) | **fixed** |
| Settings defaults (reminders on at 9:00, English, system look, blue icon) | SettingsStore.swift:167 | prefs/SettingsStore.kt:15 | matched |
| Synced preferences with per-field times | SettingsStore.swift (fieldUpdatedAt) | sync/SyncedPreferences.kt | matched |

## Open

1. **Language-dependent titles on Home/Feasts.** Not re-audited in this pass.
2. **Text size.** iOS stores `textSize` but has no setting for it; Android only carries it through sync.
3. **Diagnostics/analytics** (`DiagnosticsStore`). Not ported.
4. **Onboarding / LaunchGate.** Not re-audited in this pass; covered visually earlier.
5. **Home intention chooser** (`explicitLaunchIntentionId` on the Today CTA). Not verified on Android.
6. **Feast-day intention suggestions** (`IntentionSuggestions.forDay` feast seeds). iOS computes them but shows only the papal one, so nothing was ported.

## Suspected iOS bugs (matched on Android, listed for the owner)

* The replace alert says the old Rosary is replaced "once you move past the first step", but it is replaced
  as soon as you confirm.
* Cancelling the replace alert credits the seconds the alert was open to the old saved Rosary and pauses its clock.
* `RosaryConfig.intentionsStep` is ignored by the sequence builder (looks intentional: the intention step is a sheet).
