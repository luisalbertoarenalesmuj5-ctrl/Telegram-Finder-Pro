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
const ADMIN_UID = "admin_789";
const ADMIN_EMAIL = "leomessimuj@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function baseGroupPayload(ownerId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    name: "Comunidad Dev Guatemala",
    description: "Espacio publico para compartir recursos de programacion, Kotlin y desarrollo web.",
    category: "programming",
    country: "GT",
    language: "es",
    telegramLink: "https://t.me/devguatemala_pub",
    username: "devguatemala_pub",
    keywords: ["kotlin", "android", "guatemala"],
    entityType: "GROUP",
    ownerId,
    ownerName: "Alice",
    status: "pending",
    riskScore: 0,
    riskFlags: [],
    visitsCount: 0,
    reportsCount: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("telegram_groups").where("status", "==", "approved").get());
  await assertFails(db.collection("telegram_groups").doc("grp_1").set(baseGroupPayload(ALICE_UID)));
  await assertFails(db.collection("users").doc(ALICE_UID).collection("profile").doc("info").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("favorites").get());
  await assertFails(db.collection("reports").doc("grp_1_alice").get());
});

test("Authenticated user can submit valid pending group and cannot self-approve or include ghost fields", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Valid pending creation (NO @DocumentId 'id' field)
  await assertSucceeds(db.collection("telegram_groups").doc("grp_1").set(baseGroupPayload(ALICE_UID)));

  // Reject self-approval by non-admin
  await assertFails(
    db.collection("telegram_groups").doc("grp_2").set(baseGroupPayload(ALICE_UID, { status: "approved" }))
  );

  // Reject extra 'id' / ghost field
  await assertFails(
    db.collection("telegram_groups").doc("grp_3").set(baseGroupPayload(ALICE_UID, { id: "grp_3" }))
  );
  await assertFails(
    db.collection("telegram_groups").doc("grp_4").set(baseGroupPayload(ALICE_UID, { isVerified: true }))
  );

  // Reject invalid Telegram link
  await assertFails(
    db.collection("telegram_groups").doc("grp_5").set(
      baseGroupPayload(ALICE_UID, { telegramLink: "https://bit.ly/fake12345" })
    )
  );

  // Reject spoofed ownerId
  await assertFails(
    db.collection("telegram_groups").doc("grp_6").set(baseGroupPayload(BOB_UID))
  );

  // Reject future timestamp
  await assertFails(
    db.collection("telegram_groups").doc("grp_7").set(
      baseGroupPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );
});

test("Visibility, ownership edits, and cross-user isolation on telegram_groups", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("telegram_groups").doc("pending_grp").set(baseGroupPayload(ALICE_UID, { status: "pending" }));
    await db.collection("telegram_groups").doc("approved_grp").set(baseGroupPayload(ALICE_UID, { status: "approved" }));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Owner sees own pending group; Bob cannot
  await assertSucceeds(aliceDb.collection("telegram_groups").doc("pending_grp").get());
  await assertFails(bobDb.collection("telegram_groups").doc("pending_grp").get());

  // Both can query approved groups; unfiltered query fails for non-admins
  await assertSucceeds(bobDb.collection("telegram_groups").where("status", "==", "approved").get());
  await assertSucceeds(aliceDb.collection("telegram_groups").where("ownerId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("telegram_groups").get());

  // Bob can increment visitsCount by strictly +1 on approved group
  await assertSucceeds(
    bobDb.collection("telegram_groups").doc("approved_grp").update({
      visitsCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Bob cannot jump visitsCount by +5 or edit name
  await assertFails(
    bobDb.collection("telegram_groups").doc("approved_grp").update({
      visitsCount: 6,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("telegram_groups").doc("approved_grp").update({
      name: "Hijacked Name",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner editing approved group resets status to pending; cannot keep approved
  await assertFails(
    aliceDb.collection("telegram_groups").doc("approved_grp").update({
      name: "Updated Without Moderation",
      status: "approved",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("telegram_groups").doc("approved_grp").update({
      name: "Updated Needs Review",
      status: "pending",
      riskScore: 0,
      riskFlags: [],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot delete Alice's group; Alice can
  await assertFails(bobDb.collection("telegram_groups").doc("pending_grp").delete());
  await assertSucceeds(aliceDb.collection("telegram_groups").doc("pending_grp").delete());
});

test("Admin verification blocks unverified email spoofing and allows moderation", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("telegram_groups").doc("pending_grp").set(
      baseGroupPayload(ALICE_UID, { status: "pending" })
    );
  });

  // Spoofed admin with email_verified = false MUST FAIL
  const spoofDb = testEnv.authenticatedContext("spoof_1", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(spoofDb.collection("telegram_groups").get());
  await assertFails(
    spoofDb.collection("telegram_groups").doc("pending_grp").update({
      status: "approved",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Real verified admin can list all, create approved directly, and approve pending
  const admDb = adminContext().firestore();
  await assertSucceeds(admDb.collection("telegram_groups").get());
  await assertSucceeds(
    admDb.collection("telegram_groups").doc("pending_grp").update({
      status: "approved",
      moderationNote: "Verificado",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    admDb.collection("telegram_groups").doc("official_tg").set(
      baseGroupPayload(ADMIN_UID, {
        name: "Telegram Official",
        telegramLink: "https://t.me/telegram",
        username: "telegram",
        entityType: "CHANNEL",
        status: "approved",
      })
    )
  );
});

test("Atomic report creation prevents duplicates and increments reportsCount", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("telegram_groups").doc("grp_rep").set(
      baseGroupPayload(ALICE_UID, { status: "approved" })
    );
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);
  const reportRef = bobDb.collection("reports").doc(`grp_rep_${BOB_UID}`);
  const groupRef = bobDb.collection("telegram_groups").doc("grp_rep");

  // Batch write succeeds atomically
  const batch = bobDb.batch();
  batch.set(reportRef, {
    groupId: "grp_rep",
    groupName: "Comunidad Dev Guatemala",
    reporterId: BOB_UID,
    reason: "SPAM",
    details: "Envio repetitivo de enlaces externos",
    status: "open",
    createdAt: now,
    updatedAt: now,
  });
  batch.update(groupRef, { reportsCount: 1, updatedAt: now });
  await assertSucceeds(batch.commit());

  // Cannot create report with arbitrary ID to bypass dedupe
  await assertFails(
    bobDb.collection("reports").doc("random_id_999").set({
      groupId: "grp_rep",
      groupName: "Comunidad Dev Guatemala",
      reporterId: BOB_UID,
      reason: "SPAM",
      details: "Duplicate spam",
      status: "open",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot read Bob's report; Admin can list and resolve
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("reports").doc(`grp_rep_${BOB_UID}`).get());
  await assertFails(aliceDb.collection("reports").get());
  await assertSucceeds(bobDb.collection("reports").where("reporterId", "==", BOB_UID).get());

  const admDb = adminContext().firestore();
  await assertSucceeds(admDb.collection("reports").get());
  await assertSucceeds(reportRef.delete()); // cleanup by owner or admin
});

test("User PII profile, favorites, search_history and admins are strictly isolated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("info").set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      preferredTheme: "DARK",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("profile").doc("info").get());

  // Favorites
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("grp_1").set({
      groupId: "grp_1",
      groupName: "Comunidad Dev",
      category: "programming",
      country: "GT",
      telegramLink: "https://t.me/devguatemala_pub",
      entityType: "GROUP",
      createdAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("favorites").get());

  // Search history
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("search_history").doc("hist_1").set({
      query: "kotlin",
      category: "programming",
      country: "ALL",
      language: "es",
      resultCount: 3,
      createdAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("search_history").get());

  // Nobody can write to /admins
  await assertFails(aliceDb.collection("admins").doc(ALICE_UID).set({ role: "admin" }));
  await assertFails(adminContext().firestore().collection("admins").doc(BOB_UID).set({ role: "admin" }));
});
