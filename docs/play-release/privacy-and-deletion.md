# Privacy policy and account-deletion URL

Checked 14 Dec 2026, ~19:20 AWST, with plain HTTPS requests from the build box.

## Privacy policy: https://xult.ltd/privacy — live (HTTP 200)

- Names Xult Pty Ltd (ACN 668 030 591), Rosary Guide and rosaryguide.app; last updated
  14 December 2026; covers Firebase Auth/Firestore (Sydney region), App Check, sensitive
  information (religious belief) with consent, deletion in Settings, children, AU/US/EU rights.
- **It is written for iOS only.** Before the Android listing goes live, the Rosary Guide Web
  teammate needs to update it (Play reviews the policy against the app). Needed changes:
  1. "distributed through the Apple App Store" → add "and Google Play".
  2. Section "Rosary Guide iOS account and sync data" → cover Android: sign-in is Google only;
     **App Check on Android uses Google Play Integrity** (not App Attest/DeviceCheck).
  3. On-device storage: Android keeps intentions and history in the app's private storage
     (credential-encrypted by Android, readable only by the app), and **excludes all app data
     from Android backups and device-to-device transfer** (unlike iOS, guest data is not backed up).
  4. Notifications: the same "never contain the text of your intentions" statement applies to Android.
  5. Deletion: Android's flow is the same (confirm Google sign-in, delete Firestore data, then
     the Auth account, then everything on the device); the "keychain items" wording is iOS-only.
  6. **Sign out** — the policy says sign-out removes the account's data from the device. That is
     iOS behaviour (5b1ea84). **Android does not do this yet**: after sign-out the data stays on
     the device as guest data. Either port 5b1ea84 to Android before production (recommended) or
     word the policy per platform.
  7. Add the web deletion URL below.

## Account-deletion web URL — **does not exist yet**

Probed (all HTTP 404): rosaryguide.app/delete-account, /account-deletion, /delete, /privacy,
/support; xult.ltd/delete-account, /account-deletion. Google Play requires a web link where
users can request deletion without reinstalling the app.

**Proposed URL:** `https://rosaryguide.app/delete-account` (the Rosary Guide Web teammate must
publish it; nothing has been published from here). Draft page text:

---

### Delete your Rosary Guide account

Rosary Guide is published by Xult Pty Ltd. You only have an account if you chose to sign in;
if you use Rosary Guide as a guest, everything is on your device and deleting the app removes it.

**Delete it in the app (fastest)**

1. Open Rosary Guide on your iPhone, iPad or Android device and make sure you are signed in.
2. Go to **Profile**, tap **Settings** (the gear), then **Delete account**.
3. Confirm with the same Google (or Apple) account you signed in with.

Rosary Guide then permanently deletes, straight away:

- your intentions (titles, notes and their details),
- your prayer progress and history (prayed days, completed Rosaries and any Rosary in progress),
- your synced settings,
- your Rosary Guide sign-in account (Firebase Authentication),

and then removes Rosary Guide's data from that device. This cannot be undone.

**No longer have the app?**

Send a request through the [contact form](https://xult.ltd/support) from the email address of
the Google or Apple account you used, with the subject "Delete my Rosary Guide account". We will
confirm your identity, delete the same data listed above, and reply when it is done, normally
within 30 days.

**What is kept**

We keep nothing from a deleted account. Google may hold deleted data in its backups for a
limited period under its own deletion practices. If you wrote to us, we keep that
correspondence as described in our [privacy policy](https://xult.ltd/privacy).

---

Notes for the web teammate: link this page from rosaryguide.app's footer and from
xult.ltd/privacy; confirm the contact-form URL (xult.ltd/support was assumed from the site
navigation, "Support"); keep the wording in step with the policy's Section 7.
