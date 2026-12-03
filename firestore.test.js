const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_001";
const TEACHER_UID = "teacher_002";
const OUTSIDER_UID = "outsider_999";
const CENTER_ID = ADMIN_UID;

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

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated user: denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ADMIN_UID).get());
  await assertFails(unauth.collection("centers").doc(CENTER_ID).get());
  await assertFails(
    unauth.collection("centers").doc(CENTER_ID).collection("students").where("memberUids", "array-contains", ADMIN_UID).get()
  );
});

test("UserProfile: blocks self-assigned ADMIN unless bootstrapped verified email; blocks cross-user reads", async () => {
  const now = pastDate();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID, { email: "teacher@example.com", email_verified: true }).firestore();

  // Cannot self-assign ADMIN
  await assertFails(
    teacherDb.collection("users").doc(TEACHER_UID).set({
      userId: TEACHER_UID,
      email: "teacher@example.com",
      displayName: "Ustoz Karim",
      role: "ADMIN",
      centerId: CENTER_ID,
      subject: "Matematika",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unverified spoofed admin email must fail
  const spoofDb = testEnv.authenticatedContext("spoof_uid", { email: "itkoders@gmail.com", email_verified: false }).firestore();
  await assertFails(
    spoofDb.collection("users").doc("spoof_uid").set({
      userId: "spoof_uid",
      email: "itkoders@gmail.com",
      displayName: "Spoof",
      role: "ADMIN",
      centerId: "spoof_uid",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Legitimate TEACHER profile creation succeeds
  await assertSucceeds(
    teacherDb.collection("users").doc(TEACHER_UID).set({
      userId: TEACHER_UID,
      email: "teacher@example.com",
      displayName: "Ustoz Karim",
      role: "TEACHER",
      centerId: CENTER_ID,
      subject: "Matematika",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Outsider cannot read teacher profile PII
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  await assertFails(outsiderDb.collection("users").doc(TEACHER_UID).get());
});

test("Center & Students: owner creates, teacher in memberUids queries with filter, outsider & unfiltered list denied", async () => {
  const now = pastDate();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: "itkoders@gmail.com", email_verified: true }).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  // Create center with weights summing to 100
  await assertSucceeds(
    adminDb.collection("centers").doc(CENTER_ID).set({
      ownerUid: ADMIN_UID,
      name: "Ta'lim Markazi",
      memberUids: [ADMIN_UID, TEACHER_UID],
      testWeight: 50,
      attendanceWeight: 25,
      homeworkWeight: 25,
      parentPortalEnabled: false,
      version: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Weights != 100 must fail
  await assertFails(
    adminDb.collection("centers").doc(CENTER_ID).update({
      testWeight: 80,
      attendanceWeight: 25,
      homeworkWeight: 25,
      updatedAt: pastDate(1000),
    })
  );

  // Teacher cannot update center weights
  await assertFails(
    teacherDb.collection("centers").doc(CENTER_ID).update({
      testWeight: 60,
      attendanceWeight: 20,
      homeworkWeight: 20,
      updatedAt: pastDate(1000),
    })
  );

  // Student creation by teacher (assigned teacherUid == TEACHER_UID)
  const studentRef = teacherDb.collection("centers").doc(CENTER_ID).collection("students").doc("stu_1");
  await assertSucceeds(
    studentRef.set({
      ownerUid: ADMIN_UID,
      teacherUid: TEACHER_UID,
      memberUids: [ADMIN_UID, TEACHER_UID],
      fullName: "Azizbek Rahimov",
      phone: "+998901234567",
      parentPhone: "+998907654321",
      groupId: "grp_1",
      groupName: "Matematika A",
      subject: "Matematika",
      enrolledDate: "2026-11-01",
      monthlyFee: 450000,
      discountPercent: 10,
      version: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Shadow update with ghost field must fail
  await assertFails(
    studentRef.update({
      fullName: "Azizbek R.",
      isVerified: true,
      updatedAt: pastDate(1000),
    })
  );

  // Filtered query succeeds for member; unfiltered fails; outsider fails
  await assertSucceeds(
    teacherDb.collection("centers").doc(CENTER_ID).collection("students")
      .where("memberUids", "array-contains", TEACHER_UID).get()
  );
  await assertFails(
    teacherDb.collection("centers").doc(CENTER_ID).collection("students").get()
  );
  await assertFails(
    outsiderDb.collection("centers").doc(CENTER_ID).collection("students").doc("stu_1").get()
  );
  await assertFails(
    outsiderDb.collection("centers").doc(CENTER_ID).collection("students")
      .where("memberUids", "array-contains", ADMIN_UID).get()
  );
});

test("Tests, Attempts, Attendance, Homework, Payments, Notifications: full parity and future timestamp rejection", async () => {
  const now = pastDate();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: "itkoders@gmail.com", email_verified: true }).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();

  // Future timestamp must fail
  await assertFails(
    teacherDb.collection("centers").doc(CENTER_ID).collection("groups").doc("grp_1").set({
      ownerUid: ADMIN_UID,
      teacherUid: TEACHER_UID,
      memberUids: [ADMIN_UID, TEACHER_UID],
      name: "Matematika A",
      subject: "Matematika",
      teacherName: "Ustoz Karim",
      scheduleDays: "Du-Chor-Ju",
      lessonTime: "15:00",
      version: 1,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: now,
    })
  );

  // Valid group
  await assertSucceeds(
    teacherDb.collection("centers").doc(CENTER_ID).collection("groups").doc("grp_1").set({
      ownerUid: ADMIN_UID,
      teacherUid: TEACHER_UID,
      memberUids: [ADMIN_UID, TEACHER_UID],
      name: "Matematika A",
      subject: "Matematika",
      teacherName: "Ustoz Karim",
      scheduleDays: "Du-Chor-Ju",
      lessonTime: "15:00",
      version: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid attendance
  await assertSucceeds(
    teacherDb.collection("centers").doc(CENTER_ID).collection("attendance").doc("att_1").set({
      ownerUid: ADMIN_UID,
      teacherUid: TEACHER_UID,
      memberUids: [ADMIN_UID, TEACHER_UID],
      studentId: "stu_1",
      groupId: "grp_1",
      date: "2026-11-30",
      monthKey: "2026-11",
      status: "KELDI",
      version: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid homework
  await assertSucceeds(
    teacherDb.collection("centers").doc(CENTER_ID).collection("homework").doc("hw_1").set({
      ownerUid: ADMIN_UID,
      teacherUid: TEACHER_UID,
      memberUids: [ADMIN_UID, TEACHER_UID],
      studentId: "stu_1",
      groupId: "grp_1",
      assignedDate: "2026-11-30",
      title: "Logarifmlar",
      content: "1-20 misollar",
      completionStatus: "BAJARILDI",
      readinessScore: 92,
      teacherComment: "A'lo darajada",
      version: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid test
  await assertSucceeds(
    teacherDb.collection("centers").doc(CENTER_ID).collection("tests").doc("tst_1").set({
      ownerUid: ADMIN_UID,
      teacherUid: TEACHER_UID,
      memberUids: [ADMIN_UID, TEACHER_UID],
      title: "Choraklik Nazorat",
      subject: "Matematika",
      groupId: "grp_1",
      durationMinutes: 45,
      questionCount: 2,
      questions: [
        { index: 1, text: "2+2=?", optionA: "3", optionB: "4", optionC: "5", optionD: "6", correctOption: "B", anchorId: "A1" },
        { index: 2, text: "3*3=?", optionA: "6", optionB: "9", optionC: "12", optionD: "3", correctOption: "B", anchorId: "" },
      ],
      anchorCalibrated: true,
      version: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid test attempt (attemptKey == docId)
  await assertSucceeds(
    teacherDb.collection("centers").doc(CENTER_ID).collection("testAttempts").doc("att_key_1").set({
      ownerUid: ADMIN_UID,
      teacherUid: TEACHER_UID,
      memberUids: [ADMIN_UID, TEACHER_UID],
      attemptKey: "att_key_1",
      testId: "tst_1",
      testTitle: "Choraklik Nazorat",
      studentId: "stu_1",
      groupId: "grp_1",
      mode: "ONLAYN",
      answers: ["B", "B"],
      correctCount: 2,
      wrongCount: 0,
      percentage: 100.0,
      wrongQuestions: [],
      uncertainQuestions: [],
      raschTheta: 1.45,
      raschSe: 0.62,
      submittedAtEpoch: 1796035000,
      version: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid payment & notification
  await assertSucceeds(
    adminDb.collection("centers").doc(CENTER_ID).collection("payments").doc("pay_1").set({
      ownerUid: ADMIN_UID,
      teacherUid: TEACHER_UID,
      memberUids: [ADMIN_UID, TEACHER_UID],
      studentId: "stu_1",
      studentName: "Azizbek Rahimov",
      monthKey: "2026-11",
      monthlyFee: 450000,
      discountAmount: 45000,
      paidAmount: 405000,
      debtAmount: 0,
      paymentDate: "2026-11-30",
      paymentType: "TOLIQ",
      version: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    teacherDb.collection("centers").doc(CENTER_ID).collection("notifications").doc("notif_1").set({
      ownerUid: ADMIN_UID,
      teacherUid: TEACHER_UID,
      memberUids: [ADMIN_UID, TEACHER_UID],
      studentId: "stu_1",
      studentName: "Azizbek Rahimov",
      type: "TEST",
      title: "Test natijasi tayyor",
      message: "Azizbek Rahimov 100% natija oldi.",
      read: false,
      sentTelegram: false,
      createdAtEpoch: 1796035000,
      version: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("ParentPortal: prevents listing by outsiders, allows secret-keyed get when enabled, blocks raw code leaks", async () => {
  const now = pastDate();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();
  const parentDb = testEnv.authenticatedContext("parent_google_uid").firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const portalKey = "a".repeat(64);
  const disabledKey = "b".repeat(64);

  const buildPayload = (enabled) => ({
    ownerUid: ADMIN_UID,
    teacherUid: TEACHER_UID,
    memberUids: [ADMIN_UID, TEACHER_UID],
    centerId: CENTER_ID,
    centerName: "Ta'lim Markazi",
    studentId: "stu_1",
    studentName: "Azizbek Rahimov",
    groupName: "Matematika A",
    subject: "Matematika",
    teacherName: "Ustoz Karim",
    enrolledDate: "2026-11-01",
    portalLogin: "azizbek.rahimov.482",
    parentPortalEnabled: enabled,
    overallRatingScore: 88.5,
    averageTestPercent: 90.0,
    attendancePercent: 95.0,
    homeworkCompletionPercent: 85.0,
    averageReadinessScore: 86.0,
    raschTheta: 1.25,
    hasRaschTheta: true,
    raschLevelUz: "Yuqori daraja",
    presentCount: 19,
    absentCount: 1,
    lateCount: 0,
    excusedCount: 0,
    currentMonthDue: 405000,
    currentMonthPaid: 405000,
    currentMonthDebt: 0,
    testScoresHistory: [85.0, 90.0],
    recentTestsJson: "[]",
    recentAttendanceJson: "[]",
    recentHomeworkJson: "[]",
    recentPaymentsJson: "[]",
    recentAlertsJson: "[]",
    version: 1,
    createdAt: now,
    updatedAt: now,
  });

  // Member teacher can create enabled and disabled portal snapshots
  await assertSucceeds(teacherDb.collection("parentPortals").doc(portalKey).set(buildPayload(true)));
  await assertSucceeds(teacherDb.collection("parentPortals").doc(disabledKey).set(buildPayload(false)));

  // Unauthenticated parent cannot read
  await assertFails(unauthDb.collection("parentPortals").doc(portalKey).get());

  // Signed-in parent CANNOT list all parentPortals (enumeration blocked!)
  await assertFails(parentDb.collection("parentPortals").get());
  await assertFails(parentDb.collection("parentPortals").where("studentId", "==", "stu_1").get());

  // Signed-in parent CAN get exact portalKey when enabled, but CANNOT get disabled portal
  await assertSucceeds(parentDb.collection("parentPortals").doc(portalKey).get());
  await assertFails(parentDb.collection("parentPortals").doc(disabledKey).get());

  // Signed-in parent CANNOT tamper or overwrite snapshot
  await assertFails(parentDb.collection("parentPortals").doc(portalKey).update({ averageTestPercent: 100.0, updatedAt: pastDate(1000) }));

  // Member teacher CAN list their own center's portals and update snapshot
  await assertSucceeds(teacherDb.collection("parentPortals").where("memberUids", "array-contains", TEACHER_UID).get());
  await assertSucceeds(teacherDb.collection("parentPortals").doc(portalKey).update({
    averageTestPercent: 92.0,
    version: 2,
    updatedAt: pastDate(1000),
  }));

  // Reject invalid non-SHA256 doc id
  await assertFails(teacherDb.collection("parentPortals").doc("short_key").set(buildPayload(true)));
});

test("TeacherInvites & Admin Panel: SHA-256 lookup, single claim, center/group self-join, revocation, and tamper protection", async () => {
  const now = pastDate();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: "itkoders@gmail.com", email_verified: true }).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID, { email: "karim@example.com", email_verified: true }).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const inviteKey = "c".repeat(64);
  const disabledInviteKey = "d".repeat(64);

  // Admin creates center first
  await assertSucceeds(
    adminDb.collection("centers").doc(CENTER_ID).set({
      ownerUid: ADMIN_UID,
      name: "Ta'lim Markazi",
      memberUids: [ADMIN_UID],
      testWeight: 50,
      attendanceWeight: 25,
      homeworkWeight: 25,
      parentPortalEnabled: true,
      version: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin creates teacher record with login/code and pending UID
  await assertSucceeds(
    adminDb.collection("centers").doc(CENTER_ID).collection("teachers").doc("tch_1").set({
      ownerUid: ADMIN_UID,
      teacherUid: "pending_tch_1",
      memberUids: [ADMIN_UID],
      fullName: "Ustoz Karim",
      email: "",
      phone: "+998901112233",
      subject: "Matematika",
      active: true,
      portalLogin: "ustoz.karim.101",
      portalCode: "UK-4821",
      inviteKey,
      lastInviteKey: "",
      assignedGroupIds: ["grp_pre"],
      canManageStudents: true,
      canManageTests: true,
      canManagePayments: false,
      salaryPercent: 40,
      version: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin pre-assigns group before teacher claims
  await assertSucceeds(
    adminDb.collection("centers").doc(CENTER_ID).collection("groups").doc("grp_pre").set({
      ownerUid: ADMIN_UID,
      teacherUid: "pending_tch_1",
      memberUids: [ADMIN_UID],
      name: "Matematika Pro",
      subject: "Matematika",
      teacherName: "Ustoz Karim",
      scheduleDays: "Du-Chor-Ju",
      lessonTime: "16:00",
      assignedTeacherId: "tch_1",
      version: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  const buildInvite = (active, teacherRecordId = "tch_1") => ({
    ownerUid: ADMIN_UID,
    teacherUid: ADMIN_UID,
    memberUids: [ADMIN_UID],
    centerId: CENTER_ID,
    centerName: "Ta'lim Markazi",
    teacherRecordId,
    fullName: "Ustoz Karim",
    phone: "+998901112233",
    subject: "Matematika",
    portalLogin: "ustoz.karim.101",
    active,
    claimedUid: "",
    claimedEmail: "",
    canManageStudents: true,
    canManageTests: true,
    canManagePayments: false,
    salaryPercent: 40,
    version: 1,
    createdAt: now,
    updatedAt: now,
  });

  // Admin can create active & disabled invites; non-admin & unauth cannot create or list
  await assertSucceeds(adminDb.collection("teacherInvites").doc(inviteKey).set(buildInvite(true)));
  await assertSucceeds(adminDb.collection("teacherInvites").doc(disabledInviteKey).set(buildInvite(false, "tch_disabled")));
  await assertFails(teacherDb.collection("teacherInvites").doc("e".repeat(64)).set(buildInvite(true)));
  await assertFails(unauthDb.collection("teacherInvites").doc(inviteKey).get());
  await assertFails(teacherDb.collection("teacherInvites").get());
  await assertFails(outsiderDb.collection("teacherInvites").get());

  // Teacher CANNOT get disabled invite; CAN get active invite by exact 64-hex key
  await assertFails(teacherDb.collection("teacherInvites").doc(disabledInviteKey).get());
  await assertSucceeds(teacherDb.collection("teacherInvites").doc(inviteKey).get());

  // Teacher CANNOT join center using disabled invite
  await assertFails(
    teacherDb.collection("centers").doc(CENTER_ID).update({
      memberUids: [ADMIN_UID, TEACHER_UID],
      lastInviteKey: disabledInviteKey,
      version: 2,
      updatedAt: pastDate(1000),
    })
  );

  // Teacher claims active invite (cannot escalate permissions or salaryPercent)
  await assertFails(
    teacherDb.collection("teacherInvites").doc(inviteKey).update({
      claimedUid: TEACHER_UID,
      claimedEmail: "karim@example.com",
      memberUids: [ADMIN_UID, TEACHER_UID],
      canManagePayments: true,
      salaryPercent: 90,
      version: 2,
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    teacherDb.collection("teacherInvites").doc(inviteKey).update({
      claimedUid: TEACHER_UID,
      claimedEmail: "karim@example.com",
      memberUids: [ADMIN_UID, TEACHER_UID],
      version: 2,
      updatedAt: pastDate(1000),
    })
  );

  // Another user CANNOT hijack an already-claimed invite!
  await assertFails(outsiderDb.collection("teacherInvites").doc(inviteKey).update({
    claimedUid: OUTSIDER_UID,
    claimedEmail: "evil@example.com",
    memberUids: [ADMIN_UID, TEACHER_UID, OUTSIDER_UID],
    version: 3,
    updatedAt: pastDate(500),
  }));
  await assertFails(outsiderDb.collection("centers").doc(CENTER_ID).update({
    memberUids: [ADMIN_UID, OUTSIDER_UID],
    lastInviteKey: inviteKey,
    version: 2,
    updatedAt: pastDate(500),
  }));

  // Claimed teacher CAN self-join center, teacher record, and pre-assigned group
  await assertSucceeds(
    teacherDb.collection("centers").doc(CENTER_ID).update({
      memberUids: [ADMIN_UID, TEACHER_UID],
      lastInviteKey: inviteKey,
      version: 2,
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    teacherDb.collection("centers").doc(CENTER_ID).collection("teachers").doc("tch_1").update({
      teacherUid: TEACHER_UID,
      email: "karim@example.com",
      memberUids: [ADMIN_UID, TEACHER_UID],
      lastInviteKey: inviteKey,
      version: 2,
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    teacherDb.collection("centers").doc(CENTER_ID).collection("groups").doc("grp_pre").get()
  );
  await assertSucceeds(
    teacherDb.collection("centers").doc(CENTER_ID).collection("groups").doc("grp_pre").update({
      teacherUid: TEACHER_UID,
      memberUids: [ADMIN_UID, TEACHER_UID],
      version: 2,
      updatedAt: pastDate(1000),
    })
  );
});

test("AdminPortals: SHA-256 passcode lookup, co-admin self-join, code rotation, and privilege isolation", async () => {
  const now = pastDate();
  const ownerDb = testEnv.authenticatedContext(ADMIN_UID, { email: "itkoders@gmail.com", email_verified: true }).firestore();
  const secondAdminDb = testEnv.authenticatedContext("second_admin_uid", { email: "other@example.com", email_verified: true }).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID, { email: "teacher@example.com", email_verified: true }).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const adminKey1 = "a".repeat(64);
  const adminKey2 = "b".repeat(64);

  // Owner creates center with initial adminCodeHash
  await assertSucceeds(
    ownerDb.collection("centers").doc(CENTER_ID).set({
      ownerUid: ADMIN_UID,
      name: "Quvonchbek Akademiyasi",
      memberUids: [ADMIN_UID],
      adminUids: [ADMIN_UID],
      adminCodeHash: adminKey1,
      lastAdminKey: adminKey1,
      testWeight: 50,
      attendanceWeight: 25,
      homeworkWeight: 25,
      parentPortalEnabled: true,
      version: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner creates /adminPortals/{adminKey1}
  await assertSucceeds(
    ownerDb.collection("adminPortals").doc(adminKey1).set({
      ownerUid: ADMIN_UID,
      teacherUid: ADMIN_UID,
      memberUids: [ADMIN_UID],
      centerId: CENTER_ID,
      centerName: "Quvonchbek Akademiyasi",
      active: true,
      version: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unauthenticated & listing denied
  await assertFails(unauthDb.collection("adminPortals").doc(adminKey1).get());
  await assertFails(secondAdminDb.collection("adminPortals").get());
  await assertFails(teacherDb.collection("adminPortals").doc("f".repeat(64)).set({
    ownerUid: ADMIN_UID,
    teacherUid: TEACHER_UID,
    memberUids: [ADMIN_UID, TEACHER_UID],
    centerId: CENTER_ID,
    centerName: "Quvonchbek Akademiyasi",
    active: true,
    version: 1,
    createdAt: now,
    updatedAt: now,
  }));

  // Wrong key CANNOT join center as admin
  await assertFails(
    secondAdminDb.collection("centers").doc(CENTER_ID).update({
      memberUids: [ADMIN_UID, "second_admin_uid"],
      adminUids: [ADMIN_UID, "second_admin_uid"],
      lastAdminKey: adminKey2,
      version: 2,
      updatedAt: pastDate(1000),
    })
  );

  // Valid key CAN read portal doc and self-join center adminUids + memberUids
  await assertSucceeds(secondAdminDb.collection("adminPortals").doc(adminKey1).get());
  await assertSucceeds(
    secondAdminDb.collection("centers").doc(CENTER_ID).update({
      memberUids: [ADMIN_UID, "second_admin_uid"],
      adminUids: [ADMIN_UID, "second_admin_uid"],
      lastAdminKey: adminKey1,
      version: 2,
      updatedAt: pastDate(1000),
    })
  );

  // Co-admin CANNOT tamper with center weights during self-join if not yet admin (now they ARE admin, so let's verify teacher still cannot tamper)
  await assertFails(
    teacherDb.collection("centers").doc(CENTER_ID).update({
      memberUids: [ADMIN_UID, "second_admin_uid", TEACHER_UID],
      adminUids: [ADMIN_UID, "second_admin_uid", TEACHER_UID],
      lastAdminKey: adminKey1,
      testWeight: 100,
      attendanceWeight: 0,
      homeworkWeight: 0,
      version: 3,
      updatedAt: pastDate(800),
    })
  );

  // Co-admin CAN rotate/update Admin passcode in adminPortals & center
  await assertSucceeds(
    secondAdminDb.collection("adminPortals").doc(adminKey2).set({
      ownerUid: ADMIN_UID,
      teacherUid: ADMIN_UID,
      memberUids: [ADMIN_UID, "second_admin_uid"],
      centerId: CENTER_ID,
      centerName: "Quvonchbek Akademiyasi",
      active: true,
      version: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    secondAdminDb.collection("centers").doc(CENTER_ID).update({
      adminCodeHash: adminKey2,
      lastAdminKey: adminKey2,
      version: 3,
      updatedAt: pastDate(700),
    })
  );
  await assertSucceeds(
    secondAdminDb.collection("adminPortals").doc(adminKey1).delete()
  );

  // Old adminKey1 can no longer be used to join
  await assertFails(
    teacherDb.collection("centers").doc(CENTER_ID).update({
      memberUids: [ADMIN_UID, "second_admin_uid", TEACHER_UID],
      adminUids: [ADMIN_UID, "second_admin_uid", TEACHER_UID],
      lastAdminKey: adminKey1,
      version: 4,
      updatedAt: pastDate(500),
    })
  );

  // Admin can publish valid https:// auto-update config on center; http:// or non-admin update fails
  await assertSucceeds(
    ownerDb.collection("centers").doc(CENTER_ID).update({
      latestAppVersionCode: 2,
      latestAppVersionName: "1.1",
      updateDownloadUrl: "https://github.com/example/talim-nazorati/releases/latest",
      updateNotes: "Tezlik va barqarorlik yaxshilandi",
      githubUpdateRepo: "example/talim-nazorati",
      version: 4,
      updatedAt: pastDate(400),
    })
  );

  await assertFails(
    ownerDb.collection("centers").doc(CENTER_ID).update({
      updateDownloadUrl: "http://insecure.example.com/app.apk",
      version: 5,
      updatedAt: pastDate(300),
    })
  );

  await assertFails(
    teacherDb.collection("centers").doc(CENTER_ID).update({
      latestAppVersionCode: 99,
      version: 5,
      updatedAt: pastDate(300),
    })
  );
});



