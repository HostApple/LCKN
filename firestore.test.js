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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function validChallengePayload(uid, offsetMs = 5000) {
  const ts = new Date(Date.now() - offsetMs);
  return {
    userId: uid,
    durationDays: 16,
    dailyGoalHours: 7.0,
    startEpochDay: 20800,
    verdictDismissed: false,
    reminderEnabled: false,
    reminderHour: 20,
    reminderMinute: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user: cannot read or write challenges, subjects, or studyLogs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/challenges`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/subjects`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/studyLogs`).get());
  await assertFails(
    unauthDb
      .collection(`users/${ALICE_UID}/challenges`)
      .doc("active")
      .set(validChallengePayload(ALICE_UID))
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's collections", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db
      .collection(`users/${ALICE_UID}/challenges`)
      .doc("active")
      .set(validChallengePayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/challenges`).get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/challenges`).doc("active").get()
  );
  await assertFails(
    bobDb
      .collection(`users/${ALICE_UID}/challenges`)
      .doc("active")
      .update({ durationDays: 1, updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    bobDb
      .collection(`users/${ALICE_UID}/subjects`)
      .doc("sub_1")
      .set({
        userId: BOB_UID,
        name: "Hijack",
        createdAt: new Date(Date.now() - 1000),
        updatedAt: new Date(Date.now() - 1000),
      })
  );
});

test("Authenticated owner: valid Challenge create, partial updates, and rejection of shadow/invalid fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const challengeRef = aliceDb
    .collection(`users/${ALICE_UID}/challenges`)
    .doc("active");

  await assertSucceeds(challengeRef.set(validChallengePayload(ALICE_UID)));

  // Action 1: update challenge parameters
  await assertSucceeds(
    challengeRef.update({
      durationDays: 21,
      dailyGoalHours: 6.5,
      startEpochDay: 20801,
      verdictDismissed: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Action 2: dismiss verdict
  await assertSucceeds(
    challengeRef.update({
      verdictDismissed: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Action 3: update reminder preferences
  await assertSucceeds(
    challengeRef.update({
      reminderEnabled: true,
      reminderHour: 21,
      reminderMinute: 30,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/challenges`)
      .doc("ghost")
      .set({
        ...validChallengePayload(ALICE_UID),
        isAdmin: true,
      })
  );

  // Reject immutable createdAt overwrite
  await assertFails(
    challengeRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject out-of-range durationDays or future timestamp
  await assertFails(
    challengeRef.update({
      durationDays: 0,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    challengeRef.update({
      verdictDismissed: false,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Authenticated owner: valid Subject & StudyLog CRUD and relational challenge check", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // StudyLog cannot be created before parent challenge exists
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/studyLogs`).doc("log_1").set({
      userId: ALICE_UID,
      challengeId: "active",
      subjectId: "general",
      subjectName: "GENERAL",
      epochDay: 20800,
      hours: 3.5,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Create challenge & subject
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/challenges`)
      .doc("active")
      .set(validChallengePayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/subjects`).doc("dsa").set({
      userId: ALICE_UID,
      name: "ALGORITHMS",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Create valid study log (both float and integer hours satisfy `is number`)
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/studyLogs`).doc("log_1").set({
      userId: ALICE_UID,
      challengeId: "active",
      subjectId: "dsa",
      subjectName: "ALGORITHMS",
      epochDay: 20800,
      hours: 3.5,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject @DocumentId `id` key inside payload
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/studyLogs`).doc("log_2").set({
      id: "log_2",
      userId: ALICE_UID,
      challengeId: "active",
      subjectId: "dsa",
      subjectName: "ALGORITHMS",
      epochDay: 20800,
      hours: 2,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject > 24 hours or <= 0 hours
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/studyLogs`).doc("log_3").set({
      userId: ALICE_UID,
      challengeId: "active",
      subjectId: "dsa",
      subjectName: "ALGORITHMS",
      epochDay: 20800,
      hours: 25.0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update on study log
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/studyLogs`).doc("log_1").update({
      hours: 7.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List queries match Kotlin repository paths
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/challenges`).get());
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/subjects`).get());
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/studyLogs`).get());

  // Delete succeeds for owner
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/studyLogs`).doc("log_1").delete()
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/subjects`).doc("dsa").delete()
  );
});
