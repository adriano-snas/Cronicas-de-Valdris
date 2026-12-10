const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_adventurer_123";
const BOB_UID = "bob_sorcerer_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts = new Date(Date.now() - 1000)) {
  return {
    userId: uid,
    displayName: "Aldric the Bold",
    themeMode: "TORCHLIGHT_DARK",
    languageCode: "pt-BR",
    victoriesCount: 0,
    runsStartedCount: 1,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validSave(uid, ts = new Date(Date.now() - 1000)) {
  return {
    userId: uid,
    slotName: "Active Quest",
    heroName: "Aldric",
    activeSlot: true,
    status: "IN_PROGRESS",
    currentSectionId: 1,
    initialSkill: 10,
    currentSkill: 10,
    initialStamina: 20,
    currentStamina: 20,
    initialLuck: 9,
    currentLuck: 9,
    gold: 10,
    provisions: 4,
    items: ["basic_sword", "health_potion"],
    equippedWeaponId: "basic_sword",
    weaponSkillBonus: 0,
    visitedSectionIds: [1],
    claimedSectionIds: [],
    defeatedCombatSectionIds: [],
    resolvedLuckSectionIds: [],
    enemiesDefeatedCount: 0,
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

test("Unauthenticated users cannot read or write profiles or saves", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("saves").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("saves")
      .doc("save_1")
      .set(validSave(ALICE_UID))
  );
});

test("Owner can create and partially update UserProfile with valid language and theme", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      languageCode: "es",
      themeMode: "PARCHMENT_LIGHT",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid languageCode
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      languageCode: "fr",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field (Shadow Update Test)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future timestamp tampering
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themeMode: "TORCHLIGHT_DARK",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Owner can create, list, update, and archive AdventureSave; terminal status locks gameplay mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const saveRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("saves")
    .doc("run_main");

  // List empty subcollection succeeds (no existing() reference in allow list)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saves").get()
  );

  await assertSucceeds(saveRef.set(validSave(ALICE_UID, created)));

  // Progress update while IN_PROGRESS succeeds
  await assertSucceeds(
    saveRef.update({
      currentSectionId: 42,
      currentStamina: 16,
      currentLuck: 8,
      gold: 25,
      items: ["basic_sword", "health_potion", "iron_key"],
      visitedSectionIds: [1, 14, 42],
      claimedSectionIds: [14],
      defeatedCombatSectionIds: [14],
      enemiesDefeatedCount: 1,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Reject out-of-bounds sectionId (> 400)
  await assertFails(
    saveRef.update({
      currentSectionId: 405,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    saveRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Transition to VICTORY at section 400
  await assertSucceeds(
    saveRef.update({
      currentSectionId: 400,
      status: "VICTORY",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: cannot modify stats or status after VICTORY
  await assertFails(
    saveRef.update({
      gold: 9999,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Archiving slot (activeSlot=false) still allowed on terminal run
  await assertSucceeds(
    saveRef.update({
      activeSlot: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject `@DocumentId` key 'id' on create
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("saves")
      .doc("run_bad_id")
      .set({
        id: "run_bad_id",
        ...validSave(ALICE_UID, created),
      })
  );
});

test("Cross-user isolation: Alice cannot read, list, or modify Bob's profile or saves", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb.collection("users").doc(BOB_UID).set(validProfile(BOB_UID));
    await adminDb
      .collection("users")
      .doc(BOB_UID)
      .collection("saves")
      .doc("bob_save")
      .set(validSave(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("saves").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("saves")
      .doc("bob_save")
      .get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("saves")
      .doc("bob_save")
      .delete()
  );
});
