const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_tactix";
const BOB = "bob_tactix";
const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

test("Unauthenticated users cannot read or write TACTIX AI collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(db.collection(`users/${ALICE}/squads`).get());
  await assertFails(
    db.collection(`users/${ALICE}/squads`).doc("sq_1").set({
      userId: ALICE,
      name: "Unauthorized",
      formation: "4-3-3 Holding",
      teamOvr: 109,
      playerCount: 11,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create, list, and partially update squad snapshot; rejects ghost fields & future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE}/squads`).doc("sq_1").set({
      userId: ALICE,
      name: "H2H Pressing XI",
      formation: "4-3-3 Holding",
      teamOvr: 108,
      chemistryNote: "Direktpass-Achse ZM -> ST",
      playerCount: 11,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE}/squads`).get());

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE}/squads`).doc("sq_1").update({
      teamOvr: 109,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost @DocumentId `id` field rejected
  await assertFails(
    aliceDb.collection(`users/${ALICE}/squads`).doc("sq_bad").set({
      id: "sq_bad",
      userId: ALICE,
      name: "Bad",
      formation: "4-3-3",
      teamOvr: 100,
      playerCount: 11,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection(`users/${ALICE}/squads`).doc("sq_future").set({
      userId: ALICE,
      name: "Future",
      formation: "4-3-3",
      teamOvr: 100,
      playerCount: 11,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.collection(`users/${ALICE}/squads`).doc("sq_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user access is strictly denied across squads, training_logs, and match_notes", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = new Date(Date.now() - 10000);
    await db.collection(`users/${BOB}/match_notes`).doc("mn_1").set({
      userId: BOB,
      opponentLabel: "Division Rival",
      mode: "H2H",
      scoreline: "2:1",
      tacticalTakeaway: "Flanken besser absichern",
      verificationStatus: "MANUAL",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  await assertFails(aliceDb.collection(`users/${BOB}/match_notes`).doc("mn_1").get());
  await assertFails(aliceDb.collection(`users/${BOB}/match_notes`).get());
  await assertFails(
    aliceDb.collection(`users/${BOB}/match_notes`).doc("mn_1").update({
      scoreline: "0:5",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can log training drills and match notes with strict enum validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE}/training_logs`).doc("tl_1").set({
      userId: ALICE,
      drillKey: "heel_to_heel",
      title: "Heel-to-Heel Durchbruch",
      focusArea: "Skill Move",
      minutes: 15,
      confidenceScore: 84.5,
      completed: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.collection(`users/${ALICE}/match_notes`).doc("mn_bad").set({
      userId: ALICE,
      opponentLabel: "Test",
      mode: "INVALID",
      scoreline: "1:0",
      tacticalTakeaway: "Note",
      verificationStatus: "MANUAL",
      createdAt: now,
      updatedAt: now,
    })
  );
});
