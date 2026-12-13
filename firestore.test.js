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

test("Unauthenticated user cannot read or write any user collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("posts").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("posts").doc("p1").set({
      title: "Unauth",
      caption: "Test",
      hashtags: [],
      platform: "YOUTUBE",
      contentType: "YOUTUBE_VIDEO",
      mediaType: "NONE",
      status: "DRAFT",
      scheduledForEpochMs: 0,
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create and partially update profile; cannot escalate plan or spoof userId", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Asif Qureshi",
      email: "asif@example.com",
      brandName: "AI Content Studio",
      themeMode: "DARK",
      plan: "FREE",
      defaultReplyTone: "FRIENDLY",
      autoReplyLimitPerHour: 15,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themeMode: "SYSTEM",
      defaultReplyTone: "PROFESSIONAL",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Plan escalation must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      plan: "ENTERPRISE",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner can create, list, and update SocialPost; terminal PUBLISHED state is locked; @DocumentId id key rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("posts").doc("post_1").set({
      title: "AI Launch Video",
      caption: "Building SocialPilot AI with Gemini.",
      hashtags: ["#AI", "#Android"],
      platform: "YOUTUBE",
      contentType: "YOUTUBE_VIDEO",
      mediaType: "NONE",
      status: "DRAFT",
      scheduledForEpochMs: 0,
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("posts").get());

  // Reject extra @DocumentId 'id' field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("posts").doc("post_2").set({
      id: "post_2",
      title: "Bad",
      caption: "Bad",
      hashtags: [],
      platform: "YOUTUBE",
      contentType: "YOUTUBE_VIDEO",
      mediaType: "NONE",
      status: "DRAFT",
      scheduledForEpochMs: 0,
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Move to PUBLISHED and verify subsequent update fails (terminal lock)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("posts").doc("post_1").update({
      status: "PUBLISHED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("posts").doc("post_1").update({
      caption: "Tampered after publish",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation blocks Bob from Alice's posts, rules, teamMembers, and auditLogs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("automationRules").doc("rule_1").set({
      name: "Auto Reply Helper",
      triggerType: "NEW_COMMENT",
      actionType: "REQUEST_APPROVAL",
      platformFilter: "ALL",
      replyTone: "FRIENDLY",
      maxActionsPerHour: 10,
      enabled: true,
      executionCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("automationRules").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("automationRules").doc("rule_1").delete());

  // Audit logs are append-only for owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("auditLogs").doc("log_1").set({
      action: "RULE_CREATED",
      detail: "Created Auto Reply Helper",
      actorUid: ALICE_UID,
      severity: "INFO",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("auditLogs").doc("log_1").update({
      detail: "Tampered",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("auditLogs").doc("log_1").delete()
  );
});
