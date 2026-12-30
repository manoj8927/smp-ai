const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_2";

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

test("Unauthenticated users cannot read or write any user collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("conversations").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Intruder",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User profile create, partial update, and cross-user isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid update
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Pro",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Shadow field rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    bob.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user read/write rejected
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("conversations").get());
});

test("Conversations and messages CRUD, queries, and rule parity", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  const convRef = alice.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1");
  await assertSucceeds(
    convRef.set({
      userId: ALICE_UID,
      title: "Architecture Chat",
      providerId: "firebase_gemini",
      modelId: "gemini-4-hydrogen",
      pinned: false,
      lastMessagePreview: "Hello",
      messageCount: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject redundant @DocumentId `id` field
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_2").set({
      id: "conv_2",
      userId: ALICE_UID,
      title: "Bad Doc",
      providerId: "firebase_gemini",
      modelId: "gemini-4-hydrogen",
      pinned: false,
      lastMessagePreview: "",
      messageCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid update (pin & rename)
  await assertSucceeds(
    convRef.update({
      title: "Pinned Chat",
      pinned: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List query on empty/populated subcollection succeeds for owner
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("conversations").get()
  );

  // Message create & feedback update
  const msgRef = convRef.collection("messages").doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      conversationId: "conv_1",
      role: "assistant",
      content: "Here is your Kotlin snippet.",
      providerId: "firebase_gemini",
      modelId: "gemini-4-hydrogen",
      feedback: "none",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    msgRef.update({
      feedback: "like",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cannot mutate role on update
  await assertFails(
    msgRef.update({
      role: "user",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot read Alice's messages
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").collection("messages").get()
  );
});

test("Memories and MediaHistory ownership and validation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").set({
      userId: ALICE_UID,
      title: "Preferred Language",
      content: "Always answer Kotlin questions using Jetpack Compose.",
      category: "Coding",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("mediaHistory").doc("med_1").set({
      userId: ALICE_UID,
      mediaType: "image",
      prompt: "Futuristic glass prism",
      providerId: "firebase_gemini",
      modelId: "gemini-nano-banana-2.1",
      aspectRatio: "1:1",
      status: "completed",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(bob.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("mediaHistory").get());
});
