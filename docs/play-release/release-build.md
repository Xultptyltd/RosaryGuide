# Release build, signing and verification

## Identity

| | Value |
|---|---|
| applicationId | `app.rosaryguide.android` (matches Firebase app 1:365777448061:android:0c7baf321c53b419c5d514; permanent after the first Play upload) |
| versionCode | 1 |
| versionName | 1.593 (= iOS MARKETING_VERSION on audit-sprint-native, bumped in 9f8efc8) |
| minSdk / targetSdk / compileSdk | 26 / **36** / 37.2 |

**Target SDK:** Google Play requires new apps and updates to target **Android 16 (API 36)** since
31 Aug 2026 (extension window ended 1 Nov 2026) — developer.android.com/google/play/requirements/target-sdk,
checked 14 Dec 2026. targetSdk 36 meets it. The next bump (API 37) is expected to be required
from about Aug 2027.

## Build

```bash
./gradlew -Dorg.gradle.jvmargs=-Xmx3g -Pkotlin.compiler.execution.strategy=in-process \
  -Prosaryguide.keystoreProperties=/home/box/rosaryguide-release/keystore.properties \
  :app:bundleRelease :app:assembleRelease
```

- R8 full mode: `isMinifyEnabled = true`, `isShrinkResources = true`, rules in
  `app/proguard-rules.pro` (Log.v/d/i/w stripped; Credential Manager provider kept; kotlinx
  serializers; enums) plus library consumer rules (Firebase, Hilt, WorkManager, Lottie,
  serialization). `res/raw/rg_keep.xml` keeps art drawables looked up by name and the Firebase
  string resources.
- Without a keystore.properties the release build is produced **unsigned** (CI, other machines).

## Signing

- **Upload key** (generated on the build box, 14 Dec 2026 19:05 AWST): RSA 4096, PKCS12, alias
  `upload`, valid to 1 May 2054, DN `CN=Rosary Guide Upload, O=XULT PTY LTD, C=AU`.
  - Keystore: `/home/box/rosaryguide-release/upload-keystore.jks`
  - Passwords: `/home/box/rosaryguide-release/keystore.properties` (mode 600; folder mode 700).
    Never committed (`keystore.properties`, `*.jks`, `*.keystore` are in .gitignore).
  - SHA-1 `B2:28:7D:F2:C3:45:71:65:FE:62:10:06:C7:3C:BD:93:75:0D:67:F7`
  - SHA-256 `A2:FB:00:E1:02:54:89:E6:63:BE:AC:F4:57:24:02:1B:66:AD:2D:32:FE:96:50:1D:34:5A:8C:CA:87:67:C3:E4`
- **Back it up now.** The box can be replaced. Copy both files to Shasa's password manager or
  another secure store. If the upload key is lost, Play App Signing lets Shasa request an upload
  key reset (Play Console > App integrity), which takes a few days; the app itself is not lost.
- **Play App Signing** (mandatory for new apps since Aug 2021): on the first upload, accept the
  Google-generated **app signing key**. Google re-signs every APK delivered from Play with it; our
  upload key only proves uploads come from us. Consequences:
  - Devices that install from Play see the **app signing key** certificate, not the upload key.
  - Its SHA-1 and SHA-256 (Play Console > Test and release > App integrity > App signing) must be
    added to Firebase (Google sign-in) and App Check (Play Integrity) — see the checklist.
  - Sideloaded release APKs signed with the upload key cannot be updated by the Play version
    (different signature) — uninstall first.

## Firebase SHA fingerprints (registered 14 Dec 2026, via the Firebase MCP tools)

| Certificate | SHA-1 | SHA-256 | Status |
|---|---|---|---|
| Debug (box `~/.android/debug.keystore`) | 6A:3C:87:…:A7:50 | — | already registered |
| Upload key | B2:28:7D:…:67:F7 | A2:FB:00:…:C3:E4 | **registered** (Firebase created an Android OAuth client; `app/google-services.json` refreshed) |
| Play app signing key | after first upload | after first upload | **Shasa must add** |

## Verification done on the box (no device: the emulator cannot start because of a KVM bug)

- `apksigner verify`: APK signature scheme v2 valid, signer = upload key (SHA-256 a2fb00e1…c3e4).
  v1 is off (minSdk 26 ≥ 24, so v1 is not needed).
- `jarsigner -verify` on the AAB: verified, signer = upload key.
- `bundletool validate` passes; `bundletool build-apks --mode=universal` produces an APK.
- `aapt2 dump badging`: package/version/SDKs as above; manifest has allowBackup=false,
  dataExtractionRules, fullBackupContent, networkSecurityConfig, usesCleartextTraffic=false.
- `dexdump` parses the minified `classes.dex` (6.2 MB, ~7,000 classes). Kept and present:
  MainActivity, RosaryGuideApplication, ReminderReceiver, Firebase Auth/Firestore/App Check
  registrars, Play Integrity registrar, `CredentialProviderPlayServicesImpl`. Absent as intended:
  the App Check debug provider, and the stripped log strings.
- R8 mapping (`mapping-<sha>.txt`, ~506k entries) obfuscates app classes (e.g. `AccountSync -> n3`)
  and is embedded in the AAB (BUNDLE-METADATA/…/proguard.map) for Play's de-obfuscation.
- **Not verified:** runtime behaviour of the minified build on a device (reflection paths, sign-in,
  Firestore, notifications). Do the internal-test device check in rollout-plan.md step 2 before
  any wider release.
