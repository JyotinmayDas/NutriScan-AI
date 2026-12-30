const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_nutri_123";
const BOB_UID = "bob_nutri_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    calorieGoal: 2100,
    proteinGoalG: 130,
    carbsGoalG: 220,
    fatGoalG: 70,
    fiberGoalG: 30,
    dietaryTags: ["High Protein", "Low Sodium"],
    createdAt: ts,
    updatedAt: ts,
  };
}

function validScan(uid, ts = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    foodName: "Avocado Egg Nourish Bowl",
    scanMode: "MEAL_PHOTO",
    mealType: "LUNCH",
    servingSize: "1 bowl (340g)",
    servings: 1.0,
    calories: 520,
    proteinG: 24.5,
    carbsG: 32.0,
    fatG: 31.5,
    fiberG: 9.2,
    sugarG: 4.1,
    sodiumMg: 410,
    healthScore: 88,
    healthGrade: "A",
    aiSummary: "Balanced whole-food bowl rich in healthy fats, fiber, and clean protein.",
    highlights: ["High fiber", "Heart-healthy fats", "Low added sugar"],
    warnings: [],
    allergens: ["Eggs"],
    ingredients: ["Avocado", "Poached egg", "Baby spinach", "Blueberries", "Almonds"],
    dateKey: "2026-12-29",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validHydration(uid, dateKey = "2026-12-29", ts = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    dateKey,
    intakeMl: 1250,
    goalMl: 2500,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write profile or scans", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).collection("scans").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("scans").doc("scan_1").set(validScan(ALICE_UID)));
  await assertFails(db.collection("users").doc(ALICE_UID).collection("profile").doc("preferences").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("profile").doc("preferences").set(validProfile(ALICE_UID)));
});

test("Owner can list empty scans subcollection, create, partially update, and delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const scansRef = aliceDb.collection("users").doc(ALICE_UID).collection("scans");

  // Empty list must succeed (rule does not inspect existing() on user subcollection list)
  await assertSucceeds(scansRef.get());

  // Create Kotlin-aligned payload (no @DocumentId `id` field)
  const created = new Date(Date.now() - 10000);
  await assertSucceeds(scansRef.doc("scan_1").set(validScan(ALICE_UID, created)));

  // Partial update of mutable fields only
  await assertSucceeds(
    scansRef.doc("scan_1").update({
      mealType: "DINNER",
      servings: 1.5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List non-empty
  await assertSucceeds(scansRef.get());

  // Reject ghost field
  await assertFails(scansRef.doc("scan_2").set({ ...validScan(ALICE_UID), extraHack: true }));

  // Reject `id` field in body
  await assertFails(scansRef.doc("scan_3").set({ ...validScan(ALICE_UID), id: "scan_3" }));

  // Reject mutating immutable createdAt
  await assertFails(
    scansRef.doc("scan_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject mutating future timestamp
  await assertFails(
    scansRef.doc("scan_4").set(validScan(ALICE_UID, new Date(Date.now() + 60000)))
  );

  // Reject out-of-range score / invalid enum / invalid dateKey
  await assertFails(scansRef.doc("scan_5").set({ ...validScan(ALICE_UID), healthScore: 150 }));
  await assertFails(scansRef.doc("scan_6").set({ ...validScan(ALICE_UID), mealType: "MIDNIGHT" }));
  await assertFails(scansRef.doc("scan_7").set({ ...validScan(ALICE_UID), dateKey: "12/29/2026" }));

  // Optional thumbnailBase64 allowed within size bound, rejected when oversized or mutated
  await assertSucceeds(scansRef.doc("scan_thumb").set({ ...validScan(ALICE_UID, created), thumbnailBase64: "abc123base64==" }));
  await assertFails(scansRef.doc("scan_thumb_huge").set({ ...validScan(ALICE_UID, created), thumbnailBase64: "a".repeat(60001) }));
  await assertFails(
    scansRef.doc("scan_thumb").update({
      thumbnailBase64: "tampered",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete succeeds
  await assertSucceeds(scansRef.doc("scan_1").delete());
});

test("Owner can manage profile preferences only under docId 'preferences'", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID).collection("profile");

  const created = new Date(Date.now() - 10000);
  await assertSucceeds(profileRef.doc("preferences").set(validProfile(ALICE_UID, created)));
  await assertSucceeds(profileRef.doc("preferences").get());
  await assertSucceeds(
    profileRef.doc("preferences").update({
      calorieGoal: 2250,
      dietaryTags: ["Vegetarian", "High Protein"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Wrong docId rejected
  await assertFails(profileRef.doc("other").set(validProfile(ALICE_UID, created)));
  // Out of bounds calorieGoal rejected
  await assertFails(
    profileRef.doc("preferences").update({
      calorieGoal: 50,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user access to scans and profile is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).collection("scans").doc("bob_1").set(validScan(BOB_UID));
    await db.collection("users").doc(BOB_UID).collection("profile").doc("preferences").set(validProfile(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("scans").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("scans").doc("bob_1").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("scans").doc("bob_1").delete());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("scans").doc("hack").set(validScan(ALICE_UID)));
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("profile").doc("preferences").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("hydration").doc("2026-12-29").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("hydration").doc("2026-12-29").set(validHydration(ALICE_UID)));
});

test("Owner can manage daily hydration logs with dateKey and bounds enforcement", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const hydrationRef = aliceDb.collection("users").doc(ALICE_UID).collection("hydration");
  const created = new Date(Date.now() - 10000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("hydration").doc("2026-12-29").get());
  await assertSucceeds(hydrationRef.doc("2026-12-29").get());
  await assertSucceeds(hydrationRef.doc("2026-12-29").set(validHydration(ALICE_UID, "2026-12-29", created)));
  await assertSucceeds(
    hydrationRef.doc("2026-12-29").update({
      intakeMl: 1750,
      goalMl: 3000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid dateKey docId or mismatched dateKey field rejected
  await assertFails(hydrationRef.doc("today").set(validHydration(ALICE_UID, "today", created)));
  await assertFails(hydrationRef.doc("2026-12-28").set(validHydration(ALICE_UID, "2026-12-29", created)));

  // Out-of-bounds intakeMl or goalMl rejected
  await assertFails(
    hydrationRef.doc("2026-12-29").update({
      intakeMl: -250,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    hydrationRef.doc("2026-12-29").update({
      goalMl: 100,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable createdAt cannot change
  await assertFails(
    hydrationRef.doc("2026-12-29").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
