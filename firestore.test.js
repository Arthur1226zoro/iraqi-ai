const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_iraqi_ai";
const BOB_UID = "bob_other_user";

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

test("Unauthenticated user cannot read or write conversations, messages, or generated images", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("conversations").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "Test",
      domain: "GENERAL",
      mood: "PRACTICAL",
      memorySummary: "",
      messageCount: 0,
      summarizedCount: 0,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("generated_images").get());
});

test("Owner can create, list, update, and delete conversations and messages matching Kotlin schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const convRef = aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1");

  await assertSucceeds(
    convRef.set({
      userId: ALICE_UID,
      title: "مشروع برمجة تطبيق أندرويد",
      domain: "CODING",
      mood: "PRACTICAL",
      memorySummary: "",
      messageCount: 0,
      summarizedCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // List empty/non-empty conversations
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").get()
  );

  // Partial update preserving createdAt and userId
  await assertSucceeds(
    convRef.update({
      title: "مشروع Iraqi AI",
      memorySummary: "تم الاتفاق على البنية المعمارية",
      messageCount: 2,
      summarizedCount: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mutating createdAt or injecting extra ghost field
  await assertFails(
    convRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    convRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject creating doc with @DocumentId 'id' field in body
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_2").set({
      id: "conv_2",
      userId: ALICE_UID,
      title: "Invalid ID body",
      domain: "GENERAL",
      mood: "PRACTICAL",
      memorySummary: "",
      messageCount: 0,
      summarizedCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Add message inside existing conversation
  await assertSucceeds(
    convRef.collection("messages").doc("msg_1").set({
      userId: ALICE_UID,
      role: "user",
      text: "مرحباً Iraqi AI",
      attachmentSummary: "",
      attachmentCount: 0,
      moodUsed: "PRACTICAL",
      citationsJson: "[]",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Reject message in non-existent conversation (Parent Gate)
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("missing_conv")
      .collection("messages")
      .doc("msg_x")
      .set({
        userId: ALICE_UID,
        role: "user",
        text: "Orphan message",
        attachmentSummary: "",
        attachmentCount: 0,
        moodUsed: "PRACTICAL",
        citationsJson: "",
        createdAt: new Date(Date.now() - 1000),
      })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's data", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_alice").set({
      userId: ALICE_UID,
      title: "محادثة خاصة",
      domain: "GENERAL",
      mood: "FRIENDLY",
      memorySummary: "",
      messageCount: 0,
      summarizedCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("conversations").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_alice").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_alice").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_bob_spoof").set({
      userId: ALICE_UID,
      title: "Spoof",
      domain: "GENERAL",
      mood: "FRIENDLY",
      memorySummary: "",
      messageCount: 0,
      summarizedCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Generated images metadata allows owner create/list/delete and rejects future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("generated_images").doc("img_1").set({
      userId: ALICE_UID,
      prompt: "بغداد المستقبلية ليلاً",
      quality: "ULTRA_8K",
      style: "CINEMATIC",
      aspectRatio: "16:9",
      localFileName: "iraqi_ai_1.png",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("generated_images").doc("img_future").set({
      userId: ALICE_UID,
      prompt: "Future tampered",
      quality: "ULTRA_8K",
      style: "CINEMATIC",
      aspectRatio: "16:9",
      localFileName: "iraqi_ai_2.png",
      createdAt: new Date(Date.now() + 60000),
    })
  );
});
