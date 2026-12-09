"use strict";

const { randomUUID } = require("node:crypto");
const { initializeApp, deleteApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");

const PROJECT_ID = "demo-libros";

// Connects the Admin SDK to the Firestore emulator only; refuses to run against a real project.
function emulatorDb(t) {
  if (!process.env.FIRESTORE_EMULATOR_HOST) {
    throw new Error("FIRESTORE_EMULATOR_HOST is not set: run under firebase emulators:exec --only firestore");
  }
  const app = initializeApp({ projectId: PROJECT_ID }, `emulator-${randomUUID()}`);
  t.after(() => deleteApp(app));
  return getFirestore(app);
}

const uniqueUid = (label) => `${label}-${randomUUID()}`;

module.exports = { emulatorDb, uniqueUid };
