const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("moodEntries").get()
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("chatMessages").doc("m1").set({
      userId: ALICE_UID,
      sender: "user",
      text: "Hola",
      createdAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user isolation blocks Bob from reading or writing Alice's subcollections", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("moodEntries").doc("e1").set({
      userId: ALICE_UID,
      mood: "FELIZ",
      intensity: 4,
      note: "Me sentí bien hoy",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("moodEntries").doc("e1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("moodEntries").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("moodEntries").doc("e1").update({
      note: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can manage profile, chat messages, mood entries, projects, and reminders", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  // Profile
  const profileRef = db.collection("users").doc(ALICE_UID).collection("profile").doc("preferences");
  await assertSucceeds(
    profileRef.set({
      userId: ALICE_UID,
      displayName: "Emi",
      dailyMessagesEnabled: true,
      motivationFrequencyHours: 4,
      lastWidgetMood: "FELIZ",
      lastDailyMessage: "¡Hoy puedes con pasitos pequeños!",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    profileRef.update({
      lastWidgetMood: "TRANQUILO",
      updatedAt: updated,
    })
  );

  // Chat messages + reaction
  const msgRef = db.collection("users").doc(ALICE_UID).collection("chatMessages").doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      sender: "companion",
      companionId: "kira",
      text: "¡Hola! Qué alegría verte por aquí.",
      createdAt: created,
    })
  );
  await assertSucceeds(
    msgRef.update({
      reaction: "❤️",
    })
  );
  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).collection("chatMessages").orderBy("createdAt", "asc").get()
  );

  // Companion bonds
  const bondRef = db.collection("users").doc(ALICE_UID).collection("companionBonds").doc("kira");
  await assertSucceeds(
    bondRef.set({
      userId: ALICE_UID,
      companionId: "kira",
      xp: 20,
      level: 1,
      interactions: 1,
      claimedGifts: [],
      favoriteMemories: [],
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    bondRef.update({
      xp: 60,
      level: 2,
      interactions: 2,
      claimedGifts: ["lv2"],
      updatedAt: updated,
    })
  );

  // Worry notes
  const worryRef = db.collection("users").doc(ALICE_UID).collection("worryNotes").doc("worry_1");
  await assertSucceeds(
    worryRef.set({
      userId: ALICE_UID,
      text: "Me preocupa no llegar a tiempo con mi tarea.",
      status: "TRANSFORMADA",
      reframeNote: "Empieza con diez minutos tranquilos, paso a paso.",
      companionId: "mina",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Mood entries
  const moodRef = db.collection("users").doc(ALICE_UID).collection("moodEntries").doc("mood_1");
  await assertSucceeds(
    moodRef.set({
      userId: ALICE_UID,
      mood: "TRANQUILO",
      intensity: 3,
      note: "Respiré hondo antes de empezar.",
      gratitude: "Un café calientito",
      tags: ["calma", "mañana"],
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    moodRef.update({
      companionNote: "Qué bonito gesto contigo misma.",
      companionId: "hana",
      updatedAt: updated,
    })
  );
  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).collection("moodEntries").orderBy("createdAt", "desc").get()
  );

  // Projects
  const projRef = db.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1");
  await assertSucceeds(
    projRef.set({
      userId: ALICE_UID,
      title: "Terminar cuaderno de dibujo",
      description: "Una página tranquila al día",
      category: "CREATIVO",
      progress: 25,
      completedSteps: 1,
      totalSteps: 4,
      status: "ACTIVO",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    projRef.update({
      completedSteps: 2,
      progress: 50,
      updatedAt: updated,
    })
  );

  // Reminders
  const remRef = db.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1");
  await assertSucceeds(
    remRef.set({
      userId: ALICE_UID,
      title: "Tomar agüita",
      message: "¡No olvides hidratarte, te quiero bien!",
      reminderType: "AGUA",
      hour: 10,
      minute: 30,
      enabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    remRef.update({
      enabled: false,
      updatedAt: updated,
    })
  );
});

test("Rejects shadow fields, @DocumentId id field, future timestamps, invalid bounds, and immutable mutation", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Extra `id` field must fail
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("moodEntries").doc("bad_id").set({
      id: "bad_id",
      userId: ALICE_UID,
      mood: "FELIZ",
      intensity: 4,
      note: "No id allowed",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Shadow field must fail
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("projects").doc("bad_shadow").set({
      userId: ALICE_UID,
      title: "Test",
      category: "PERSONAL",
      progress: 0,
      completedSteps: 0,
      totalSteps: 3,
      status: "ACTIVO",
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Future timestamp must fail
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("chatMessages").doc("bad_time").set({
      userId: ALICE_UID,
      sender: "user",
      text: "Timestamp futuro",
      createdAt: new Date(Date.now() + 60000),
    })
  );

  // CompletedSteps > TotalSteps must fail
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("projects").doc("bad_steps").set({
      userId: ALICE_UID,
      title: "Pasos inválidos",
      category: "ESTUDIO",
      progress: 100,
      completedSteps: 5,
      totalSteps: 3,
      status: "ACTIVO",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Mutating immutable createdAt must fail
  const moodRef = db.collection("users").doc(ALICE_UID).collection("moodEntries").doc("m_imm");
  await assertSucceeds(
    moodRef.set({
      userId: ALICE_UID,
      mood: "CALMA" === "CALMA" ? "TRANQUILO" : "FELIZ",
      intensity: 3,
      note: "Ok",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    moodRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
