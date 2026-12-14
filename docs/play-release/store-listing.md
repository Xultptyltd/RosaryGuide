# Store listing (draft) — Rosary Guide for Android

Source copy: the live iOS App Store listing (id6814299309, version 1.592, read 14 Dec 2026) and
rosaryguide.app. Changes for Android are marked in the notes at the end. Paste into
Play Console > Grow users > Store presence > Main store listing.

| Field | Value | Limit |
|---|---|---|
| App name | `Rosary Guide` | 12 / 30 |
| Short description | `Today’s mysteries, already chosen. Pray the Rosary bead by bead.` | 64 / 80 |
| App category | Lifestyle (iOS uses Lifestyle, with Reference second) | |
| Tags (pick up to 5) | Religion & spirituality, Prayer, Lifestyle (choose the closest offered) | |
| Contact email | Shasa to choose (support address shown publicly on Play) | required |
| Website | `https://rosaryguide.app/` | |
| Privacy policy | `https://xult.ltd/privacy` (see privacy-and-deletion.md: needs Android wording) | required |

## Full description (2,480 / 4,000 characters)

```
Rosary Guide leads you through the Holy Rosary, one bead at a time. Today's mysteries are already chosen, the prayers are those of the Church, and the app keeps your place.

Open the app and the day's mysteries are ready, following the traditional weekday pattern. When a feast suggests a different set, Rosary Guide offers it, and you can always choose another.

Each decade begins with the mystery, a short passage of Scripture, its fruit and a sculpted image to rest your eyes on. Then the prayers follow in order, with a bead map that shows where you are. Pray in English, in Latin, or with both side by side.

Bring your intentions to prayer. Keep the people, needs and hopes you want to remember, offer a Rosary for them, and see the Holy Father's intention for the month.

When you finish, a short word from the saints closes your prayer.

Everything is free. There are no ads and no purchases. You can use the whole app without an account. If you like, sign in with Google to back up your intentions, prayer history and settings and keep them in step across your devices, including the Rosary Guide app for iPhone and iPad.

What's inside

- Today's mysteries, following the traditional weekday pattern
- A bead-by-bead guide through the opening prayers, five decades and closing prayers
- Scripture, a fruit and a sculpted image for each of the twenty mysteries
- English, Latin, or both side by side
- Scripture in the Catholic Public Domain Version, the Douay-Rheims or the Latin Vulgate
- Your own Rosary: add or leave out the Fatima prayer, O Sacrament most holy, the closing prayers, the Memorare and the Prayer to Saint Michael
- Intentions for yourself, for someone else, or for the Church and the world, offered one at a time or several together
- The Holy Father's monthly prayer intention
- A feast calendar with Marian and liturgical feasts, their Scripture, traditions and suggested mysteries
- An introduction to the Rosary, a library of prayers with their history, the Fifteen Promises and answers to common questions
- Prayer streaks, prayer history and gentle milestones
- Daily reminders, feast-day alerts and a weekly Sunday quote, if you want them
- Day and night appearance and a choice of app icons

Your prayer stays yours. Rosary Guide does not track you and shows no advertising. Without an account, your data stays on this device. With an account, it is stored for you alone, and you can delete the account and its data from Settings at any time.
```

## Graphics

| Asset | File | Spec check |
|---|---|---|
| App icon 512×512 | Export from `app/src/main/res/mipmap-*` source art (blue icon) — Shasa/designer to supply the 512 px PNG used for iOS | 512×512, 32-bit PNG |
| Feature graphic | `graphics/feature-graphic-1024x500.png` | 1024×500, RGB PNG, no alpha |
| Phone screenshots (6) | `graphics/screenshots/01-today.png` … `06-night.png` | 1440×2560 (9:16), RGB PNG |

Screenshots are built from the Robolectric harness renders (`/workspace/parity-refs/android/`)
by `graphics/make_graphics.py`; rerun it after UI changes. Captions:

1. Today’s mysteries — Already chosen for each day
2. Bead by bead — The prayers in order, your place kept
3. Rest on each mystery — Scripture, its fruit and a sculpted image
4. Feasts of the year — Marian and liturgical feasts
5. A word from the saints — To close your prayer
6. Day and night — A calm screen for evening prayer

They are harness renders, not device captures (the box emulator cannot run). Before
production, Shasa may want to replace them with real-device captures from the internal test.

## Android-specific changes from the iOS copy

- "sign in with Apple or Google" → "sign in with Google" (Android offers Google only), plus a
  note that the account syncs with the iPhone/iPad app.
- "World English Bible (Catholic Edition)" → "Catholic Public Domain Version" (the Android
  default; also what iOS 1.592's release notes say. The iOS description still names WEB — worth fixing there too).
- "adjustable text size" removed: Android has no text-size control yet.
- "up to four together" → "several together" (Android's limit is in code, not checked against iOS UI wording).
- Added streaks, the Fifteen Promises and the weekly Sunday quote (in iOS 1.592's release notes and on Android).
- No price or "free" text in graphics (Play metadata policy); "Everything is free" stays in the description as on iOS.
