/**
 * OnCampus — Firestore seed script.
 *
 * Pushes:
 *   - 5 demo campuses to `/campuses/<auto-id>`
 *   - 3 valid student IDs per campus to `/validStudentIds/<campusId>/ids/<id>`
 *   - ~12 demo signals across the campuses
 *
 * USAGE
 *   1. Make sure you have Node.js installed (`node --version` ≥ 18).
 *   2. From this folder:   npm install firebase-admin
 *   3. Drop your Firebase service-account JSON next to this file as
 *      `serviceAccountKey.json` (gitignored).
 *   4. Run:   node seed.js
 *
 *   You can re-run it any time — demo content is tagged with `demo: true`
 *   and cleared before re-inserting.
 *
 *   Valid student IDs used for demo logins (any campus): 10000001, 10000002, 10000003
 *   PIN: choose your own on first login, then it sticks.
 */

const admin = require("firebase-admin");
const serviceAccount = require("./serviceAccountKey.json");

admin.initializeApp({ credential: admin.credential.cert(serviceAccount) });
const db = admin.firestore();

// ---------------------------------------------------------------------------
//  Demo data
// ---------------------------------------------------------------------------

// Note: the seed uses *named* document IDs so the seed signals can point to
// the same campusId every time. The admin "Add Campus" flow uses auto-ids,
// which is also fine — both shapes coexist.
const CAMPUSES = [
  { id: "ku_main",    name: "Kenyatta University - Main",   latitude: -1.1796, longitude: 36.9319, address: "Thika Road, Nairobi", idFormat: "\\d{6,10}" },
  { id: "uon_main",   name: "University of Nairobi - Main", latitude: -1.2790, longitude: 36.8166, address: "University Way, Nairobi", idFormat: "\\d{6,10}" },
  { id: "jkuat_main", name: "JKUAT - Juja Main",            latitude: -1.0951, longitude: 37.0145, address: "Thika Superhighway, Juja", idFormat: "\\d{6,10}" },
  { id: "strathmore", name: "Strathmore University",        latitude: -1.3098, longitude: 36.8141, address: "Ole Sangale Road, Nairobi", idFormat: "\\d{6,10}" },
  { id: "usiu",       name: "USIU-Africa",                  latitude: -1.2202, longitude: 36.8849, address: "Thika Road, Nairobi", idFormat: "\\d{6,10}" },
];

const DEMO_VALID_IDS = ["10000001", "10000002", "10000003"];

const NOW = Date.now();
const HOUR = 60 * 60 * 1000;

const SIGNALS = [
  { text: "Free pizza in the engineering block until 4pm — student council event!",        category: "Food",         campusId: "ku_main", minutesAgo: 5,   durationHours: 2, confirmCount: 12, disputeCount: 0, thankCount: 8, offset: { lat: 0.0010,  lng: 0.0008 } },
  { text: "Library wing 2 is completely empty right now. Quiet zone is open.",             category: "Study",        campusId: "ku_main", minutesAgo: 12,  durationHours: 1, confirmCount: 5,  disputeCount: 0, thankCount: 9, offset: { lat: -0.0005, lng: 0.0010 } },
  { text: "Long queue at the bursar's office, came back. Try after 2pm.",                  category: "Alert",        campusId: "ku_main", minutesAgo: 25,  durationHours: 1, confirmCount: 18, disputeCount: 1, thankCount: 14, offset: { lat: -0.0008, lng: -0.0003 } },
  { text: "Lost a black HP laptop bag near LH3. If found please call 0712 345 678.",       category: "Lost & Found", campusId: "ku_main", minutesAgo: 45,  durationHours: 6, confirmCount: 0,  disputeCount: 0, thankCount: 4, offset: { lat: 0.0003, lng: -0.0006 } },
  { text: "ECO 201 lecture moved from LH4 to LH7 today.",                                  category: "Event",        campusId: "ku_main", minutesAgo: 60,  durationHours: 2, confirmCount: 22, disputeCount: 2, thankCount: 11, offset: { lat: 0.0006, lng: -0.0011 } },
  { text: "Hostel block C water has been restored.",                                       category: "General",      campusId: "ku_main", minutesAgo: 75,  durationHours: 1, confirmCount: 8,  disputeCount: 0, thankCount: 6, offset: { lat: -0.0014, lng: 0.0005 } },
  { text: "Career fair starts at 10am tomorrow in the main hall — all faculties welcome.", category: "Event",        campusId: "ku_main", minutesAgo: 90,  durationHours: 12, confirmCount: 31, disputeCount: 0, thankCount: 27, offset: { lat: 0.0001, lng: 0.0003 } },
  { text: "Slippery floor outside chemistry lab — be careful.",                            category: "Alert",        campusId: "ku_main", minutesAgo: 110, durationHours: 1, confirmCount: 9,  disputeCount: 0, thankCount: 12, offset: { lat: -0.0010, lng: 0.0014 } },
  { text: "Free coffee at JKUAT entrepreneurs hub today, first 50 students.",              category: "Food",         campusId: "jkuat_main", minutesAgo: 8,  durationHours: 1, confirmCount: 6, disputeCount: 0, thankCount: 3, offset: { lat: 0, lng: 0 } },
  { text: "UoN main library will close at 6pm today for maintenance.",                     category: "Alert",        campusId: "uon_main",   minutesAgo: 30, durationHours: 4, confirmCount: 14, disputeCount: 0, thankCount: 9, offset: { lat: 0, lng: 0 } },
  { text: "Strathmore: meet-up for AI club, 4pm, room SBS 304.",                           category: "Event",        campusId: "strathmore", minutesAgo: 20, durationHours: 3, confirmCount: 4, disputeCount: 0, thankCount: 5, offset: { lat: 0, lng: 0 } },
  { text: "USIU cafeteria has new ugali + sukuma combo at 250 KSh.",                       category: "Food",         campusId: "usiu",       minutesAgo: 15, durationHours: 2, confirmCount: 7, disputeCount: 1, thankCount: 4, offset: { lat: 0, lng: 0 } },
];

// ---------------------------------------------------------------------------
//  Run
// ---------------------------------------------------------------------------

async function clearOldDemoSignals() {
  const snap = await db.collection("signals").where("demo", "==", true).get();
  if (snap.empty) return 0;
  const batch = db.batch();
  snap.docs.forEach((d) => batch.delete(d.ref));
  await batch.commit();
  return snap.size;
}

async function seedCampuses() {
  const batch = db.batch();
  for (const c of CAMPUSES) {
    batch.set(db.collection("campuses").doc(c.id), {
      name: c.name,
      latitude: c.latitude,
      longitude: c.longitude,
      address: c.address,
      idFormat: c.idFormat,
    });
  }
  await batch.commit();
  return CAMPUSES.length;
}

async function seedValidIds() {
  let total = 0;
  for (const c of CAMPUSES) {
    const batch = db.batch();
    for (const id of DEMO_VALID_IDS) {
      batch.set(
        db.collection("validStudentIds").doc(c.id).collection("ids").doc(id),
        { active: true }
      );
      total++;
    }
    await batch.commit();
  }
  return total;
}

async function seedSignals() {
  const byId = Object.fromEntries(CAMPUSES.map((c) => [c.id, c]));
  let count = 0;
  for (const s of SIGNALS) {
    const c = byId[s.campusId];
    if (!c) continue;
    const timestamp = NOW - s.minutesAgo * 60 * 1000;
    const expiryTimestamp = timestamp + s.durationHours * HOUR;
    await db.collection("signals").add({
      text: s.text,
      category: s.category,
      campusId: s.campusId,
      timestamp,
      expiryTimestamp,
      userId: "demo_user",
      latitude: c.latitude + (s.offset?.lat ?? 0),
      longitude: c.longitude + (s.offset?.lng ?? 0),
      confirmCount: s.confirmCount,
      disputeCount: s.disputeCount,
      thankCount: s.thankCount,
      imageUrl: "",
      demo: true,
    });
    count++;
  }
  return count;
}

(async () => {
  console.log("OnCampus seed — starting");
  const removed = await clearOldDemoSignals();
  if (removed) console.log(` cleared ${removed} old demo signals`);
  const c = await seedCampuses();
  console.log(` upserted ${c} campuses`);
  const v = await seedValidIds();
  console.log(` upserted ${v} valid student-IDs (${DEMO_VALID_IDS.join(", ")} per campus)`);
  const s = await seedSignals();
  console.log(` inserted ${s} signals`);
  console.log("Done.");
  process.exit(0);
})().catch((err) => {
  console.error("Seed failed:", err);
  process.exit(1);
});
