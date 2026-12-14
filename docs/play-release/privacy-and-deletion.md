# Privacy policy update and account-deletion page — final text for Rosary Guide Web

Checked 14 Dec 2026, 19:20 AWST, rechecked ~19:45 AWST: https://xult.ltd/privacy and
https://xult.ltd/support return HTTP 200; https://rosaryguide.app/delete-account returns 404.
Rosary Guide Web will publish both texts below. Nothing has been published from here.

Status of the text: **final, ready to publish.** It reflects Android as of the sign-out wipe
(commit 80ac4fd, matching iOS 5b1ea84): on both platforms, signing out removes that account's
intentions, prayer history and synced copies from the device.

---

## Part 1 — Account-deletion page

**URL:** `https://rosaryguide.app/delete-account`
**Page title:** Delete your Rosary Guide account

### Delete your Rosary Guide account

Rosary Guide is published by Xult Pty Ltd. You only have an account if you chose to sign in. If you use Rosary Guide as a guest, everything is kept on your device, and uninstalling the app removes it.

**Delete it in the app (fastest)**

1. Open Rosary Guide on your iPhone, iPad or Android device and make sure you are signed in.
2. Go to **Profile**, tap **Settings** (the gear), then **Delete account**.
3. Confirm with the same Google account you signed in with (on iPhone and iPad, the Apple or Google account you used).

Rosary Guide then permanently deletes, straight away:

- your intentions (their titles, notes and details);
- your prayer progress and history (prayed days, completed Rosaries and any Rosary in progress);
- your synced settings;
- your Rosary Guide sign-in account.

It then removes Rosary Guide's data from that device. This cannot be undone.

**If you no longer have the app**

Send a request through the [contact form](https://xult.ltd/support) from the email address of the Google or Apple account you signed in with, with the subject "Delete my Rosary Guide account". We will check that the account is yours, delete the same data listed above, and reply when it is done, normally within 30 days.

**Signing out is different**

Signing out does not delete your account. On iPhone, iPad and Android, signing out removes that account's intentions, prayer history and synced copies from the device; they stay saved in your account and return when you sign in again. To delete the account and its data, use **Delete account**.

**What is kept**

We keep nothing from a deleted account. Google may keep deleted data in its backups for a limited time, under its own deletion practices. If you wrote to us, we keep that correspondence as described in our [privacy policy](https://xult.ltd/privacy).

---

## Part 2 — Changes to the privacy policy (https://xult.ltd/privacy)

Apply these to the current policy (last updated 14 December 2026). Wording is final; keep the
rest of the policy as it is. Update the "Last updated" date to the day of publication.

**2.1 Opening paragraph — replace**
> publishes **Rosary Guide** at rosaryguide.app, and is the developer of the Rosary Guide application distributed through the Apple App Store

**with**
> publishes **Rosary Guide** at rosaryguide.app, and is the developer of the Rosary Guide application distributed through the Apple App Store and Google Play

**2.2 "You can continue as a guest…" sentence — replace** "or to use Rosary Guide on iOS" **with** "or to use the Rosary Guide app".

**2.3 "On-device application state" — replace the sentences from** "Rosary Guide keeps intentions and prayer history in app storage protected by iOS Data Protection…" **through** "…because it is restored from your account when you sign in again." **with:**

> On iPhone and iPad, Rosary Guide keeps intentions and prayer history in app storage protected by iOS Data Protection, which other apps cannot read. Guest data is included in the iCloud or computer backups you make of your device, so it can be restored to a new device. Data that belongs to a signed-in account, and the app's offline copy of synced data, is excluded from those backups because it is restored from your account when you sign in again. On Android, Rosary Guide keeps intentions and prayer history in the app's private storage, which Android encrypts and other apps cannot read, and excludes all of its data from Android backups and device-to-device transfer; after signing in again, your account's data is restored from your account.

(The following sentences, "Reminders, feast alerts, and quote notifications … stays on the device even if you later sign in.", stay unchanged.)

**2.4 Section heading "Rosary Guide iOS account and sync data" — rename to** "Rosary Guide account and sync data".

**2.5 In that section — replace** "if you sign in to Rosary Guide on iOS with Sign in with Apple or Sign in with Google" **with** "if you sign in to Rosary Guide with Sign in with Apple or Sign in with Google on iPhone or iPad, or with Sign in with Google on Android".

**2.6 In that section — replace the App Check sentence** "While you are signed in, Firebase App Check sends a device attestation token from Apple (App Attest, or DeviceCheck where App Attest is not available) with requests, so Google can confirm they come from the genuine app; it is used only for security and to prevent abuse." **with:**

> While you are signed in, Firebase App Check sends a device attestation token with requests, so Google can confirm they come from the genuine app: from Apple (App Attest, or DeviceCheck where App Attest is not available) on iPhone and iPad, and from Google Play Integrity on Android. It is used only for security and to prevent abuse.

**2.7 Section 7 (Retention), deletion paragraph — replace** "Finally the app removes everything Rosary Guide stored on your device, including intentions, prayer history, settings and saved copies for any account, caches, diagnostics, and its keychain items, keeping only your app icon choice and whether the app has chosen its default appearance." **with:**

> Finally the app removes everything Rosary Guide stored on your device, including intentions, prayer history, settings and synced copies for any account, caches and diagnostics (and, on iPhone and iPad, its keychain items), keeping only your app icon choice and, on iPhone and iPad, whether the app has chosen its default appearance.

**2.8 Section 7 (Retention), sign-out paragraph — keep as it is.** It already describes both platforms correctly:
> Sign out removes that account's intentions, prayer history, and synced copies from your device. They stay saved in your account and return when you sign in again. Guest data and display settings stay on the device. If changes made offline have not reached your account when you sign out, the app keeps them in its offline copy until you next sign in, so they are not lost.

**2.9 Section 7 — add after the sign-out paragraph:**

> You can also ask us to delete your account from the web: see [Delete your Rosary Guide account](https://rosaryguide.app/delete-account).

**2.10 Section 9 (Children) — replace** "On iOS you can continue as a guest without an account" **with** "In the app you can continue as a guest without an account".

---

Notes for Rosary Guide Web: link the deletion page from the rosaryguide.app footer and from
xult.ltd/privacy (2.9). The contact form link is https://xult.ltd/support (live). Play Console's
Data safety "Delete account URL" should be `https://rosaryguide.app/delete-account` once live.
