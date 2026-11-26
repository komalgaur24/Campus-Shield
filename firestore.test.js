const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const STUDENT_UID = "student_alice_123";
const OFFICIAL_UID = "security_bob_456";
const OTHER_STUDENT_UID = "student_charlie_789";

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

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

function makeProfile(uid, role = "Student") {
  const now = pastDate(5000);
  return {
    userId: uid,
    displayName: "Alice Rivera",
    username: "alice_r",
    role,
    department: role === "Security" ? "Campus Security" : "Computer Science",
    campusId: "CS-2026-01",
    bio: "Safety volunteer",
    avatarColorHex: "#00D4FF",
    avatarIcon: "shield",
    accountVerified: true,
    themeMode: "dark",
    createdAt: now,
    updatedAt: now,
  };
}

function makeIncident(reporterId, status = "SUBMITTED") {
  const now = pastDate(5000);
  return {
    incidentCode: "INC-1001",
    reporterId,
    reporterName: "Alice Rivera",
    reporterRole: "Student",
    title: "Smoke near Engineering Lab 2",
    description: "Visible smoke detected near north electrical panel on 2nd floor.",
    category: "Fire or smoke",
    severity: "High",
    status,
    visibility: "campus",
    building: "Engineering Laboratories",
    floor: "2nd Floor",
    room: "Lab 204",
    zone: "North Wing",
    landmark: "North Stairwell",
    indoor: true,
    latitude: 37.4221,
    longitude: -122.0841,
    accuracyMeters: 8.5,
    locationSource: "Fused GPS + Manual Floor",
    nearestMedical: "Campus Medical Centre (210m)",
    nearestExit: "North Wing Fire Exit B",
    nearestSecurity: "Security Post Alpha (140m)",
    nearestAssembly: "Central Quad Assembly Zone",
    evidenceCount: 1,
    evidenceSummary: "Photo captured via CameraX",
    evidenceHash: "a1b2c3d4e5f6",
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("incidents").where("visibility", "==", "campus").get());
  await assertFails(unauthDb.collection("users").doc(STUDENT_UID).set(makeProfile(STUDENT_UID)));
  await assertFails(unauthDb.collection("landmarks").where("visibility", "==", "campus").get());
  await assertFails(unauthDb.collection("notifications").where("visibility", "==", "campus").get());
});

test("User profile and private PII isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const bobDb = testEnv.authenticatedContext(OFFICIAL_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(STUDENT_UID).set(makeProfile(STUDENT_UID)));
  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_UID).collection("private").doc("info").set({
      userId: STUDENT_UID,
      email: "alice@campus.edu",
      recoveryEmail: "alice.recovery@gmail.com",
      notifyIncidents: true,
      notifyAlarms: true,
      sharePreciseGps: true,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Cross-user read/write on profile and private PII must fail
  await assertFails(bobDb.collection("users").doc(STUDENT_UID).get());
  await assertFails(bobDb.collection("users").doc(STUDENT_UID).collection("private").doc("info").get());
  await assertFails(aliceDb.collection("users").doc(STUDENT_UID).set({ ...makeProfile(STUDENT_UID), id: STUDENT_UID }));

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(STUDENT_UID).update({
      displayName: "Future Alice",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Alarms CRUD strictly scoped to owner", async () => {
  const aliceDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(OTHER_STUDENT_UID).firestore();
  const now = pastDate(3000);

  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_UID).collection("alarms").doc("alarm_1").set({
      userId: STUDENT_UID,
      title: "Evening Walk Check-In",
      hour: 21,
      minute: 30,
      enabled: true,
      repeatDays: ["MON", "WED", "FRI"],
      soundId: "shield_pulse",
      soundLabel: "Shield Pulse",
      vibrate: true,
      alarmType: "Safety Check-In",
      note: "Check in before leaving library",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(STUDENT_UID).collection("alarms").get());
  await assertFails(charlieDb.collection("users").doc(STUDENT_UID).collection("alarms").get());
  await assertFails(
    charlieDb.collection("users").doc(STUDENT_UID).collection("alarms").doc("alarm_1").update({
      enabled: false,
      updatedAt: pastDate(1000),
    })
  );
});

test("Incident submission, AI enrichment, official verification, and query alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const bobDb = testEnv.authenticatedContext(OFFICIAL_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(OTHER_STUDENT_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(STUDENT_UID).set(makeProfile(STUDENT_UID, "Student")));
  await assertSucceeds(bobDb.collection("users").doc(OFFICIAL_UID).set(makeProfile(OFFICIAL_UID, "Security")));
  await assertSucceeds(charlieDb.collection("users").doc(OTHER_STUDENT_UID).set(makeProfile(OTHER_STUDENT_UID, "Student")));

  // Student cannot submit a pre-verified incident
  await assertFails(aliceDb.collection("incidents").doc("inc_bad").set(makeIncident(STUDENT_UID, "VERIFIED")));

  // Student submits SUBMITTED incident
  await assertSucceeds(aliceDb.collection("incidents").doc("inc_1").set(makeIncident(STUDENT_UID, "SUBMITTED")));

  // Student attaches 3-agent outputs without changing status
  await assertSucceeds(
    aliceDb.collection("incidents").doc("inc_1").update({
      agent1Category: "Fire or smoke",
      agent1Severity: "High",
      agent1Confidence: 0.92,
      agent1Summary: "Smoke detected near electrical panel. Missing: exact breaker ID.",
      agent1Status: "Completed",
      agent2Priority: "High",
      agent2Department: "Fire & Safety Team",
      agent2ActionsText: "1. Evacuate Lab 204\n2. Dispatch Campus Fire & Security\nPrecaution: Exit via North Stairwell.",
      agent2Status: "Completed",
      agent3NotificationTitle: "HIGH FIRE ALERT — INC-1001",
      agent3NotificationBody: "Engineering Laboratories, 2nd Floor, Lab 204 | Depts: Fire & Safety, Security",
      agent3Status: "Completed",
      updatedAt: pastDate(1000),
    })
  );

  // Student CANNOT verify their own incident
  await assertFails(
    aliceDb.collection("incidents").doc("inc_1").update({
      status: "VERIFIED",
      updatedAt: pastDate(500),
    })
  );

  // Another student CANNOT verify an incident
  await assertFails(
    charlieDb.collection("incidents").doc("inc_1").update({
      status: "VERIFIED",
      updatedAt: pastDate(500),
    })
  );

  // Security official CAN verify and assign
  await assertSucceeds(
    bobDb.collection("incidents").doc("inc_1").update({
      status: "VERIFIED",
      assignedDepartment: "Campus Security",
      verifiedByUid: OFFICIAL_UID,
      verifiedByName: "Officer Bob",
      verifiedByRole: "Security",
      verificationRemarks: "Confirmed via CCTV & patrol dispatch.",
      updatedAt: pastDate(300),
    })
  );

  // Aligned campus query succeeds; unfiltered query fails
  await assertSucceeds(charlieDb.collection("incidents").where("visibility", "==", "campus").get());
  await assertFails(charlieDb.collection("incidents").get());
});

test("Landmarks, shared routes, and real-time notifications rules", async () => {
  const aliceDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const bobDb = testEnv.authenticatedContext(OFFICIAL_UID).firestore();
  const now = pastDate(4000);

  await assertSucceeds(
    aliceDb.collection("landmarks").doc("lm_1").set({
      ownerId: STUDENT_UID,
      ownerName: "Alice",
      name: "Emergency Blue Light #4",
      category: "Safe Zone",
      building: "Library",
      floor: "Ground Floor",
      notes: "Working emergency intercom & AED nearby",
      latitude: 37.422,
      longitude: -122.084,
      mapX: 0.42,
      mapY: 0.35,
      visibility: "campus",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(bobDb.collection("landmarks").where("visibility", "==", "campus").get());
  await assertFails(bobDb.collection("landmarks").doc("lm_1").delete());

  await assertSucceeds(
    aliceDb.collection("shared_routes").doc("rt_1").set({
      ownerId: STUDENT_UID,
      ownerName: "Alice",
      routeName: "Library to Hostel North",
      shareCode: "SHIELD-904",
      visibility: "shared",
      pointsJson: "[{\"lat\":37.422,\"lng\":-122.084}]",
      totalDistanceMeters: 340.5,
      activeTracking: true,
      lastLat: 37.422,
      lastLng: -122.084,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(bobDb.collection("shared_routes").where("visibility", "==", "shared").get());

  await assertSucceeds(
    aliceDb.collection("notifications").doc("notif_1").set({
      incidentId: "inc_1",
      incidentCode: "INC-1001",
      senderId: STUDENT_UID,
      title: "New Incident Reported: INC-1001",
      body: "Smoke near Engineering Lab 2",
      category: "Fire or smoke",
      severity: "High",
      targetRole: "ALL",
      visibility: "campus",
      acknowledgedByIds: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob acknowledges the notification
  await assertSucceeds(
    bobDb.collection("notifications").doc("notif_1").update({
      acknowledgedByIds: [OFFICIAL_UID],
      updatedAt: pastDate(500),
    })
  );
});
