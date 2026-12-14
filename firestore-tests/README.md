# Android Firestore write replay

`deployed.firestore.rules` is a verbatim copy of `firestore.rules` from
Xultptyltd/RosaryGuide `audit-sprint-native` (last changed in 7a75807, 14 Dec 2026, sha256
`e44211613b02b193f380105dc6cfce7a4c839c60ca1ff73e5adf0539a5ddbaed`). It is a **test fixture**:
the rules are owned and deployed from the iOS repo. Never deploy from this folder (there is no
`firebase.json` here on purpose; the emulator uses `firebase.emulator.json`).

```bash
# 1. Generate the payloads with the app's own code
./gradlew :core:data:testDebugUnitTest --tests '*FirestoreWriteFixturesTest'
# 2. Replay them in the Firestore emulator (needs Java 11+ and Node 18+)
cd firestore-tests && npm ci && npm test
```

If the iOS rules change, copy the new file over `deployed.firestore.rules` and rerun.
