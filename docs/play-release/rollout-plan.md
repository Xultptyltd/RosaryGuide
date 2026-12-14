# Rollout plan — first Google Play release

Policy checked 14 Dec 2026 against Play Console Help, "App testing requirements for new personal
developer accounts" (support.google.com/googleplay/android-developer/answer/14151465):
**personal developer accounts created after 13 Nov 2023 must run a closed test with at least 12
testers opted in continuously for the preceding 14 days before they can apply for production
access.** Organisation accounts are not covered by that requirement (Google's page and setup
guide label the step "personal accounts only"); an organisation account needs a D-U-N-S number
for XULT PTY LTD and organisation verification.

**There is no Play developer account yet** (Shasa, 14 Dec 2026). Creating it is step 1, and it
starts with the account-type decision.

## Personal or organisation account

| | Personal | Organisation (XULT PTY LTD) |
|---|---|---|
| Closed test before production | **Required**: ≥ 12 testers opted in continuously for 14 days, then apply for production access | Not required |
| Verification | Identity verification of the individual | Organisation verification, which needs a **D-U-N-S number** for XULT PTY LTD (free from Dun & Bradstreet, can take days to weeks if the company has none yet) |
| Developer name on Play | The individual's name (or a chosen developer name) | The organisation's name (XULT PTY LTD) |
| Time to first production release | At least 14 days of closed testing plus reviews | Shorter; still subject to review |

Recommendation: an organisation account fits a company publisher and avoids the 14-day closed
test, but needs the D-U-N-S number first. **Shasa decides.**

## Steps

1. **Create the Google Play developer account (Shasa).** First choose **personal or
   organisation** (table above). Then sign up at play.google.com/console, pay the one-off US$25
   registration fee, and complete verification (identity; for an organisation, D-U-N-S and
   organisation details). Then create the app "Rosary Guide": default language English
   (Australia or United States, Shasa's choice), app (not game), free. Once free, an app cannot
   be changed to paid.
2. **Internal testing.** Upload `RosaryGuide-1.593-vc1-<sha>.aab` to Internal
   testing; accept Play App Signing (Google-generated app signing key) on first upload. Add up to
   100 testers (Shasa, family, the team). Builds reach testers in minutes and need no review of
   the store listing. Use this to:
   - copy the **app signing key SHA-1/SHA-256** (App integrity > App signing) into Firebase
     (Project settings > Android app). **Google sign-in will fail on Play-installed builds until
     this is done.**
   - do the first real-device run (this has not been possible on the build box: the emulator
     cannot start because of a KVM bug). Check: launch, guest flow, prayer, notifications,
     Google sign-in, sync with an iPhone on the same account, delete account.
   - read the Play pre-launch report (automatic robo tests on real devices) for crashes.
3. **Complete app content** (data safety, content rating, target audience, ads, app access,
   privacy policy URL, deletion URL) and the main store listing. Closed testing needs these.
4. **Closed testing.**
   - *Personal account:* closed track with ≥ 12 testers (an email list or Google Group). Each
     must opt in via the web link and stay opted in for 14 continuous days; a tester who leaves
     and rejoins restarts their count. Recruit ~15–20 to keep a margin. Ship fixes to the track
     during the test (raise `versionCode` each upload). After day 14 with ≥ 12 qualifying
     testers, apply for production access (Dashboard), answering the questions about the test.
     Google's review of the application typically takes up to about a week.
   - *Organisation account:* a closed test is optional; a short one (a few days with the same
     testers as internal) is still recommended.
5. **Production.** Staged rollout: 10% → 25% → 50% → 100% over about a week, watching Android
   vitals (crash rate < 1.09%, ANR < 0.47% user-perceived thresholds), Firebase Auth sign-in
   errors and App Check metrics (monitor-only). Halt the rollout if crash-free sessions drop.
   Every production release is reviewed by Google (first review can take several days).
6. **After launch.** App Check stays unenforced until the criteria in app-check-plan.md are met.

## Versioning

- versionName follows iOS MARKETING_VERSION (1.593 now).
- versionCode starts at 1 and must increase with **every** upload to any track. Suggest
  `versionCode = <iOS build number> * 100 + n` or a simple counter; decide before upload 2.
- Keep `mapping-<sha>.txt` for every uploaded build (it is also inside the AAB's
  BUNDLE-METADATA, which Play uses to de-obfuscate crash stacks automatically).
