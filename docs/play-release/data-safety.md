# Data safety form (draft answers)

Matches the iOS privacy manifest (`RosaryGuide/PrivacyInfo.xcprivacy`, commit 056ed15:
User ID, Other user content, Sensitive info, Email, Name, Device ID; all linked to the user,
none used for tracking, app functionality only) and xult.ltd/privacy (14 Dec 2026).
Play Console > Policy > App content > Data safety.

## Overview questions

| Question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | **Yes** |
| Is all of the user data collected by your app encrypted in transit? | **Yes** (HTTPS/TLS only; `cleartextTrafficPermitted=false`) |
| Which account creation methods does your app support? | **OAuth** (Sign in with Google). Accounts are optional; the app works fully as a guest. |
| Do you provide a way for users to request that their data is deleted? | **Yes**: in-app (Profile > Settings > Delete account) and the web URL in privacy-and-deletion.md |
| Delete account URL | `https://rosaryguide.app/delete-account` (**not live yet**: draft in privacy-and-deletion.md) |
| Has your app been independently validated against a global security standard (MASA)? | No |

## Data types

"Collected" = sent off the device (to Firebase/Google Cloud, which Play treats as a service
provider, so **nothing is "shared"**). Every type below is collected **only when the user signs
in**, so mark each as **optional** ("users can choose whether this data is collected").
Processing is never ephemeral (it is stored in Firestore/Auth while the account exists).

| Play category > type | Collected | Shared | Optional | Purposes | What it is |
|---|---|---|---|---|---|
| Personal info > **Name** | Yes | No | Yes | Account management | Google sign-in gives Firebase Auth the Google profile name. The app does not display or use it. |
| Personal info > **Email address** | Yes | No | Yes | Account management | Google account email held by Firebase Auth. Not used by the app. |
| Personal info > **User IDs** | Yes | No | Yes | App functionality, Account management | Firebase Auth UID; the Firestore path `/users/{uid}`. |
| Personal info > **Political or religious beliefs** | Yes | No | Yes | App functionality | Intentions and prayer history can reveal religious belief (sensitive information, collected with consent at sign-in, as in the privacy policy). |
| App activity > **Other user-generated content** | Yes | No | Yes | App functionality | Intention titles and notes, the in-progress Rosary and completed Rosaries (prayed days), synced settings. |
| Device or other IDs > **Device or other IDs** | Yes | No | Yes* | Fraud prevention, security, and compliance | Firebase App Check sends a Play Integrity token with requests while signed in, so Firebase can confirm the genuine app. |

\* App Check tokens accompany Firebase requests, which only happen when signed in.

**Not collected:** location (precise or approximate), contacts, photos/videos, audio, files,
calendar, health, financial info, messages, web browsing, app interactions/analytics,
crash logs, diagnostics, performance data, installed apps. There is no analytics, Crashlytics,
advertising or tracking SDK in the build (Firebase Auth, Firestore and App Check only).

### Decisions (Shasa, 14 Dec 2026)

- **IP address: "Approximate location" stays UNTICKED.** Firebase Auth processes IP addresses for
  abuse prevention. Google's guidance treats IP addresses as needing disclosure only when used
  to estimate location; Rosary Guide does not use them for that.

### Other notes

- **Prayer history** fits Play's "Other user-generated content" best; the "App interactions" type
  is meant for analytics-style usage counts, which the app does not collect.
- If App Check is ever removed from the Android build, untick Device or other IDs.
- **Sign-out (Android now matches iOS 5b1ea84):** signing out removes that account's intentions,
  prayer history and synced copies from the device; the account's cloud copy stays until the
  account is deleted. This does not change any answer: data is still "collected" while signed in,
  and deletion is still offered in the app and on the web.

## Security practices section (what the listing will show)

- Data is encrypted in transit.
- You can request that data be deleted.
- No data shared with third parties.
- Optional: "Committed to follow the Play Families Policy" — **No** (not a Families app).
