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

test("Unauthenticated user: cannot read or write challenges, subjects, studyLogs, nognLogs, or appUpdates", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/challenges`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/subjects`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/studyLogs`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/nognLogs`).get());
  await assertFails(unauthDb.collection("appUpdates").doc("latest").get());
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
    await db
      .collection(`users/${ALICE_UID}/nognLogs`)
      .doc("20800")
      .set({
        userId: ALICE_UID,
        epochDay: 20800,
        status: "yeay",
        createdAt: new Date(Date.now() - 5000),
        updatedAt: new Date(Date.now() - 5000),
      });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/challenges`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/nognLogs`).get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/challenges`).doc("active").get()
  );
  await assertFails(
    bobDb
      .collection(`users/${ALICE_UID}/nognLogs`)
      .doc("20800")
      .update({ status: "gnd", updatedAt: new Date(Date.now() - 1000) })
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

  await assertSucceeds(
    challengeRef.update({
      durationDays: 21,
      dailyGoalHours: 6.5,
      startEpochDay: 20801,
      verdictDismissed: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    challengeRef.update({
      verdictDismissed: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    challengeRef.update({
      reminderEnabled: true,
      reminderHour: 21,
      reminderMinute: 30,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/challenges`)
      .doc("ghost")
      .set({
        ...validChallengePayload(ALICE_UID),
        isAdmin: true,
      })
  );

  await assertFails(
    challengeRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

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

test("Authenticated owner: append-only StudyLog create/list and rejection of update/delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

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

  // Study logs are immutable: update and delete must fail
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/studyLogs`).doc("log_1").update({
      hours: 7.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/studyLogs`).doc("log_1").delete()
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/challenges`).get());
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/subjects`).get());
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/studyLogs`).get());
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/subjects`).doc("dsa").delete()
  );
});

test("Authenticated owner: NoGn daily logs CRUD validation and immutable epochDay/delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const nognRef = aliceDb.collection(`users/${ALICE_UID}/nognLogs`).doc("20800");

  await assertSucceeds(
    nognRef.set({
      userId: ALICE_UID,
      epochDay: 20800,
      status: "yeay",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    nognRef.update({
      status: "resisted",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  await assertSucceeds(
    nognRef.update({
      status: "gnd",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid status
  await assertFails(
    nognRef.update({
      status: "maybe",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject mismatched doc ID
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/nognLogs`).doc("20801").set({
      userId: ALICE_UID,
      epochDay: 20802,
      status: "yeay",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject delete
  await assertFails(nognRef.delete());
});

test("appUpdates/latest is read-only get for signed-in users", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("appUpdates").doc("latest").set({
      versionCode: 2,
      versionName: "1.1",
      downloadUrl: "https://github.com/example/lckn/releases/latest",
      notes: "Added NoGn tracker",
      forceUpdate: false,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("appUpdates").doc("latest").get());
  await assertFails(aliceDb.collection("appUpdates").get());
  await assertFails(aliceDb.collection("appUpdates").doc("other").get());
  await assertFails(
    aliceDb.collection("appUpdates").doc("latest").set({
      versionCode: 99,
      versionName: "9.9",
      downloadUrl: "https://evil.example/a.apk",
    })
  );
});
