const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "kepala_gudang_1";
const ADMIN_EMAIL = "restuakbarullah8@gmail.com";
const STAFF_GUDANG_UID = "staf_gudang_1";
const STAFF_DEPT_UID = "staf_dept_1";
const STAFF_DEPT_2_UID = "staf_dept_2";
const FINANCE_UID = "finance_1";
const PENDING_UID = "pending_1";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowPast(msAgo = 1000) {
  return new Date(Date.now() - msAgo);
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

async function seedUsers() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = nowPast(10000);
    await db.collection("users").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      displayName: "Kepala Gudang",
      email: ADMIN_EMAIL,
      role: "KEPALA_GUDANG",
      department: "Gudang",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(STAFF_GUDANG_UID).set({
      uid: STAFF_GUDANG_UID,
      displayName: "Staf Gudang",
      email: "gudang@hotel.id",
      role: "STAF_GUDANG",
      department: "Gudang",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(STAFF_DEPT_UID).set({
      uid: STAFF_DEPT_UID,
      displayName: "Chef Kitchen",
      email: "kitchen@hotel.id",
      role: "STAF_DEPARTEMEN",
      department: "Kitchen",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(STAFF_DEPT_2_UID).set({
      uid: STAFF_DEPT_2_UID,
      displayName: "Bartender",
      email: "bar@hotel.id",
      role: "STAF_DEPARTEMEN",
      department: "Bar",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(FINANCE_UID).set({
      uid: FINANCE_UID,
      displayName: "Accounting",
      email: "finance@hotel.id",
      role: "FINANCE",
      department: "Finance",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(PENDING_UID).set({
      uid: PENDING_UID,
      displayName: "Staf Baru",
      email: "baru@hotel.id",
      role: "MENUNGGU_VERIFIKASI",
      active: false,
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

test("Unauthenticated users are denied all access", async () => {
  await seedUsers();
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("items").get());
  await assertFails(unauth.collection("categories").get());
  await assertFails(unauth.collection("users").doc(ADMIN_UID).get());
});

test("Pending unverified user cannot read items or elevate own role", async () => {
  await seedUsers();
  const pending = testEnv.authenticatedContext(PENDING_UID).firestore();
  await assertFails(pending.collection("items").get());
  await assertFails(
    pending.collection("users").doc(PENDING_UID).update({
      role: "KEPALA_GUDANG",
      active: true,
      updatedAt: nowPast(500),
    })
  );
});

test("New staff registers strictly as MENUNGGU_VERIFIKASI", async () => {
  const newUid = "new_user_99";
  const db = testEnv.authenticatedContext(newUid, { email: "staf@hotel.id", email_verified: true }).firestore();
  const ts = nowPast(1000);
  await assertSucceeds(
    db.collection("users").doc(newUid).set({
      uid: newUid,
      displayName: "Staf Baru",
      email: "staf@hotel.id",
      role: "MENUNGGU_VERIFIKASI",
      active: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    db.collection("users").doc("evil_user").set({
      uid: "evil_user",
      displayName: "Hacker",
      email: "evil@hotel.id",
      role: "KEPALA_GUDANG",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Kepala Gudang can manage items, categories, and verify users", async () => {
  await seedUsers();
  const admin = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const ts = nowPast(1000);

  await assertSucceeds(
    admin.collection("items").doc("item_1").set({
      code: "KIT-001",
      name: "Beras Pandan Wangi",
      department: "Kitchen",
      subCategory: "Dry Goods & Groceries",
      unit: "Kg",
      minStock: 20,
      currentStock: 50,
      unitPrice: 16500,
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    admin.collection("users").doc(PENDING_UID).update({
      role: "STAF_GUDANG",
      department: "Gudang",
      active: true,
      updatedAt: nowPast(500),
    })
  );
});

test("Staf Gudang can update stock qty but CANNOT change unitPrice", async () => {
  await seedUsers();
  const ts = nowPast(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("items").doc("item_1").set({
      code: "KIT-001",
      name: "Minyak Goreng",
      department: "Kitchen",
      subCategory: "Dry Goods & Groceries",
      unit: "Liter",
      minStock: 10,
      currentStock: 30,
      unitPrice: 18000,
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const staffGudang = testEnv.authenticatedContext(STAFF_GUDANG_UID).firestore();
  await assertSucceeds(
    staffGudang.collection("items").doc("item_1").update({
      currentStock: 45,
      nearestExpiry: "2027-06-30",
      updatedAt: nowPast(500),
    })
  );
  await assertFails(
    staffGudang.collection("items").doc("item_1").update({
      unitPrice: 25000,
      updatedAt: nowPast(500),
    })
  );
});

test("Staf Departemen can only read/create own requests and cannot approve", async () => {
  await seedUsers();
  const ts = nowPast(5000);
  const reqPayload = {
    requestNumber: "REQ-20261230-001",
    flowType: "Permintaan Kitchen",
    department: "Kitchen",
    requesterId: STAFF_DEPT_UID,
    requesterName: "Chef Kitchen",
    status: "Menunggu Approval",
    deliveryMethod: "Ambil di Gudang",
    totalEstimatedCost: 33000,
    totalApprovedCost: 0,
    items: [
      {
        itemId: "item_1",
        itemCode: "KIT-001",
        itemName: "Beras",
        department: "Kitchen",
        subCategory: "Dry Goods & Groceries",
        unit: "Kg",
        unitPrice: 16500,
        requestedQty: 2,
        approvedQty: 0,
        stockAtRequest: 50,
      },
    ],
    createdAt: ts,
    updatedAt: ts,
  };

  const dept1 = testEnv.authenticatedContext(STAFF_DEPT_UID).firestore();
  const dept2 = testEnv.authenticatedContext(STAFF_DEPT_2_UID).firestore();

  await assertSucceeds(dept1.collection("requests").doc("req_1").set(reqPayload));
  await assertSucceeds(dept1.collection("requests").where("requesterId", "==", STAFF_DEPT_UID).get());
  await assertFails(dept1.collection("requests").get());
  await assertFails(dept2.collection("requests").doc("req_1").get());
  await assertFails(
    dept1.collection("requests").doc("req_1").update({
      status: "Disetujui Penuh",
      updatedAt: nowPast(500),
    })
  );
});

test("Finance has read-only access to reports data and cannot write", async () => {
  await seedUsers();
  const finance = testEnv.authenticatedContext(FINANCE_UID).firestore();
  await assertSucceeds(finance.collection("items").get());
  await assertSucceeds(finance.collection("requests").get());
  await assertSucceeds(finance.collection("opnames").get());
  await assertSucceeds(finance.collection("stock_movements").get());
  await assertFails(
    finance.collection("items").doc("item_x").set({
      code: "X",
      name: "Blocked",
      department: "Kitchen",
      subCategory: "Dry Goods & Groceries",
      unit: "Pcs",
      minStock: 1,
      currentStock: 1,
      unitPrice: 1000,
      createdBy: FINANCE_UID,
      createdAt: nowPast(1000),
      updatedAt: nowPast(1000),
    })
  );
});
