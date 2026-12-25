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

const pastDate = (offsetMs = 5000) => new Date(Date.now() - offsetMs);
const futureDate = () => new Date(Date.now() + 120000);

test("Unauthenticated users are denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("properties").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("units").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("maintenance").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("messages").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("automations").get()
  );
});

test("User profile: Kotlin create, partial update, theme switch, and immutable guards", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Owner",
      email: "alice@example.com",
      activeView: "LANDLORD",
      dashboardTheme: "FOREST_BRASS",
      autoRemindersEnabled: true,
      reminderDaysBeforeDue: 5,
      leaseRenewalDaysBefore: 60,
      autoReceiptsEnabled: true,
      overdueNotificationsEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update (matches KeystoneRepository.updateProfilePreferences)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dashboardTheme: "OBSIDIAN_NIGHT",
      activeView: "TENANT",
      updatedAt: pastDate(1000),
    })
  );

  // Reject invalid theme enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dashboardTheme: "RAINBOW_HACK",
      updatedAt: pastDate(500),
    })
  );

  // Reject mutating immutable createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future Alice",
      updatedAt: futureDate(),
    })
  );

  // Cross-user isolation
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(500),
    })
  );
});

test("Properties & Units: valid Kotlin payloads, list queries, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("properties").doc("prop_1").set({
      userId: ALICE_UID,
      name: "The Meridian Flats",
      address: "418 Alder Street",
      city: "Portland, OR",
      propertyType: "APARTMENT",
      imageKey: "meridian",
      totalUnits: 6,
      purchaseYear: 2019,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject @DocumentId "id" field inside document payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("properties").doc("prop_bad").set({
      id: "prop_bad",
      userId: ALICE_UID,
      name: "Bad Prop",
      address: "1 Main",
      city: "NYC",
      propertyType: "APARTMENT",
      imageKey: "meridian",
      totalUnits: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject oversized property name
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("properties").doc("prop_big").set({
      userId: ALICE_UID,
      name: "X".repeat(120),
      address: "1 Main",
      city: "NYC",
      propertyType: "APARTMENT",
      imageKey: "meridian",
      totalUnits: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Unit listing create + tenant assignment partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("units").doc("unit_101").set({
      userId: ALICE_UID,
      propertyId: "prop_1",
      propertyName: "The Meridian Flats",
      unitNumber: "101",
      bedrooms: 2,
      bathrooms: 1.5,
      sqft: 950,
      monthlyRent: 2350,
      depositAmount: 2350,
      status: "VACANT",
      dueDay: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("units").doc("unit_101").update({
      status: "OCCUPIED",
      tenantName: "Maya Lin",
      tenantEmail: "maya@example.com",
      monthlyRent: 2400,
      dueDay: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Owner list succeeds; cross-user list fails
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("properties").orderBy("createdAt", "desc").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("properties").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("units").get()
  );
});

test("Transactions, Maintenance, Messages, and Automations enforce schema and ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(8000);

  // Transaction (Rent income)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").set({
      userId: ALICE_UID,
      kind: "INCOME",
      category: "RENT",
      title: "Dec Rent — Unit 101",
      amount: 2350.0,
      status: "OVERDUE",
      paymentMethod: "ONLINE_ACH",
      propertyId: "prop_1",
      propertyName: "The Meridian Flats",
      unitId: "unit_101",
      unitNumber: "101",
      tenantName: "Maya Lin",
      receiptNumber: "RCP-202612-1234",
      dateIso: "2026-12-01",
      taxDeductible: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Mark paid with check number
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").update({
      status: "PAID",
      paymentMethod: "CHECK",
      checkNumber: "4412",
      dateIso: "2026-12-10",
      updatedAt: pastDate(1000),
    })
  );

  // Reject negative transaction amount
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_neg").set({
      userId: ALICE_UID,
      kind: "EXPENSE",
      category: "REPAIRS",
      title: "Bad amount",
      amount: -50,
      status: "PAID",
      paymentMethod: "CASH",
      receiptNumber: "EXP-1",
      dateIso: "2026-12-01",
      taxDeductible: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Maintenance ticket create & resolve
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("maintenance").doc("mnt_1").set({
      userId: ALICE_UID,
      propertyName: "The Meridian Flats",
      unitNumber: "101",
      title: "Slow drain",
      description: "Kitchen sink drains slowly.",
      category: "PLUMBING",
      priority: "MEDIUM",
      status: "OPEN",
      estimatedCost: 150,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("maintenance").doc("mnt_1").update({
      status: "RESOLVED",
      updatedAt: pastDate(1000),
    })
  );

  // Chat message create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("messages").doc("msg_1").set({
      userId: ALICE_UID,
      threadId: "unit_101",
      threadTitle: "Maya Lin",
      propertyName: "The Meridian Flats",
      unitNumber: "101",
      senderRole: "LANDLORD",
      senderName: "Alice",
      body: "Checking in on the kitchen sink repair!",
      messageType: "CHAT",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Automation rule create + toggle
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("automations").doc("auto_1").set({
      userId: ALICE_UID,
      title: "5-Day Rent Reminder",
      triggerType: "PAYMENT_REMINDER",
      daysOffset: 5,
      templateBody: "Hi {tenant}, rent of {rent} is due on the {dueDay}th.",
      enabled: true,
      sentCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("automations").doc("auto_1").update({
      enabled: false,
      sentCount: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Shadow update attack with ghost field must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("automations").doc("auto_1").update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );
});
