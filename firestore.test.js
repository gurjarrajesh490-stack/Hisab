const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_rajesh_1";
const OWNER_EMAIL = "owner@example.com";
const STAFF_UID = "staff_driver_1";
const STAFF_EMAIL = "driver1@example.com";
const BLOCKED_STAFF_UID = "staff_blocked_2";
const BLOCKED_STAFF_EMAIL = "blocked@example.com";
const OUTSIDER_UID = "outsider_999";
const OUTSIDER_EMAIL = "outsider@example.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function ownerDb() {
  return testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
}

function staffDb(verified = true) {
  return testEnv
    .authenticatedContext(STAFF_UID, { email: STAFF_EMAIL, email_verified: verified })
    .firestore();
}

function blockedStaffDb() {
  return testEnv
    .authenticatedContext(BLOCKED_STAFF_UID, { email: BLOCKED_STAFF_EMAIL, email_verified: true })
    .firestore();
}

function outsiderDb() {
  return testEnv
    .authenticatedContext(OUTSIDER_UID, { email: OUTSIDER_EMAIL, email_verified: true })
    .firestore();
}

function fleetPayload(approvedEmails = [STAFF_EMAIL]) {
  const now = new Date(Date.now() - 2000);
  return {
    ownerId: OWNER_UID,
    ownerEmail: OWNER_EMAIL,
    ownerName: "Rajesh Malik",
    firmName: "Shree Balaji Transport",
    expenseItems: ["Diesel", "Toll/FASTag", "Driver Bhatta/Khuraki"],
    approvedStaffEmails: approvedEmails,
    setupCompleted: true,
    createdAt: now,
    updatedAt: now,
  };
}

function truckPayload(approvedEmails = [STAFF_EMAIL]) {
  const now = new Date(Date.now() - 2000);
  return {
    ownerId: OWNER_UID,
    truckNumber: "RJ32GE9192",
    modelName: "Tata 12-Tyre",
    driverName: "Ramesh Driver",
    approvedStaffEmails: approvedEmails,
    createdAt: now,
    updatedAt: now,
  };
}

function staffExpensePayload(approvedEmails = [STAFF_EMAIL], status = "PENDING") {
  const now = new Date(Date.now() - 2000);
  return {
    ownerId: OWNER_UID,
    truckId: "truck_1",
    truckNumber: "RJ32GE9192",
    expenseName: "Diesel",
    amount: 5500,
    approvedAmount: 5500,
    dateIso: "2026-12-06",
    dateMillis: Date.now() - 5000,
    note: "HP Pump Jaipur Highway",
    parchiPhotoBase64: "",
    submittedByUid: STAFF_UID,
    submittedByEmail: STAFF_EMAIL,
    submittedByName: "Ramesh Driver",
    submittedByRole: "STAFF",
    status,
    rejectionReason: "",
    reviewedByName: "",
    reviewedAtMillis: 0,
    approvedStaffEmails: approvedEmails,
    createdAt: now,
    updatedAt: now,
  };
}

function bhadaPayload(approvedEmails = [STAFF_EMAIL]) {
  const now = new Date(Date.now() - 2000);
  return {
    ownerId: OWNER_UID,
    truckId: "truck_1",
    truckNumber: "RJ32GE9192",
    partyName: "Shree Cement",
    routeNote: "Jaipur -> Delhi",
    amount: 25000,
    collectionType: "NAGAD_CASH",
    dateIso: "2026-12-06",
    dateMillis: Date.now() - 5000,
    collectedByUid: STAFF_UID,
    collectedByEmail: STAFF_EMAIL,
    collectedByName: "Ramesh Driver",
    collectedByRole: "STAFF",
    approvedStaffEmails: approvedEmails,
    createdAt: now,
    updatedAt: now,
  };
}

function handoverPayload(approvedEmails = [STAFF_EMAIL]) {
  const now = new Date(Date.now() - 2000);
  return {
    ownerId: OWNER_UID,
    truckId: "truck_1",
    truckNumber: "RJ32GE9192",
    amount: 15000,
    mode: "Cash",
    dateIso: "2026-12-06",
    dateMillis: Date.now() - 5000,
    note: "Office mein diya",
    staffUid: STAFF_UID,
    staffEmail: STAFF_EMAIL,
    staffName: "Ramesh Driver",
    status: "PENDING",
    rejectionReason: "",
    reviewedByName: "",
    reviewedAtMillis: 0,
    approvedStaffEmails: approvedEmails,
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated users and unverified emails cannot access fleet or staff data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("fleets").doc(OWNER_UID).set(fleetPayload());
  });

  await assertFails(unauthDb.collection("fleets").doc(OWNER_UID).get());
  await assertFails(unauthDb.collection("staff_access").get());

  // Email spoofing test: matching email but email_verified = false MUST fail
  await assertFails(staffDb(false).collection("fleets").doc(OWNER_UID).get());
});

test("Owner setup, Staff Email ID approval registry, and blocked/outsider denial", async () => {
  const now = new Date(Date.now() - 2000);
  await assertSucceeds(ownerDb().collection("fleets").doc(OWNER_UID).set(fleetPayload([STAFF_EMAIL])));
  await assertSucceeds(
    ownerDb().collection("staff_access").doc("staff_1").set({
      ownerId: OWNER_UID,
      firmName: "Shree Balaji Transport",
      email: STAFF_EMAIL,
      staffName: "Ramesh Driver",
      designation: "Driver",
      status: "APPROVED",
      statusNote: "",
      staffUid: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Staff can query ONLY their own staff_access record by email
  await assertSucceeds(
    staffDb().collection("staff_access").where("email", "==", STAFF_EMAIL).get()
  );
  // Unfiltered staff_access query rejected
  await assertFails(staffDb().collection("staff_access").get());
  // Outsider cannot read staff_1
  await assertFails(outsiderDb().collection("staff_access").doc("staff_1").get());

  // Approved staff can bind own UID, cannot self-modify status
  await assertSucceeds(
    staffDb().collection("staff_access").doc("staff_1").update({
      staffUid: STAFF_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    staffDb().collection("staff_access").doc("staff_1").update({
      status: "BLOCKED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Blocked staff not in approvedStaffEmails cannot read fleet
  await assertFails(blockedStaffDb().collection("fleets").doc(OWNER_UID).get());
});

test("Staff expense workflow: Pending -> Rejected -> Resubmit -> Approved (permanently locked)", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("fleets").doc(OWNER_UID).set(fleetPayload([STAFF_EMAIL]));
    await ctx.firestore().collection("fleets").doc(OWNER_UID).collection("trucks").doc("truck_1").set(truckPayload([STAFF_EMAIL]));
  });

  // Staff cannot submit pre-approved expense
  await assertFails(
    staffDb().collection("fleets").doc(OWNER_UID).collection("expenses").doc("exp_bad")
      .set(staffExpensePayload([STAFF_EMAIL], "APPROVED"))
  );

  // Staff submits valid PENDING expense
  await assertSucceeds(
    staffDb().collection("fleets").doc(OWNER_UID).collection("expenses").doc("exp_1")
      .set(staffExpensePayload([STAFF_EMAIL], "PENDING"))
  );

  // Staff queries fleet expenses with approvedStaffEmails filter (aligned with rules)
  await assertSucceeds(
    staffDb().collection("fleets").doc(OWNER_UID).collection("expenses")
      .where("approvedStaffEmails", "array-contains", STAFF_EMAIL).get()
  );
  // Unfiltered query by staff fails
  await assertFails(
    staffDb().collection("fleets").doc(OWNER_UID).collection("expenses").get()
  );
  // Owner unfiltered query succeeds via ownerId path wildcard
  await assertSucceeds(
    ownerDb().collection("fleets").doc(OWNER_UID).collection("expenses").get()
  );

  // Owner rejects with reason
  await assertSucceeds(
    ownerDb().collection("fleets").doc(OWNER_UID).collection("expenses").doc("exp_1").update({
      status: "REJECTED",
      rejectionReason: "Parchi photo saaf nahi hai, dobara bhejo",
      reviewedByName: "Rajesh Malik",
      reviewedAtMillis: Date.now() - 1000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Staff fixes & resubmits REJECTED expense
  await assertSucceeds(
    staffDb().collection("fleets").doc(OWNER_UID).collection("expenses").doc("exp_1").update({
      amount: 5200,
      approvedAmount: 5200,
      status: "PENDING",
      rejectionReason: "",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner approves with edited amount
  await assertSucceeds(
    ownerDb().collection("fleets").doc(OWNER_UID).collection("expenses").doc("exp_1").update({
      status: "APPROVED",
      approvedAmount: 5000,
      reviewedByName: "Rajesh Malik",
      reviewedAtMillis: Date.now() - 200,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // CRITICAL LOCK: Staff CANNOT edit or delete an APPROVED expense
  await assertFails(
    staffDb().collection("fleets").doc(OWNER_UID).collection("expenses").doc("exp_1").update({
      amount: 9999,
      status: "PENDING",
      rejectionReason: "",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    staffDb().collection("fleets").doc(OWNER_UID).collection("expenses").doc("exp_1").delete()
  );
});

test("Nagad Bhada, Cash Handover verification, and Owner-private Partners & Nikasi", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("fleets").doc(OWNER_UID).set(fleetPayload([STAFF_EMAIL]));
  });

  // Staff records Nagad Bhada Liya
  await assertSucceeds(
    staffDb().collection("fleets").doc(OWNER_UID).collection("bhada_entries").doc("b_1")
      .set(bhadaPayload([STAFF_EMAIL]))
  );

  // Staff submits Cash Handover to Owner
  await assertSucceeds(
    staffDb().collection("fleets").doc(OWNER_UID).collection("cash_handovers").doc("h_1")
      .set(handoverPayload([STAFF_EMAIL]))
  );

  // Owner approves Cash Handover (Paisa Mil Gaya)
  await assertSucceeds(
    ownerDb().collection("fleets").doc(OWNER_UID).collection("cash_handovers").doc("h_1").update({
      status: "APPROVED",
      reviewedByName: "Rajesh Malik",
      reviewedAtMillis: Date.now() - 200,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Owner creates Partner & Owner Nikasi; Staff CANNOT read or write them
  const now = new Date(Date.now() - 1000);
  await assertSucceeds(
    ownerDb().collection("fleets").doc(OWNER_UID).collection("partners").doc("p_1").set({
      ownerId: OWNER_UID,
      partnerName: "Suresh Bhai",
      contactInfo: "9829011223",
      linkedTruckId: "truck_1",
      linkedTruckNumber: "RJ32GE9192",
      sharePercent: 50,
      investmentAmount: 500000,
      notes: "50% truck partner",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    ownerDb().collection("fleets").doc(OWNER_UID).collection("owner_withdrawals").doc("w_1").set({
      ownerId: OWNER_UID,
      amount: 25000,
      dateIso: "2026-12-06",
      dateMillis: Date.now() - 2000,
      mode: "Cash",
      category: "Owner Salary",
      note: "Monthly personal salary",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(staffDb().collection("fleets").doc(OWNER_UID).collection("partners").get());
  await assertFails(staffDb().collection("fleets").doc(OWNER_UID).collection("owner_withdrawals").get());
});

test("Supplier workflow: Email approval, Pending hisab -> Owner Edit / Approve / Reject, and strict isolation", async () => {
  const SUPPLIER_UID = "supplier_diesel_1";
  const SUPPLIER_EMAIL = "pump@example.com";
  const OTHER_SUPPLIER_UID = "supplier_tyre_2";
  const OTHER_SUPPLIER_EMAIL = "tyre@example.com";

  const supplierDb = () =>
    testEnv
      .authenticatedContext(SUPPLIER_UID, { email: SUPPLIER_EMAIL, email_verified: true })
      .firestore();
  const otherSupplierDb = () =>
    testEnv
      .authenticatedContext(OTHER_SUPPLIER_UID, { email: OTHER_SUPPLIER_EMAIL, email_verified: true })
      .firestore();

  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("fleets").doc(OWNER_UID).set({
      ...fleetPayload([STAFF_EMAIL]),
      approvedSupplierEmails: [SUPPLIER_EMAIL],
    });
    await ctx.firestore().collection("fleets").doc(OWNER_UID).collection("trucks").doc("truck_1").set({
      ...truckPayload([STAFF_EMAIL]),
      approvedSupplierEmails: [SUPPLIER_EMAIL],
    });
    await ctx.firestore().collection("supplier_access").doc("sup_1").set({
      ownerId: OWNER_UID,
      firmName: "Shree Balaji Transport",
      email: SUPPLIER_EMAIL,
      supplierName: "Balaji Diesel Pump",
      category: "Diesel Pump",
      status: "APPROVED",
      statusNote: "",
      supplierUid: "",
      createdAt: now,
      updatedAt: now,
    });
  });

  // Approved supplier can read own access record & bind UID, and read trucks
  await assertSucceeds(
    supplierDb().collection("supplier_access").where("email", "==", SUPPLIER_EMAIL).get()
  );
  await assertSucceeds(
    supplierDb().collection("supplier_access").doc("sup_1").update({
      supplierUid: SUPPLIER_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    supplierDb().collection("fleets").doc(OWNER_UID).collection("trucks")
      .where("approvedSupplierEmails", "array-contains", SUPPLIER_EMAIL).get()
  );

  // Supplier CANNOT read Staff expenses, Bhada, Partners, or Owner Nikasi
  await assertFails(supplierDb().collection("fleets").doc(OWNER_UID).collection("expenses").get());
  await assertFails(supplierDb().collection("fleets").doc(OWNER_UID).collection("bhada_entries").get());
  await assertFails(supplierDb().collection("fleets").doc(OWNER_UID).collection("partners").get());

  // Supplier submits PENDING hisab entry
  const baseSupplierEntry = {
    ownerId: OWNER_UID,
    truckId: "truck_1",
    truckNumber: "RJ32GE9192",
    itemTitle: "120L Diesel",
    entryType: "BILL",
    amount: 11200,
    originalAmount: 11200,
    dateIso: "2026-12-06",
    dateMillis: Date.now() - 3000,
    billNumber: "INV-204",
    note: "Full tank highway",
    parchiPhotoBase64: "",
    supplierUid: SUPPLIER_UID,
    supplierEmail: SUPPLIER_EMAIL,
    supplierName: "Balaji Diesel Pump",
    status: "PENDING",
    ownerEdited: false,
    ownerEditNote: "",
    rejectionReason: "",
    reviewedByName: "",
    reviewedAtMillis: 0,
    createdAt: now,
    updatedAt: now,
  };

  // Supplier cannot self-approve
  await assertFails(
    supplierDb().collection("fleets").doc(OWNER_UID).collection("supplier_entries").doc("se_bad")
      .set({ ...baseSupplierEntry, status: "APPROVED" })
  );

  // Valid PENDING submit succeeds
  await assertSucceeds(
    supplierDb().collection("fleets").doc(OWNER_UID).collection("supplier_entries").doc("se_1")
      .set(baseSupplierEntry)
  );

  // Supplier queries own entries; another supplier CANNOT read se_1
  await assertSucceeds(
    supplierDb().collection("fleets").doc(OWNER_UID).collection("supplier_entries")
      .where("supplierEmail", "==", SUPPLIER_EMAIL).get()
  );
  await assertFails(
    otherSupplierDb().collection("fleets").doc(OWNER_UID).collection("supplier_entries").doc("se_1").get()
  );

  // Owner EDITS the supplier entry (preserving originalAmount = 11200, changing amount -> 10800, status -> EDITED)
  await assertSucceeds(
    ownerDb().collection("fleets").doc(OWNER_UID).collection("supplier_entries").doc("se_1").update({
      amount: 10800,
      status: "EDITED",
      ownerEdited: true,
      ownerEditNote: "Rate ₹90/L ke hisab se ₹10,800 adjust kiya",
      reviewedByName: "Rajesh Malik",
      reviewedAtMillis: Date.now() - 800,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Supplier sees the EDITED entry but CANNOT tamper with it
  await assertSucceeds(
    supplierDb().collection("fleets").doc(OWNER_UID).collection("supplier_entries").doc("se_1").get()
  );
  await assertFails(
    supplierDb().collection("fleets").doc(OWNER_UID).collection("supplier_entries").doc("se_1").update({
      amount: 15000,
      status: "PENDING",
      ownerEdited: false,
      rejectionReason: "",
      originalAmount: 15000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner can Approve after editing
  await assertSucceeds(
    ownerDb().collection("fleets").doc(OWNER_UID).collection("supplier_entries").doc("se_1").update({
      status: "APPROVED",
      reviewedByName: "Rajesh Malik",
      reviewedAtMillis: Date.now() - 400,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Owner Rejects a second entry -> Supplier fixes & resubmits
  await assertSucceeds(
    supplierDb().collection("fleets").doc(OWNER_UID).collection("supplier_entries").doc("se_2")
      .set({ ...baseSupplierEntry, itemTitle: "Air Filter", amount: 1800, originalAmount: 1800 })
  );
  await assertSucceeds(
    ownerDb().collection("fleets").doc(OWNER_UID).collection("supplier_entries").doc("se_2").update({
      status: "REJECTED",
      rejectionReason: "Bill number galat hai",
      reviewedByName: "Rajesh Malik",
      reviewedAtMillis: Date.now() - 300,
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    supplierDb().collection("fleets").doc(OWNER_UID).collection("supplier_entries").doc("se_2").update({
      amount: 1650,
      originalAmount: 1650,
      billNumber: "INV-209",
      status: "PENDING",
      ownerEdited: false,
      rejectionReason: "",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Staff salary plans (Monthly, Per Trip, Commission) and Edit Salary rules + Owner Nikasi edit", async () => {
  const now = new Date(Date.now() - 2000);
  await assertSucceeds(ownerDb().collection("fleets").doc(OWNER_UID).set(fleetPayload([STAFF_EMAIL])));

  // Owner creates Staff with Monthly + Commission salary plan
  await assertSucceeds(
    ownerDb().collection("staff_access").doc("staff_sal_1").set({
      ownerId: OWNER_UID,
      firmName: "Shree Balaji Transport",
      email: STAFF_EMAIL,
      staffName: "Suresh Driver",
      designation: "Driver",
      salaryType: "MONTHLY",
      baseSalaryAmount: 18000,
      commissionPercent: 5,
      salaryNote: "18k monthly + 5% bhada commission",
      status: "APPROVED",
      statusNote: "",
      staffUid: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner edits Staff salary to PER_TRIP and COMMISSION
  await assertSucceeds(
    ownerDb().collection("staff_access").doc("staff_sal_1").update({
      staffName: "Suresh Senior Driver",
      designation: "Driver",
      salaryType: "PER_TRIP",
      baseSalaryAmount: 1500,
      commissionPercent: 2.5,
      salaryNote: "1500 per trip + 2.5% commission",
      updatedAt: new Date(Date.now() - 900),
    })
  );

  await assertSucceeds(
    ownerDb().collection("staff_access").doc("staff_sal_1").update({
      staffName: "Suresh Senior Driver",
      designation: "Driver",
      salaryType: "COMMISSION",
      baseSalaryAmount: 0,
      commissionPercent: 12,
      salaryNote: "12% direct bhada commission",
      updatedAt: new Date(Date.now() - 700),
    })
  );

  // Invalid salary type or commission > 100 MUST fail
  await assertFails(
    ownerDb().collection("staff_access").doc("staff_sal_1").update({
      salaryType: "WEEKLY_INVALID",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    ownerDb().collection("staff_access").doc("staff_sal_1").update({
      commissionPercent: 150,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Staff CANNOT edit their own salary
  await assertFails(
    staffDb().collection("staff_access").doc("staff_sal_1").update({
      baseSalaryAmount: 99999,
      commissionPercent: 50,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Owner creates and edits Owner Salary / Personal Nikasi
  await assertSucceeds(
    ownerDb().collection("fleets").doc(OWNER_UID).collection("owner_withdrawals").doc("w_edit_1").set({
      ownerId: OWNER_UID,
      amount: 20000,
      dateIso: "2026-12-06",
      dateMillis: Date.now() - 2000,
      mode: "Cash",
      category: "Owner Salary",
      note: "Initial salary",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    ownerDb().collection("fleets").doc(OWNER_UID).collection("owner_withdrawals").doc("w_edit_1").update({
      amount: 25000,
      dateIso: "2026-12-07",
      dateMillis: Date.now() - 1000,
      mode: "UPI",
      category: "Owner Salary",
      note: "Edited salary",
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("Supplier route driver kharcha (Neemrana/Alwar/Gurugram), Fleet supplierRoutes sync, and Bhada driverKharchaAmount", async () => {
  const now = new Date(Date.now() - 2000);
  await assertSucceeds(
    ownerDb().collection("fleets").doc(OWNER_UID).set({
      ...fleetPayload([STAFF_EMAIL]),
      supplierRoutes: [],
    })
  );

  // Owner adds Supplier with routeLocation, distanceKm, tripDriverKharcha (1200) and salaryDriverKharcha (400)
  await assertSucceeds(
    ownerDb().collection("supplier_access").doc("sup_neemrana").set({
      ownerId: OWNER_UID,
      firmName: "Shree Balaji Transport",
      email: "neemrana@example.com",
      supplierName: "Neemrana Plant",
      category: "Loading Party / Plant",
      routeLocation: "Neemrana",
      distanceKm: 120,
      tripDriverKharcha: 1200,
      salaryDriverKharcha: 400,
      status: "APPROVED",
      statusNote: "",
      supplierUid: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner updates Supplier route driver kharcha (e.g. Gurugram 2000 / 700)
  await assertSucceeds(
    ownerDb().collection("supplier_access").doc("sup_neemrana").update({
      supplierName: "Gurugram Warehouse",
      category: "Loading Party / Plant",
      routeLocation: "Gurugram",
      distanceKm: 220,
      tripDriverKharcha: 2000,
      salaryDriverKharcha: 700,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Negative driver kharcha MUST fail
  await assertFails(
    ownerDb().collection("supplier_access").doc("sup_neemrana").update({
      tripDriverKharcha: -500,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Owner syncs supplierRoutes onto FleetWorkspace for Staff/Owner quick access
  await assertSucceeds(
    ownerDb().collection("fleets").doc(OWNER_UID).update({
      supplierRoutes: [
        {
          supplierId: "sup_neemrana",
          supplierName: "Gurugram Warehouse",
          routeLocation: "Gurugram",
          distanceKm: 220,
          tripDriverKharcha: 2000,
          salaryDriverKharcha: 700,
        },
      ],
      updatedAt: new Date(Date.now() - 700),
    })
  );

  // Owner records Bhada entry linked to Supplier route & driver kharcha
  await assertSucceeds(
    ownerDb().collection("fleets").doc(OWNER_UID).collection("bhada_entries").doc("b_route_1").set({
      ...bhadaPayload([STAFF_EMAIL]),
      collectedByUid: OWNER_UID,
      collectedByEmail: OWNER_EMAIL,
      collectedByName: "Rajesh Malik",
      collectedByRole: "OWNER",
      supplierId: "sup_neemrana",
      supplierName: "Gurugram Warehouse",
      driverEmail: STAFF_EMAIL,
      driverKharchaAmount: 2000,
    })
  );

  // Staff with defaultRouteKharcha succeeds on create & update
  await assertSucceeds(
    ownerDb().collection("staff_access").doc("staff_route_1").set({
      ownerId: OWNER_UID,
      firmName: "Shree Balaji Transport",
      email: STAFF_EMAIL,
      staffName: "Ramesh Driver",
      designation: "Driver",
      salaryType: "MONTHLY",
      baseSalaryAmount: 18000,
      commissionPercent: 5,
      defaultRouteKharcha: 400,
      salaryNote: "18k monthly + route bhatta",
      status: "APPROVED",
      statusNote: "",
      staffUid: "",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Approved Supplier can read ONLY their own bhada_entries via supplierEmail (multi-supplier isolation)", async () => {
  const now = new Date(Date.now() - 2000);
  const SUP1_UID = "sup_rakesh_1";
  const SUP1_EMAIL = "rakesh.party@example.com";
  const SUP2_UID = "sup_other_2";
  const SUP2_EMAIL = "other.party@example.com";

  const sup1Db = () =>
    testEnv.authenticatedContext(SUP1_UID, { email: SUP1_EMAIL, email_verified: true }).firestore();
  const sup2Db = () =>
    testEnv.authenticatedContext(SUP2_UID, { email: SUP2_EMAIL, email_verified: true }).firestore();

  await assertSucceeds(
    ownerDb().collection("fleets").doc(OWNER_UID).set({
      ...fleetPayload([STAFF_EMAIL]),
      approvedSupplierEmails: [SUP1_EMAIL, SUP2_EMAIL],
    })
  );

  // Owner creates trip for Supplier 1 with supplierEmail
  await assertSucceeds(
    ownerDb().collection("fleets").doc(OWNER_UID).collection("bhada_entries").doc("b_sup1").set({
      ...bhadaPayload([STAFF_EMAIL]),
      collectedByUid: OWNER_UID,
      collectedByEmail: OWNER_EMAIL,
      collectedByName: "Rajesh Malik",
      collectedByRole: "OWNER",
      partyName: "Rakesh",
      supplierId: "sup_1",
      supplierName: "Rakesh",
      supplierEmail: SUP1_EMAIL,
      materialType: "Safed Dust",
      billingMode: "PER_TON",
      weightTons: 38.5,
      ratePerTon: 450,
      amount: 17325,
    })
  );

  // Staff creates unloading Nagad entry for Supplier 2 with supplierEmail
  await assertSucceeds(
    staffDb().collection("fleets").doc(OWNER_UID).collection("bhada_entries").doc("b_sup2").set({
      ...bhadaPayload([STAFF_EMAIL]),
      partyName: "Other Party",
      supplierId: "sup_2",
      supplierName: "Other Party",
      supplierEmail: SUP2_EMAIL,
      amount: 12000,
    })
  );

  // Supplier 1 CAN read their own trip (get + scoped list)
  await assertSucceeds(
    sup1Db().collection("fleets").doc(OWNER_UID).collection("bhada_entries").doc("b_sup1").get()
  );
  await assertSucceeds(
    sup1Db()
      .collection("fleets")
      .doc(OWNER_UID)
      .collection("bhada_entries")
      .where("supplierEmail", "==", SUP1_EMAIL)
      .get()
  );

  // Supplier 1 CANNOT read Supplier 2's trip or list unfiltered
  await assertFails(
    sup1Db().collection("fleets").doc(OWNER_UID).collection("bhada_entries").doc("b_sup2").get()
  );
  await assertFails(
    sup1Db().collection("fleets").doc(OWNER_UID).collection("bhada_entries").get()
  );

  // Supplier 2 CANNOT read Supplier 1's trip
  await assertFails(
    sup2Db().collection("fleets").doc(OWNER_UID).collection("bhada_entries").doc("b_sup1").get()
  );

  // Outsider (not in approvedSupplierEmails) CANNOT read Supplier 1's trip
  await assertFails(
    outsiderDb().collection("fleets").doc(OWNER_UID).collection("bhada_entries").doc("b_sup1").get()
  );

  // Owner CAN backfill supplierEmail on an existing bhada_entry
  await assertSucceeds(
    ownerDb().collection("fleets").doc(OWNER_UID).collection("bhada_entries").doc("b_sup1").update({
      supplierEmail: SUP1_EMAIL,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Driver without email (optional login) with fixedTripCommission and dailyFoodAllowance", async () => {
  const now = new Date(Date.now() - 2000);
  await assertSucceeds(ownerDb().collection("fleets").doc(OWNER_UID).set(fleetPayload([])));

  // Owner creates Driver WITHOUT email, with fixed per-trip commission and daily food allowance
  await assertSucceeds(
    ownerDb().collection("staff_access").doc("driver_no_email_1").set({
      ownerId: OWNER_UID,
      firmName: "Shree Balaji Transport",
      email: "",
      staffName: "Mahesh Driver",
      designation: "Driver",
      salaryType: "MONTHLY",
      baseSalaryAmount: 12000,
      commissionPercent: 0,
      fixedTripCommission: 500,
      dailyFoodAllowance: 250,
      defaultRouteKharcha: 0,
      salaryNote: "12k + 500/trip + 250/day khana",
      status: "APPROVED",
      statusNote: "",
      staffUid: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner updates fixedTripCommission and dailyFoodAllowance
  await assertSucceeds(
    ownerDb().collection("staff_access").doc("driver_no_email_1").update({
      staffName: "Mahesh Driver",
      designation: "Driver",
      salaryType: "MONTHLY",
      baseSalaryAmount: 14000,
      commissionPercent: 0,
      fixedTripCommission: 600,
      dailyFoodAllowance: 300,
      salaryNote: "Updated pay",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Outsider or other staff CANNOT read or tamper with no-email driver record
  await assertFails(outsiderDb().collection("staff_access").doc("driver_no_email_1").get());
  await assertFails(staffDb().collection("staff_access").doc("driver_no_email_1").get());
  await assertFails(
    staffDb().collection("staff_access").doc("driver_no_email_1").update({
      staffUid: STAFF_UID,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Negative fixedTripCommission or dailyFoodAllowance MUST fail
  await assertFails(
    ownerDb().collection("staff_access").doc("driver_no_email_1").update({
      fixedTripCommission: -100,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    ownerDb().collection("staff_access").doc("driver_no_email_1").update({
      dailyFoodAllowance: -50,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});




