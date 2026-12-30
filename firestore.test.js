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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write workouts", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("workouts").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("workouts").doc("w1").set({
      userId: ALICE_UID,
      title: "Squats",
      category: "STRENGTH",
      durationMinutes: 45,
      caloriesBurned: 380,
      completed: false,
      dateKey: "2026-12-25",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, list, partially update, and delete workouts; ghost fields and cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const wRef = aliceDb.collection("users").doc(ALICE_UID).collection("workouts").doc("w1");

  await assertSucceeds(
    wRef.set({
      userId: ALICE_UID,
      title: "Barbell Bench Press",
      category: "STRENGTH",
      durationMinutes: 50,
      caloriesBurned: 420,
      completed: false,
      dateKey: "2026-12-25",
      notes: "4x8 heavy sets",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("workouts").get());
  await assertSucceeds(wRef.update({ completed: true, updatedAt: new Date(Date.now() - 1000) }));

  // Immutable createdAt mutation fails
  await assertFails(wRef.update({ createdAt: new Date(Date.now() - 500), updatedAt: new Date(Date.now() - 500) }));

  // Ghost / @DocumentId field fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("workouts").doc("w2").set({
      id: "w2",
      userId: ALICE_UID,
      title: "Deadlift",
      category: "STRENGTH",
      durationMinutes: 40,
      caloriesBurned: 450,
      completed: false,
      dateKey: "2026-12-25",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user access denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("workouts").doc("w1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("workouts").get());
});

test("Owner can manage meals, weights, daily ratings, and settings with strict validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("meals").doc("m1").set({
      userId: ALICE_UID,
      name: "Chicken Rice Bowl",
      mealType: "LUNCH",
      calories: 620,
      proteinGrams: 48,
      carbsGrams: 65,
      fatGrams: 16,
      dateKey: "2026-12-25",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("weights").doc("wt1").set({
      userId: ALICE_UID,
      weightKg: 72.4,
      dateKey: "2026-12-25",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ratings").doc("2026-12-25").set({
      userId: ALICE_UID,
      dateKey: "2026-12-25",
      score: 9,
      tags: ["Discipline", "Energy"],
      note: "Locked in today.",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Score out of bounds fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("ratings").doc("2026-12-26").set({
      userId: ALICE_UID,
      dateKey: "2026-12-26",
      score: 15,
      tags: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Settings doc must have id 'settings'
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("settings").set({
      userId: ALICE_UID,
      dailyCalorieBurnGoal: 600,
      dailyCalorieIntakeGoal: 2200,
      targetWeightKg: 70.0,
      preferredLanguage: "zh",
      themeMode: "DARK",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("other").set({
      userId: ALICE_UID,
      dailyCalorieBurnGoal: 600,
      dailyCalorieIntakeGoal: 2200,
      targetWeightKg: 70.0,
      preferredLanguage: "zh",
      themeMode: "DARK",
      createdAt: created,
      updatedAt: created,
    })
  );
});
