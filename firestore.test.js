const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write profiles", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      personaId: "jarvis",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner can create and partially update valid profile", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Aarav User",
      personaId: "jarvis",
      speechRate: 0.98,
      speechPitch: 0.92,
      autoSpeak: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).update({
      personaId: "friday",
      speechRate: 1.04,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Blocks invalid persona, shadow fields, future timestamps, and immutable createdAt edits", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 10000);

  await assertFails(
    db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      personaId: "unknown_bot",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(
    db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      personaId: "jarvis",
      isPremium: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(
    db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      personaId: "jarvis",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: past,
    })
  );

  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      personaId: "jarvis",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(
    db.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user access and collection listing are denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const past = new Date(Date.now() - 10000);
    await ctx.firestore().collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      personaId: "ultron",
      createdAt: past,
      updatedAt: past,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      personaId: "atlas",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection("users").get());
});
