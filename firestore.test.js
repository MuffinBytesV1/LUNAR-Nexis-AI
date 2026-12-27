const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "owner_admin_001";
const ADMIN_EMAIL = "uwainporter341@gmail.com";
const ALICE_UID = "alice_google_123";
const BOB_UID = "bob_gmail_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminDb() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
}

function spoofedAdminDb() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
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

test("Unauthenticated user cannot read, list, or write user accounts or system config", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("system").doc("config").get());
  await assertFails(unauthDb.collection("admin_logs").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      handle: "@alice",
      email: "alice@gmail.com",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Regular user can create/update own profile and increment usage, but cannot escalate or unban self", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Explorer",
      handle: "@alice",
      email: "alice@gmail.com",
      bio: "Exploring space with Lunar",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Regular user cannot list all users or read other users
  await assertFails(aliceDb.collection("users").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());

  // Regular user cannot self-grant unlimited usage or change accountStatus
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      usageTier: "unlimited",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyLimit: 9999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      accountStatus: "banned",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Regular user can tick daily usage counter from 0 -> 1 on new date, then 1 -> 2
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      usageCountToday: 1,
      usageResetDate: "2026-12-27",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      usageCountToday: 2,
      usageResetDate: "2026-12-27",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Regular user cannot decrease their usage counter on the same day
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      usageCountToday: 0,
      usageResetDate: "2026-12-27",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Verified admin can list users, ban/kick, set limits, update global config, and write audit logs", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      handle: "@bob",
      email: "bob@gmail.com",
      createdAt: new Date(Date.now() - 5000),
      updatedAt: new Date(Date.now() - 5000),
    });
  });

  const admin = adminDb();
  await assertSucceeds(admin.collection("users").get());

  // Set limited usage
  await assertSucceeds(
    admin.collection("users").doc(BOB_UID).update({
      usageTier: "limited",
      dailyLimit: 5,
      moderationReason: "Trial limit",
      moderatedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Kick Bob
  await assertSucceeds(
    admin.collection("users").doc(BOB_UID).update({
      accountStatus: "kicked",
      moderationReason: "Take a breather",
      sessionVersion: 1,
      moderatedAt: new Date(Date.now() - 800),
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Bob CAN rejoin (kicked -> active)
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).update({
      accountStatus: "active",
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // Ban Bob
  await assertSucceeds(
    admin.collection("users").doc(BOB_UID).update({
      accountStatus: "banned",
      moderationReason: "Abuse",
      moderatedAt: new Date(Date.now() - 400),
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Bob CANNOT unban himself (banned -> active)
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).update({
      accountStatus: "active",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Update global config (Give All default)
  await assertSucceeds(
    admin.collection("system").doc("config").set({
      defaultUsageTier: "limited",
      defaultDailyLimit: 10,
      updatedBy: ADMIN_EMAIL,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Signed-in Bob can read global config but cannot modify it
  await assertSucceeds(bobDb.collection("system").doc("config").get());
  await assertFails(
    bobDb.collection("system").doc("config").update({
      defaultUsageTier: "unlimited",
      updatedAt: new Date(Date.now() - 50),
    })
  );

  // Admin can write immutable audit log; cannot update or delete it
  await assertSucceeds(
    admin.collection("admin_logs").doc("log_1").set({
      action: "ban",
      target: "bob@gmail.com",
      detail: "Banned bob@gmail.com: Abuse",
      adminEmail: ADMIN_EMAIL,
      createdAt: new Date(Date.now() - 50),
    })
  );
  await assertFails(
    admin.collection("admin_logs").doc("log_1").update({ detail: "tampered" })
  );
  await assertFails(admin.collection("admin_logs").doc("log_1").delete());
});

test("Email spoofing test: unverified admin email is rejected", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      handle: "@bob",
      email: "bob@gmail.com",
      createdAt: new Date(Date.now() - 5000),
      updatedAt: new Date(Date.now() - 5000),
    });
  });

  const spoof = spoofedAdminDb();
  await assertFails(spoof.collection("users").get());
  await assertFails(
    spoof.collection("users").doc(BOB_UID).update({
      accountStatus: "banned",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    spoof.collection("system").doc("config").set({
      defaultUsageTier: "unlimited",
      defaultDailyLimit: 50,
      updatedBy: ADMIN_EMAIL,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(spoof.collection("admin_logs").get());
});
