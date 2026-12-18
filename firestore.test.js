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
    createdByRole: "warga",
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

  await assertSucceeds(dbA.collection("submissions").doc("sub_1").set(
    validSubmissionPayload(WARGA_A, { attachmentSlots: ["ktp", "pengantar_rtrw"] })
  ));
  await assertSucceeds(
    dbA.collection("submissions")
      .where("userId", "==", WARGA_A)
      .where("createdByRole", "==", "warga")
      .orderBy("createdAt", "desc")
      .limit(25)
      .get()
  );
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
  await assertSucceeds(
    rtOwn.collection("submissions")
      .where("rw", "==", "001")
      .where("rt", "==", "002")
      .where("createdByRole", "==", "warga")
      .orderBy("createdAt", "desc")
      .limit(25)
      .get()
  );
  await assertSucceeds(rtOwn.collection("submissions").doc("sub_1").collection("attachments").get());
  await assertFails(rtOwn.collection("submissions").get());
  await assertFails(rtOther.collection("submissions").doc("sub_1").get());
  await assertFails(rtOther.collection("submissions").doc("sub_1").collection("attachments").get());
  await assertFails(rtOwn.collection("citizens").get());

  // RW cannot read sub_1 before RT verifies it
  await assertFails(rwOwn.collection("submissions").doc("sub_1").get());
  await assertSucceeds(
    rwOwn.collection("submissions")
      .where("rw", "==", "001")
      .where("rtVerified", "==", true)
      .orderBy("createdAt", "desc")
      .limit(25)
      .get()
  );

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
  delete legacyDoc.createdByRole;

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
  await assertFails(delegatedDb.collection("frontOffices").get());
  await assertSucceeds(primaryDb.collection("frontOffices").get());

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
    foDb.collection("submissions")
      .where("rtVerified", "==", true)
      .where("rwVerified", "==", true)
      .orderBy("createdAt", "desc")
      .limit(25)
      .get()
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

  // Supervisor can read own grant doc, cannot list all or self-revoke; only primary admin can list/revoke
  await assertSucceeds(supDb.collection("supervisors").doc(SUPERVISOR_UID).get());
  await assertFails(supDb.collection("supervisors").get());
  await assertFails(supDb.collection("supervisors").doc(SUPERVISOR_UID).delete());
  await assertFails(delegatedDb.collection("supervisors").get());
  await assertSucceeds(primaryDb.collection("supervisors").get());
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
  await assertSucceeds(
    foDb.collection("submissions")
      .where("userId", "==", FRONT_OFFICE_UID)
      .orderBy("createdAt", "desc")
      .limit(25)
      .get()
  );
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
  await assertSucceeds(
    supDb.collection("submissions")
      .where("createdByRole", "==", "front_office")
      .orderBy("createdAt", "desc")
      .limit(25)
      .get()
  );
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

test("Atomic WriteBatch creates submission and attachments together; rejects unlisted slotId or non-initial status", async () => {
  const dbA = testEnv.authenticatedContext(WARGA_A, { email: "a@gmail.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 1000);
  const att = (slotId) => ({
    userId: WARGA_A,
    slotId,
    label: slotId.toUpperCase(),
    mimeType: "image/jpeg",
    base64Data: "0123456789abcdef0123",
    createdAt: now,
  });

  // Valid atomic batch succeeds
  const okBatch = dbA.batch();
  const subRef = dbA.collection("submissions").doc("sub_batch_ok");
  okBatch.set(subRef, validSubmissionPayload(WARGA_A, { attachmentSlots: ["ktp", "kk"] }));
  okBatch.set(subRef.collection("attachments").doc("ktp"), att("ktp"));
  okBatch.set(subRef.collection("attachments").doc("kk"), att("kk"));
  await assertSucceeds(okBatch.commit());

  // Unlisted slotId rejected even if slot name is globally valid
  const unlistedBatch = dbA.batch();
  const subRef2 = dbA.collection("submissions").doc("sub_batch_bad");
  unlistedBatch.set(subRef2, validSubmissionPayload(WARGA_A, { attachmentSlots: ["ktp"] }));
  unlistedBatch.set(subRef2.collection("attachments").doc("kk"), att("kk"));
  await assertFails(unlistedBatch.commit());

  // Uploading attachment after submission moved out of initial status fails
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("submissions").doc("sub_moved").set(
      validSubmissionPayload(WARGA_A, { status: "DIPROSES", attachmentSlots: ["ktp", "kk"] })
    );
  });
  await assertFails(
    dbA.collection("submissions").doc("sub_moved").collection("attachments").doc("kk").set(att("kk"))
  );
});

test("RT cannot list or get Front Office submissions; RW and Admin cannot bypass FO submissions", async () => {
  await seedStaffRoles();
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("submissions").doc("sub_fo_rt").set(validSubmissionPayload(FRONT_OFFICE_UID, {
      status: "MENUNGGU_SUPERVISOR",
      createdByRole: "front_office",
      createdByName: "Petugas FO",
      rw: "001",
      rt: "002",
    }));
  });

  const rtDb = testEnv.authenticatedContext(RT_01_02, { email: "rt12@gmail.com", email_verified: true }).firestore();
  const rwDb = testEnv.authenticatedContext(RW_01, { email: "rw01@gmail.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  // RT list without createdByRole == 'warga' is rejected
  await assertFails(rtDb.collection("submissions").where("rw", "==", "001").where("rt", "==", "002").get());
  await assertFails(rtDb.collection("submissions").doc("sub_fo_rt").get());

  // RW cannot read/update FO submission even if status were tampered
  await assertFails(rwDb.collection("submissions").doc("sub_fo_rt").get());
  await assertFails(rwDb.collection("submissions").doc("sub_fo_rt").update({
    status: "MENUNGGU", rwVerified: true, rwStatementAccepted: true, updatedAt: now,
  }));

  // Admin cannot bypass FO submission into RT/RW-verified citizen path
  await assertFails(adminDb.collection("submissions").doc("sub_fo_rt").update({
    status: "MENUNGGU",
    rtVerified: true, rtVerifiedBy: "Bypass Admin", rtVerifiedAt: now, rtStatementAccepted: true,
    rwVerified: true, rwVerifiedBy: "Bypass Admin", rwVerifiedAt: now, rwStatementAccepted: true,
    bypassedByAdmin: true, bypassReason: "Coba bypass FO", bypassedBy: "Admin", bypassedAt: now,
    updatedAt: now,
  }));
});

test("Demoted Front Office loses access to prior FO submissions while keeping own warga submissions", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    // Note: FRONT_OFFICE_UID intentionally has NO /frontOffices/ grant (demoted)
    await db.collection("submissions").doc("sub_old_fo").set(validSubmissionPayload(FRONT_OFFICE_UID, {
      status: "MENUNGGU_SUPERVISOR",
      createdByRole: "front_office",
      createdByName: "Eks FO",
      attachmentSlots: ["ktp", "kk"],
    }));
    await db.collection("submissions").doc("sub_old_fo").collection("attachments").doc("ktp").set({
      userId: FRONT_OFFICE_UID, slotId: "ktp", label: "KTP", mimeType: "image/jpeg",
      base64Data: "0123456789abcdef0123", createdAt: now,
    });
    await db.collection("submissions").doc("sub_own_warga").set(validSubmissionPayload(FRONT_OFFICE_UID, {
      createdByRole: "warga",
    }));
  });

  const demotedDb = testEnv.authenticatedContext(FRONT_OFFICE_UID, { email: "fo@gmail.com", email_verified: true }).firestore();

  await assertFails(demotedDb.collection("submissions").doc("sub_old_fo").get());
  await assertFails(demotedDb.collection("submissions").doc("sub_old_fo").collection("attachments").doc("ktp").get());
  await assertFails(demotedDb.collection("submissions").doc("sub_old_fo").collection("attachments").get());
  await assertFails(demotedDb.collection("submissions").doc("sub_old_fo").collection("attachments").doc("kk").set({
    userId: FRONT_OFFICE_UID, slotId: "kk", label: "KK", mimeType: "image/jpeg",
    base64Data: "0123456789abcdef0123", createdAt: now,
  }));
  await assertFails(demotedDb.collection("submissions").where("userId", "==", FRONT_OFFICE_UID).get());

  // Own warga submission remains readable and listable
  await assertSucceeds(demotedDb.collection("submissions").doc("sub_own_warga").get());
  await assertSucceeds(
    demotedDb.collection("submissions")
      .where("userId", "==", FRONT_OFFICE_UID)
      .where("createdByRole", "==", "warga")
      .orderBy("createdAt", "desc")
      .limit(25)
      .get()
  );
});

test("Users email spoofing on create, non-admin users list, and settings list are rejected", async () => {
  const now = new Date(Date.now() - 1000);
  const dbA = testEnv.authenticatedContext(WARGA_A, { email: "alice@gmail.com", email_verified: true }).firestore();
  const primaryDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  // Spoofed email on create rejected
  await assertFails(dbA.collection("users").doc(WARGA_A).set({
    userId: WARGA_A, email: "spoofed@gmail.com", displayName: "Alice",
    role: "warga", createdAt: now, updatedAt: now,
  }));
  // Matching email (case-insensitive) succeeds
  await assertSucceeds(dbA.collection("users").doc(WARGA_A).set({
    userId: WARGA_A, email: "Alice@Gmail.com", displayName: "Alice",
    role: "warga", createdAt: now, updatedAt: now,
  }));

  // Non-admin cannot list users even filtered by own userId
  await assertFails(dbA.collection("users").where("userId", "==", WARGA_A).get());
  await assertSucceeds(primaryDb.collection("users").orderBy("displayName").limit(25).get());

  // settings list is rejected even for primary admin; get('office') succeeds
  await assertFails(primaryDb.collection("settings").get());
  await assertSucceeds(dbA.collection("settings").doc("office").get());
});

test("Role grants enforce mutual exclusivity with staffRoles and each other unless removed in same batch", async () => {
  await seedStaffRoles();
  const now = new Date(Date.now() - 1000);
  const primaryDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  const grantFor = (uid, email) => ({
    userId: uid, email, displayName: "User", addedBy: ADMIN_UID, createdAt: now,
  });

  // Cannot grant frontOffices/supervisors/admins to user with active staffRoles
  await assertFails(primaryDb.collection("frontOffices").doc(RT_01_02).set(grantFor(RT_01_02, "rt12@gmail.com")));
  await assertFails(primaryDb.collection("supervisors").doc(RT_01_02).set(grantFor(RT_01_02, "rt12@gmail.com")));
  await assertFails(primaryDb.collection("admins").doc(RT_01_02).set(grantFor(RT_01_02, "rt12@gmail.com")));

  // Succeeds when deleting staffRoles in the same atomic batch
  const swapBatch = primaryDb.batch();
  swapBatch.delete(primaryDb.collection("staffRoles").doc(RT_01_02));
  swapBatch.set(primaryDb.collection("frontOffices").doc(RT_01_02), grantFor(RT_01_02, "rt12@gmail.com"));
  await assertSucceeds(swapBatch.commit());

  // Cannot assign staffRoles to a user holding frontOffices grant
  await assertFails(primaryDb.collection("staffRoles").doc(RT_01_02).set({
    userId: RT_01_02, email: "rt12@gmail.com", role: "rt", kodeWilayah: "RW01-RT02",
    lingkungan: "Cimenyan I", rw: "001", rt: "002", name: "YANA",
    jabatan: "KETUA RT. 02/01", active: true, assignedBy: ADMIN_UID, updatedAt: now,
  }));

  // Cannot also add supervisors without deleting frontOffices in same batch
  await assertFails(primaryDb.collection("supervisors").doc(RT_01_02).set(grantFor(RT_01_02, "rt12@gmail.com")));
});

test("Terminal SELESAI/DITOLAK submissions lock edits for Front Office and Supervisor while reprint and Admin override work", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("frontOffices").doc(FRONT_OFFICE_UID).set({
      userId: FRONT_OFFICE_UID, email: "fo@gmail.com", displayName: "FO", addedBy: ADMIN_UID, createdAt: now,
    });
    await db.collection("supervisors").doc(SUPERVISOR_UID).set({
      userId: SUPERVISOR_UID, email: "sup@gmail.com", displayName: "Sup", addedBy: ADMIN_UID, createdAt: now,
    });
    await db.collection("submissions").doc("sub_done_warga").set(validSubmissionPayload(WARGA_A, {
      status: "SELESAI", rtVerified: true, rwVerified: true, printCount: 1,
    }));
    await db.collection("submissions").doc("sub_rej_fo").set(validSubmissionPayload(FRONT_OFFICE_UID, {
      status: "DITOLAK", createdByRole: "front_office",
    }));
  });

  const foDb = testEnv.authenticatedContext(FRONT_OFFICE_UID, { email: "fo@gmail.com", email_verified: true }).firestore();
  const supDb = testEnv.authenticatedContext(SUPERVISOR_UID, { email: "sup@gmail.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const t = new Date(Date.now() - 500);

  // FO cannot edit status/notes on SELESAI; CAN reprint
  await assertFails(foDb.collection("submissions").doc("sub_done_warga").update({
    adminNote: "Diubah setelah selesai", updatedAt: t,
  }));
  await assertFails(foDb.collection("submissions").doc("sub_done_warga").update({
    status: "DIPROSES", updatedAt: t,
  }));
  await assertSucceeds(foDb.collection("submissions").doc("sub_done_warga").update({
    printCount: 2, lastPrintedAt: t, updatedAt: t,
  }));

  // Supervisor cannot reopen DITOLAK FO submission
  await assertFails(supDb.collection("submissions").doc("sub_rej_fo").update({
    status: "DISETUJUI", updatedAt: t,
  }));

  // Admin can still override both terminal submissions
  await assertSucceeds(adminDb.collection("submissions").doc("sub_done_warga").update({
    adminNote: "Koreksi admin", updatedAt: t,
  }));
  await assertSucceeds(adminDb.collection("submissions").doc("sub_rej_fo").update({
    status: "DIPROSES", adminNote: "Dibuka kembali oleh admin", updatedAt: t,
  }));
});

test("Submission create rejects statusHistory.size() > 1 and blocks active RT/RW staff", async () => {
  await seedStaffRoles();
  const dbA = testEnv.authenticatedContext(WARGA_A, { email: "a@gmail.com", email_verified: true }).firestore();
  const rtDb = testEnv.authenticatedContext(RT_01_02, { email: "rt12@gmail.com", email_verified: true }).firestore();
  const rwDb = testEnv.authenticatedContext(RW_01, { email: "rw01@gmail.com", email_verified: true }).firestore();
  const base = validSubmissionPayload(WARGA_A);

  await assertFails(dbA.collection("submissions").doc("sub_hist2").set({
    ...base,
    statusHistory: [
      base.statusHistory[0],
      { status: "MENUNGGU_RT", note: "Extra", actorName: "A", actorRole: "warga", timestampMillis: Date.now() - 1000 },
    ],
  }));
  await assertFails(rtDb.collection("submissions").doc("sub_by_rt").set(validSubmissionPayload(RT_01_02)));
  await assertFails(rwDb.collection("submissions").doc("sub_by_rw").set(validSubmissionPayload(RW_01)));
});

test("Admin cannot revert Front Office submission to MENUNGGU_RT or MENUNGGU_RW", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("submissions").doc("sub_fo_rev").set(validSubmissionPayload(FRONT_OFFICE_UID, {
      status: "DIPROSES",
      createdByRole: "front_office",
      createdByName: "Petugas FO",
    }));
  });
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  await assertFails(adminDb.collection("submissions").doc("sub_fo_rev").update({
    status: "MENUNGGU_RT", updatedAt: now,
  }));
  await assertFails(adminDb.collection("submissions").doc("sub_fo_rev").update({
    status: "MENUNGGU_RW", updatedAt: now,
  }));
  await assertSucceeds(adminDb.collection("submissions").doc("sub_fo_rev").update({
    status: "MENUNGGU_SUPERVISOR", updatedAt: now,
  }));
});

test("Warga can submit all 12 letter services (parent-first and atomic batch) with up to 5 attachments", async () => {
  const dbA = testEnv.authenticatedContext(WARGA_A, { email: "alice@gmail.com", email_verified: true }).firestore();
  const sampleBase64 = "data_base64_valid_payload_1234567890";
  const now = new Date(Date.now() - 1000);

  const cases = [
    { key: "f07", code: "F.07", name: "Pengajuan BPJS / KIS PBI", slots: ["ktp", "kk", "pendukung_1"] },
    { key: "f09", code: "F.09", name: "Surat Keterangan Kematian", purpose: "Pelaporan Kematian", slots: ["ktp", "ktp_alm", "kk", "pendukung_1"] },
    { key: "f11", code: "F.11", name: "Domisili Tempat Tinggal", slots: ["ktp", "kk", "pengantar_rtrw", "pendukung_1"] },
    { key: "f13_pt", code: "F.13", name: "Domisili Lembaga, Yayasan & Perusahaan", domicileSubtype: "Perseroan Terbatas (PT)", nik: "", slots: ["ktp", "ktp_pimpinan", "sk_pendirian", "pengantar_rtrw", "pendukung_1"] },
    { key: "f13_cv", code: "F.13", name: "Domisili Lembaga, Yayasan & Perusahaan", domicileSubtype: "Persekutuan Commanditer (CV)", nik: "", slots: ["ktp", "ktp_pimpinan", "sk_pendirian", "pengantar_rtrw", "pendukung_1"] },
    { key: "f19", code: "F.19", name: "Keterangan Belum Menikah", slots: ["ktp", "kk", "pendukung_1"] },
    { key: "f20", code: "F.20", name: "Keterangan Janda / Duda", slots: ["ktp", "kk", "akta_cerai", "pendukung_1"] },
    { key: "f22", code: "F.22", name: "SKTM Pendidikan / Sekolah", slots: ["ktp", "kk", "kia", "pendukung_1"] },
    { key: "f23", code: "F.23", name: "Keterangan Penghasilan", slots: ["ktp", "kk", "bukti_penghasilan", "pendukung_1"] },
    { key: "f24", code: "F.24", name: "Surat Keterangan Usaha (SKU)", slots: ["ktp", "kk", "kegiatan_usaha", "pendukung_1"] },
    { key: "f27", code: "F.27", name: "Belum Memiliki Rumah", slots: ["ktp", "kk", "pendukung_1"] },
    { key: "f28", code: "F.28", name: "Domisili Tempat Usaha", slots: ["ktp", "kk", "kegiatan_usaha", "pengantar_rtrw", "pendukung_1"] },
    { key: "f38", code: "F.38", name: "Keterangan Belum Bekerja", slots: ["ktp", "kk", "pendukung_1"] },
  ];

  for (const c of cases) {
    const overrides = {
      trackingCode: `LNT-${c.code.replace(".", "")}-2612-1001`,
      serviceCode: c.code,
      serviceName: c.name,
      attachmentSlots: c.slots,
      ...(c.domicileSubtype ? { domicileSubtype: c.domicileSubtype } : {}),
      ...(c.nik !== undefined ? { nik: c.nik } : {}),
      ...(c.purpose ? { purpose: c.purpose } : {}),
    };

    // 1. Parent-first + batched attachments (matches LanteraRepository.createSubmission)
    const seqRef = dbA.collection("submissions").doc(`sub_seq_${c.key}`);
    await assertSucceeds(seqRef.set(validSubmissionPayload(WARGA_A, overrides)));
    const attBatch = dbA.batch();
    for (const slotId of c.slots) {
      attBatch.set(seqRef.collection("attachments").doc(slotId), {
        userId: WARGA_A,
        slotId,
        label: `Lampiran ${slotId}`,
        mimeType: "image/jpeg",
        base64Data: sampleBase64,
        createdAt: now,
      });
    }
    await assertSucceeds(attBatch.commit());

    // 2. Single atomic WriteBatch (parent + all attachments together)
    const atomicRef = dbA.collection("submissions").doc(`sub_atm_${c.key}`);
    const fullBatch = dbA.batch();
    fullBatch.set(atomicRef, validSubmissionPayload(WARGA_A, overrides));
    for (const slotId of c.slots) {
      fullBatch.set(atomicRef.collection("attachments").doc(slotId), {
        userId: WARGA_A,
        slotId,
        label: `Lampiran ${slotId}`,
        mimeType: "image/jpeg",
        base64Data: sampleBase64,
        createdAt: now,
      });
    }
    await assertSucceeds(fullBatch.commit());
  }
});

test("Blank token email fallback, malformed staffRoles parity, unified RW invite claim, and missing parent guards", async () => {
  const now = new Date(Date.now() - 2000);
  const blankEmailUid = "warga_blank_email";
  const malformedRtUid = "malformed_rt_uid";
  const rwClaimUid = "rw_claim_user";
  const invId = inviteHash("RW25", "SandiRw25!");
  const missingInvId = inviteHash("RW99", "TidakAda");

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("staffRoles").doc(malformedRtUid).set({
      userId: malformedRtUid, email: "m@gmail.com", role: "rt", kodeWilayah: "RW00-RT00",
      rw: "", rt: "", name: "Malformed", jabatan: "KETUA RT", active: true,
      assignedBy: ADMIN_UID, updatedAt: now,
    });
    await db.collection("officialInvites").doc(invId).set({
      role: "rw", kodeWilayah: "RW25", lingkungan: "Cimenyan II", rw: "025", rt: "",
      name: "BUDI SANTOSO", jabatan: "KETUA RW. 25", claimed: false,
      createdBy: ADMIN_UID, createdAt: now,
    });
  });

  // Blank auth token email can create profile with fallback email & submit as warga
  const blankDb = testEnv.authenticatedContext(blankEmailUid, { email: "", email_verified: false }).firestore();
  await assertSucceeds(blankDb.collection("users").doc(blankEmailUid).set({
    userId: blankEmailUid, email: "user@example.com", displayName: "Pengguna",
    role: "warga", createdAt: now, updatedAt: now,
  }));
  await assertSucceeds(blankDb.collection("submissions").doc("sub_blank_email").set(
    validSubmissionPayload(blankEmailUid, { applicantEmail: "warga@example.com", attachmentSlots: [] })
  ));

  // Malformed active RT doc (blank rw/rt) matches client checkStaffRole and does not block Warga submission
  const malformedDb = testEnv.authenticatedContext(malformedRtUid, { email: "m@gmail.com", email_verified: true }).firestore();
  await assertSucceeds(malformedDb.collection("submissions").doc("sub_malformed_rt").set(
    validSubmissionPayload(malformedRtUid, { attachmentSlots: [] })
  ));

  // Unified RW invite claim succeeds without role-tab check
  const rwClaimDb = testEnv.authenticatedContext(rwClaimUid, { email: "rw25@gmail.com", email_verified: true }).firestore();
  const claimBatch = rwClaimDb.batch();
  claimBatch.update(rwClaimDb.collection("officialInvites").doc(invId), {
    claimed: true, claimedBy: rwClaimUid, claimedAt: now,
  });
  claimBatch.set(rwClaimDb.collection("staffRoles").doc(rwClaimUid), {
    userId: rwClaimUid, email: "rw25@gmail.com", role: "rw", kodeWilayah: "RW25",
    lingkungan: "Cimenyan II", rw: "025", rt: "", name: "BUDI SANTOSO",
    jabatan: "KETUA RW. 25", active: true, assignedBy: rwClaimUid,
    inviteId: invId, username: "RW25", firstLoginAt: now, lastLoginAt: now,
    loginCount: 1, updatedAt: now,
  });
  await assertSucceeds(claimBatch.commit());

  // Self-claim against nonexistent invite is cleanly denied
  const dbA = testEnv.authenticatedContext(WARGA_A, { email: "alice@gmail.com", email_verified: true }).firestore();
  await assertFails(dbA.collection("staffRoles").doc(WARGA_A).set({
    userId: WARGA_A, email: "alice@gmail.com", role: "rw", kodeWilayah: "RW99",
    lingkungan: "", rw: "099", rt: "", name: "Fake", jabatan: "KETUA RW. 99",
    active: true, assignedBy: WARGA_A, inviteId: missingInvId, loginCount: 1, updatedAt: now,
  }));

  // Attachment create for nonexistent parent submission is cleanly denied
  await assertFails(dbA.collection("submissions").doc("does_not_exist").collection("attachments").doc("ktp").set({
    userId: WARGA_A, slotId: "ktp", label: "e-KTP", mimeType: "image/jpeg",
    base64Data: "data_base64_valid_payload_1234567890", createdAt: now,
  }));
});

