# Firebase App Check plan (Android) — monitor only, nothing enforced

Status at 992403b: the Android client installs App Check before any Firebase call
(`app/src/{release,debug}/.../AppCheckInstaller.kt`, called from `RosaryGuideAppBase.onCreate`).
**No enforcement has been turned on and none should be until the criteria below are met.**
iOS already sends App Attest/DeviceCheck tokens (see the iOS privacy policy).

## Providers

| Build | Provider | Notes |
|---|---|---|
| release (Play) | `PlayIntegrityAppCheckProviderFactory` | Needs the Play Integrity API linked to Cloud project 365777448061 and the app registered in App Check with the **app signing key SHA-256** (from Play App Signing, available after the first upload). |
| debug | `DebugAppCheckProviderFactory` | Logs a debug secret to logcat on first run. Register it in App Check > Apps > ⋮ > Manage debug tokens, one per developer device/emulator. The debug provider is not in the release dex (verified with dexdump). |

While unregistered or unenforced, token failures do not block requests: Firestore and Auth keep
working and the requests show as "unverified" in the App Check metrics.

## Steps (Shasa, Firebase/Play consoles)

1. Play Console > Test and release > App integrity > Play Integrity API: link the Google Cloud
   project **rosary-guide-f5c02 (365777448061)**.
2. Firebase console > App Check > Apps > Android app `app.rosaryguide.android` > Play Integrity:
   register, entering the **app signing key SHA-256** from Play Console > App integrity > App signing
   (the upload key's SHA-256 is not what Play-installed devices present).
3. Optionally also add the upload key SHA-256 (A2:FB:…:C3:E4) so sideloaded release APKs signed
   with the upload key verify during internal checks.
4. Register debug tokens for developer devices.
5. Leave **Cloud Firestore** and **Authentication** in App Check set to **Unenforced** (monitor).

## Monitoring (2–4 weeks after Android reaches testers)

Firebase console > App Check > APIs > Cloud Firestore (and Authentication) shows, per app,
Verified / Unverified (outdated client, invalid, unknown origin) requests.

## Enforcement criteria (all must hold, for both iOS and Android)

- ≥ 99% of Firestore requests from current app versions are **verified** for 14 consecutive days.
- The remaining unverified share is explained (old builds without App Check, emulators, rooted
  devices) and acceptable to lose.
- The minimum app versions that send App Check tokens (iOS 1.592+, Android versionCode 1+) make
  up ≥ 95% of active users, or older versions are blocked/prompted to update.
- Play Integrity quota is sufficient for the user base (standard tier is 10,000 requests/day by
  default; App Check caches tokens, but check usage in Play Console before enforcing).
- Debug tokens are registered for every developer and CI device, and the Firestore emulator
  tests are unaffected (they do not use App Check).
- A rollback is agreed: switch the product back to Unenforced in the console (takes effect in
  minutes, no app release needed).

Enforcement is a console switch per product (Firestore, then Auth) and is Shasa's decision. It
is **not** part of this release.

## Risks

- Enforcing before the Play app signing SHA-256 is registered would refuse every Play-installed
  Android client.
- Play Integrity fails on devices without Google Play services (some Huawei, custom ROMs) and on
  many rooted devices; those users would lose sync under enforcement.
