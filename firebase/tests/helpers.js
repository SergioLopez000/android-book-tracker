// Shared setup for the Firestore rules tests. Run through `firebase emulators:exec` so that
// FIRESTORE_EMULATOR_HOST is set; the project id is a demo id, so no credentials are involved.
const { readFileSync } = require("node:fs");
const { join } = require("node:path");
const { initializeTestEnvironment } = require("@firebase/rules-unit-testing");
const { Timestamp, serverTimestamp } = require("firebase/firestore");

const PROJECT_ID = "demo-libros";
const RULES_PATH = join(__dirname, "..", "firestore.rules");

async function createTestEnv() {
  return initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules: readFileSync(RULES_PATH, "utf8") },
  });
}

// A book that satisfies every rule; `overrides` replaces or (with undefined) removes fields.
function validBook(overrides = {}) {
  const book = {
    title: "Dune",
    author: "Frank Herbert",
    coverUrl: null,
    rating: 4.5,
    review: "A classic.",
    dateFinishedEpochDay: 19800,
    updatedAt: serverTimestamp(),
    ...overrides,
  };
  for (const key of Object.keys(book)) {
    if (book[key] === undefined) delete book[key];
  }
  return book;
}

module.exports = { PROJECT_ID, createTestEnv, validBook, Timestamp };
