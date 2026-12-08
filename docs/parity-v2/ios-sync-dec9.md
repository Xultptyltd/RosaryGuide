# iOS sync — 9 Dec 2026

Source of truth: `origin/audit-sprint-native` at `1b97d1c`.

Commits after `72df010` (streaks on History), `37056a8` (first-Home notification prompt and 9:00 am reminder default; ancestor of `72df010`), and `7adfc44` (debug History-tab hook). Nothing after these markers lives only on a Liquid Glass preview branch; later commits on other `cursor/*` and `release/1.590-11` branches are older side work and are ignored.

Where later commits change the same surface, the latest state wins.

| Commit | Subject | User-facing? |
| --- | --- | --- |
| `7f1b9b7` | Add size-class layout and spacing tokens for screen templates. | No visual change on phone widths. Port as Android layout tokens and replace literals. |
| `26e619d` | Show the prayer streak on Home, not History. | Yes. Moves the streak off History onto the Home header. Superseded in presentation by the sheet commits below. |
| `b769eac` | Restyle the Home streak as a plain glyph and a streaks sheet. | Yes. Plain Marian-blue flame + current count, no capsule; opens a sheet. |
| `bf0c221` | Add See all history to the streaks sheet and give it more air. | Yes, intermediate. Later replaced by the underlined "View prayer history" link. |
| `d467b11` | Pin See all history and Done to the bottom of the streaks sheet. | Yes, intermediate. Later only Done stays pinned. |
| `e27ffd7` | Let the streaks sheet content scroll behind its bottom button bar. | Yes. Content scrolls behind the pinned Done bar. |
| `af3473c` | Lay out the streaks sheet like the Prayer rhythm reference. | Yes. Centred title, two cards, This week, history link, stats. |
| `a97ac97` | Rename the streaks sheet to Prayer streaks and share Profile's week row and section divider. | Yes. Title "Prayer streaks"; week row is the shared Profile "Your prayer" strip; curved section divider. |
| `ea4bdfe` | Tighten the streaks sheet divider spacing and divide the two stats. | Yes. 16 dp around the curved divider; hairline between week-run and days-this-year. Final sheet spacing. |
| `26019b1` | History calendar: outline completed Rosary days, grey outline for partial days. | Yes. Completed is a 2 dp Marian-blue outline with ink numeral; partial is a 2 dp grey outline. |
| `f902221` | Default fresh installs to Dark appearance. | Yes. Fresh install Dark; prior-use devices with no saved appearance stay System; no sync timestamp so a synced appearance wins. |
| `2d1307a` | Use the underlined ink text button for View prayer history. | Yes. Shared underlined ink text button, same as "Back to today". |
| `23c5353` | Firestore rules: allow `cpdv` as a rosaryConfig translation. | No. Shared Firestore rules — do not port or edit rules. |
| `0872b44` | Add the Catholic Public Domain Version as the default Bible translation. | Yes. CPDV default, picker order CPDV / Douay-Rheims / Latin Vulgate, verbatim CPDV excerpts. |
| `1b97d1c` | Bump to version 1.592 (14). | No. iOS marketing/build version only. |

## Listed by the iOS notes

- `7f1b9b7` tokens
- Streaks to Home: `b769eac`, `e27ffd7`, `af3473c`, `a97ac97`, `ea4bdfe` (final state wins)
- `26019b1` History markers
- `f902221` Dark default
- `0872b44` and `23c5353` CPDV

## Unlisted on audit-sprint-native after the markers

- `26e619d` — user-facing; first move of the streak to Home. Port as part of the final Home streak.
- `bf0c221` — user-facing intermediate; superseded (See all history → View prayer history).
- `d467b11` — user-facing intermediate; superseded (both buttons pinned → Done only).
- `2d1307a` — user-facing; underlined ink "View prayer history". Port with the final sheet.
- `1b97d1c` — not user-facing.

## Do not port

- `23c5353` Firestore rules.
- `7adfc44` is the marker, not a new user-facing change (debug screenshot hook).
