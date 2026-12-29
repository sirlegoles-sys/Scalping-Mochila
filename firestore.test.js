const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_trader_01";
const BOB_UID = "bob_trader_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, ts) {
  return {
    userId: uid,
    displayName: "Juan Kamilo",
    email: "juan@example.com",
    themeStyle: "OBSIDIANA_PRO",
    riskBaseUsd: 10.0,
    alertsPaused: false,
    viableOnlyNotifications: true,
    scanIntervalSeconds: 30,
    aiServiceEnabled: true,
    disclaimerAccepted: true,
    enabledWindows: ["NUEVA_YORK", "LONDRES", "TOKIO"],
    favoriteSymbols: ["BTC/USD", "EUR/USD", "NVDA"],
    countryCode: "CO",
    languageCode: "es",
    timezoneId: "America/Bogota",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validJournalPayload(uid, ts) {
  return {
    userId: uid,
    symbol: "BTC/USD",
    direction: "ALZA",
    strategyTag: "INT-09 Pivotes",
    notes: "Entrada confirmada sobre PP con cruce EMA 9/20.",
    netPnlUsd: 4.5,
    createdAt: ts,
    updatedAt: ts,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write profiles or journal notes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, ts))
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("journal_notes")
      .get()
  );
});

test("Authenticated owner can create, read, partial-update, and delete own profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created))
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update mirroring Kotlin UserCloudRepository.updatePreferences
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themeStyle: "NOCHE_SUAVE",
      aiServiceEnabled: false,
      countryCode: "MX",
      languageCode: "en",
      timezoneId: "America/Mexico_City",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Listing /users collection is always forbidden (PII isolation)
  await assertFails(aliceDb.collection("users").get());

  // Owner can delete own profile (Play Store account deletion)
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).delete());
});

test("Profile security guards reject ghost fields, invalid theme, future timestamp, and immutable edits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Ghost field / role escalation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...validProfilePayload(ALICE_UID, created),
      isAdmin: true,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfilePayload(ALICE_UID, new Date(Date.now() + 60000)))
  );

  // Valid create first
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created))
  );

  // Immutable createdAt change rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid theme enum rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themeStyle: "HACKED_THEME",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid language/country enum rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      languageCode: "xx",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      countryCode: "ZZ",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation blocks Bob from reading, updating, or deleting Alice profile and notes", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created));
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("journal_notes")
      .doc("note_01")
      .set(validJournalPayload(ALICE_UID, created));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).delete());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("journal_notes").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("journal_notes").doc("note_01").delete()
  );
});

test("Owner can list, create, update, and delete own journal_notes subcollection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Empty list query succeeds without undefined property errors
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("journal_notes").get()
  );

  // Create note matching Kotlin payload (no "id" field)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("journal_notes")
      .doc("note_01")
      .set(validJournalPayload(ALICE_UID, created))
  );

  // Reject extra @DocumentId "id" key
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("journal_notes")
      .doc("note_02")
      .set({
        id: "note_02",
        ...validJournalPayload(ALICE_UID, created),
      })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("journal_notes")
      .doc("note_01")
      .update({
        notes: "Cerrado en objetivo R1.",
        netPnlUsd: 7.25,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // List & delete succeed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("journal_notes").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("journal_notes").doc("note_01").delete()
  );
});
