// Shared setup for the Firestore rules tests. Run through `firebase emulators:exec` so that
// FIRESTORE_EMULATOR_HOST is set; the project id is a demo id, so no credentials are involved.
const { readFileSync } = require("node:fs");
const { join } = require("node:path");
const { initializeTestEnvironment } = require("@firebase/rules-unit-testing");
const { Timestamp, serverTimestamp, doc, setDoc, writeBatch } = require("firebase/firestore");

const PROJECT_ID = "demo-libros";
const RULES_PATH = join(__dirname, "..", "firestore.rules");

async function createTestEnv() {
  return initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules: readFileSync(RULES_PATH, "utf8") },
  });
}

// Applies `overrides` to `base`: a value replaces the field, `undefined` removes it.
function withOverrides(base, overrides) {
  const data = { ...base, ...overrides };
  for (const key of Object.keys(data)) {
    if (data[key] === undefined) delete data[key];
  }
  return data;
}

// A book that satisfies every rule; `overrides` replaces or (with undefined) removes fields.
function validBook(overrides = {}) {
  return withOverrides({
    title: "Dune",
    author: "Frank Herbert",
    coverUrl: null,
    rating: 7,
    review: "A classic.",
    dateFinishedEpochDay: 19800,
    updatedAt: serverTimestamp(),
  }, overrides);
}

// A movie that satisfies every rule; `overrides` replaces or (with undefined) removes fields.
function validMovie(overrides = {}) {
  return withOverrides({
    title: "Past Lives",
    director: "Celine Song",
    year: 2023,
    rating: 8,
    review: "Quiet and precise.",
    dateWatchedEpochDay: 19800,
    updatedAt: serverTimestamp(),
  }, overrides);
}

// A wishlist book ("Want to read"): no date, rating or review; `addedAt` is the server time it was added.
function validWishlistBook(overrides = {}) {
  return withOverrides({
    title: "Dune",
    author: "Frank Herbert",
    coverUrl: null,
    status: "wishlist",
    addedAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  }, overrides);
}

// A wishlist movie ("Want to watch"): no date, rating or review; `addedAt` is the server time it was added.
function validWishlistMovie(overrides = {}) {
  return withOverrides({
    title: "Past Lives",
    director: "Celine Song",
    status: "wishlist",
    addedAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  }, overrides);
}

const DAY_MS = 24 * 60 * 60 * 1000;
const inDays = (n) => Timestamp.fromMillis(Date.now() + n * DAY_MS);

const validList = (overrides = {}) => withOverrides({ name: "Club", createdAt: serverTimestamp() }, overrides);

const validMember = (uid, overrides = {}) =>
  withOverrides({ uid, displayName: "Ana", joinedAt: serverTimestamp(), inviteCode: null }, overrides);

const validInvite = (listId = "l1", overrides = {}) =>
  withOverrides({ listId, expiresAt: inDays(7), maxUses: 10, uses: 0 }, overrides);

// Writes documents bypassing the rules. `docs` maps a document path to its data.
async function seed(env, docs) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    for (const [path, data] of Object.entries(docs)) {
      await setDoc(doc(ctx.firestore(), path), data);
    }
  });
}

// Seeds list `l1` with the given member uids and, optionally, an invite and a book.
async function seedList(env, uids, extra = {}) {
  const past = Timestamp.fromMillis(0);
  const docs = { "lists/l1": { name: "Club", createdAt: past } };
  for (const uid of uids) docs[`lists/l1/members/${uid}`] = validMember(uid, { joinedAt: past });
  await seed(env, { ...docs, ...extra });
}

// The batch a user sends to join list `listId` with `code`: member entry plus `uses` on the invite.
function joinBatch(db, uid, code, { listId = "l1", uses = 1, memberOverrides = {} } = {}) {
  const batch = writeBatch(db);
  batch.set(doc(db, `lists/${listId}/members/${uid}`), validMember(uid, { inviteCode: code, ...memberOverrides }));
  batch.update(doc(db, `invites/${code}`), { uses });
  return batch;
}

module.exports = {
  PROJECT_ID, createTestEnv, validBook, validMovie, validWishlistBook, validWishlistMovie, validList, validMember, validInvite, seed, seedList, joinBatch, inDays, Timestamp,
};
