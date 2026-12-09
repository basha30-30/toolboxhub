const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "Alice Developer",
    darkModeEnabled: false,
    recentToolIds: ["word_counter", "json_formatter"],
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validSavedResultPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    toolRouteId: "ai_text_rewriter",
    toolTitle: "AI Text Rewriter",
    title: "Polished product launch paragraph",
    content: "ToolBoxHub delivers fast, privacy-first tools on Android.",
    pinned: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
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

test("Unauthenticated users cannot read or write user profiles or saved results", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("savedResults").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("savedResults")
      .doc("res_1")
      .set(validSavedResultPayload(ALICE_UID))
  );
});

test("Owner can create, read, and partially update their own workspace profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID)));
  await assertSucceeds(profileRef.get());

  // Partial update: dark mode toggle
  await assertSucceeds(
    profileRef.update({
      darkModeEnabled: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Partial update: recent tool IDs
  await assertSucceeds(
    profileRef.update({
      recentToolIds: ["ai_text_rewriter", "word_counter"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject ghost field injection ("Shadow Update")
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject future timestamp spoofing
  await assertFails(
    profileRef.update({
      darkModeEnabled: false,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject oversized recentToolIds (> 12)
  await assertFails(
    profileRef.update({
      recentToolIds: Array.from({ length: 13 }, (_, i) => `tool_${i}`),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Users cannot list /users or access another user's profile or saved results", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID));
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("savedResults")
      .doc("bob_res_1")
      .set(validSavedResultPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      darkModeEnabled: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("savedResults").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("savedResults")
      .doc("bob_res_1")
      .get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("savedResults")
      .doc("bob_res_1")
      .delete()
  );
});

test("Owner can create, list (including empty), pin, update, and delete savedResults", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const savedCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("savedResults");

  // Unfiltered subcollection list succeeds even when empty
  await assertSucceeds(savedCol.get());

  // Mirror Kotlin create payload (no @DocumentId `id` key)
  await assertSucceeds(
    savedCol.doc("res_1").set(validSavedResultPayload(ALICE_UID))
  );

  // Mirror Kotlin repository query: orderBy("createdAt", DESCENDING)
  await assertSucceeds(savedCol.orderBy("createdAt", "desc").get());

  // Partial update: pin toggle
  await assertSucceeds(
    savedCol.doc("res_1").update({
      pinned: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Partial update: rename title
  await assertSucceeds(
    savedCol.doc("res_1").update({
      title: "Updated launch copy",
      updatedAt: new Date(Date.now() - 250),
    })
  );

  // Reject @DocumentId `id` field on create
  await assertFails(
    savedCol
      .doc("res_2")
      .set(validSavedResultPayload(ALICE_UID, { id: "res_2" }))
  );

  // Reject identity spoofing
  await assertFails(
    savedCol
      .doc("res_3")
      .set(validSavedResultPayload(ALICE_UID, { userId: BOB_UID }))
  );

  // Reject invalid type / value poisoning on pin update
  await assertFails(
    savedCol.doc("res_1").update({
      pinned: "yes",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject oversized content (> 20000 chars)
  await assertFails(
    savedCol
      .doc("res_4")
      .set(validSavedResultPayload(ALICE_UID, { content: "x".repeat(20001) }))
  );

  // Delete succeeds for owner
  await assertSucceeds(savedCol.doc("res_1").delete());
});
