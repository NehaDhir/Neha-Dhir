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

test("Unauthenticated user: denied all reads and writes on users, meals, and dailyLogs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("meals").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("dailyLogs").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("dailyLogs").doc("2026-12-13").set({
      userId: ALICE_UID,
      dateKey: "2026-12-13",
      waterCups: 4,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Owner: onboarding quiz profile create, nutrient goals update, and validation bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      dailyCalorieGoal: 1850,
      proteinGoalG: 120,
      fatGoalG: 55,
      fiberGoalG: 32,
      carbsGoalG: 210,
      waterGoalCups: 12,
      goalType: "LOSE",
      activityLevel: "MODERATE",
      dietStyle: "HIGH_PROTEIN",
      currentWeightKg: 78.5,
      targetWeightKg: 70.0,
      heightCm: 172,
      age: 28,
      quizDone: true,
      displayName: "Alice",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update of goals & current weight
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyCalorieGoal: 1900,
      proteinGoalG: 130,
      fatGoalG: 60,
      fiberGoalG: 35,
      currentWeightKg: 77.2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid fiber goal out of bounds
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fiberGoalG: 5,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyCalorieGoal: 1900,
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner: meals with calories + protein/fat/fiber/carbs + date range queries succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const mealsRef = aliceDb.collection("users").doc(ALICE_UID).collection("meals");

  // Range query for weekly/monthly report on empty subcollection
  await assertSucceeds(
    mealsRef
      .where("dateKey", ">=", "2026-12-01")
      .where("dateKey", "<=", "2026-12-31")
      .get()
  );

  // Create meal with macros & portion
  await assertSucceeds(
    mealsRef.doc("meal_1").set({
      userId: ALICE_UID,
      name: "Dal & Rice",
      calories: 385,
      proteinG: 14,
      fatG: 4,
      fiberG: 9,
      carbsG: 72,
      portion: "1 cup each",
      category: "LUNCH",
      dateKey: "2026-12-13",
      note: "Dal (~180 kcal) + White rice (~205 kcal)",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update with macros
  await assertSucceeds(
    mealsRef.doc("meal_1").update({
      name: "Dal & Brown Rice",
      calories: 370,
      proteinG: 15,
      fatG: 5,
      fiberG: 12,
      carbsG: 68,
      portion: "1 cup each",
      category: "LUNCH",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject negative protein
  await assertFails(
    mealsRef.doc("meal_bad_macro").set({
      userId: ALICE_UID,
      name: "Bad Meal",
      calories: 200,
      proteinG: -5,
      category: "SNACK",
      dateKey: "2026-12-13",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Owner: dailyLogs hydration create, update, range query; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const logsRef = aliceDb.collection("users").doc(ALICE_UID).collection("dailyLogs");

  await assertSucceeds(
    logsRef.doc("2026-12-13").set({
      userId: ALICE_UID,
      dateKey: "2026-12-13",
      waterCups: 6,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    logsRef.doc("2026-12-13").update({
      waterCups: 7,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    logsRef
      .where("dateKey", ">=", "2026-12-06")
      .where("dateKey", "<=", "2026-12-13")
      .get()
  );

  // Reject mismatched dateKey vs doc ID
  await assertFails(
    logsRef.doc("2026-12-14").set({
      userId: ALICE_UID,
      dateKey: "2026-12-13",
      waterCups: 2,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user isolation
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("dailyLogs").doc("2026-12-13").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("meals").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("weightLogs").get()
  );
});

test("Owner: weightLogs create, list, delete, bounds check; unauth/cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 4000);
  const weightRef = aliceDb.collection("users").doc(ALICE_UID).collection("weightLogs");

  await assertSucceeds(weightRef.get());
  await assertSucceeds(
    weightRef.doc("w1").set({
      userId: ALICE_UID,
      weightKg: 86.5,
      dateKey: "2026-12-13",
      note: "Morning weigh-in",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject out-of-range weight
  await assertFails(
    weightRef.doc("w_bad").set({
      userId: ALICE_UID,
      weightKg: 10,
      dateKey: "2026-12-13",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject cross-user write
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("weightLogs").doc("w2").set({
      userId: ALICE_UID,
      weightKg: 80,
      dateKey: "2026-12-13",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(weightRef.doc("w1").delete());
});
