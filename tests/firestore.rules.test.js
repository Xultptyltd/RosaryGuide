const fs = require("fs");
const path = require("path");
const {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} = require("@firebase/rules-unit-testing");
const {
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  serverTimestamp,
  runTransaction,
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

    // Deny anonymous and other-account access for every supported private path,
    // including list queries and mutation attempts, not just single-document reads.
    for (const outsider of [anon, bob]) {
      for (const path of ["meta/preferences", "meta/progress", `intentions/${VALID_ID}`]) {
        const target = doc(outsider, `users/alice/${path}`);
        await assertFails(getDoc(target));
        await assertFails(setDoc(target, path.startsWith("intentions/") ? validIntention() : path.endsWith("preferences") ? validPreferences() : validProgress()));
        await assertFails(updateDoc(target, { updatedAt: new Date() }));
        await assertFails(deleteDoc(target));
      }
      await assertFails(getDocs(collection(outsider, "users/alice/meta")));
      await assertFails(getDocs(collection(outsider, "users/alice/intentions")));
    }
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

    await assertSucceeds(deleteDoc(aliceDoc));
    await assertSucceeds(setDoc(aliceDoc, validIntention({carryBase: 10, carryCounts: {[VALID_ID]: 1}, timesCarried: 11})));
    await assertFails(setDoc(aliceDoc, validIntention({carryBase: -1})));
    await assertFails(setDoc(aliceDoc, validIntention({carryBase: "10"})));
    await assertFails(setDoc(aliceDoc, validIntention({carryCounts: []})));
    await assertFails(setDoc(aliceDoc, validIntention({carryCounts: Object.fromEntries(Array.from({length: 1025}, (_, i) => [`d${i}`, 1]))})));
    await assertSucceeds(setDoc(aliceDoc, validIntention({carryBase: 10, carryCounts: {}, timesCarried: 10})));
    async function addOfflineComponent(device) {
      await runTransaction(alice, async tx => {
        const current = (await tx.get(aliceDoc)).data();
        const carryCounts = {...current.carryCounts, [device]: Math.max(current.carryCounts[device] || 0, 1)};
        tx.set(aliceDoc, {...current, carryCounts, timesCarried: current.carryBase + Object.values(carryCounts).reduce((a, b) => a + b, 0)});
      });
    }
    await Promise.all([addOfflineComponent(VALID_ID), addOfflineComponent("22222222-2222-4222-8222-222222222222")]);
    await addOfflineComponent(VALID_ID);
    if ((await getDoc(aliceDoc)).data().timesCarried !== 12) throw new Error("Concurrent offering counts were lost or duplicated");
    console.log("All Firestore rules tests passed.");
  } finally {
    await testEnv.cleanup();
  }
}

main().catch((error) => {
  console.error(error);
  process.exit(1);
});
