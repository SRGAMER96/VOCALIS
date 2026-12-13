const { describe, it, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds
} = require("@firebase/rules-unit-testing");
const {
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  collection,
  getDocs,
  query,
  orderBy,
  serverTimestamp
} = require("firebase/firestore");

const PROJECT_ID = "demo-vocalis-rules";
const DB_ID = "ai-studio-android-bd78863e-d9d0-4082-8cc0-f016157de9f5";

let testEnv;

function validUserProfile(uid) {
  return {
    uid,
    displayName: "Alex Rivera",
    email: "alex@example.com",
    updatedAt: serverTimestamp()
  };
}

function validProject(userId) {
  return {
    userId,
    name: "Q4 Brand Documentary",
    description: "Warm documentary read",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  };
}

function validLine(userId, projectId) {
  return {
    userId,
    projectId,
    orderIndex: 0,
    title: "Scene 1 - Opening Hook",
    scriptText: "Before dawn breaks, the studio wakes up.",
    multiSpeaker: false,
    selectedTakeId: null,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  };
}

function validTake(userId, lineId = null, projectId = null) {
  const payload = {
    userId,
    label: "Opening Hook Take 1",
    scriptSnapshot: "Before dawn breaks, the studio wakes up.",
    voicePrimary: "Kore",
    multiSpeaker: false,
    styleDirection: "Warm documentary narrator",
    languageCode: "en-US",
    modelId: "gemini-3.1-flash-tts-preview",
    localFileName: "take_abc.wav",
    durationMs: 4200,
    waveformPeaks: [0.2, 0.5, 0.8, 0.4],
    favorite: false,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  };
  if (lineId !== null) payload.lineId = lineId;
  if (projectId !== null) payload.projectId = projectId;
  return payload;
}

function validPreferences(userId) {
  return {
    userId,
    preferredModelId: "gemini-3.1-flash-tts-preview",
    defaultVoiceId: "Kore",
    defaultStylePreset: "NARRATION",
    defaultLanguageCode: "auto",
    defaultExportQuality: "STUDIO",
    themeMode: "DARK",
    favoriteVoiceIds: ["Kore", "Charon"],
    updatedAt: serverTimestamp()
  };
}

describe("Vocalis Firestore Security Rules", () => {
  before(async () => {
    const rules = fs.readFileSync("firestore.rules", "utf8");
    testEnv = await initializeTestEnvironment({
      projectId: PROJECT_ID,
      firestore: {
        databaseId: DB_ID,
        rules,
        host: "127.0.0.1",
        port: 8085
      }
    });
  });

  after(async () => {
    await testEnv.cleanup();
  });

  beforeEach(async () => {
    await testEnv.clearFirestore();
  });

  it("denies all unauthenticated reads and writes", async () => {
    const anonDb = testEnv.unauthenticatedContext().firestore();
    await assertFails(getDoc(doc(anonDb, "users", "alice")));
    await assertFails(setDoc(doc(anonDb, "users", "alice", "projects", "p1"), validProject("alice")));
    await assertFails(getDocs(collection(anonDb, "users", "alice", "takes")));
  });

  it("allows owner to create/read/update user profile, rejects cross-user and extra id", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const bobDb = testEnv.authenticatedContext("bob").firestore();

    await assertSucceeds(setDoc(doc(aliceDb, "users", "alice"), validUserProfile("alice")));
    await assertSucceeds(getDoc(doc(aliceDb, "users", "alice")));
    await assertSucceeds(updateDoc(doc(aliceDb, "users", "alice"), {
      displayName: "Alex R.",
      updatedAt: serverTimestamp()
    }));

    // Bob cannot read or write Alice's profile
    await assertFails(getDoc(doc(bobDb, "users", "alice")));
    await assertFails(setDoc(doc(bobDb, "users", "alice"), validUserProfile("alice")));

    // Reject stray @DocumentId 'id' field
    await assertFails(setDoc(doc(aliceDb, "users", "alice2"), {
      id: "alice2",
      ...validUserProfile("alice2")
    }));
  });

  it("allows owner project CRUD + ordered list query, blocks cross-user and immutable createdAt tampering", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const bobDb = testEnv.authenticatedContext("bob").firestore();
    const projectRef = doc(aliceDb, "users", "alice", "projects", "proj1");

    await assertSucceeds(setDoc(projectRef, validProject("alice")));
    await assertSucceeds(updateDoc(projectRef, {
      name: "Updated Documentary",
      updatedAt: serverTimestamp()
    }));
    await assertSucceeds(updateDoc(projectRef, {
      updatedAt: serverTimestamp()
    }));

    // Immutable createdAt change rejected
    await assertFails(updateDoc(projectRef, {
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    }));

    // List query succeeds on owner path
    await assertSucceeds(getDocs(query(collection(aliceDb, "users", "alice", "projects"), orderBy("updatedAt", "desc"))));

    // Cross-user rejected
    await assertFails(getDoc(doc(bobDb, "users", "alice", "projects", "proj1")));
    await assertFails(deleteDoc(doc(bobDb, "users", "alice", "projects", "proj1")));

    // Owner delete succeeds
    await assertSucceeds(deleteDoc(projectRef));
  });

  it("allows script lines create, partial selectedTakeId update, list, and delete", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const bobDb = testEnv.authenticatedContext("bob").firestore();
    const lineRef = doc(aliceDb, "users", "alice", "projects", "proj1", "lines", "line1");

    await assertSucceeds(setDoc(lineRef, validLine("alice", "proj1")));
    await assertSucceeds(updateDoc(lineRef, {
      selectedTakeId: "take_123",
      updatedAt: serverTimestamp()
    }));
    await assertSucceeds(getDocs(query(
      collection(aliceDb, "users", "alice", "projects", "proj1", "lines"),
      orderBy("orderIndex", "asc")
    )));

    // Reject mismatched projectId
    await assertFails(setDoc(doc(aliceDb, "users", "alice", "projects", "proj1", "lines", "bad"), {
      ...validLine("alice", "other_proj")
    }));
    await assertFails(getDocs(collection(bobDb, "users", "alice", "projects", "proj1", "lines")));
    await assertSucceeds(deleteDoc(lineRef));
  });

  it("allows take create, rename/favorite updates, list, and delete; blocks immutable scriptSnapshot edits", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const bobDb = testEnv.authenticatedContext("bob").firestore();
    const takeRef = doc(aliceDb, "users", "alice", "takes", "take1");

    await assertSucceeds(setDoc(takeRef, validTake("alice", "line1", "proj1")));
    await assertSucceeds(updateDoc(takeRef, {
      label: "Renamed Take",
      updatedAt: serverTimestamp()
    }));
    await assertSucceeds(updateDoc(takeRef, {
      favorite: true,
      updatedAt: serverTimestamp()
    }));
    await assertSucceeds(getDocs(query(collection(aliceDb, "users", "alice", "takes"), orderBy("createdAt", "desc"))));

    // Reject mutating scriptSnapshot or voicePrimary
    await assertFails(updateDoc(takeRef, {
      scriptSnapshot: "Tampered",
      updatedAt: serverTimestamp()
    }));

    // Reject stray 'id' field
    await assertFails(setDoc(doc(aliceDb, "users", "alice", "takes", "take2"), {
      id: "take2",
      ...validTake("alice")
    }));

    // Cross-user rejected
    await assertFails(getDoc(doc(bobDb, "users", "alice", "takes", "take1")));
    await assertSucceeds(deleteDoc(takeRef));
  });

  it("allows preferences doc at 'settings' only and rejects arbitrary preference doc IDs or extra fields", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const prefRef = doc(aliceDb, "users", "alice", "preferences", "settings");

    await assertSucceeds(setDoc(prefRef, validPreferences("alice")));
    await assertSucceeds(updateDoc(prefRef, {
      themeMode: "LIGHT",
      updatedAt: serverTimestamp()
    }));

    // Disallow wrong doc ID
    await assertFails(setDoc(doc(aliceDb, "users", "alice", "preferences", "other"), validPreferences("alice")));

    // Disallow saving customApiKey in Firestore preferences
    await assertFails(setDoc(prefRef, {
      ...validPreferences("alice"),
      customApiKey: "AIzaSecret"
    }));
  });
});
