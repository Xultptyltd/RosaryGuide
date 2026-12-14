# App content declarations (draft answers)

Play Console > Policy > App content. iOS reference: App Store age rating **12+** for
"Infrequent/Mild Realistic Violence" (the Passion mysteries: scourging, crowning with thorns,
crucifixion, shown as white sculpture with Scripture text; no blood or gore).

## Content rating (IARC questionnaire)

| Question | Answer |
|---|---|
| Email for IARC certificates | Shasa to supply |
| Category | **Reference, News, or Educational** (a guide to a traditional prayer with Scripture, feasts and prayer history; not a game, not social) |
| Violence | **Yes, mild**: static artistic depictions (sculpture) of Christ's Passion and the related Scripture verses. Not realistic gore, no blood, nothing interactive, no violence against people the user controls. |
| Fear / horror | No |
| Sexuality / nudity | No (classical sculpture, clothed; no sexual content) |
| Language (profanity, crude humour) | No |
| Controlled substances (drugs, alcohol, tobacco) | No (the Wedding at Cana is depicted; there is no alcohol use content — answer No) |
| Gambling / simulated gambling | No |
| User interaction: users can interact or exchange content with other users | **No** (intentions are private to the account; no chat, no sharing, no public profiles) |
| Shares the user's current location with other users | No |
| Allows users to purchase digital goods | No |
| Unrestricted internet / web browser | No |
| Is the app a news app? | No |
| Promotes religion | Answer per the form's wording if asked; religious content is the app's subject and is not offensive or hateful |

Expected outcome: around PEGI 7 / ESRB Everyone 10+ / USK 6 / ClassInd 10 for mild violence in
religious art. If the questionnaire returns something higher than iOS's 12+, review the
violence answer with Shasa before submitting; do not under-declare.

## Target audience and content

| Question | Answer |
|---|---|
| Target age groups | **13–15, 16–17, 18 and over** (do not tick any under-13 group: that would place the app under the Families policy and its SDK restrictions) |
| Could the app unintentionally appeal to children? | **No**: devotional text, Scripture and classical sculpture; no cartoons, games or child-directed design |
| Store listing shows "not designed for children"? | Accept the default |

Rationale: matches the iOS 12+ positioning, and the privacy policy's children section (no
knowing collection from under-13s / under-16s in the EEA/UK for accounts).

## Ads

**No, my app does not contain ads.** No ad SDKs, no ad networks, no house ads.

## Other declarations

| Declaration | Answer |
|---|---|
| App access | **All functionality is available without special access**: the whole app works as a guest; Google sign-in is optional and uses the reviewer's own Google account. No test credentials needed. |
| Government app | No |
| Financial features | None |
| Health apps | Not a health app |
| News app | No |
| COVID-19 contact tracing/status | No |
| Data safety | See data-safety.md |
| Advertising ID | **No**: the app does not use the advertising ID (no `AD_ID` permission in the merged manifest) |
| Exact alarms | The merged manifest declares `SCHEDULE_EXACT_ALARM` (reminders). It is user-granted and needs no Play declaration; `USE_EXACT_ALARM` (which does) is not used |
| Foreground service | `FOREGROUND_SERVICE` comes from WorkManager's library manifest; the app declares no foreground-service types, so no FGS declaration should be requested. If Play asks, answer that the app does not start foreground services |
| Photo and video permissions | None requested |
