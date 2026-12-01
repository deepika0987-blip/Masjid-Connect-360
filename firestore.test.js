const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";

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

test("Unauthenticated users cannot read or write user profiles or registrations", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Unauthorized",
      preferredLanguage: "en",
      district: "Pune",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("registrations")
      .get()
  );
});

test("Authenticated owner can create and partially update own user profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Maulana Tariq",
      email: "tariq@gmail.com",
      preferredLanguage: "en",
      district: "Pune",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "ur",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / role escalation attempt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future Tamper",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user access to profiles and registrations is denied", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob User",
      preferredLanguage: "en",
      district: "Delhi",
      createdAt: created,
      updatedAt: created,
    });
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("registrations")
      .doc("reg_bob_1")
      .set({
        masjidCode: "MSJ-DL-SOU-009",
        masjidName: "Masjid Bob",
        address: "10 Jamia Nagar",
        stateName: "Delhi",
        district: "South Delhi",
        city: "New Delhi",
        pinCode: "110025",
        latitude: 28.56,
        longitude: 77.28,
        imamName: "Imam Bilal",
        prayerHallCapacity: 300,
        status: "PENDING_HQ",
        createdAt: created,
        updatedAt: created,
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("registrations")
      .get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("registrations")
      .doc("reg_bob_1")
      .update({ masjidName: "Hijacked", updatedAt: new Date(Date.now() - 500) })
  );
});

test("Owner can submit and list Kotlin-mirrored masjid registration without id field", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("registrations")
      .doc("reg_001")
      .set({
        masjidCode: "MSJ-MH-PUN-006",
        masjidName: "Masjid Al-Madina",
        address: "120 MG Road",
        stateName: "Maharashtra",
        district: "Pune",
        city: "Pune",
        pinCode: "411001",
        latitude: 18.5204,
        longitude: 73.8567,
        imamName: "Imam Rashid",
        prayerHallCapacity: 400,
        status: "PENDING_HQ",
        createdAt: now,
        updatedAt: now,
      })
  );

  // List matches FirestoreUserRepository.observeUserRegistrations
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("registrations")
      .get()
  );

  // Reject including @DocumentId `id` inside written document payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("registrations")
      .doc("reg_002")
      .set({
        id: "reg_002",
        masjidCode: "MSJ-MH-PUN-007",
        masjidName: "Masjid Invalid ID Field",
        address: "122 MG Road",
        stateName: "Maharashtra",
        district: "Pune",
        city: "Pune",
        pinCode: "411001",
        latitude: 18.5204,
        longitude: 73.8567,
        imamName: "Imam Rashid",
        prayerHallCapacity: 200,
        status: "PENDING_HQ",
        createdAt: now,
        updatedAt: now,
      })
  );
});

test("Owner can record and update monthly photo inspection metadata; others cannot", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("photoInspections")
      .doc("MSJ-MH-PUN-001_2026-11_FRONT")
      .set({
        masjidId: "MSJ-MH-PUN-001",
        monthKey: "2026-11",
        slotName: "FRONT",
        description: "Front gate freshly painted and clean",
        capturedAtText: "2026-11-28 01:40:12",
        gpsCoordinates: "18.4689, 73.8902",
        storagePath: "inspections/MSJ-MH-PUN-001/2026-11/FRONT_123.jpg",
        downloadUrl: "https://firebasestorage.googleapis.com/v0/b/demo/o/front.jpg",
        uploadedBy: "Imam Rashid",
        status: "SUBMITTED",
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("photoInspections")
      .get()
  );

  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("photoInspections")
      .get()
  );
});

test("Owner can manage expenseThresholds and paymentObligations; cross-user and invalid payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const thresholdRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("expenseThresholds")
    .doc("THR-MSJ-MH-PUN-001");

  await assertSucceeds(
    thresholdRef.set({
      scopeKey: "MSJ-MH-PUN-001",
      monthlyLimitInr: 60000,
      warningRatio: 0.8,
      includePendingBills: true,
      enabled: true,
      updatedBy: "Maulana Tariq",
      updatedAtText: "2026-11-28 02:00",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    thresholdRef.update({
      monthlyLimitInr: 75000,
      warningRatio: 0.85,
      includePendingBills: false,
      enabled: true,
      updatedBy: "Maulana Tariq",
      updatedAtText: "2026-11-28 02:05",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenseThresholds")
      .get()
  );

  const obligationRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("paymentObligations")
    .doc("DUE-101");

  await assertSucceeds(
    obligationRef.set({
      masjidId: "MSJ-MH-PUN-001",
      title: "MSEDCL Utility Bill",
      categoryName: "ELECTRICITY",
      vendorOrPayee: "MSEDCL",
      amountInr: 12450,
      dueDate: "2026-11-30",
      reminderDaysBefore: 4,
      critical: true,
      paid: false,
      notes: "Disconnection warning",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    obligationRef.update({
      paid: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject negative limit
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenseThresholds")
      .doc("THR-BAD")
      .set({
        scopeKey: "MSJ-MH-PUN-002",
        monthlyLimitInr: -100,
        warningRatio: 0.8,
        includePendingBills: true,
        enabled: true,
        updatedBy: "Alice",
        updatedAtText: "2026-11-28 02:00",
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("paymentObligations")
      .get()
  );
});

test("Owner can log and list exportHistory reports and submit worldwide country registrations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("registrations")
      .doc("reg_uk_001")
      .set({
        masjidCode: "MSJ-GR-TOW-009",
        masjidName: "East London Masjid Branch",
        address: "82 Whitechapel Road",
        stateName: "Greater London",
        country: "United Kingdom",
        district: "Tower Hamlets",
        city: "London",
        pinCode: "E1 6AN",
        latitude: 51.5194,
        longitude: -0.0715,
        imamName: "Imam Abdullah",
        prayerHallCapacity: 1200,
        status: "PENDING_HQ",
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("exportHistory")
      .doc("EXP_202611_PDF")
      .set({
        fileName: "MSJ-MH-PUN-001_2026-11_Statement.pdf",
        formatLabel: "PDF",
        mimeType: "application/pdf",
        masjidId: "MSJ-MH-PUN-001",
        scopeTitle: "Masjid-e-Noor Central",
        monthKey: "2026-11",
        consolidated: false,
        exportedByName: "Maulana Tariq Qureshi",
        exportedByRole: "Super Admin / HQ Administrator",
        exportedAtText: "2026-11-29 04:40",
        fileSizeBytes: 18420,
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("exportHistory")
      .get()
  );

  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("exportHistory")
      .get()
  );
});
