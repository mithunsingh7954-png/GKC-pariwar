const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_gkc_uid";
const ADMIN_EMAIL = "mithunsingh7954@gmail.com";
const ADMIN_PHONE = "+919905323709";
const TEACHER2_UID = "teacher_2_uid";
const TEACHER2_EMAIL = "teacher2.gkc@gmail.com";
const TEACHER2_PHONE = "+917462902870";
const TEACHER3_PENDING_UID = "teacher_3_pending_uid";
const TEACHER3_PENDING_EMAIL = "teacher3.pending@gmail.com";
const TEACHER3_PENDING_PHONE = "+917546997648";
const UNAUTHORIZED_UID = "unauth_google_uid";
const UNAUTHORIZED_EMAIL = "random.teacher@gmail.com";
const STUDENT_UID = "student_rohit";
const STUDENT_EMAIL = "rohit.student@gmail.com";
const OTHER_STUDENT_UID = "student_ananya";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowPast(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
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

test("Unauthenticated requests are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("study_materials").where("published", "==", true).get());
  await assertFails(unauthDb.collection("teachers").get());
  await assertFails(unauthDb.collection("users").doc(STUDENT_UID).get());
  await assertFails(unauthDb.collection("admin_settings").doc("main").get());
  await assertFails(unauthDb.collection("app_settings").doc("main").get());
  await assertFails(
    unauthDb.collection("chat_history").doc("c1").set({
      userId: STUDENT_UID,
      sessionId: "s1",
      sender: "user",
      text: "Help",
      language: "en",
      createdAt: nowPast(),
      updatedAt: nowPast(),
    })
  );
});

test("Admin mobile number alone does NOT grant admin privileges; verified Google Admin succeeds", async () => {
  const phoneOnlyDb = testEnv.authenticatedContext("phone_spoof_uid", {
    phone_number: ADMIN_PHONE,
  }).firestore();
  const ts = nowPast(5000);

  // Mobile number +919905323709 WITHOUT verified Google email or UID allowlist is DENIED admin role & admin_settings
  await assertFails(
    phoneOnlyDb.collection("users").doc("phone_spoof_uid").set({
      userId: "phone_spoof_uid",
      fullName: "Phone Spoof",
      email: "",
      mobileNumber: ADMIN_PHONE,
      role: "admin",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    phoneOnlyDb.collection("admin_settings").doc("main").set({
      adminEmails: [ADMIN_EMAIL],
      adminUids: ["phone_spoof_uid"],
      maxTeacherSlots: 5,
      updatedBy: "phone_spoof_uid",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Verified Google Admin account succeeds
  const adminGoogleDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    adminGoogleDb.collection("users").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      fullName: "GKC Administrator",
      email: ADMIN_EMAIL,
      mobileNumber: ADMIN_PHONE,
      role: "admin",
      className: "All",
      board: "ALL",
      section: "Admin",
      preferredLanguage: "en",
      photoUrl: "https://example.com/admin.jpg",
      profileCompleted: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    adminGoogleDb.collection("admin_settings").doc("main").set({
      adminEmails: [ADMIN_EMAIL],
      adminUids: [ADMIN_UID],
      maxTeacherSlots: 5,
      instituteName: "Gyan Kunj Classes",
      tagline: "One Platform. Complete Learning.",
      contactPhone: ADMIN_PHONE,
      updatedBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin configures 5 teacher slots (max 5)
  await assertSucceeds(
    adminGoogleDb.collection("teacher_whitelist").doc("slot_1").set({
      slotId: "slot_1",
      teacherEmail: ADMIN_EMAIL,
      teacherUid: ADMIN_UID,
      teacherPhone: ADMIN_PHONE,
      fullName: "Teacher 1 (Lead Faculty)",
      subject: "Mathematics & Science",
      qualification: "Senior Faculty",
      designation: "Lead Faculty",
      status: "ACTIVE",
      claimedByUid: "",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminGoogleDb.collection("teacher_whitelist").doc("slot_2").set({
      slotId: "slot_2",
      teacherEmail: TEACHER2_EMAIL,
      teacherUid: "",
      teacherPhone: TEACHER2_PHONE,
      fullName: "Teacher 2 (Faculty)",
      subject: "Physics & Chemistry",
      status: "ACTIVE",
      claimedByUid: "",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminGoogleDb.collection("teacher_whitelist").doc("slot_3").set({
      slotId: "slot_3",
      teacherEmail: TEACHER3_PENDING_EMAIL,
      teacherUid: "",
      teacherPhone: TEACHER3_PENDING_PHONE,
      fullName: "Teacher 3 (Pending Confirmation)",
      subject: "Biology",
      status: "PENDING_CONFIRMATION",
      claimedByUid: "",
      active: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminGoogleDb.collection("teacher_whitelist").doc("slot_4").set({
      slotId: "slot_4",
      teacherEmail: "",
      teacherUid: "",
      teacherPhone: "",
      fullName: "RESERVED - NOT CONFIGURED",
      subject: "Reserved",
      status: "RESERVED_NOT_CONFIGURED",
      claimedByUid: "",
      active: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminGoogleDb.collection("teacher_whitelist").doc("slot_5").set({
      slotId: "slot_5",
      teacherEmail: "",
      teacherUid: "",
      teacherPhone: "",
      fullName: "RESERVED - NOT CONFIGURED",
      subject: "Reserved",
      status: "RESERVED_NOT_CONFIGURED",
      claimedByUid: "",
      active: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 6th teacher slot is strictly rejected by backend rules
  await assertFails(
    adminGoogleDb.collection("teacher_whitelist").doc("slot_6").set({
      slotId: "slot_6",
      teacherEmail: "extra@gmail.com",
      teacherPhone: "+919000000006",
      fullName: "Extra Teacher",
      subject: "Physics",
      status: "ACTIVE",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Admin and Teacher roles remain separate even when sharing Google identity", async () => {
  const sharedDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const ts = nowPast(6000);

  await assertSucceeds(
    sharedDb.collection("teacher_whitelist").doc("slot_1").set({
      slotId: "slot_1",
      teacherEmail: ADMIN_EMAIL,
      teacherUid: ADMIN_UID,
      teacherPhone: ADMIN_PHONE,
      fullName: "Teacher 1 (Lead Faculty)",
      subject: "Mathematics",
      status: "ACTIVE",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    sharedDb.collection("teachers").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      slotId: "slot_1",
      fullName: "Teacher 1 (Lead Faculty)",
      qualification: "Senior Faculty",
      subject: "Mathematics",
      designation: "Lead Faculty",
      mobileNumber: ADMIN_PHONE,
      email: ADMIN_EMAIL,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    sharedDb.collection("users").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      fullName: "Teacher 1",
      email: ADMIN_EMAIL,
      mobileNumber: ADMIN_PHONE,
      role: "teacher",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // While operating in 'teacher' role, admin-only collections are DENIED
  await assertFails(
    sharedDb.collection("admin_settings").doc("main").set({
      adminEmails: [ADMIN_EMAIL],
      adminUids: [ADMIN_UID],
      maxTeacherSlots: 5,
      updatedBy: ADMIN_UID,
      createdAt: nowPast(),
      updatedAt: nowPast(),
    })
  );
  await assertFails(
    sharedDb.collection("app_settings").doc("main").set({
      instituteName: "Gyan Kunj Classes",
      tagline: "One Platform. Complete Learning.",
      address: "Begusarai, Bihar",
      contactPhone: ADMIN_PHONE,
      updatedBy: ADMIN_UID,
      createdAt: nowPast(),
      updatedAt: nowPast(),
    })
  );
  // Yet teacher permissions succeed
  await assertSucceeds(
    sharedDb.collection("subjects").doc("subj_math").set({
      name: "Mathematics",
      className: "Class 10",
      board: "CBSE",
      createdBy: ADMIN_UID,
      createdAt: nowPast(),
      updatedAt: nowPast(),
    })
  );
});

test("Authorized Teacher 2 (verified Google email/UID) succeeds; phone-only claim, Teacher 3 pending & unauthorized Google accounts are rejected; Teacher cannot access admin controls", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const teacher2GoogleDb = testEnv.authenticatedContext(TEACHER2_UID, {
    email: TEACHER2_EMAIL,
    email_verified: true,
  }).firestore();
  const teacher2PhoneOnlyDb = testEnv.authenticatedContext("phone_only_t2_uid", {
    phone_number: TEACHER2_PHONE,
  }).firestore();
  const teacher3PendingDb = testEnv.authenticatedContext(TEACHER3_PENDING_UID, {
    email: TEACHER3_PENDING_EMAIL,
    email_verified: true,
  }).firestore();
  const unauthGoogleDb = testEnv.authenticatedContext(UNAUTHORIZED_UID, {
    email: UNAUTHORIZED_EMAIL,
    email_verified: true,
  }).firestore();
  const ts = nowPast(8000);

  await assertSucceeds(
    adminDb.collection("teacher_whitelist").doc("slot_2").set({
      slotId: "slot_2",
      teacherEmail: TEACHER2_EMAIL,
      teacherUid: "",
      teacherPhone: TEACHER2_PHONE,
      fullName: "Teacher 2",
      subject: "Science",
      status: "ACTIVE",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminDb.collection("teacher_whitelist").doc("slot_3").set({
      slotId: "slot_3",
      teacherEmail: TEACHER3_PENDING_EMAIL,
      teacherUid: "",
      teacherPhone: TEACHER3_PENDING_PHONE,
      fullName: "Teacher 3 (Pending)",
      subject: "Biology",
      status: "PENDING_CONFIRMATION",
      active: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Mobile number alone CANNOT query or claim teacher whitelist
  await assertFails(
    teacher2PhoneOnlyDb.collection("teacher_whitelist").where("teacherPhone", "==", TEACHER2_PHONE).get()
  );

  // Teacher 2 queries own slot via verified Google email & succeeds
  await assertSucceeds(
    teacher2GoogleDb.collection("teacher_whitelist").where("teacherEmail", "==", TEACHER2_EMAIL).get()
  );
  await assertFails(teacher2GoogleDb.collection("teacher_whitelist").get());

  // Teacher 2 claims slot_2, creates teacher doc + user doc with role='teacher'
  await assertSucceeds(
    teacher2GoogleDb.collection("teacher_whitelist").doc("slot_2").update({
      claimedByUid: TEACHER2_UID,
      updatedAt: nowPast(6000),
    })
  );
  await assertSucceeds(
    teacher2GoogleDb.collection("teachers").doc(TEACHER2_UID).set({
      userId: TEACHER2_UID,
      slotId: "slot_2",
      fullName: "Teacher 2",
      qualification: "M.Sc.",
      subject: "Science",
      designation: "Faculty",
      mobileNumber: TEACHER2_PHONE,
      email: TEACHER2_EMAIL,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    teacher2GoogleDb.collection("users").doc(TEACHER2_UID).set({
      userId: TEACHER2_UID,
      fullName: "Teacher 2",
      email: TEACHER2_EMAIL,
      role: "teacher",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Teacher 2 CANNOT access admin-only controls or self-escalate to admin
  await assertFails(
    teacher2GoogleDb.collection("users").doc(TEACHER2_UID).update({
      role: "admin",
      updatedAt: nowPast(2000),
    })
  );
  await assertFails(
    teacher2GoogleDb.collection("admin_settings").doc("main").set({
      adminEmails: [TEACHER2_EMAIL],
      adminUids: [TEACHER2_UID],
      maxTeacherSlots: 5,
      updatedBy: TEACHER2_UID,
      createdAt: nowPast(),
      updatedAt: nowPast(),
    })
  );

  // Teacher 3 (pending confirmation, active=false) is REJECTED by backend
  await assertFails(
    teacher3PendingDb.collection("teacher_whitelist").doc("slot_3").update({
      claimedByUid: TEACHER3_PENDING_UID,
      updatedAt: nowPast(),
    })
  );
  await assertFails(
    teacher3PendingDb.collection("teachers").doc(TEACHER3_PENDING_UID).set({
      userId: TEACHER3_PENDING_UID,
      slotId: "slot_3",
      fullName: "Teacher 3",
      qualification: "M.Sc.",
      subject: "Biology",
      designation: "Faculty",
      mobileNumber: TEACHER3_PENDING_PHONE,
      email: TEACHER3_PENDING_EMAIL,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Unauthorized Google account is REJECTED from teacher whitelist / teachers
  await assertFails(
    unauthGoogleDb.collection("teacher_whitelist").where("teacherEmail", "==", TEACHER2_EMAIL).get()
  );
  await assertFails(
    unauthGoogleDb.collection("teachers").doc(UNAUTHORIZED_UID).set({
      userId: UNAUTHORIZED_UID,
      slotId: "slot_4",
      fullName: "Fake Teacher",
      qualification: "None",
      subject: "Math",
      designation: "Faculty",
      mobileNumber: "",
      email: UNAUTHORIZED_EMAIL,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("New student Google auto-registration, returning student updates, and strict block from teacher/admin dashboards", async () => {
  const studentDb = testEnv.authenticatedContext(STUDENT_UID, {
    email: STUDENT_EMAIL,
    email_verified: true,
  }).firestore();
  const otherStudentDb = testEnv.authenticatedContext(OTHER_STUDENT_UID, {
    email: "ananya@gmail.com",
    email_verified: true,
  }).firestore();
  const ts = nowPast(5000);

  // Student cannot register directly as teacher or admin
  await assertFails(
    studentDb.collection("users").doc(STUDENT_UID).set({
      userId: STUDENT_UID,
      fullName: "Rohit Kumar",
      email: STUDENT_EMAIL,
      role: "teacher",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Auto-create student profile right after Google Sign-In (mobileNumber & parentContact optional initially)
  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_UID).set({
      userId: STUDENT_UID,
      fullName: "Rohit Kumar",
      email: STUDENT_EMAIL,
      mobileNumber: "",
      role: "student",
      className: "Class 10",
      board: "CBSE",
      section: "A",
      preferredLanguage: "en",
      photoUrl: "https://lh3.googleusercontent.com/a/rohit",
      profileCompleted: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    studentDb.collection("students").doc(STUDENT_UID).set({
      userId: STUDENT_UID,
      fullName: "Rohit Kumar",
      email: STUDENT_EMAIL,
      photoUrl: "https://lh3.googleusercontent.com/a/rohit",
      mobileNumber: "",
      className: "Class 10",
      board: "CBSE",
      section: "A",
      parentContact: "",
      attendancePercent: 100,
      averageScore: 0,
      profileCompleted: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Student completes academic profile details
  await assertSucceeds(
    studentDb.collection("students").doc(STUDENT_UID).update({
      className: "Class 12",
      board: "BSEB",
      section: "B",
      mobileNumber: "+919123456789",
      parentContact: "+919800001111",
      profileCompleted: true,
      updatedAt: nowPast(),
    })
  );

  // Student CANNOT escalate role, write study_materials, or read another student's profile
  await assertFails(
    studentDb.collection("users").doc(STUDENT_UID).update({
      role: "teacher",
      updatedAt: nowPast(),
    })
  );
  await assertFails(
    studentDb.collection("study_materials").doc("mat_hack").set({
      title: "Student Hack",
      materialType: "NOTE",
      className: "Class 10",
      board: "CBSE",
      subject: "Mathematics",
      teacherId: STUDENT_UID,
      teacherName: "Rohit",
      published: true,
      createdAt: nowPast(),
      updatedAt: nowPast(),
    })
  );
  await assertFails(otherStudentDb.collection("students").doc(STUDENT_UID).get());
  await assertFails(studentDb.collection("users").get());
});

test("Phase 3: Study materials, homework, assignments, and online exams enforce teacher CRUD, student class/board scoping, and immutable marks/reviews", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const teacher2Db = testEnv.authenticatedContext(TEACHER2_UID, {
    email: TEACHER2_EMAIL,
    email_verified: true,
  }).firestore();
  const student10CbseDb = testEnv.authenticatedContext(STUDENT_UID, {
    email: STUDENT_EMAIL,
    email_verified: true,
  }).firestore();
  const student12BsebDb = testEnv.authenticatedContext(OTHER_STUDENT_UID, {
    email: "ananya@gmail.com",
    email_verified: true,
  }).firestore();
  const ts = nowPast(10000);

  // Seed active teacher 2 and two students (Class 10 CBSE & Class 12 BSEB)
  await assertSucceeds(
    adminDb.collection("teacher_whitelist").doc("slot_2").set({
      slotId: "slot_2",
      teacherEmail: TEACHER2_EMAIL,
      teacherUid: TEACHER2_UID,
      teacherPhone: TEACHER2_PHONE,
      fullName: "Teacher 2",
      subject: "Science",
      status: "ACTIVE",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    teacher2Db.collection("teachers").doc(TEACHER2_UID).set({
      userId: TEACHER2_UID,
      slotId: "slot_2",
      fullName: "Teacher 2",
      qualification: "M.Sc.",
      subject: "Science",
      designation: "Faculty",
      mobileNumber: TEACHER2_PHONE,
      email: TEACHER2_EMAIL,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    teacher2Db.collection("users").doc(TEACHER2_UID).set({
      userId: TEACHER2_UID,
      fullName: "Teacher 2",
      email: TEACHER2_EMAIL,
      role: "teacher",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    student10CbseDb.collection("users").doc(STUDENT_UID).set({
      userId: STUDENT_UID,
      fullName: "Rohit Kumar",
      email: STUDENT_EMAIL,
      role: "student",
      className: "Class 10",
      board: "CBSE",
      section: "A",
      profileCompleted: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    student12BsebDb.collection("users").doc(OTHER_STUDENT_UID).set({
      userId: OTHER_STUDENT_UID,
      fullName: "Ananya Kumari",
      email: "ananya@gmail.com",
      role: "student",
      className: "Class 12",
      board: "BSEB",
      section: "A",
      profileCompleted: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 1. Teacher uploads PDF metadata (published) + Draft (unpublished) + Class 12 BSEB material
  await assertSucceeds(
    teacher2Db.collection("study_materials").doc("mat_10_cbse").set({
      title: "Light Reflection Notes",
      description: "Important formulas and ray diagrams",
      chapter: "Chapter 10",
      materialType: "PDF",
      className: "Class 10",
      board: "CBSE",
      subject: "Science",
      fileUrl: "https://firebasestorage.googleapis.com/v0/b/gkc/o/study_materials%2Flight.pdf",
      fileName: "light.pdf",
      fileSizeLabel: "1.2 MB",
      contentPreview: "Mirror formula: 1/f = 1/v + 1/u",
      teacherId: TEACHER2_UID,
      teacherName: "Teacher 2",
      published: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    teacher2Db.collection("study_materials").doc("mat_10_draft").set({
      title: "Draft Electricity Notes",
      description: "Draft only",
      chapter: "Chapter 12",
      materialType: "PDF",
      className: "Class 10",
      board: "CBSE",
      subject: "Science",
      teacherId: TEACHER2_UID,
      teacherName: "Teacher 2",
      published: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    teacher2Db.collection("study_materials").doc("mat_12_bseb").set({
      title: "Class 12 Electrostatics",
      description: "BSEB Special",
      chapter: "Chapter 1",
      materialType: "PDF",
      className: "Class 12",
      board: "BSEB",
      subject: "Physics",
      teacherId: TEACHER2_UID,
      teacherName: "Teacher 2",
      published: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 2. Student (Class 10 CBSE) reads matching published PDF
  await assertSucceeds(
    student10CbseDb.collection("study_materials").doc("mat_10_cbse").get()
  );

  // 3. Student is DENIED reading unpublished draft or another class/board's materials
  await assertFails(student10CbseDb.collection("study_materials").doc("mat_10_draft").get());
  await assertFails(student10CbseDb.collection("study_materials").doc("mat_12_bseb").get());

  // 4. Teacher creates homework for Class 10 CBSE & Class 12 BSEB
  await assertSucceeds(
    teacher2Db.collection("homework").doc("hw_10").set({
      title: "Optics Numericals",
      description: "Solve Q1-Q10",
      className: "Class 10",
      board: "CBSE",
      subject: "Science",
      dueDateLabel: "Tomorrow 5 PM",
      attachmentName: "optics.pdf",
      attachmentUrl: "https://example.com/optics.pdf",
      teacherId: TEACHER2_UID,
      teacherName: "Teacher 2",
      published: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    teacher2Db.collection("homework").doc("hw_12").set({
      title: "Gauss Law",
      description: "Derive flux equations",
      className: "Class 12",
      board: "BSEB",
      subject: "Physics",
      dueDateLabel: "Friday",
      teacherId: TEACHER2_UID,
      teacherName: "Teacher 2",
      published: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(student10CbseDb.collection("homework").doc("hw_12").get());

  // 5. Student submits homework for their class/board; wrong class/board & self-review are denied
  await assertSucceeds(
    student10CbseDb.collection("homework_submissions").doc("hwsub_1").set({
      homeworkId: "hw_10",
      homeworkTitle: "Optics Numericals",
      studentId: STUDENT_UID,
      studentName: "Rohit Kumar",
      className: "Class 10",
      board: "CBSE",
      answerText: "Solved all 10 problems in attached PDF.",
      attachmentName: "rohit_hw.pdf",
      attachmentUrl: "https://example.com/rohit_hw.pdf",
      status: "SUBMITTED",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    student10CbseDb.collection("homework_submissions").doc("hwsub_wrong").set({
      homeworkId: "hw_12",
      homeworkTitle: "Gauss Law",
      studentId: STUDENT_UID,
      studentName: "Rohit Kumar",
      className: "Class 10",
      board: "CBSE",
      answerText: "Trying wrong class homework",
      status: "SUBMITTED",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    student10CbseDb.collection("homework_submissions").doc("hwsub_cheat").set({
      homeworkId: "hw_10",
      homeworkTitle: "Optics Numericals",
      studentId: STUDENT_UID,
      studentName: "Rohit Kumar",
      className: "Class 10",
      board: "CBSE",
      answerText: "Self reviewed",
      status: "REVIEWED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 6. Teacher reviews homework submission & student cannot alter feedback/status afterwards
  await assertSucceeds(
    teacher2Db.collection("homework_submissions").doc("hwsub_1").update({
      status: "REVIEWED",
      teacherFeedback: "Very neat ray diagrams!",
      reviewedBy: "Teacher 2",
      updatedAt: nowPast(3000),
    })
  );
  await assertFails(
    student10CbseDb.collection("homework_submissions").doc("hwsub_1").update({
      answerText: "Edited after review",
      updatedAt: nowPast(1000),
    })
  );

  // 7. Teacher creates an online exam + graded assignment
  await assertSucceeds(
    teacher2Db.collection("assignments").doc("asg_10").set({
      title: "Unit 1 Assignment",
      description: "Write short notes",
      className: "Class 10",
      board: "CBSE",
      subject: "Science",
      dueDateLabel: "Monday",
      maxMarks: 20,
      teacherId: TEACHER2_UID,
      teacherName: "Teacher 2",
      published: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    teacher2Db.collection("examinations").doc("exam_10").set({
      title: "Science Weekly Quiz",
      subject: "Science",
      className: "Class 10",
      board: "CBSE",
      durationMinutes: 15,
      totalMarks: 4,
      questions: [
        { question: "SI unit of power of lens?", options: ["Dioptre", "Watt"], correctIndex: 0, marks: 2 },
        { question: "Speed of light in vacuum?", options: ["3x10^8 m/s", "3x10^6 m/s"], correctIndex: 0, marks: 2 },
      ],
      teacherId: TEACHER2_UID,
      teacherName: "Teacher 2",
      published: true,
      closed: false,
      resultsPublished: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(student12BsebDb.collection("examinations").doc("exam_10").get());

  // 8. Student submits online exam & assignment (without marks)
  await assertSucceeds(
    student10CbseDb.collection("exam_submissions").doc("exsub_1").set({
      examId: "exam_10",
      examTitle: "Science Weekly Quiz",
      subject: "Science",
      className: "Class 10",
      board: "CBSE",
      studentId: STUDENT_UID,
      studentName: "Rohit Kumar",
      selectedAnswers: { "0": 0, "1": 0 },
      score: 4,
      totalMarks: 4,
      percentage: 100,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    student10CbseDb.collection("results").doc("res_1").set({
      examId: "exam_10",
      examTitle: "Science Weekly Quiz",
      subject: "Science",
      className: "Class 10",
      board: "CBSE",
      studentId: STUDENT_UID,
      studentName: "Rohit Kumar",
      score: 4,
      totalMarks: 4,
      percentage: 100,
      remarks: "Excellent performance!",
      evaluatedBy: "GKC Auto-Evaluator",
      published: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    student10CbseDb.collection("submissions").doc("asgsub_1").set({
      assignmentId: "asg_10",
      assignmentTitle: "Unit 1 Assignment",
      studentId: STUDENT_UID,
      studentName: "Rohit Kumar",
      className: "Class 10",
      answerText: "Submitted assignment notes.",
      status: "SUBMITTED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 9. Student is DENIED modifying marks/scores on results, exam_submissions, or submissions
  await assertFails(
    student10CbseDb.collection("results").doc("res_1").update({
      score: 4,
      remarks: "Hacked",
      updatedAt: nowPast(),
    })
  );
  await assertFails(
    student10CbseDb.collection("exam_submissions").doc("exsub_1").update({
      score: 4,
      updatedAt: nowPast(),
    })
  );
  await assertFails(
    student10CbseDb.collection("submissions").doc("asgsub_cheat").set({
      assignmentId: "asg_10",
      assignmentTitle: "Unit 1 Assignment",
      studentId: STUDENT_UID,
      studentName: "Rohit Kumar",
      className: "Class 10",
      answerText: "Cheat",
      status: "SUBMITTED",
      marksObtained: 20,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 10. Another student is DENIED reading Rohit's homework_submissions, submissions, exam_submissions, or results
  await assertFails(student12BsebDb.collection("homework_submissions").doc("hwsub_1").get());
  await assertFails(student12BsebDb.collection("submissions").doc("asgsub_1").get());
  await assertFails(student12BsebDb.collection("exam_submissions").doc("exsub_1").get());
  await assertFails(student12BsebDb.collection("results").doc("res_1").get());
});

test("Phase 4: GKC AI TEACHER enforces private chats, monotonic daily usage limits, teacher class controls, and admin config", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const teacher2Db = testEnv.authenticatedContext(TEACHER2_UID, {
    email: TEACHER2_EMAIL,
    email_verified: true,
  }).firestore();
  const student10Db = testEnv.authenticatedContext(STUDENT_UID, {
    email: STUDENT_EMAIL,
    email_verified: true,
  }).firestore();
  const student12Db = testEnv.authenticatedContext(OTHER_STUDENT_UID, {
    email: "ananya@gmail.com",
    email_verified: true,
  }).firestore();
  const ts = nowPast(10000);

  // Seed admin, teacher2, and students
  await assertSucceeds(
    adminDb.collection("teacher_whitelist").doc("slot_2").set({
      slotId: "slot_2",
      teacherEmail: TEACHER2_EMAIL,
      teacherUid: TEACHER2_UID,
      teacherPhone: TEACHER2_PHONE,
      fullName: "Teacher 2",
      subject: "Science",
      status: "ACTIVE",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    teacher2Db.collection("teachers").doc(TEACHER2_UID).set({
      userId: TEACHER2_UID,
      slotId: "slot_2",
      fullName: "Teacher 2",
      qualification: "M.Sc.",
      subject: "Science",
      designation: "Faculty",
      mobileNumber: TEACHER2_PHONE,
      email: TEACHER2_EMAIL,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    teacher2Db.collection("users").doc(TEACHER2_UID).set({
      userId: TEACHER2_UID,
      fullName: "Teacher 2",
      email: TEACHER2_EMAIL,
      role: "teacher",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    student10Db.collection("users").doc(STUDENT_UID).set({
      userId: STUDENT_UID,
      fullName: "Rohit Kumar",
      email: STUDENT_EMAIL,
      role: "student",
      className: "Class 10",
      board: "CBSE",
      section: "A",
      profileCompleted: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    student12Db.collection("users").doc(OTHER_STUDENT_UID).set({
      userId: OTHER_STUDENT_UID,
      fullName: "Ananya Kumari",
      email: "ananya@gmail.com",
      role: "student",
      className: "Class 12",
      board: "BSEB",
      section: "A",
      profileCompleted: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 1. Unauthenticated requests rejected across all Phase 4 AI collections
  await assertFails(unauthDb.collection("ai_config").doc("main").get());
  await assertFails(unauthDb.collection("ai_conversations").doc("conv_1").get());
  await assertFails(unauthDb.collection("ai_messages").doc("msg_1").get());
  await assertFails(unauthDb.collection("ai_usage").doc(`${STUDENT_UID}_2026-12-15`).get());

  // 2. Admin configures ai_config/main; unsupported model or student write is rejected
  await assertFails(
    student10Db.collection("ai_config").doc("main").set({
      enabled: true,
      disabledClasses: [],
      activeModel: "gemini-4-hydrogen",
      fallbackModel: "gemini-3.5-flash-lite",
      dailyLimitPerUser: 500,
      allowImageInput: true,
      allowPdfInput: true,
      updatedBy: STUDENT_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    adminDb.collection("ai_config").doc("main").set({
      enabled: true,
      disabledClasses: [],
      activeModel: "unsupported-paid-model",
      fallbackModel: "gemini-3.5-flash-lite",
      dailyLimitPerUser: 10,
      allowImageInput: true,
      allowPdfInput: true,
      updatedBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminDb.collection("ai_config").doc("main").set({
      enabled: true,
      disabledClasses: [],
      activeModel: "gemini-4-hydrogen",
      fallbackModel: "gemini-3.5-flash-lite",
      dailyLimitPerUser: 2,
      allowImageInput: true,
      allowPdfInput: true,
      updatedBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 3. Private student conversations and messages: student can create/read own; other students, teachers, AND admin CANNOT read them
  await assertSucceeds(
    student10Db.collection("ai_conversations").doc("conv_rohit").set({
      conversationId: "conv_rohit",
      userId: STUDENT_UID,
      title: "Quadratic Equations",
      className: "Class 10",
      board: "CBSE",
      language: "en",
      messageCount: 1,
      lastMessagePreview: "Explain x^2 - 5x + 6 = 0",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    student10Db.collection("ai_messages").doc("msg_rohit_1").set({
      conversationId: "conv_rohit",
      userId: STUDENT_UID,
      sender: "user",
      text: "Explain x^2 - 5x + 6 = 0",
      attachmentType: "NONE",
      attachmentSizeKb: 0,
      language: "en",
      status: "COMPLETED",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(student12Db.collection("ai_conversations").doc("conv_rohit").get());
  await assertFails(student12Db.collection("ai_messages").doc("msg_rohit_1").get());
  await assertFails(teacher2Db.collection("ai_conversations").doc("conv_rohit").get());
  await assertFails(teacher2Db.collection("ai_messages").doc("msg_rohit_1").get());
  await assertFails(adminDb.collection("ai_conversations").doc("conv_rohit").get());
  await assertFails(adminDb.collection("ai_messages").doc("msg_rohit_1").get());

  // 4. Daily usage tracking: monotonic +1, enforces dailyLimitPerUser = 2
  const usageId = `${STUDENT_UID}_2026-12-15`;
  await assertFails(
    student10Db.collection("ai_usage").doc(usageId).set({
      userId: STUDENT_UID,
      userName: "Rohit Kumar",
      className: "Class 10",
      board: "CBSE",
      dateKey: "2026-12-15",
      requestCount: 2, // Must start at 1
      attachmentCount: 0,
      lastModelUsed: "gemini-4-hydrogen",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    student10Db.collection("ai_usage").doc(usageId).set({
      userId: STUDENT_UID,
      userName: "Rohit Kumar",
      className: "Class 10",
      board: "CBSE",
      dateKey: "2026-12-15",
      requestCount: 1,
      attachmentCount: 0,
      lastModelUsed: "gemini-4-hydrogen",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    student10Db.collection("ai_usage").doc(usageId).update({
      requestCount: 2,
      attachmentCount: 1,
      lastModelUsed: "gemini-3.5-flash-lite",
      updatedAt: nowPast(2000),
    })
  );
  // 3rd request exceeds dailyLimitPerUser (2)
  await assertFails(
    student10Db.collection("ai_usage").doc(usageId).update({
      requestCount: 3,
      updatedAt: nowPast(1000),
    })
  );

  // Teacher & Admin CAN read aggregate ai_usage stats
  await assertSucceeds(teacher2Db.collection("ai_usage").get());
  await assertSucceeds(adminDb.collection("ai_usage").get());
  await assertFails(student12Db.collection("ai_usage").doc(usageId).get());

  // 5. Teacher can toggle disabledClasses ONLY; cannot modify activeModel or dailyLimitPerUser
  await assertFails(
    teacher2Db.collection("ai_config").doc("main").update({
      dailyLimitPerUser: 200,
      updatedBy: TEACHER2_UID,
      updatedAt: nowPast(1000),
    })
  );
  await assertSucceeds(
    teacher2Db.collection("ai_config").doc("main").update({
      disabledClasses: ["Class 10"],
      updatedBy: TEACHER2_UID,
      updatedAt: nowPast(1000),
    })
  );

  // Student in Class 10 is now blocked from creating new ai_usage logs; Student in Class 12 still allowed
  await assertFails(
    student10Db.collection("ai_usage").doc(`${STUDENT_UID}_2026-12-16`).set({
      userId: STUDENT_UID,
      userName: "Rohit Kumar",
      className: "Class 10",
      board: "CBSE",
      dateKey: "2026-12-16",
      requestCount: 1,
      attachmentCount: 0,
      lastModelUsed: "gemini-4-hydrogen",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    student12Db.collection("ai_usage").doc(`${OTHER_STUDENT_UID}_2026-12-16`).set({
      userId: OTHER_STUDENT_UID,
      userName: "Ananya Kumari",
      className: "Class 12",
      board: "BSEB",
      dateKey: "2026-12-16",
      requestCount: 1,
      attachmentCount: 0,
      lastModelUsed: "gemini-4-hydrogen",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("8. Phase 5: notifications, FCM tokens, history, notices, enquiries, location & teacher publish", async () => {
  const ts = nowPast(5000);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const teacher2Db = testEnv.authenticatedContext(TEACHER2_UID, {
    email: TEACHER2_EMAIL,
    email_verified: true,
  }).firestore();
  const student10Db = testEnv.authenticatedContext(STUDENT_UID, {
    email: STUDENT_EMAIL,
    email_verified: true,
  }).firestore();
  const student12Db = testEnv.authenticatedContext(OTHER_STUDENT_UID, {
    email: "ananya.student@gmail.com",
    email_verified: true,
  }).firestore();

  // Seed admin user, teacher_whitelist slot_2, teacher doc, and two students
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      fullName: "Admin",
      email: ADMIN_EMAIL,
      role: "admin",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("teacher_whitelist").doc("slot_2").set({
      slotId: "slot_2",
      teacherEmail: TEACHER2_EMAIL,
      teacherPhone: TEACHER2_PHONE,
      fullName: "Rajesh Sir",
      subject: "Mathematics",
      status: "ACTIVE",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("teachers").doc(TEACHER2_UID).set({
      userId: TEACHER2_UID,
      slotId: "slot_2",
      fullName: "Rajesh Sir",
      qualification: "M.Sc. Mathematics",
      subject: "Mathematics",
      designation: "Senior Faculty",
      mobileNumber: TEACHER2_PHONE,
      active: true,
      published: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(STUDENT_UID).set({
      userId: STUDENT_UID,
      fullName: "Rohit Kumar",
      email: STUDENT_EMAIL,
      role: "student",
      className: "Class 10",
      board: "CBSE",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(OTHER_STUDENT_UID).set({
      userId: OTHER_STUDENT_UID,
      fullName: "Ananya Kumari",
      email: "ananya.student@gmail.com",
      role: "student",
      className: "Class 12",
      board: "BSEB",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // 1. notification_tokens: owner create/read, other student denied
  await assertSucceeds(
    student10Db.collection("notification_tokens").doc(STUDENT_UID).set({
      userId: STUDENT_UID,
      token: "fcm_dummy_token_1234567890_student10",
      role: "student",
      className: "Class 10",
      board: "CBSE",
      platform: "android",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(student10Db.collection("notification_tokens").doc(STUDENT_UID).get());
  await assertFails(student12Db.collection("notification_tokens").doc(STUDENT_UID).get());

  // 2. notifications: teacher sends to student, student marks read, other student denied read/spam
  await assertSucceeds(
    teacher2Db.collection("notifications").doc("notif_hw_1").set({
      userId: STUDENT_UID,
      title: "New Homework",
      body: "Complete chapter 3 exercises",
      category: "HOMEWORK",
      targetAudience: "CLASS",
      targetClass: "Class 10",
      targetBoard: "CBSE",
      relatedId: "hw_1",
      targetRoute: "homework",
      senderId: TEACHER2_UID,
      senderName: "Rajesh Sir",
      senderRole: "teacher",
      read: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    student10Db.collection("notifications").doc("notif_hw_1").update({
      read: true,
      updatedAt: nowPast(1000),
    })
  );
  await assertFails(student12Db.collection("notifications").doc("notif_hw_1").get());
  await assertFails(
    student12Db.collection("notifications").doc("spam_1").set({
      userId: STUDENT_UID,
      title: "Spam",
      body: "Not allowed",
      category: "ANNOUNCEMENT",
      senderId: OTHER_STUDENT_UID,
      read: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Student CAN send scoped SUBMISSION / REGISTRATION alert to an active teacher doc with matching senderId
  await assertSucceeds(
    student10Db.collection("notifications").doc("notif_sub_1").set({
      userId: TEACHER2_UID,
      title: "Homework Submitted",
      body: "Rohit submitted Chapter 3",
      category: "SUBMISSION",
      targetAudience: "TEACHERS_ADMINS",
      targetClass: "Class 10",
      targetBoard: "CBSE",
      targetRoute: "homework",
      senderId: STUDENT_UID,
      senderName: "Rohit Kumar",
      senderRole: "student",
      read: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Student cannot spoof senderId
  await assertFails(
    student10Db.collection("notifications").doc("notif_sub_spoof").set({
      userId: TEACHER2_UID,
      title: "Fake Submission",
      body: "Spoofed",
      category: "SUBMISSION",
      senderId: OTHER_STUDENT_UID,
      read: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 3. notification_history: teacher create/read, student denied
  await assertSucceeds(
    teacher2Db.collection("notification_history").doc("hist_1").set({
      title: "Unit Test Notice",
      message: "Physics test on Monday",
      category: "EXAM",
      targetAudience: "CLASS",
      targetClass: "Class 10",
      targetBoard: "CBSE",
      relatedId: "exam_1",
      targetRoute: "exams",
      recipientCount: 1,
      sentBy: TEACHER2_UID,
      sentByName: "Rajesh Sir",
      sentByRole: "teacher",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(teacher2Db.collection("notification_history").doc("hist_1").get());
  await assertFails(student10Db.collection("notification_history").doc("hist_1").get());

  // 4. announcements (Notice Board): published visible to matching student; draft denied to student
  await assertSucceeds(
    teacher2Db.collection("announcements").doc("notice_pub").set({
      title: "Admission Open",
      message: "Enrollments open for new batch",
      category: "ADMISSION",
      targetClass: "All",
      targetBoard: "ALL",
      priority: "NORMAL",
      noticeDate: "2026-12-24",
      attachmentUrl: "https://example.com/notice.pdf",
      attachmentName: "Admission Brochure",
      published: true,
      authorId: TEACHER2_UID,
      authorName: "Rajesh Sir",
      authorRole: "teacher",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    teacher2Db.collection("announcements").doc("notice_draft").set({
      title: "Draft Holiday",
      message: "Pending confirmation",
      category: "HOLIDAY",
      targetClass: "All",
      targetBoard: "ALL",
      priority: "NORMAL",
      published: false,
      authorId: TEACHER2_UID,
      authorName: "Rajesh Sir",
      authorRole: "teacher",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(student10Db.collection("announcements").doc("notice_pub").get());
  await assertFails(student10Db.collection("announcements").doc("notice_draft").get());

  // 5. admission_enquiries: student creates NEW, cannot set ENROLLED or read others; teacher reads; admin updates status
  await assertSucceeds(
    student10Db.collection("admission_enquiries").doc("enq_1").set({
      userId: STUDENT_UID,
      studentName: "Rohit Kumar",
      parentName: "Ramesh Kumar",
      contactNumber: "+919876543210",
      className: "Class 10",
      board: "CBSE",
      message: "Interested in Science batch",
      status: "NEW",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    student10Db.collection("admission_enquiries").doc("enq_bad").set({
      userId: STUDENT_UID,
      studentName: "Rohit Kumar",
      contactNumber: "+919876543210",
      className: "Class 10",
      board: "CBSE",
      status: "ENROLLED",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(student12Db.collection("admission_enquiries").doc("enq_1").get());
  await assertSucceeds(teacher2Db.collection("admission_enquiries").doc("enq_1").get());
  await assertFails(
    teacher2Db.collection("admission_enquiries").doc("enq_1").update({
      status: "CONTACTED",
      updatedAt: nowPast(1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("admission_enquiries").doc("enq_1").update({
      status: "CONTACTED",
      updatedAt: nowPast(1000),
    })
  );

  // 6. teachers.published: teacher cannot toggle own published flag; admin can
  await assertFails(
    teacher2Db.collection("teachers").doc(TEACHER2_UID).update({
      published: false,
      updatedAt: nowPast(1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("teachers").doc(TEACHER2_UID).update({
      published: false,
      updatedAt: nowPast(1000),
    })
  );

  // 7. app_settings: Phase 5 fields admin-only write, student read
  await assertSucceeds(
    adminDb.collection("app_settings").doc("main").set({
      instituteName: "GYAN KUNJ CLASSES",
      tagline: "One Platform. Complete Learning.",
      address: "Baraipura Chowk, West of Hanuman Mandir, Begusarai, Bihar, India",
      contactPhone: "+919905323709",
      officeHours: "Mon - Sat, 7:00 AM - 7:00 PM",
      locationVerified: true,
      admissionOpen: true,
      updatedBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(student10Db.collection("app_settings").doc("main").get());
  await assertFails(
    student10Db.collection("app_settings").doc("main").update({
      locationVerified: false,
      updatedAt: nowPast(1000),
    })
  );
});

test("9. Phase 6: Admin Panel security (slot_6 denied, teacher permissions, student active, app_settings, immutable audit logs & moderation)", async () => {
  const ts = nowPast(5000);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const teacher2Db = testEnv.authenticatedContext(TEACHER2_UID, {
    email: TEACHER2_EMAIL,
    email_verified: true,
  }).firestore();
  const student10Db = testEnv.authenticatedContext(STUDENT_UID, {
    email: STUDENT_EMAIL,
    email_verified: true,
  }).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      fullName: "Admin",
      email: ADMIN_EMAIL,
      role: "admin",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("teacher_whitelist").doc("slot_2").set({
      slotId: "slot_2",
      teacherEmail: TEACHER2_EMAIL,
      teacherPhone: TEACHER2_PHONE,
      fullName: "Rajesh Sir",
      subject: "Mathematics",
      status: "ACTIVE",
      active: true,
      permissions: ["STUDY_MATERIALS", "HOMEWORK"],
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("teachers").doc(TEACHER2_UID).set({
      userId: TEACHER2_UID,
      slotId: "slot_2",
      fullName: "Rajesh Sir",
      qualification: "M.Sc. Mathematics",
      subject: "Mathematics",
      designation: "Faculty",
      mobileNumber: TEACHER2_PHONE,
      active: true,
      published: true,
      permissions: ["STUDY_MATERIALS", "HOMEWORK"],
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(STUDENT_UID).set({
      userId: STUDENT_UID,
      fullName: "Rohit Kumar",
      email: STUDENT_EMAIL,
      role: "student",
      className: "Class 10",
      board: "CBSE",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("students").doc(STUDENT_UID).set({
      userId: STUDENT_UID,
      fullName: "Rohit Kumar",
      email: STUDENT_EMAIL,
      className: "Class 10",
      board: "CBSE",
      section: "A",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("study_materials").doc("mat_t2").set({
      title: "Quadratic Equations PDF",
      materialType: "PDF",
      className: "Class 10",
      board: "CBSE",
      subject: "Mathematics",
      teacherId: TEACHER2_UID,
      teacherName: "Rajesh Sir",
      published: true,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // 1. Max 5 teacher slots strictly enforced
  await assertFails(
    adminDb.collection("teacher_whitelist").doc("slot_6").set({
      slotId: "slot_6",
      teacherEmail: "sixth@gmail.com",
      teacherPhone: "+919000000006",
      fullName: "Sixth Teacher",
      subject: "Physics",
      status: "ACTIVE",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 2. Teacher cannot edit own permissions or active flag; Admin can
  await assertFails(
    teacher2Db.collection("teachers").doc(TEACHER2_UID).update({
      permissions: ["STUDY_MATERIALS", "HOMEWORK", "EXAMS"],
      updatedAt: nowPast(1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("teachers").doc(TEACHER2_UID).update({
      permissions: ["STUDY_MATERIALS", "HOMEWORK", "EXAMS"],
      updatedAt: nowPast(1000),
    })
  );

  // 3. Admin can deactivate student; student cannot reactivate self or elevate role
  await assertSucceeds(
    adminDb.collection("students").doc(STUDENT_UID).update({
      active: false,
      updatedAt: nowPast(1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(STUDENT_UID).update({
      active: false,
      updatedAt: nowPast(1000),
    })
  );
  await assertFails(
    student10Db.collection("students").doc(STUDENT_UID).update({
      active: true,
      updatedAt: nowPast(500),
    })
  );
  await assertFails(
    student10Db.collection("users").doc(STUDENT_UID).update({
      active: true,
      updatedAt: nowPast(500),
    })
  );
  await assertFails(
    student10Db.collection("users").doc(STUDENT_UID).update({
      role: "admin",
      updatedAt: nowPast(500),
    })
  );

  // 4. Expanded app_settings: Admin write allowed, teacher/student denied, student read allowed
  await assertSucceeds(
    adminDb.collection("app_settings").doc("main").set({
      instituteName: "GYAN KUNJ CLASSES",
      appName: "GKC PARIWAR",
      logoUrl: "https://example.com/logo.png",
      tagline: "One Platform. Complete Learning.",
      address: "Baraipura Chowk, West of Hanuman Mandir, Begusarai, Bihar, India",
      contactPhone: "+919905323709",
      aboutText: "Premier coaching for Classes 1-12.",
      admissionInfo: "Admissions open for CBSE & BSEB.",
      importantNotice: "Sunday weekly test at 9 AM.",
      locationVerified: true,
      admissionOpen: true,
      updatedBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(student10Db.collection("app_settings").doc("main").get());
  await assertFails(
    teacher2Db.collection("app_settings").doc("main").update({
      importantNotice: "Unauthorized notice",
      updatedAt: nowPast(1000),
    })
  );

  // 5. Admin can unpublish & delete teacher's study material
  await assertSucceeds(
    adminDb.collection("study_materials").doc("mat_t2").update({
      published: false,
      updatedAt: nowPast(1000),
    })
  );
  await assertSucceeds(adminDb.collection("study_materials").doc("mat_t2").delete());

  // 6. Immutable admin_activity_logs: Admin create/read allowed, update/delete denied, secrets denied, student/teacher denied
  await assertSucceeds(
    adminDb.collection("admin_activity_logs").doc("log_1").set({
      actionType: "STUDENT_DEACTIVATED",
      targetType: "students",
      targetId: STUDENT_UID,
      summary: "Deactivated student Rohit Kumar",
      actorUid: ADMIN_UID,
      actorName: "GKC Admin",
      actorRole: "admin",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(adminDb.collection("admin_activity_logs").doc("log_1").get());
  await assertFails(
    adminDb.collection("admin_activity_logs").doc("log_1").update({
      summary: "Tampered",
      updatedAt: nowPast(500),
    })
  );
  await assertFails(adminDb.collection("admin_activity_logs").doc("log_1").delete());
  await assertFails(
    adminDb.collection("admin_activity_logs").doc("log_secret").set({
      actionType: "SECRET_TEST",
      targetType: "system",
      targetId: "x",
      summary: "Should reject token field",
      token: "forbidden_token",
      actorUid: ADMIN_UID,
      actorName: "GKC Admin",
      actorRole: "admin",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(teacher2Db.collection("admin_activity_logs").doc("log_1").get());
  await assertFails(student10Db.collection("admin_activity_logs").doc("log_1").get());
  await assertFails(
    teacher2Db.collection("admin_activity_logs").doc("log_t2").set({
      actionType: "FORGED",
      targetType: "system",
      targetId: "x",
      summary: "Teacher cannot write admin log",
      actorUid: TEACHER2_UID,
      actorName: "Rajesh Sir",
      actorRole: "admin",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Phase 7: Deactivated users (users/{uid}.active == false) are blocked from protected writes but can read own status", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const disabledStudentDb = testEnv.authenticatedContext(STUDENT_UID, {
    email: STUDENT_EMAIL,
    email_verified: true,
  }).firestore();
  const ts = nowPast(5000);

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(STUDENT_UID).set({
      userId: STUDENT_UID,
      fullName: "Rohit Kumar",
      email: STUDENT_EMAIL,
      role: "student",
      className: "Class 10",
      board: "CBSE",
      section: "A",
      active: false,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("students").doc(STUDENT_UID).set({
      userId: STUDENT_UID,
      fullName: "Rohit Kumar",
      email: STUDENT_EMAIL,
      className: "Class 10",
      board: "CBSE",
      section: "A",
      active: false,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("homework").doc("hw_active_check").set({
      title: "Triangles Worksheet",
      description: "Solve Q1 to Q5",
      className: "Class 10",
      board: "CBSE",
      subject: "Mathematics",
      dueDateLabel: "Friday",
      teacherId: ADMIN_UID,
      teacherName: "GKC Admin",
      published: true,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Disabled student CAN still read own users/{uid} doc so UI shows Account Deactivated screen
  await assertSucceeds(disabledStudentDb.collection("users").doc(STUDENT_UID).get());

  // Disabled student CANNOT update own student profile
  await assertFails(
    disabledStudentDb.collection("students").doc(STUDENT_UID).update({
      mobileNumber: "+919000000000",
      updatedAt: nowPast(1000),
    })
  );

  // Disabled student CANNOT submit homework
  await assertFails(
    disabledStudentDb.collection("homework_submissions").doc("hw_sub_disabled").set({
      homeworkId: "hw_active_check",
      homeworkTitle: "Triangles Worksheet",
      studentId: STUDENT_UID,
      studentName: "Rohit Kumar",
      className: "Class 10",
      answerText: "My answers",
      status: "SUBMITTED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Disabled student CANNOT create admission enquiry
  await assertFails(
    disabledStudentDb.collection("admission_enquiries").doc("enq_disabled").set({
      userId: STUDENT_UID,
      studentName: "Rohit Kumar",
      contactNumber: "9876543210",
      className: "Class 10",
      board: "CBSE",
      status: "NEW",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Disabled student CANNOT create AI conversations or increment AI usage
  await assertFails(
    disabledStudentDb.collection("ai_conversations").doc("conv_disabled").set({
      conversationId: "conv_disabled",
      userId: STUDENT_UID,
      title: "Disabled AI test",
      language: "en",
      messageCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    disabledStudentDb.collection("ai_usage").doc(`${STUDENT_UID}_2026-12-25`).set({
      userId: STUDENT_UID,
      className: "Class 10",
      board: "CBSE",
      dateKey: "2026-12-25",
      requestCount: 1,
      attachmentCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin CAN reactivate the student, then enquiry creation succeeds again
  await assertSucceeds(
    adminDb.collection("users").doc(STUDENT_UID).update({
      active: true,
      updatedAt: nowPast(500),
    })
  );
  await assertSucceeds(
    disabledStudentDb.collection("admission_enquiries").doc("enq_reactivated").set({
      userId: STUDENT_UID,
      studentName: "Rohit Kumar",
      contactNumber: "9876543210",
      className: "Class 10",
      board: "CBSE",
      status: "NEW",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});



