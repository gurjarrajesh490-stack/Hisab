const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const PARTNER1_UID = "partner_1_uid";
const PARTNER2_UID = "partner_2_uid";
const PARTNER3_UID = "partner_3_uid";
const OUTSIDER_UID = "outsider_999";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validFleetPayload(ownerUid = PARTNER1_UID, members = [PARTNER1_UID]) {
  const now = new Date(Date.now() - 2000);
  return {
    ownerId: ownerUid,
    fleetName: "Bharat Transport Co.",
    inviteCode: "TRK842",
    partner1Name: "Rajesh",
    partner2Name: "Suresh",
    partner3Name: "Mahesh",
    partner1Uid: ownerUid,
    partner2Uid: "",
    partner3Uid: "",
    memberUids: members,
    createdAt: now,
    updatedAt: now,
  };
}

function validVehiclePayload(fleetId, members = [PARTNER1_UID], uid = PARTNER1_UID) {
  const now = new Date(Date.now() - 2000);
  return {
    fleetId,
    vehicleNumber: "RJ-14-GT-4521",
    modelName: "Tata Prima 12-Tyre",
    driverName: "Ramesh Kumar",
    memberUids: members,
    addedBy: "Rajesh",
    addedByUid: uid,
    createdAt: now,
    updatedAt: now,
  };
}

function validTripPayload(fleetId, vehicleId, members = [PARTNER1_UID], uid = PARTNER1_UID) {
  const now = new Date(Date.now() - 2000);
  return {
    fleetId,
    vehicleId,
    vehicleNumber: "RJ-14-GT-4521",
    dateMillis: Date.now() - 10000,
    dateIso: "2026-12-02",
    partyName: "Shree Cement Ltd",
    fromLocation: "Jaipur",
    toLocation: "Ahmedabad",
    weightTons: 28.5,
    ratePerTon: 1850,
    totalBhada: 52725,
    advanceReceived: 20000,
    balancePending: 32725,
    paymentStatus: "Pending",
    receivedBy: "Partner 1",
    notes: "Bilty #402",
    memberUids: members,
    addedBy: "Rajesh",
    addedByUid: uid,
    createdAt: now,
    updatedAt: now,
  };
}

function validExpensePayload(fleetId, vehicleId, members = [PARTNER1_UID], uid = PARTNER1_UID, includeLitres = true) {
  const now = new Date(Date.now() - 2000);
  const payload = {
    fleetId,
    vehicleId,
    vehicleNumber: "RJ-14-GT-4521",
    dateMillis: Date.now() - 10000,
    dateIso: "2026-12-02",
    category: includeLitres ? "Diesel / Fuel" : "FASTag Recharge",
    amount: includeLitres ? 14500 : 5000,
    paidBy: "Partner 1",
    notes: includeLitres ? "HP Pump Kishangarh" : "Paytm FASTag",
    memberUids: members,
    addedBy: "Rajesh",
    addedByUid: uid,
    createdAt: now,
    updatedAt: now,
  };
  if (includeLitres) {
    payload.litres = 155.5;
  }
  return payload;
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(PARTNER1_UID).get());
  await assertFails(unauthDb.collection("fleets").get());
  await assertFails(unauthDb.collection("fleet_invites").doc("TRK842").get());
  await assertFails(
    unauthDb.collection("fleets").doc("fleet_1").set(validFleetPayload())
  );
});

test("Users collection isolates PII to owner only and blocks list & shadow fields", async () => {
  const p1Db = testEnv.authenticatedContext(PARTNER1_UID).firestore();
  const p2Db = testEnv.authenticatedContext(PARTNER2_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    p1Db.collection("users").doc(PARTNER1_UID).set({
      userId: PARTNER1_UID,
      partnerName: "Rajesh",
      email: "rajesh@example.com",
      activeFleetId: "fleet_1",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner can get & update
  await assertSucceeds(p1Db.collection("users").doc(PARTNER1_UID).get());
  await assertSucceeds(
    p1Db.collection("users").doc(PARTNER1_UID).update({
      partnerName: "Rajesh Gurjar",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Other user cannot get or list
  await assertFails(p2Db.collection("users").doc(PARTNER1_UID).get());
  await assertFails(p1Db.collection("users").get());

  // Shadow field rejected
  await assertFails(
    p1Db.collection("users").doc(PARTNER1_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt rejected
  await assertFails(
    p1Db.collection("users").doc(PARTNER1_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Fleet creation, invite lookup, partner join (up to 3), and outsider denial", async () => {
  const p1Db = testEnv.authenticatedContext(PARTNER1_UID).firestore();
  const p2Db = testEnv.authenticatedContext(PARTNER2_UID).firestore();
  const p3Db = testEnv.authenticatedContext(PARTNER3_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  // Partner 1 creates fleet + invite
  await assertSucceeds(
    p1Db.collection("fleets").doc("fleet_1").set(validFleetPayload())
  );
  await assertSucceeds(
    p1Db.collection("fleet_invites").doc("TRK842").set({
      fleetId: "fleet_1",
      fleetName: "Bharat Transport Co.",
      ownerId: PARTNER1_UID,
      createdAt: new Date(Date.now() - 2000),
    })
  );

  // Invite cannot be listed, only exact-doc get
  await assertFails(p2Db.collection("fleet_invites").get());
  await assertSucceeds(p2Db.collection("fleet_invites").doc("TRK842").get());

  // Unfiltered fleet list query fails; memberUids filtered query succeeds
  await assertFails(p1Db.collection("fleets").get());
  await assertSucceeds(
    p1Db.collection("fleets").where("memberUids", "array-contains", PARTNER1_UID).get()
  );

  // Partner 2 joins via update adding own UID
  await assertSucceeds(
    p2Db.collection("fleets").doc("fleet_1").update({
      memberUids: [PARTNER1_UID, PARTNER2_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Partner 3 joins as 3rd member
  await assertSucceeds(
    p3Db.collection("fleets").doc("fleet_1").update({
      memberUids: [PARTNER1_UID, PARTNER2_UID, PARTNER3_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 4th person (outsider) cannot join (max 3 partners) or read
  await assertFails(
    outsiderDb.collection("fleets").doc("fleet_1").update({
      memberUids: [PARTNER1_UID, PARTNER2_UID, PARTNER3_UID, OUTSIDER_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(outsiderDb.collection("fleets").doc("fleet_1").get());
});

test("Vehicles, Trips, and Expenses: Kotlin-aligned CRUD, queries, and rule validation", async () => {
  const p1Db = testEnv.authenticatedContext(PARTNER1_UID).firestore();
  const p2Db = testEnv.authenticatedContext(PARTNER2_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  const members = [PARTNER1_UID, PARTNER2_UID];
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("fleets").doc("fleet_1").set(
      validFleetPayload(PARTNER1_UID, members)
    );
  });

  // Create vehicle
  await assertSucceeds(
    p1Db.collection("fleets").doc("fleet_1").collection("vehicles").doc("veh_1")
      .set(validVehiclePayload("fleet_1", members, PARTNER1_UID))
  );

  // Create trip (NO id key)
  await assertSucceeds(
    p1Db.collection("fleets").doc("fleet_1").collection("trips").doc("trip_1")
      .set(validTripPayload("fleet_1", "veh_1", members, PARTNER1_UID))
  );

  // Create Diesel expense with litres AND FASTag Recharge without litres
  await assertSucceeds(
    p1Db.collection("fleets").doc("fleet_1").collection("expenses").doc("exp_1")
      .set(validExpensePayload("fleet_1", "veh_1", members, PARTNER1_UID, true))
  );
  await assertSucceeds(
    p2Db.collection("fleets").doc("fleet_1").collection("expenses").doc("exp_2")
      .set(validExpensePayload("fleet_1", "veh_1", members, PARTNER2_UID, false))
  );

  // Partner 2 can list with memberUids filter, unfiltered fails
  await assertSucceeds(
    p2Db.collection("fleets").doc("fleet_1").collection("trips")
      .where("memberUids", "array-contains", PARTNER2_UID).get()
  );
  await assertFails(
    p2Db.collection("fleets").doc("fleet_1").collection("trips").get()
  );

  // Partial update on trip & expense succeeds
  await assertSucceeds(
    p2Db.collection("fleets").doc("fleet_1").collection("trips").doc("trip_1").update({
      paymentStatus: "Paid",
      advanceReceived: 52725,
      balancePending: 0,
      addedBy: "Suresh",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    p1Db.collection("fleets").doc("fleet_1").collection("expenses").doc("exp_1").update({
      amount: 15200,
      litres: 162,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid expense category, extra @DocumentId 'id' field, and future timestamp
  const badCategory = validExpensePayload("fleet_1", "veh_1", members, PARTNER1_UID, false);
  badCategory.category = "Random Unlisted Category";
  await assertFails(
    p1Db.collection("fleets").doc("fleet_1").collection("expenses").doc("exp_bad_cat").set(badCategory)
  );

  const badIdKey = validTripPayload("fleet_1", "veh_1", members, PARTNER1_UID);
  badIdKey.id = "trip_bad_id";
  await assertFails(
    p1Db.collection("fleets").doc("fleet_1").collection("trips").doc("trip_bad_id").set(badIdKey)
  );

  const futureTrip = validTripPayload("fleet_1", "veh_1", members, PARTNER1_UID);
  futureTrip.createdAt = new Date(Date.now() + 60000);
  await assertFails(
    p1Db.collection("fleets").doc("fleet_1").collection("trips").doc("trip_future").set(futureTrip)
  );

  // Outsider cannot read, write, or delete subcollection records
  await assertFails(
    outsiderDb.collection("fleets").doc("fleet_1").collection("trips").doc("trip_1").get()
  );
  await assertFails(
    outsiderDb.collection("fleets").doc("fleet_1").collection("expenses").doc("exp_1").delete()
  );

  // Authorized partner can delete
  await assertSucceeds(
    p2Db.collection("fleets").doc("fleet_1").collection("expenses").doc("exp_2").delete()
  );
});
