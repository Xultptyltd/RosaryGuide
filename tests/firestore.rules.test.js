const fs = require("fs");
const path = require("path");
const rulesTesting = require("@firebase/rules-unit-testing");
const { initializeTestEnvironment } = rulesTesting;

// Every expectation is counted so the run reports how many checks passed.
let checks = 0;
const assertSucceeds = (promise) => rulesTesting.assertSucceeds(promise).then((result) => { checks += 1; return result; });
const assertFails = (promise) => rulesTesting.assertFails(promise).then((result) => { checks += 1; return result; });
const {
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  serverTimestamp,
  setDoc,
  updateDoc,
} = require("firebase/firestore");

const PROJECT_ID = "rosary-guide-rules-test";
const RULES = fs.readFileSync("firestore.rules", "utf8");
const VALID_ID = "11111111-1111-4111-8111-111111111111";

function validIntention(overrides = {}) {
  return {
    schemaVersion: 1,
    title: "For Mum",
    timesCarried: 0,
    isPinned: false,
    createdAt: new Date("2026-09-26T00:00:00Z"),
    category: "personal",
    accent: "skyBlue",
    suggestOn: ["glorious"],
    updatedAt: serverTimestamp(),
    ...overrides,
  };
}

function validPreferences(overrides = {}) {
  return {
    schemaVersion: 1,
    appearance: "dark",
    prayerLanguage: "english",
    rosaryLanguage: "english",
    textSize: "medium",
    includeSaintMichael: false,
    hideIntentionText: true,
    dailyReminderEnabled: true,
    dailyReminderMinutes: 19 * 60,
    feastAlertsEnabled: false,
    feastAlertMinutes: 8 * 60,
    appIcon: "blue",
    updatedAt: new Date(),
    ...overrides,
  };
}

function validSession(overrides = {}) {
  return {
    mysterySet: "joyful",
    stepIndex: 12,
    startedAt: new Date(),
    updatedAt: new Date(),
    includeSaintMichael: false,
    language: "bilingual",
    intentionId: VALID_ID,
    intentionTitle: "For Mum",
    ...overrides,
  };
}

function validProgress(overrides = {}) {
  return {
    schemaVersion: 1,
    completedDays: ["2026-10-03", "2026-10-04"],
    session: validSession(),
    sessionChangedAt: new Date(),
    updatedAt: new Date(),
    ...overrides,
  };
}

/** Replaces the fixture's `{ "__timestamp": true }` markers with the current time. */
function withTimestamps(value) {
  if (Array.isArray(value)) return value.map(withTimestamps);
  if (value && typeof value === "object") {
    if (value.__timestamp === true) return new Date();
    return Object.fromEntries(Object.entries(value).map(([key, item]) => [key, withTimestamps(item)]));
  }
  return value;
}

function withoutKey(object, key) {
  const copy = { ...object };
  delete copy[key];
  return copy;
}

async function main() {
  const testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: RULES,
      host: "127.0.0.1",
      port: 8080,
    },
  });

  try {
    const alice = testEnv.authenticatedContext("alice").firestore();
    const bob = testEnv.authenticatedContext("bob").firestore();
    const anon = testEnv.unauthenticatedContext().firestore();
    const aliceDoc = doc(alice, "users/alice/intentions", VALID_ID);
    const bobDocFromAlice = doc(alice, "users/bob/intentions", VALID_ID);

    await assertFails(getDoc(doc(anon, "users/alice/intentions", VALID_ID)));
    await assertSucceeds(setDoc(aliceDoc, validIntention()));
    await assertSucceeds(getDoc(aliceDoc));
    // updatedAt may be the client's edit time (offline conflicts resolve by it).
    await assertSucceeds(setDoc(aliceDoc, validIntention({ updatedAt: new Date("2026-10-01T00:00:00Z") })));
    await assertFails(setDoc(aliceDoc, validIntention({ updatedAt: "yesterday" })));
    // archivedAt: optional, a past (or near) timestamp; the app deletes it on unarchive.
    await assertSucceeds(setDoc(aliceDoc, validIntention({ archivedAt: new Date("2026-10-01T00:00:00Z") })));
    await assertFails(setDoc(aliceDoc, validIntention({ archivedAt: new Date(Date.now() + 3 * 24 * 3600 * 1000) })));
    await assertFails(setDoc(aliceDoc, validIntention({ archivedAt: true })));
    await assertSucceeds(setDoc(aliceDoc, validIntention()));
    await assertSucceeds(getDocs(collection(alice, "users/alice/intentions")));

    await assertFails(getDoc(doc(bob, "users/alice/intentions", VALID_ID)));
    await assertFails(getDocs(collection(bob, "users/alice/intentions")));
    await assertFails(setDoc(bobDocFromAlice, validIntention()));
    await assertFails(updateDoc(bobDocFromAlice, { title: "Stolen" }));
    await assertFails(deleteDoc(bobDocFromAlice));

    await assertFails(setDoc(doc(alice, "users/alice/intentions", "not-a-uuid"), validIntention()));
    await assertFails(setDoc(doc(alice, "users/alice/intentions", "22222222-2222-4222-8222-222222222222"), validIntention({ ownerUid: "alice" })));
    await assertFails(setDoc(doc(alice, "users/alice/intentions", "33333333-3333-4333-8333-333333333333"), validIntention({ title: "" })));
    await assertFails(setDoc(doc(alice, "users/alice/intentions", "44444444-4444-4444-8444-444444444444"), validIntention({ note: "x".repeat(2001) })));
    await assertFails(setDoc(doc(alice, "users/alice/intentions", "55555555-5555-4555-8555-555555555555"), validIntention({ timesCarried: -1 })));
    await assertFails(setDoc(doc(alice, "users/alice/intentions", "66666666-6666-4666-8666-666666666666"), validIntention({ category: "admin" })));
    await assertFails(setDoc(doc(alice, "users/alice/intentions", "77777777-7777-4777-8777-777777777777"), validIntention({ suggestOn: ["unknown"] })));
    // Preferences and progress
    const prefs = doc(alice, "users/alice/meta/preferences");
    const progress = doc(alice, "users/alice/meta/progress");
    const farFuture = new Date(Date.now() + 3 * 24 * 60 * 60 * 1000);

    await assertFails(getDoc(doc(anon, "users/alice/meta/preferences")));
    await assertSucceeds(getDoc(prefs));
    await assertSucceeds(setDoc(prefs, validPreferences()));
    await assertSucceeds(setDoc(prefs, validPreferences({ appIcon: "white", dailyReminderMinutes: 0 })));
    await assertSucceeds(getDoc(prefs));
    await assertFails(getDoc(doc(bob, "users/alice/meta/preferences")));
    await assertFails(setDoc(doc(bob, "users/alice/meta/preferences"), validPreferences()));
    await assertFails(deleteDoc(doc(bob, "users/alice/meta/preferences")));
    await assertFails(setDoc(prefs, validPreferences({ isAdmin: true })));
    await assertFails(setDoc(prefs, withoutKey(validPreferences(), "appIcon")));
    await assertFails(setDoc(prefs, validPreferences({ appearance: "neon" })));
    await assertFails(setDoc(prefs, validPreferences({ dailyReminderMinutes: 1440 })));
    await assertFails(setDoc(prefs, validPreferences({ dailyReminderMinutes: "19:00" })));
    await assertSucceeds(setDoc(prefs, validPreferences({ feastAlertMinutes: 0 })));
    await assertSucceeds(setDoc(prefs, validPreferences({ feastAlertMinutes: 1439 })));
    await assertFails(setDoc(prefs, validPreferences({ feastAlertMinutes: 1440 })));
    await assertFails(setDoc(prefs, validPreferences({ feastAlertMinutes: -1 })));
    await assertFails(setDoc(prefs, validPreferences({ feastAlertMinutes: "08:00" })));
    await assertFails(setDoc(prefs, withoutKey(validPreferences(), "feastAlertMinutes")));
    await assertFails(setDoc(prefs, validPreferences({ hideIntentionText: "yes" })));
    await assertFails(setDoc(prefs, validPreferences({ updatedAt: farFuture })));
    await assertFails(setDoc(prefs, validPreferences({ schemaVersion: 2 })));
    // Per-field change times (optional)
    await assertSucceeds(setDoc(prefs, validPreferences({ fieldUpdatedAt: { textSize: new Date(), rosaryConfig: new Date(0) } })));
    await assertSucceeds(setDoc(prefs, validPreferences({ fieldUpdatedAt: {} })));
    await assertFails(setDoc(prefs, validPreferences({ fieldUpdatedAt: { isAdmin: new Date() } })));
    await assertFails(setDoc(prefs, validPreferences({ fieldUpdatedAt: { textSize: "today" } })));
    await assertFails(setDoc(prefs, validPreferences({ fieldUpdatedAt: { textSize: farFuture } })));
    await assertFails(setDoc(prefs, validPreferences({ fieldUpdatedAt: [new Date()] })));
    await assertFails(setDoc(doc(alice, "users/alice/meta/other"), validPreferences()));
    await assertFails(getDoc(doc(alice, "users/alice/meta/other")));
    await assertFails(getDocs(collection(alice, "users/alice/meta")));

    await assertSucceeds(setDoc(progress, validProgress()));
    await assertSucceeds(setDoc(progress, validProgress({ completedDays: [], historyResetAt: new Date() })));
    await assertSucceeds(setDoc(progress, withoutKey(validProgress(), "session")));
    await assertSucceeds(setDoc(progress, validProgress({ session: withoutKey(withoutKey(validSession(), "intentionId"), "intentionTitle") })));
    await assertSucceeds(setDoc(progress, validProgress({ sessionChangedAt: new Date(0) })));
    await assertFails(setDoc(doc(bob, "users/alice/meta/progress"), validProgress()));
    await assertFails(setDoc(progress, validProgress({ completedDays: ["2026-10-04", "x".repeat(500)] })));
    await assertFails(setDoc(progress, validProgress({ completedDays: ["2026-10-04", 5] })));
    await assertFails(setDoc(progress, validProgress({ completedDays: Array.from({ length: 401 }, () => "2026-01-01") })));
    await assertFails(setDoc(progress, validProgress({ completedDays: "2026-10-04" })));
    await assertFails(setDoc(progress, validProgress({ streak: 4 })));
    await assertFails(setDoc(progress, validProgress({ session: validSession({ stepIndex: 501 }) })));
    await assertFails(setDoc(progress, validProgress({ session: validSession({ mysterySet: "other" }) })));
    await assertFails(setDoc(progress, validProgress({ session: validSession({ intentionId: "nope" }) })));
    await assertFails(setDoc(progress, validProgress({ session: validSession({ intentionTitle: "x".repeat(161) }) })));
    const ids = ["11111111-1111-4111-8111-111111111111", "22222222-2222-4222-8222-222222222222", "33333333-3333-4333-8333-333333333333", "44444444-4444-4444-8444-444444444444"];
    await assertSucceeds(setDoc(progress, validProgress({ session: validSession({ intentionIds: ids, intentionTitles: ["A", "B", "C", "D"] }) })));
    await assertSucceeds(setDoc(progress, validProgress({ session: validSession({ intentionIds: [], intentionTitles: [] }) })));
    await assertFails(setDoc(progress, validProgress({ session: validSession({ intentionIds: [...ids, ids[0]] }) })));
    await assertFails(setDoc(progress, validProgress({ session: validSession({ intentionIds: ["nope"] }) })));
    await assertFails(setDoc(progress, validProgress({ session: validSession({ intentionIds: "11111111-1111-4111-8111-111111111111" }) })));
    await assertFails(setDoc(progress, validProgress({ session: validSession({ intentionTitles: ["x".repeat(161)] }) })));
    await assertFails(setDoc(progress, validProgress({ session: validSession({ intentionTitles: ["A", 2] }) })));
    await assertFails(setDoc(progress, validProgress({ session: validSession({ extra: 1 }) })));
    const sessionConfig = { translation: "vulgate", fatimaPrayer: true, oSacrament: false, closingPrayers: true, memorare: false, saintMichael: true, intentionsStep: true };
    await assertSucceeds(setDoc(progress, validProgress({ session: validSession({ intentionIds: ids, intentionTitles: ["A", "B", "C", "D"], rosaryConfig: sessionConfig }) })));
    await assertSucceeds(setDoc(progress, validProgress({ session: validSession({ rosaryConfig: {} }) })));
    await assertFails(setDoc(progress, validProgress({ session: validSession({ rosaryConfig: { ...sessionConfig, translation: "kjv" } }) })));
    // Catholic Public Domain Version, plus the older tokens, stay valid; unknown ones do not.
    for (const translation of ["cpdv", "douayRheims", "vulgate", "rsv2ce"]) {
      await assertSucceeds(setDoc(progress, validProgress({ session: validSession({ rosaryConfig: { ...sessionConfig, translation } }) })));
      await assertSucceeds(setDoc(prefs, validPreferences({ rosaryConfig: { ...sessionConfig, translation } })));
    }
    await assertFails(setDoc(prefs, validPreferences({ rosaryConfig: { ...sessionConfig, translation: "CPDV" } })));
    await assertFails(setDoc(prefs, validPreferences({ rosaryConfig: { ...sessionConfig, translation: "kjv" } })));
    await assertFails(setDoc(progress, validProgress({ session: validSession({ rosaryConfig: { ...sessionConfig, memorare: "yes" } }) })));
    await assertSucceeds(setDoc(progress, validProgress({ session: validSession({ rosaryConfig: { ...sessionConfig, showBeads: false } }) })));
    await assertFails(setDoc(progress, validProgress({ session: validSession({ rosaryConfig: { ...sessionConfig, showBeads: "no" } }) })));
    await assertFails(setDoc(progress, validProgress({ session: validSession({ rosaryConfig: { ...sessionConfig, isAdmin: true } }) })));
    await assertFails(setDoc(progress, validProgress({ session: validSession({ rosaryConfig: "default" }) })));
    // The exact payload the app writes (RosaryGuideTests SessionSyncPayloadTests checks it matches).
    const appPayload = withTimestamps(JSON.parse(fs.readFileSync(path.join(__dirname, "fixtures/app-progress-payload.json"), "utf8")));
    await assertSucceeds(setDoc(progress, appPayload));
    await assertSucceeds(setDoc(progress, { ...appPayload, rosaries: { [VALID_ID]: { mysterySet: "sorrowful", startedAt: new Date(), completedAt: new Date(), duration: 1200, intentionTitles: ["For Mum"] } } }));
    const rosary = { mysterySet: "joyful", startedAt: new Date(), completedAt: new Date(), duration: 1200, intentionTitles: ["For Mum"] };
    await assertSucceeds(setDoc(progress, validProgress({ rosaries: { [VALID_ID]: rosary } })));
    await assertSucceeds(setDoc(progress, validProgress({ rosaries: {} })));
    await assertFails(setDoc(progress, validProgress({ rosaries: [rosary] })));
    await assertFails(setDoc(progress, validProgress({ rosaries: Object.fromEntries(Array.from({ length: 1501 }, (_, i) => [`r${i}`, 1])) })));
    await assertFails(setDoc(progress, validProgress({ updatedAt: farFuture })));
    await assertFails(setDoc(progress, withoutKey(validProgress(), "sessionChangedAt")));

    await assertFails(deleteDoc(doc(alice, "users/alice/meta/other")));
    await assertSucceeds(deleteDoc(prefs));
    await assertSucceeds(deleteDoc(progress));

    // Carried-count fields (iOS and Android write these): optional, typed and bounded.
    await assertSucceeds(setDoc(aliceDoc, validIntention()));
    await assertSucceeds(setDoc(aliceDoc, validIntention({ carryBase: 3, carryCounts: { deviceA: 2, deviceB: 5 } })));
    await assertSucceeds(setDoc(aliceDoc, validIntention({ carryBase: 0, carryCounts: {} })));
    await assertFails(setDoc(aliceDoc, validIntention({ carryBase: -1 })));
    await assertFails(setDoc(aliceDoc, validIntention({ carryBase: 100001 })));
    await assertFails(setDoc(aliceDoc, validIntention({ carryBase: "3" })));
    await assertFails(setDoc(aliceDoc, validIntention({ carryCounts: [1, 2] })));
    await assertFails(setDoc(aliceDoc, validIntention({ carryCounts: Object.fromEntries(Array.from({ length: 1025 }, (_, i) => [`d${i}`, 1])) })));
    // Times from a clock far ahead would win every later merge, so they are refused.
    const threeDays = new Date(Date.now() + 3 * 24 * 3600 * 1000);
    const inAnHour = new Date(Date.now() + 3600 * 1000);
    await assertSucceeds(setDoc(aliceDoc, validIntention({ updatedAt: inAnHour, createdAt: inAnHour, lastCarriedAt: inAnHour })));
    await assertFails(setDoc(aliceDoc, validIntention({ updatedAt: threeDays })));
    await assertFails(setDoc(aliceDoc, validIntention({ createdAt: threeDays })));
    await assertFails(setDoc(aliceDoc, validIntention({ lastCarriedAt: threeDays })));
    await assertFails(setDoc(aliceDoc, validIntention({ lastCarriedAt: "today" })));
    await assertSucceeds(setDoc(aliceDoc, validIntention({ expiresAt: threeDays })));

    // Cross-account access: another signed-in user can never read, list, write or delete
    // anything under someone else's uid, even with a valid payload.
    await assertSucceeds(setDoc(prefs, validPreferences()));
    await assertSucceeds(setDoc(progress, validProgress()));
    for (const reader of [bob, anon]) {
      await assertFails(getDoc(doc(reader, "users/alice/intentions", VALID_ID)));
      await assertFails(getDocs(collection(reader, "users/alice/intentions")));
      await assertFails(getDoc(doc(reader, "users/alice/meta/preferences")));
      await assertFails(getDoc(doc(reader, "users/alice/meta/progress")));
      await assertFails(getDocs(collection(reader, "users/alice/meta")));
      await assertFails(setDoc(doc(reader, "users/alice/intentions", VALID_ID), validIntention()));
      await assertFails(updateDoc(doc(reader, "users/alice/intentions", VALID_ID), { title: "Changed" }));
      await assertFails(deleteDoc(doc(reader, "users/alice/intentions", VALID_ID)));
      await assertFails(setDoc(doc(reader, "users/alice/meta/progress"), validProgress()));
      await assertFails(deleteDoc(doc(reader, "users/alice/meta/progress")));
      await assertFails(deleteDoc(doc(reader, "users/alice/meta/preferences")));
    }
    // A signed-out client cannot write under any uid, including an empty one.
    await assertFails(setDoc(doc(anon, "users/anon/intentions", VALID_ID), validIntention()));
    // Bob's own data works, and Alice cannot reach it.
    const bobOwn = doc(bob, "users/bob/intentions", VALID_ID);
    await assertSucceeds(setDoc(bobOwn, validIntention({ title: "Bob's" })));
    await assertFails(getDoc(doc(alice, "users/bob/intentions", VALID_ID)));
    await assertFails(getDocs(collection(alice, "users/bob/intentions")));
    // A collection-group query across all users is refused.
    const { collectionGroup, query } = require("firebase/firestore");
    await assertFails(getDocs(query(collectionGroup(alice, "intentions"))));
    await assertFails(getDocs(query(collectionGroup(bob, "meta"))));

    // Nothing outside the two per-user paths is readable or writable by anyone.
    for (const client of [alice, bob, anon]) {
      await assertFails(getDoc(doc(client, "users/alice")));
      await assertFails(setDoc(doc(client, "users/alice"), { name: "x" }));
      await assertFails(getDocs(collection(client, "users")));
      await assertFails(getDoc(doc(client, "public/config")));
      await assertFails(setDoc(doc(client, "public/config"), { open: true }));
      await assertFails(getDoc(doc(client, "users/alice/other/doc")));
      await assertFails(setDoc(doc(client, "users/alice/other/doc"), { a: 1 }));
      await assertFails(getDoc(doc(client, "users/alice/intentions", VALID_ID, "sub/doc")));
    }

    // Account deletion from the app: the owner can delete every document it keeps.
    await assertSucceeds(deleteDoc(bobOwn));
    await assertSucceeds(deleteDoc(prefs));
    await assertSucceeds(deleteDoc(progress));
    await assertSucceeds(deleteDoc(aliceDoc));
    await assertSucceeds(getDoc(aliceDoc));
    console.log(`All Firestore rules tests passed (${checks} checks).`);
  } finally {
    await testEnv.cleanup();
  }
}

main().catch((error) => {
  console.error(error);
  process.exit(1);
});
