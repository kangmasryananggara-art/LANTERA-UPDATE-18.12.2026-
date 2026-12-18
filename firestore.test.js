const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const crypto = require("node:crypto");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const WARGA_A = "warga_alice_1";
const WARGA_B = "warga_bob_2";
const RT_01_02 = "rt_01_02_uid";
const RT_02_01 = "rt_02_01_uid";
const RW_01 = "rw_01_uid";
const RW_02 = "rw_02_uid";
const ADMIN_UID = "admin_mekarsari_1";
const ADMIN_EMAIL = "kelurahan.mekarsari2007@gmail.com";
const DELEGATED_ADMIN_UID = "delegated_admin_1";
const FRONT_OFFICE_UID = "front_office_1";
const FRONT_OFFICE_2_UID = "front_office_2";
const SUPERVISOR_UID = "supervisor_1";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function inviteHash(username, password) {
  return crypto
    .createHash("sha256")
    .update(`lantera_mekarsari_invite_v1:${username.trim().toLowerCase()}:${password.trim()}`)
    .digest("hex");
}

function validSubmissionPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    trackingCode: "LNT-202612-1001",
    serviceCode: "F.24",
    serviceName: "Surat Keterangan Usaha",
    applicantName: "Siti Aminah",
    applicantEmail: "siti@example.com",
    applicantWhatsapp: "081234567890",
    nik: "3279014505900001",
    lingkungan: "Cimenyan I",
    rw: "001",
    rt: "002",
    purpose: "Pengajuan KUR Bank BRI",
    formData: { bidang_usaha: "Warung Sembako" },
    attachmentSlots: ["ktp"],
    statusHistory: [
      {
        status: "MENUNGGU_RT",
        note: "Permohonan dikirim oleh pemohon.",
        actorName: "Siti Aminah",
        actorRole: "warga",
        timestampMillis: Date.now() - 2000,
      },
    ],
    status: "MENUNGGU_RT",
    statementAccepted: true,
    printCount: 0,
    rtVerified: false,
    rwVerified: false,
    rtStatementAccepted: false,
    rwStatementAccepted: false,
    bypassedByAdmin: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

async function seedStaffRoles() {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("staffRoles").doc(RT_01_02).set({
      userId: RT_01_02, email: "rt12@gmail.com", role: "rt", kodeWilayah: "RW01-RT02",
      lingkungan: "Cimenyan I", rw: "001", rt: "002", name: "YANA SURYANA",
      jabatan: "KETUA RT. 02/01", active: true, assignedBy: ADMIN_UID, updatedAt: now,
    });
    await db.collection("staffRoles").doc(RT_02_01).set({
      userId: RT_02_01, email: "rt21@gmail.com", role: "rt", kodeWilayah: "RW02-RT01",
      lingkungan: "Cimenyan I", rw: "002", rt: "001", name: "TATANG SURYANA",
      jabatan: "KETUA RT. 01/02", active: true, assignedBy: ADMIN_UID, updatedAt: now,
    });
    await db.collection("staffRoles").doc(RW_01).set({
      userId: RW_01, email: "rw01@gmail.com", role: "rw", kodeWilayah: "RW01",
      lingkungan: "Cimenyan I", rw: "001", rt: "", name: "CICIH SUWIARTI, SE",
      jabatan: "KETUA RW. 01", active: true, assignedBy: ADMIN_UID, updatedAt: now,
    });
    await db.collection("staffRoles").doc(RW_02).set({
      userId: RW_02, email: "rw02@gmail.com", role: "rw", kodeWilayah: "RW02",
      lingkungan: "Cimenyan I", rw: "002", rt: "", name: "UNDANG YUHANA",
      jabatan: "KETUA RW. 02", active: true, assignedBy: ADMIN_UID, updatedAt: now,
    });
  });
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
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
  await assertFails(db.collection("submissions").get());
  await assertFails(db.collection("officials").get());
  await assertFails(db.collection("officialInvites").get());
  await assertFails(db.collection("staffRoles").get());
  await assertFails(db.collection("citizens").get());
  await assertFails(db.collection("submissions").doc("sub_1").set(validSubmissionPayload(WARGA_A)));
});

test("Warga submits at MENUNGGU_RT, cannot bypass RT/RW, cannot self-assign staff role or list officials", async () => {
  const dbA = testEnv.authenticatedContext(WARGA_A, { email: "a@gmail.com", email_verified: true }).firestore();
  const dbB = testEnv.authenticatedContext(WARGA_B, { email: "b@gmail.com", email_verified: true }).firestore();

  await assertSucceeds(dbA.collection("submissions").doc("sub_1").set(validSubmissionPayload(WARGA_A)));
  await assertSucceeds(dbA.collection("submissions").where("userId", "==", WARGA_A).get());
  await assertFails(dbA.collection("submissions").get());
  await assertFails(dbB.collection("submissions").doc("sub_1").get());
  await assertFails(dbA.collection("officials").get());
  await assertFails(dbA.collection("officialInvites").get());
  await assertFails(dbA.collection("submissions").doc("sub_bad").set(validSubmissionPayload(WARGA_A, { status: "MENUNGGU" })));
  await assertFails(dbA.collection("submissions").doc("sub_bad2").set(validSubmissionPayload(WARGA_A, { rtVerified: true })));
  await assertFails(dbA.collection("submissions").doc("sub_f08").set(validSubmissionPayload(WARGA_A, { serviceCode: "F.08" })));
  await assertSucceeds(dbA.collection("submissions").doc("sub_1").collection("attachments").doc("pengantar_rtrw").set({
    userId: WARGA_A, slotId: "pengantar_rtrw", label: "Surat Pengantar RT / RW", mimeType: "image/jpeg",
    base64Data: "0123456789abcdef0123", createdAt: new Date(Date.now() - 1000),
  }));
  await assertFails(dbA.collection("submissions").doc("sub_1").collection("attachments").doc("slot_tidak_valid").set({
    userId: WARGA_A, slotId: "slot_tidak_valid", label: "Invalid", mimeType: "image/jpeg",
    base64Data: "0123456789abcdef0123", createdAt: new Date(Date.now() - 1000),
  }));
  await assertFails(dbA.collection("submissions").doc("sub_1").update({ status: "MENUNGGU_RW", rtVerified: true, rtStatementAccepted: true, updatedAt: new Date(Date.now() - 500) }));
  await assertFails(dbA.collection("staffRoles").doc(WARGA_A).set({
    userId: WARGA_A, email: "a@gmail.com", role: "rt", kodeWilayah: "RW01-RT02",
    rw: "001", rt: "002", name: "Fake", jabatan: "RT", active: true, assignedBy: WARGA_A,
    updatedAt: new Date(Date.now() - 500),
  }));
});

test("RT/RW strict territory isolation, RW waits for RT, statement required, no editing applicant data", async () => {
  await seedStaffRoles();
  const now = new Date(Date.now() - 1000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("submissions").doc("sub_1").set(validSubmissionPayload(WARGA_A));
    await db.collection("submissions").doc("sub_1").collection("attachments").doc("ktp").set({
      userId: WARGA_A, slotId: "ktp", label: "KTP", mimeType: "image/jpeg",
      base64Data: "0123456789abcdef0123", createdAt: now,
    });
  });

  const rtOwn = testEnv.authenticatedContext(RT_01_02, { email: "rt12@gmail.com", email_verified: true }).firestore();
  const rtOther = testEnv.authenticatedContext(RT_02_01, { email: "rt21@gmail.com", email_verified: true }).firestore();
  const rwOwn = testEnv.authenticatedContext(RW_01, { email: "rw01@gmail.com", email_verified: true }).firestore();
  const rwOther = testEnv.authenticatedContext(RW_02, { email: "rw02@gmail.com", email_verified: true }).firestore();

  // RT own can query & read submission + attachment; other RT cannot
  await assertSucceeds(rtOwn.collection("submissions").where("rw", "==", "001").where("rt", "==", "002").get());
  await assertSucceeds(rtOwn.collection("submissions").doc("sub_1").collection("attachments").get());
  await assertFails(rtOwn.collection("submissions").get());
  await assertFails(rtOther.collection("submissions").doc("sub_1").get());
  await assertFails(rtOther.collection("submissions").doc("sub_1").collection("attachments").get());
  await assertFails(rtOwn.collection("citizens").get());

  // RW cannot read sub_1 before RT verifies it
  await assertFails(rwOwn.collection("submissions").doc("sub_1").get());
  await assertSucceeds(rwOwn.collection("submissions").where("rw", "==", "001").where("rtVerified", "==", true).get());

  // RT cannot approve without rtStatementAccepted
  await assertFails(rtOwn.collection("submissions").doc("sub_1").update({
    status: "MENUNGGU_RW", rtVerified: true, rtStatementAccepted: false, updatedAt: new Date(Date.now() - 500),
  }));

  // RT cannot edit applicantName or jump straight to MENUNGGU
  await assertFails(rtOwn.collection("submissions").doc("sub_1").update({
    status: "MENUNGGU_RW", rtVerified: true, rtStatementAccepted: true, applicantName: "Tampered", updatedAt: new Date(Date.now() - 500),
  }));
  await assertFails(rtOwn.collection("submissions").doc("sub_1").update({
    status: "MENUNGGU", rtVerified: true, rtStatementAccepted: true, updatedAt: new Date(Date.now() - 500),
  }));

  // RT approves properly
  await assertSucceeds(rtOwn.collection("submissions").doc("sub_1").update({
    status: "MENUNGGU_RW",
    rtVerified: true,
    rtVerifiedBy: "YANA SURYANA",
    rtVerifiedAt: new Date(Date.now() - 500),
    rtNote: "Data sesuai.",
    rtStatementAccepted: true,
    statusHistory: [...validSubmissionPayload(WARGA_A).statusHistory, {
      status: "MENUNGGU_RW", note: "Diverifikasi RT", actorName: "YANA SURYANA", actorRole: "rt", timestampMillis: Date.now() - 500,
    }],
    updatedAt: new Date(Date.now() - 500),
  }));

  // RT cannot mutate again after moving to MENUNGGU_RW
  await assertFails(rtOwn.collection("submissions").doc("sub_1").update({
    status: "DITOLAK", rtVerified: false, rtNote: "Batal", adminNote: "Batal", updatedAt: new Date(Date.now() - 400),
  }));

  // Now RW own can read & verify; RW other cannot
  await assertSucceeds(rwOwn.collection("submissions").doc("sub_1").get());
  await assertSucceeds(rwOwn.collection("submissions").doc("sub_1").collection("attachments").get());
  await assertFails(rwOther.collection("submissions").doc("sub_1").get());

  // RW approves without statement fails
  await assertFails(rwOwn.collection("submissions").doc("sub_1").update({
    status: "MENUNGGU", rwVerified: true, rwStatementAccepted: false, updatedAt: new Date(Date.now() - 300),
  }));

  // RW approves properly
  await assertSucceeds(rwOwn.collection("submissions").doc("sub_1").update({
    status: "MENUNGGU",
    rwVerified: true,
    rwVerifiedBy: "CICIH SUWIARTI, SE",
    rwVerifiedAt: new Date(Date.now() - 300),
    rwNote: "Disetujui RW 01.",
    rwStatementAccepted: true,
    statusHistory: [...validSubmissionPayload(WARGA_A).statusHistory, {
      status: "MENUNGGU", note: "Diverifikasi RW", actorName: "CICIH SUWIARTI, SE", actorRole: "rw", timestampMillis: Date.now() - 300,
    }],
    updatedAt: new Date(Date.now() - 300),
  }));
});

test("Admin cannot skip RT/RW directly without bypass, and can bypass with reason then process and print", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("submissions").doc("sub_1").set(validSubmissionPayload(WARGA_A));
  });
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  // Direct jump to DIPROSES or DISETUJUI fails while awaiting RT
  await assertFails(adminDb.collection("submissions").doc("sub_1").update({
    status: "DIPROSES", updatedAt: new Date(Date.now() - 800),
  }));
  await assertFails(adminDb.collection("submissions").doc("sub_1").update({
    status: "DISETUJUI", updatedAt: new Date(Date.now() - 800),
  }));

  // Bypass without reason fails
  await assertFails(adminDb.collection("submissions").doc("sub_1").update({
    status: "MENUNGGU", rtVerified: true, rwVerified: true, bypassedByAdmin: true, bypassReason: "",
    updatedAt: new Date(Date.now() - 700),
  }));

  // Bypass with reason succeeds
  const t = new Date(Date.now() - 600);
  await assertSucceeds(adminDb.collection("submissions").doc("sub_1").update({
    status: "MENUNGGU",
    rtVerified: true, rtVerifiedBy: "Bypass Admin", rtVerifiedAt: t, rtNote: "Ketua RT sedang di luar kota", rtStatementAccepted: true,
    rwVerified: true, rwVerifiedBy: "Bypass Admin", rwVerifiedAt: t, rwNote: "Ketua RT sedang di luar kota", rwStatementAccepted: true,
    bypassedByAdmin: true, bypassReason: "Ketua RT sedang di luar kota", bypassedBy: "Admin", bypassedAt: t,
    updatedAt: t,
  }));

  // Now admin can approve and print
  await assertSucceeds(adminDb.collection("submissions").doc("sub_1").update({
    status: "DISETUJUI", letterNumber: "", adminNote: "Siap diambil.", updatedAt: new Date(Date.now() - 400),
  }));
  await assertSucceeds(adminDb.collection("submissions").doc("sub_1").update({
    printCount: 1, lastPrintedAt: new Date(Date.now() - 200), updatedAt: new Date(Date.now() - 200),
  }));
});

test("Atomic SHA-256 invite claim grants exact staffRole once and blocks replay or role tampering", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const wargaADb = testEnv.authenticatedContext(WARGA_A, { email: "a@gmail.com", email_verified: true }).firestore();
  const wargaBDb = testEnv.authenticatedContext(WARGA_B, { email: "b@gmail.com", email_verified: true }).firestore();

  const id = inviteHash("3279010101800001", "3279010101800001");
  const now = new Date(Date.now() - 2000);
  await assertSucceeds(adminDb.collection("officialInvites").doc(id).set({
    role: "rt", kodeWilayah: "RW01-RT02", lingkungan: "Cimenyan I",
    rw: "001", rt: "002", name: "YANA SURYANA", jabatan: "KETUA RT. 02/01",
    claimed: false, createdBy: ADMIN_UID, createdAt: now,
  }));

  // Non-admin cannot list invites or get a wrong/nonexistent hash
  await assertFails(wargaADb.collection("officialInvites").get());
  await assertFails(wargaADb.collection("officialInvites").doc(inviteHash("wrong", "wrong")).get());

  // Claim with tampered role (rw instead of rt) fails
  const badBatch = wargaADb.batch();
  badBatch.update(wargaADb.collection("officialInvites").doc(id), {
    claimed: true, claimedBy: WARGA_A, claimedAt: new Date(Date.now() - 1000),
  });
  badBatch.set(wargaADb.collection("staffRoles").doc(WARGA_A), {
    userId: WARGA_A, email: "a@gmail.com", role: "rw", kodeWilayah: "RW01-RT02",
    lingkungan: "Cimenyan I", rw: "001", rt: "002", name: "YANA SURYANA",
    jabatan: "KETUA RT. 02/01", active: true, assignedBy: WARGA_A, inviteId: id,
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertFails(badBatch.commit());

  // Valid atomic claim succeeds
  const okBatch = wargaADb.batch();
  okBatch.update(wargaADb.collection("officialInvites").doc(id), {
    claimed: true, claimedBy: WARGA_A, claimedAt: new Date(Date.now() - 500),
  });
  okBatch.set(wargaADb.collection("staffRoles").doc(WARGA_A), {
    userId: WARGA_A, email: "a@gmail.com", role: "rt", kodeWilayah: "RW01-RT02",
    lingkungan: "Cimenyan I", rw: "001", rt: "002", name: "YANA SURYANA",
    jabatan: "KETUA RT. 02/01", active: true, assignedBy: WARGA_A, inviteId: id,
    updatedAt: new Date(Date.now() - 500),
  });
  await assertSucceeds(okBatch.commit());

  // Second user cannot replay claimed invite
  const replayBatch = wargaBDb.batch();
  replayBatch.update(wargaBDb.collection("officialInvites").doc(id), {
    claimed: true, claimedBy: WARGA_B, claimedAt: new Date(Date.now() - 200),
  });
  replayBatch.set(wargaBDb.collection("staffRoles").doc(WARGA_B), {
    userId: WARGA_B, email: "b@gmail.com", role: "rt", kodeWilayah: "RW01-RT02",
    lingkungan: "Cimenyan I", rw: "001", rt: "002", name: "YANA SURYANA",
    jabatan: "KETUA RT. 02/01", active: true, assignedBy: WARGA_B, inviteId: id,
    updatedAt: new Date(Date.now() - 200),
  });
  await assertFails(replayBatch.commit());
});

test("Legacy MENUNGGU submissions remain processable by admin without bypass and RT/RW can reject with note", async () => {
  await seedStaffRoles();
  const now = new Date(Date.now() - 2000);
  const legacyDoc = validSubmissionPayload(WARGA_A, { status: "MENUNGGU" });
  delete legacyDoc.rtVerified;
  delete legacyDoc.rwVerified;
  delete legacyDoc.rtStatementAccepted;
  delete legacyDoc.rwStatementAccepted;
  delete legacyDoc.bypassedByAdmin;

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("submissions").doc("sub_legacy").set(legacyDoc);
    await ctx.firestore().collection("submissions").doc("sub_rej").set(validSubmissionPayload(WARGA_A));
  });

  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const rtOwn = testEnv.authenticatedContext(RT_01_02, { email: "rt12@gmail.com", email_verified: true }).firestore();

  await assertSucceeds(adminDb.collection("submissions").doc("sub_legacy").update({
    status: "DIPROSES", updatedAt: new Date(Date.now() - 500),
  }));

  // RT reject without note fails; with note >= 3 chars succeeds
  await assertFails(rtOwn.collection("submissions").doc("sub_rej").update({
    status: "DITOLAK", rtVerified: false, rtVerifiedBy: "YANA", rtVerifiedAt: now,
    rtNote: "", adminNote: "", updatedAt: new Date(Date.now() - 400),
  }));
  await assertSucceeds(rtOwn.collection("submissions").doc("sub_rej").update({
    status: "DITOLAK", rtVerified: false, rtVerifiedBy: "YANA", rtVerifiedAt: now,
    rtNote: "Foto KTP buram", adminNote: "Foto KTP buram", updatedAt: new Date(Date.now() - 400),
  }));
});

test("Staff owner can increment own login telemetry safely and cannot tamper with role or count", async () => {
  await seedStaffRoles();
  const rtDb = testEnv.authenticatedContext(RT_01_02, { email: "rt12@gmail.com", email_verified: true }).firestore();
  const otherDb = testEnv.authenticatedContext(RT_02_01, { email: "rt21@gmail.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  const t1 = new Date(Date.now() - 1000);
  // First login telemetry succeeds (0 -> 1, sets firstLoginAt)
  await assertSucceeds(rtDb.collection("staffRoles").doc(RT_01_02).update({
    firstLoginAt: t1, lastLoginAt: t1, loginCount: 1, updatedAt: t1,
  }));

  const t2 = new Date(Date.now() - 500);
  // Subsequent login telemetry succeeds (1 -> 2, leaves firstLoginAt intact)
  await assertSucceeds(rtDb.collection("staffRoles").doc(RT_01_02).update({
    lastLoginAt: t2, loginCount: 2, updatedAt: t2,
  }));

  const t3 = new Date(Date.now() - 200);
  // Skipping loginCount fails
  await assertFails(rtDb.collection("staffRoles").doc(RT_01_02).update({
    lastLoginAt: t3, loginCount: 7, updatedAt: t3,
  }));
  // Overwriting firstLoginAt fails
  await assertFails(rtDb.collection("staffRoles").doc(RT_01_02).update({
    firstLoginAt: t3, lastLoginAt: t3, loginCount: 3, updatedAt: t3,
  }));
  // Tampering with role fails
  await assertFails(rtDb.collection("staffRoles").doc(RT_01_02).update({
    role: "rw", lastLoginAt: t3, loginCount: 3, updatedAt: t3,
  }));
  // Another staff member cannot update someone else's login count
  await assertFails(otherDb.collection("staffRoles").doc(RT_01_02).update({
    lastLoginAt: t3, loginCount: 3, updatedAt: t3,
  }));
  // Admin can read all staffRoles for recap monitoring
  await assertSucceeds(adminDb.collection("staffRoles").get());
  await assertFails(rtDb.collection("staffRoles").get());
});

test("Only primary admin can manage Front Office grants and delegated admin cannot demote Front Office", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("admins").doc(DELEGATED_ADMIN_UID).set({
      userId: DELEGATED_ADMIN_UID, email: "del@gmail.com", displayName: "Operator",
      addedBy: ADMIN_UID, createdAt: now,
    });
    await db.collection("users").doc(FRONT_OFFICE_UID).set({
      userId: FRONT_OFFICE_UID, email: "fo@gmail.com", displayName: "Petugas FO",
      role: "warga", createdAt: now, updatedAt: now,
    });
  });

  const primaryDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const delegatedDb = testEnv.authenticatedContext(DELEGATED_ADMIN_UID, { email: "del@gmail.com", email_verified: true }).firestore();
  const wargaDb = testEnv.authenticatedContext(WARGA_A, { email: "a@gmail.com", email_verified: true }).firestore();
  const foDb = testEnv.authenticatedContext(FRONT_OFFICE_UID, { email: "fo@gmail.com", email_verified: true }).firestore();

  const grantPayload = {
    userId: FRONT_OFFICE_UID, email: "fo@gmail.com", displayName: "Petugas FO",
    addedBy: ADMIN_UID, createdAt: now,
  };

  // Unauthenticated, warga, and delegated admin cannot grant Front Office
  await assertFails(testEnv.unauthenticatedContext().firestore().collection("frontOffices").doc(FRONT_OFFICE_UID).get());
  await assertFails(wargaDb.collection("frontOffices").doc(FRONT_OFFICE_UID).set({ ...grantPayload, addedBy: WARGA_A }));
  await assertFails(foDb.collection("frontOffices").doc(FRONT_OFFICE_UID).set({ ...grantPayload, addedBy: FRONT_OFFICE_UID }));
  await assertFails(delegatedDb.collection("frontOffices").doc(FRONT_OFFICE_UID).set({ ...grantPayload, addedBy: DELEGATED_ADMIN_UID }));

  // Primary admin can atomically grant Front Office and update display role
  const batch = primaryDb.batch();
  batch.set(primaryDb.collection("frontOffices").doc(FRONT_OFFICE_UID), grantPayload);
  batch.update(primaryDb.collection("users").doc(FRONT_OFFICE_UID), { role: "front_office", updatedAt: new Date(Date.now() - 1000) });
  await assertSucceeds(batch.commit());

  // Front Office can read own grant doc, cannot list all grants or self-revoke
  await assertSucceeds(foDb.collection("frontOffices").doc(FRONT_OFFICE_UID).get());
  await assertFails(foDb.collection("frontOffices").get());
  await assertFails(foDb.collection("frontOffices").doc(FRONT_OFFICE_UID).delete());
  await assertSucceeds(delegatedDb.collection("frontOffices").get());

  // Delegated admin cannot revoke grant or demote Front Office display role
  await assertFails(delegatedDb.collection("frontOffices").doc(FRONT_OFFICE_UID).delete());
  await assertFails(delegatedDb.collection("users").doc(FRONT_OFFICE_UID).update({ role: "rt", updatedAt: new Date(Date.now() - 500) }));

  // Primary admin can revoke
  await assertSucceeds(primaryDb.collection("frontOffices").doc(FRONT_OFFICE_UID).delete());
});

test("Front Office is strictly blocked from citizens, officials, staffRoles, invites, user list, admins, and settings writes", async () => {
  await seedStaffRoles();
  const now = new Date(Date.now() - 2000);
  const invId = inviteHash("RW01-RT02", "secret123");
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("frontOffices").doc(FRONT_OFFICE_UID).set({
      userId: FRONT_OFFICE_UID, email: "fo@gmail.com", displayName: "Petugas FO",
      addedBy: ADMIN_UID, createdAt: now,
    });
    await db.collection("users").doc(FRONT_OFFICE_UID).set({
      userId: FRONT_OFFICE_UID, email: "fo@gmail.com", displayName: "Petugas FO",
      role: "front_office", createdAt: now, updatedAt: now,
    });
    await db.collection("users").doc(WARGA_A).set({
      userId: WARGA_A, email: "a@gmail.com", displayName: "Alice",
      role: "warga", createdAt: now, updatedAt: now,
    });
    await db.collection("citizens").doc("cit_1").set({
      nik: "3279010101900001", fullName: "Alice", gender: "Perempuan",
      religion: "Islam", maritalStatus: "Kawin", lingkungan: "Cimenyan I",
      rw: "001", rt: "002", createdAt: now, updatedAt: now,
    });
    await db.collection("officials").doc("RW01-RT02").set({
      kodeWilayah: "RW01-RT02", role: "rt", rw: "001", rt: "002",
      name: "YANA SURYANA", jabatan: "KETUA RT. 02/01", active: true, updatedAt: now,
    });
    await db.collection("officialInvites").doc(invId).set({
      role: "rt", kodeWilayah: "RW01-RT02", lingkungan: "Cimenyan I",
      rw: "001", rt: "002", name: "YANA SURYANA", jabatan: "KETUA RT. 02/01",
      claimed: false, createdBy: ADMIN_UID, createdAt: now,
    });
    await db.collection("settings").doc("office").set({
      officeName: "Kelurahan Mekarsari", officeAddress: "Jl. Raya Mekarsari",
      officePhone: "0265741001", officeEmail: "kel@banjar.go.id",
      signerTitleLine1: "a.n. Camat Banjar", signerTitleLine2: "Lurah Mekarsari",
      signerName: "ASEP", signerNip: "199207292015071003",
      letterCounter: 10, updatedAt: now,
    });
  });

  const foDb = testEnv.authenticatedContext(FRONT_OFFICE_UID, { email: "fo@gmail.com", email_verified: true }).firestore();

  // Can read office letterhead & own profile
  await assertSucceeds(foDb.collection("settings").doc("office").get());
  await assertSucceeds(foDb.collection("users").doc(FRONT_OFFICE_UID).get());

  // Blocked from citizens
  await assertFails(foDb.collection("citizens").get());
  await assertFails(foDb.collection("citizens").doc("cit_1").get());
  await assertFails(foDb.collection("citizens").doc("cit_new").set({
    nik: "3279010101900002", fullName: "Bob", gender: "Laki-laki",
    religion: "Islam", maritalStatus: "Kawin", lingkungan: "Cimenyan I",
    rw: "001", rt: "002", createdAt: now, updatedAt: now,
  }));

  // Blocked from officials, staffRoles, officialInvites
  await assertFails(foDb.collection("officials").get());
  await assertFails(foDb.collection("officials").doc("RW01-RT02").get());
  await assertFails(foDb.collection("staffRoles").get());
  await assertFails(foDb.collection("staffRoles").doc(RT_01_02).get());
  await assertFails(foDb.collection("officialInvites").get());
  await assertFails(foDb.collection("officialInvites").doc(invId).get());

  // Blocked from self-claiming RT/RW invite even with exact hash
  const claimBatch = foDb.batch();
  claimBatch.update(foDb.collection("officialInvites").doc(invId), {
    claimed: true, claimedBy: FRONT_OFFICE_UID, claimedAt: new Date(Date.now() - 500),
  });
  claimBatch.set(foDb.collection("staffRoles").doc(FRONT_OFFICE_UID), {
    userId: FRONT_OFFICE_UID, email: "fo@gmail.com", role: "rt", kodeWilayah: "RW01-RT02",
    lingkungan: "Cimenyan I", rw: "001", rt: "002", name: "YANA SURYANA",
    jabatan: "KETUA RT. 02/01", active: true, assignedBy: FRONT_OFFICE_UID, inviteId: invId,
    updatedAt: new Date(Date.now() - 500),
  });
  await assertFails(claimBatch.commit());

  // Blocked from listing/reading other users, self-escalating role, reading admins, or writing settings
  await assertFails(foDb.collection("users").get());
  await assertFails(foDb.collection("users").doc(WARGA_A).get());
  await assertFails(foDb.collection("users").doc(FRONT_OFFICE_UID).update({ role: "admin", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(foDb.collection("admins").get());
  await assertFails(foDb.collection("settings").get());
  await assertFails(foDb.collection("settings").doc("office").update({ officeName: "Hacked", updatedAt: new Date(Date.now() - 500) }));
});

test("Front Office sees, verifies, and prints only RT+RW-verified submissions; cannot bypass, revert, or delete", async () => {
  const now = new Date(Date.now() - 3000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("frontOffices").doc(FRONT_OFFICE_UID).set({
      userId: FRONT_OFFICE_UID, email: "fo@gmail.com", displayName: "Petugas FO",
      addedBy: ADMIN_UID, createdAt: now,
    });
    // Pending RT
    await db.collection("submissions").doc("sub_rt").set(validSubmissionPayload(WARGA_A));
    await db.collection("submissions").doc("sub_rt").collection("attachments").doc("ktp").set({
      userId: WARGA_A, slotId: "ktp", label: "KTP", mimeType: "image/jpeg",
      base64Data: "0123456789abcdef0123", createdAt: now,
    });
    // Pending RW (only RT verified)
    await db.collection("submissions").doc("sub_rw").set(validSubmissionPayload(WARGA_A, {
      status: "MENUNGGU_RW", rtVerified: true, rtStatementAccepted: true, rwVerified: false,
    }));
    // Ready (both RT & RW verified)
    await db.collection("submissions").doc("sub_ready").set(validSubmissionPayload(WARGA_A, {
      status: "MENUNGGU", rtVerified: true, rtStatementAccepted: true,
      rwVerified: true, rwStatementAccepted: true,
    }));
    await db.collection("submissions").doc("sub_ready").collection("attachments").doc("ktp").set({
      userId: WARGA_A, slotId: "ktp", label: "KTP", mimeType: "image/jpeg",
      base64Data: "0123456789abcdef0123", createdAt: now,
    });
  });

  const foDb = testEnv.authenticatedContext(FRONT_OFFICE_UID, { email: "fo@gmail.com", email_verified: true }).firestore();

  // Cannot run unfiltered query or read unverified submissions/attachments
  await assertFails(foDb.collection("submissions").get());
  await assertFails(foDb.collection("submissions").where("rtVerified", "==", true).get());
  await assertFails(foDb.collection("submissions").doc("sub_rt").get());
  await assertFails(foDb.collection("submissions").doc("sub_rw").get());
  await assertFails(foDb.collection("submissions").doc("sub_rt").collection("attachments").get());

  // Cannot bypass RT/RW verification
  await assertFails(foDb.collection("submissions").doc("sub_rt").update({
    status: "MENUNGGU", rtVerified: true, rwVerified: true, bypassedByAdmin: true,
    bypassReason: "Coba bypass", updatedAt: new Date(Date.now() - 2000),
  }));
  await assertFails(foDb.collection("submissions").doc("sub_rw").update({
    status: "DIPROSES", updatedAt: new Date(Date.now() - 2000),
  }));

  // Can query filtered RT+RW-verified submissions & read doc + attachments
  await assertSucceeds(
    foDb.collection("submissions").where("rtVerified", "==", true).where("rwVerified", "==", true).get()
  );
  await assertSucceeds(foDb.collection("submissions").doc("sub_ready").get());
  await assertSucceeds(foDb.collection("submissions").doc("sub_ready").collection("attachments").get());

  // Cannot print while still MENUNGGU
  await assertFails(foDb.collection("submissions").doc("sub_ready").update({
    printCount: 1, lastPrintedAt: new Date(Date.now() - 1800), updatedAt: new Date(Date.now() - 1800),
  }));

  // Cannot revert status back to MENUNGGU_RT or MENUNGGU_RW, or tamper with rtVerified
  await assertFails(foDb.collection("submissions").doc("sub_ready").update({
    status: "MENUNGGU_RW", updatedAt: new Date(Date.now() - 1700),
  }));
  await assertFails(foDb.collection("submissions").doc("sub_ready").update({
    status: "MENUNGGU_RT", updatedAt: new Date(Date.now() - 1700),
  }));
  await assertFails(foDb.collection("submissions").doc("sub_ready").update({
    rtVerified: false, updatedAt: new Date(Date.now() - 1700),
  }));

  // Can advance status MENUNGGU -> DIPROSES -> DISETUJUI -> SELESAI with letter number & note
  await assertSucceeds(foDb.collection("submissions").doc("sub_ready").update({
    status: "DIPROSES",
    adminNote: "Sedang diverifikasi Front Office.",
    statusHistory: [...validSubmissionPayload(WARGA_A).statusHistory, {
      status: "DIPROSES", note: "Diproses FO", actorName: "Petugas FO", actorRole: "front_office", timestampMillis: Date.now() - 1500,
    }],
    updatedAt: new Date(Date.now() - 1500),
  }));
  await assertSucceeds(foDb.collection("submissions").doc("sub_ready").update({
    status: "DISETUJUI",
    letterNumber: "470 / 12 / 2026",
    adminNote: "Siap dicetak.",
    updatedAt: new Date(Date.now() - 1200),
  }));

  // Can record print count once DISETUJUI, and cannot skip count
  await assertSucceeds(foDb.collection("submissions").doc("sub_ready").update({
    printCount: 1, lastPrintedAt: new Date(Date.now() - 1000), updatedAt: new Date(Date.now() - 1000),
  }));
  await assertFails(foDb.collection("submissions").doc("sub_ready").update({
    printCount: 5, lastPrintedAt: new Date(Date.now() - 900), updatedAt: new Date(Date.now() - 900),
  }));

  // Can mark SELESAI and reprint
  await assertSucceeds(foDb.collection("submissions").doc("sub_ready").update({
    status: "SELESAI", adminNote: "Sudah diambil warga.", updatedAt: new Date(Date.now() - 800),
  }));
  await assertSucceeds(foDb.collection("submissions").doc("sub_ready").update({
    printCount: 2, lastPrintedAt: new Date(Date.now() - 600), updatedAt: new Date(Date.now() - 600),
  }));

  // Cannot delete submissions or attachments
  await assertFails(foDb.collection("submissions").doc("sub_ready").delete());
  await assertFails(foDb.collection("submissions").doc("sub_ready").collection("attachments").doc("ktp").delete());
});

test("Only primary admin can manage Supervisor grants atomically and delegated admin cannot demote Supervisor", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("admins").doc(DELEGATED_ADMIN_UID).set({
      userId: DELEGATED_ADMIN_UID, email: "del@gmail.com", displayName: "Operator",
      addedBy: ADMIN_UID, createdAt: now,
    });
    await db.collection("frontOffices").doc(SUPERVISOR_UID).set({
      userId: SUPERVISOR_UID, email: "sup@gmail.com", displayName: "Supervisor FO",
      addedBy: ADMIN_UID, createdAt: now,
    });
    await db.collection("users").doc(SUPERVISOR_UID).set({
      userId: SUPERVISOR_UID, email: "sup@gmail.com", displayName: "Supervisor FO",
      role: "front_office", createdAt: now, updatedAt: now,
    });
  });

  const primaryDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const delegatedDb = testEnv.authenticatedContext(DELEGATED_ADMIN_UID, { email: "del@gmail.com", email_verified: true }).firestore();
  const wargaDb = testEnv.authenticatedContext(WARGA_A, { email: "a@gmail.com", email_verified: true }).firestore();
  const supDb = testEnv.authenticatedContext(SUPERVISOR_UID, { email: "sup@gmail.com", email_verified: true }).firestore();

  const grantPayload = {
    userId: SUPERVISOR_UID, email: "sup@gmail.com", displayName: "Supervisor FO",
    addedBy: ADMIN_UID, createdAt: now,
  };

  // Unauthenticated, warga, self, and delegated admin cannot grant Supervisor
  await assertFails(testEnv.unauthenticatedContext().firestore().collection("supervisors").doc(SUPERVISOR_UID).get());
  await assertFails(wargaDb.collection("supervisors").doc(SUPERVISOR_UID).set({ ...grantPayload, addedBy: WARGA_A }));
  await assertFails(supDb.collection("supervisors").doc(SUPERVISOR_UID).set({ ...grantPayload, addedBy: SUPERVISOR_UID }));
  await assertFails(delegatedDb.collection("supervisors").doc(SUPERVISOR_UID).set({ ...grantPayload, addedBy: DELEGATED_ADMIN_UID }));

  // Primary admin promotes atomically: set supervisors, delete frontOffices & admins, update users.role
  const batch = primaryDb.batch();
  batch.set(primaryDb.collection("supervisors").doc(SUPERVISOR_UID), grantPayload);
  batch.delete(primaryDb.collection("frontOffices").doc(SUPERVISOR_UID));
  batch.delete(primaryDb.collection("admins").doc(SUPERVISOR_UID));
  batch.update(primaryDb.collection("users").doc(SUPERVISOR_UID), {
    role: "supervisor", updatedAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(batch.commit());

  // Supervisor can read own grant doc, cannot list all or self-revoke; delegated admin can list but not revoke/demote
  await assertSucceeds(supDb.collection("supervisors").doc(SUPERVISOR_UID).get());
  await assertFails(supDb.collection("supervisors").get());
  await assertFails(supDb.collection("supervisors").doc(SUPERVISOR_UID).delete());
  await assertSucceeds(delegatedDb.collection("supervisors").get());
  await assertFails(delegatedDb.collection("supervisors").doc(SUPERVISOR_UID).delete());
  await assertFails(delegatedDb.collection("users").doc(SUPERVISOR_UID).update({
    role: "warga", updatedAt: new Date(Date.now() - 500),
  }));

  // Primary admin can revoke
  const revokeBatch = primaryDb.batch();
  revokeBatch.delete(primaryDb.collection("supervisors").doc(SUPERVISOR_UID));
  revokeBatch.delete(primaryDb.collection("frontOffices").doc(SUPERVISOR_UID));
  revokeBatch.delete(primaryDb.collection("admins").doc(SUPERVISOR_UID));
  revokeBatch.update(primaryDb.collection("users").doc(SUPERVISOR_UID), {
    role: "warga", updatedAt: new Date(Date.now() - 200),
  });
  await assertSucceeds(revokeBatch.commit());
});

test("Supervisor is strictly blocked from citizens, officials, staffRoles, invites, user list, admins, frontOffices, and settings writes", async () => {
  await seedStaffRoles();
  const now = new Date(Date.now() - 2000);
  const invId = inviteHash("RW01-RT02", "secret456");
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("supervisors").doc(SUPERVISOR_UID).set({
      userId: SUPERVISOR_UID, email: "sup@gmail.com", displayName: "Supervisor FO",
      addedBy: ADMIN_UID, createdAt: now,
    });
    await db.collection("frontOffices").doc(FRONT_OFFICE_UID).set({
      userId: FRONT_OFFICE_UID, email: "fo@gmail.com", displayName: "Petugas FO",
      addedBy: ADMIN_UID, createdAt: now,
    });
    await db.collection("users").doc(SUPERVISOR_UID).set({
      userId: SUPERVISOR_UID, email: "sup@gmail.com", displayName: "Supervisor FO",
      role: "supervisor", createdAt: now, updatedAt: now,
    });
    await db.collection("users").doc(WARGA_A).set({
      userId: WARGA_A, email: "a@gmail.com", displayName: "Alice",
      role: "warga", createdAt: now, updatedAt: now,
    });
    await db.collection("citizens").doc("cit_1").set({
      nik: "3279010101900001", fullName: "Alice", gender: "Perempuan",
      religion: "Islam", maritalStatus: "Kawin", lingkungan: "Cimenyan I",
      rw: "001", rt: "002", createdAt: now, updatedAt: now,
    });
    await db.collection("officials").doc("RW01-RT02").set({
      kodeWilayah: "RW01-RT02", role: "rt", rw: "001", rt: "002",
      name: "YANA SURYANA", jabatan: "KETUA RT. 02/01", active: true, updatedAt: now,
    });
    await db.collection("officialInvites").doc(invId).set({
      role: "rt", kodeWilayah: "RW01-RT02", lingkungan: "Cimenyan I",
      rw: "001", rt: "002", name: "YANA SURYANA", jabatan: "KETUA RT. 02/01",
      claimed: false, createdBy: ADMIN_UID, createdAt: now,
    });
    await db.collection("settings").doc("office").set({
      officeName: "Kelurahan Mekarsari", officeAddress: "Jl. Raya Mekarsari",
      officePhone: "0265741001", officeEmail: "kel@banjar.go.id",
      signerTitleLine1: "a.n. Camat Banjar", signerTitleLine2: "Lurah Mekarsari",
      signerName: "ASEP", signerNip: "199207292015071003",
      letterCounter: 10, updatedAt: now,
    });
  });

  const supDb = testEnv.authenticatedContext(SUPERVISOR_UID, { email: "sup@gmail.com", email_verified: true }).firestore();

  // Allowed: office letterhead & own profile & own supervisor grant
  await assertSucceeds(supDb.collection("settings").doc("office").get());
  await assertSucceeds(supDb.collection("users").doc(SUPERVISOR_UID).get());
  await assertSucceeds(supDb.collection("supervisors").doc(SUPERVISOR_UID).get());

  // Blocked from citizens, officials, staffRoles, officialInvites
  await assertFails(supDb.collection("citizens").get());
  await assertFails(supDb.collection("citizens").doc("cit_1").get());
  await assertFails(supDb.collection("officials").get());
  await assertFails(supDb.collection("officials").doc("RW01-RT02").get());
  await assertFails(supDb.collection("staffRoles").get());
  await assertFails(supDb.collection("staffRoles").doc(RT_01_02).get());
  await assertFails(supDb.collection("officialInvites").get());
  await assertFails(supDb.collection("officialInvites").doc(invId).get());

  // Blocked from self-claiming RT/RW invite
  const claimBatch = supDb.batch();
  claimBatch.update(supDb.collection("officialInvites").doc(invId), {
    claimed: true, claimedBy: SUPERVISOR_UID, claimedAt: new Date(Date.now() - 500),
  });
  claimBatch.set(supDb.collection("staffRoles").doc(SUPERVISOR_UID), {
    userId: SUPERVISOR_UID, email: "sup@gmail.com", role: "rt", kodeWilayah: "RW01-RT02",
    lingkungan: "Cimenyan I", rw: "001", rt: "002", name: "YANA SURYANA",
    jabatan: "KETUA RT. 02/01", active: true, assignedBy: SUPERVISOR_UID, inviteId: invId,
    updatedAt: new Date(Date.now() - 500),
  });
  await assertFails(claimBatch.commit());

  // Blocked from listing/reading other users, self-escalating, admins, frontOffices, settings list/write
  await assertFails(supDb.collection("users").get());
  await assertFails(supDb.collection("users").doc(WARGA_A).get());
  await assertFails(supDb.collection("users").doc(SUPERVISOR_UID).update({ role: "admin", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(supDb.collection("admins").get());
  await assertFails(supDb.collection("frontOffices").get());
  await assertFails(supDb.collection("frontOffices").doc(FRONT_OFFICE_UID).get());
  await assertFails(supDb.collection("settings").get());
  await assertFails(supDb.collection("settings").doc("office").update({ officeName: "Hacked", updatedAt: new Date(Date.now() - 500) }));
});

test("Front Office creates submissions awaiting Supervisor; Supervisor approves/completes/rejects only FO submissions; creator prints after approval", async () => {
  await seedStaffRoles();
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("frontOffices").doc(FRONT_OFFICE_UID).set({
      userId: FRONT_OFFICE_UID, email: "fo@gmail.com", displayName: "Petugas FO",
      addedBy: ADMIN_UID, createdAt: now,
    });
    await db.collection("frontOffices").doc(FRONT_OFFICE_2_UID).set({
      userId: FRONT_OFFICE_2_UID, email: "fo2@gmail.com", displayName: "Petugas FO 2",
      addedBy: ADMIN_UID, createdAt: now,
    });
    await db.collection("supervisors").doc(SUPERVISOR_UID).set({
      userId: SUPERVISOR_UID, email: "sup@gmail.com", displayName: "Supervisor FO",
      addedBy: ADMIN_UID, createdAt: now,
    });
    // RT+RW verified citizen submission (Supervisor must NOT access)
    await db.collection("submissions").doc("sub_citizen").set(validSubmissionPayload(WARGA_A, {
      status: "MENUNGGU", rtVerified: true, rtStatementAccepted: true,
      rwVerified: true, rwStatementAccepted: true,
    }));
    await db.collection("submissions").doc("sub_citizen").collection("attachments").doc("ktp").set({
      userId: WARGA_A, slotId: "ktp", label: "KTP", mimeType: "image/jpeg",
      base64Data: "0123456789abcdef0123", createdAt: now,
    });
  });

  const wargaDb = testEnv.authenticatedContext(WARGA_A, { email: "a@gmail.com", email_verified: true }).firestore();
  const foDb = testEnv.authenticatedContext(FRONT_OFFICE_UID, { email: "fo@gmail.com", email_verified: true }).firestore();
  const fo2Db = testEnv.authenticatedContext(FRONT_OFFICE_2_UID, { email: "fo2@gmail.com", email_verified: true }).firestore();
  const supDb = testEnv.authenticatedContext(SUPERVISOR_UID, { email: "sup@gmail.com", email_verified: true }).firestore();
  const rtDb = testEnv.authenticatedContext(RT_01_02, { email: "rt12@gmail.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  const foPayload = validSubmissionPayload(FRONT_OFFICE_UID, {
    trackingCode: "LNT-202612-2001",
    applicantName: "Budi Santoso",
    applicantEmail: "fo@gmail.com",
    status: "MENUNGGU_SUPERVISOR",
    createdByRole: "front_office",
    createdByName: "Petugas FO",
    rtVerified: false,
    rwVerified: false,
    statusHistory: [{
      status: "MENUNGGU_SUPERVISOR",
      note: "Diajukan oleh Front Office.",
      actorName: "Petugas FO",
      actorRole: "front_office",
      timestampMillis: Date.now() - 4000,
    }],
  });

  // Warga cannot spoof createdByRole or MENUNGGU_SUPERVISOR
  await assertFails(wargaDb.collection("submissions").doc("spoof_1").set(
    validSubmissionPayload(WARGA_A, { createdByRole: "front_office", status: "MENUNGGU_SUPERVISOR" })
  ));
  await assertFails(wargaDb.collection("submissions").doc("spoof_2").set(
    validSubmissionPayload(WARGA_A, { createdByRole: "front_office" })
  ));
  await assertFails(wargaDb.collection("submissions").doc("spoof_3").set(
    validSubmissionPayload(WARGA_A, { status: "MENUNGGU_SUPERVISOR" })
  ));

  // Supervisor cannot create submissions
  await assertFails(supDb.collection("submissions").doc("sup_create_1").set(
    validSubmissionPayload(SUPERVISOR_UID, { status: "MENUNGGU_SUPERVISOR", createdByRole: "front_office" })
  ));
  await assertFails(supDb.collection("submissions").doc("sup_create_2").set(
    validSubmissionPayload(SUPERVISOR_UID)
  ));

  // Front Office cannot create with MENUNGGU_RT, MENUNGGU, DISETUJUI, or rtVerified: true
  await assertFails(foDb.collection("submissions").doc("fo_bad_1").set(
    validSubmissionPayload(FRONT_OFFICE_UID, { status: "MENUNGGU_RT", createdByRole: "front_office" })
  ));
  await assertFails(foDb.collection("submissions").doc("fo_bad_2").set(
    validSubmissionPayload(FRONT_OFFICE_UID, { status: "MENUNGGU", createdByRole: "front_office" })
  ));
  await assertFails(foDb.collection("submissions").doc("fo_bad_3").set(
    validSubmissionPayload(FRONT_OFFICE_UID, { status: "DISETUJUI", createdByRole: "front_office" })
  ));
  await assertFails(foDb.collection("submissions").doc("fo_bad_4").set(
    { ...foPayload, rtVerified: true }
  ));

  // Front Office creates valid submission + attachment
  await assertSucceeds(foDb.collection("submissions").doc("sub_fo").set(foPayload));
  await assertSucceeds(foDb.collection("submissions").doc("sub_fo").collection("attachments").doc("ktp").set({
    userId: FRONT_OFFICE_UID, slotId: "ktp", label: "KTP", mimeType: "image/jpeg",
    base64Data: "0123456789abcdef0123", createdAt: new Date(Date.now() - 3500),
  }));

  // Creator FO can query own & list unfiltered attachments; another FO cannot
  await assertSucceeds(foDb.collection("submissions").where("userId", "==", FRONT_OFFICE_UID).get());
  await assertSucceeds(foDb.collection("submissions").doc("sub_fo").collection("attachments").get());
  await assertFails(fo2Db.collection("submissions").doc("sub_fo").get());
  await assertFails(fo2Db.collection("submissions").doc("sub_fo").collection("attachments").get());

  // Creator FO cannot self-approve, change status, edit data, or print while MENUNGGU_SUPERVISOR
  await assertFails(foDb.collection("submissions").doc("sub_fo").update({
    status: "DIPROSES", updatedAt: new Date(Date.now() - 3000),
  }));
  await assertFails(foDb.collection("submissions").doc("sub_fo").update({
    status: "DISETUJUI", updatedAt: new Date(Date.now() - 3000),
  }));
  await assertFails(foDb.collection("submissions").doc("sub_fo").update({
    status: "DITOLAK", updatedAt: new Date(Date.now() - 3000),
  }));
  await assertFails(foDb.collection("submissions").doc("sub_fo").update({
    applicantName: "Diubah FO", updatedAt: new Date(Date.now() - 3000),
  }));
  await assertFails(foDb.collection("submissions").doc("sub_fo").update({
    printCount: 1, lastPrintedAt: new Date(Date.now() - 3000), updatedAt: new Date(Date.now() - 3000),
  }));

  // RT cannot get or update FO submission
  await assertFails(rtDb.collection("submissions").doc("sub_fo").get());
  await assertFails(rtDb.collection("submissions").doc("sub_fo").update({
    status: "MENUNGGU_RW", rtVerified: true, rtStatementAccepted: true, updatedAt: new Date(Date.now() - 2900),
  }));

  // Supervisor cannot list unfiltered, read/update/print citizen submission, bypass, or delete FO submission
  await assertFails(supDb.collection("submissions").get());
  await assertFails(supDb.collection("submissions").doc("sub_citizen").get());
  await assertFails(supDb.collection("submissions").doc("sub_citizen").collection("attachments").get());
  await assertFails(supDb.collection("submissions").doc("sub_citizen").update({
    status: "DIPROSES", updatedAt: new Date(Date.now() - 2800),
  }));
  await assertFails(supDb.collection("submissions").doc("sub_fo").delete());
  await assertFails(supDb.collection("submissions").doc("sub_fo").collection("attachments").doc("ktp").delete());

  // Supervisor CAN query FO submissions, get doc, list unfiltered attachments
  await assertSucceeds(supDb.collection("submissions").where("createdByRole", "==", "front_office").get());
  await assertSucceeds(supDb.collection("submissions").doc("sub_fo").get());
  await assertSucceeds(supDb.collection("submissions").doc("sub_fo").collection("attachments").get());

  // Supervisor cannot set MENUNGGU_RT, MENUNGGU_RW, MENUNGGU, or tamper createdByRole/rtVerified
  await assertFails(supDb.collection("submissions").doc("sub_fo").update({
    status: "MENUNGGU_RT", updatedAt: new Date(Date.now() - 2700),
  }));
  await assertFails(supDb.collection("submissions").doc("sub_fo").update({
    status: "MENUNGGU", updatedAt: new Date(Date.now() - 2700),
  }));
  await assertFails(supDb.collection("submissions").doc("sub_fo").update({
    createdByRole: "warga", updatedAt: new Date(Date.now() - 2700),
  }));
  await assertFails(supDb.collection("submissions").doc("sub_fo").update({
    rtVerified: true, updatedAt: new Date(Date.now() - 2700),
  }));

  // Full 13-key update payload helper matching LanteraRepository.updateSubmissionStatusAndData
  const fullUpdate = (status, note, letterNumber, offsetMs) => ({
    status,
    adminNote: note,
    letterNumber,
    statusHistory: [...foPayload.statusHistory, {
      status, note, actorName: "Supervisor FO", actorRole: "supervisor", timestampMillis: Date.now() - offsetMs,
    }],
    applicantName: "Budi Santoso",
    applicantWhatsapp: "081234567890",
    nik: "3279014505900001",
    lingkungan: "Cimenyan I",
    rw: "001",
    rt: "002",
    purpose: "Pengajuan KUR Bank BRI",
    formData: { bidang_usaha: "Warung Sembako" },
    updatedAt: new Date(Date.now() - offsetMs),
  });

  // Supervisor transitions: MENUNGGU_SUPERVISOR -> DIPROSES -> DISETUJUI
  await assertSucceeds(supDb.collection("submissions").doc("sub_fo").update(
    fullUpdate("DIPROSES", "Sedang diperiksa Supervisor.", "", 2500)
  ));
  await assertSucceeds(supDb.collection("submissions").doc("sub_fo").update(
    fullUpdate("DISETUJUI", "Disetujui Supervisor, siap cetak.", "470 / 88 / 2026", 2000)
  ));

  // Once DISETUJUI: Supervisor prints (0->1), creator FO reprints (1->2), other FO blocked, creator FO still cannot edit status
  await assertSucceeds(supDb.collection("submissions").doc("sub_fo").update({
    printCount: 1, lastPrintedAt: new Date(Date.now() - 1800), updatedAt: new Date(Date.now() - 1800),
  }));
  await assertSucceeds(foDb.collection("submissions").doc("sub_fo").update({
    printCount: 2, lastPrintedAt: new Date(Date.now() - 1600), updatedAt: new Date(Date.now() - 1600),
  }));
  await assertFails(fo2Db.collection("submissions").doc("sub_fo").update({
    printCount: 3, lastPrintedAt: new Date(Date.now() - 1500), updatedAt: new Date(Date.now() - 1500),
  }));
  await assertFails(foDb.collection("submissions").doc("sub_fo").update({
    status: "SELESAI", updatedAt: new Date(Date.now() - 1400),
  }));

  // Supervisor marks SELESAI, and rejects a second FO submission
  await assertSucceeds(supDb.collection("submissions").doc("sub_fo").update(
    fullUpdate("SELESAI", "Selesai dan diserahkan.", "470 / 88 / 2026", 1200)
  ));
  await assertSucceeds(foDb.collection("submissions").doc("sub_fo_2").set({
    ...foPayload, trackingCode: "LNT-202612-2002",
  }));
  await assertSucceeds(supDb.collection("submissions").doc("sub_fo_2").update(
    fullUpdate("DITOLAK", "Dokumen KTP tidak terbaca.", "", 1000)
  ));

  // Admin cannot set citizen submission to MENUNGGU_SUPERVISOR, but can read/update/print/delete sub_fo
  await assertFails(adminDb.collection("submissions").doc("sub_citizen").update({
    status: "MENUNGGU_SUPERVISOR", updatedAt: new Date(Date.now() - 900),
  }));
  await assertSucceeds(adminDb.collection("submissions").doc("sub_fo").get());
  await assertSucceeds(adminDb.collection("submissions").doc("sub_fo").update({
    printCount: 3, lastPrintedAt: new Date(Date.now() - 800), updatedAt: new Date(Date.now() - 800),
  }));
  await assertSucceeds(adminDb.collection("submissions").doc("sub_fo").delete());
});
