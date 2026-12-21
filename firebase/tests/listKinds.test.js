const { describe, it, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const { readFileSync } = require("node:fs");
const { join } = require("node:path");
const { assertFails, assertSucceeds, initializeTestEnvironment } = require("@firebase/rules-unit-testing");
const { doc, getDoc, getDocs, setDoc, updateDoc, deleteDoc, deleteField, collection, serverTimestamp } = require("firebase/firestore");
const { PROJECT_ID, createTestEnv, validBook, validMovie, validMember, seed, Timestamp } = require("./helpers");

// Spec FSR "List Kind Enforcement" and "List Creation Rules" (kind is immutable). A list without
// `kind` is a book list (installed-app lists). alice is a member of every seeded list, carol of none.
const PAST = Timestamp.fromMillis(0);
const KINDS = { legacy: undefined, books: "books", movies: "movies" };

async function seedKindLists(env) {
  const docs = {};
  for (const [id, kind] of Object.entries(KINDS)) {
    docs[`lists/${id}`] = kind === undefined ? { name: "Club", createdAt: PAST } : { name: "Club", createdAt: PAST, kind };
    docs[`lists/${id}/members/alice`] = validMember("alice", { joinedAt: PAST });
  }
  docs["lists/movies/movies/m1"] = validMovie({ updatedAt: new Date(0) });
  docs["lists/movies/books/bx"] = validBook({ updatedAt: new Date(0) });
  docs["lists/books/books/b1"] = validBook({ updatedAt: new Date(0) });
  await seed(env, docs);
}

describe("list kind rules", () => {
  let env;
  before(async () => {
    env = await createTestEnv();
  });
  after(async () => {
    await env.cleanup();
  });
  beforeEach(async () => {
    await env.clearFirestore();
    await seedKindLists(env);
  });

  const as = (uid) => env.authenticatedContext(uid).firestore();

  describe("kind is immutable", () => {
    it("denies adding a kind to a list stored without one", async () => {
      await assertFails(updateDoc(doc(as("alice"), "lists/legacy"), { kind: "movies" }));
      await assertFails(updateDoc(doc(as("alice"), "lists/legacy"), { kind: "books" }));
    });
    it("denies changing the kind", async () => {
      await assertFails(updateDoc(doc(as("alice"), "lists/movies"), { kind: "books" }));
      await assertFails(updateDoc(doc(as("alice"), "lists/books"), { kind: "movies" }));
    });
    it("denies removing the kind", async () => {
      await assertFails(updateDoc(doc(as("alice"), "lists/movies"), { kind: deleteField() }));
    });
    it("still allows renaming a list of each kind", async () => {
      for (const id of Object.keys(KINDS)) {
        await assertSucceeds(updateDoc(doc(as("alice"), `lists/${id}`), { name: "Renamed" }));
      }
    });
  });

  describe("items follow the list kind", () => {
    it("allows a member to write a valid movie to a movie list", async () => {
      await assertSucceeds(setDoc(doc(as("alice"), "lists/movies/movies/m2"), validMovie()));
      await assertSucceeds(updateDoc(doc(as("alice"), "lists/movies/movies/m1"), validMovie({ rating: 9 })));
    });
    it("denies a movie into a list without kind", async () => {
      await assertFails(setDoc(doc(as("alice"), "lists/legacy/movies/m2"), validMovie()));
    });
    it("denies a movie into a book list", async () => {
      await assertFails(setDoc(doc(as("alice"), "lists/books/movies/m2"), validMovie()));
    });
    it("denies a book into a movie list", async () => {
      await assertFails(setDoc(doc(as("alice"), "lists/movies/books/b2"), validBook()));
    });
    it("denies updating a book stored in a movie list", async () => {
      await assertFails(updateDoc(doc(as("alice"), "lists/movies/books/bx"), validBook({ title: "Y" })));
    });
    it("denies a list movie update that adds a field or sets a client time", async () => {
      await assertFails(updateDoc(doc(as("alice"), "lists/movies/movies/m1"), { addedBy: "alice", updatedAt: serverTimestamp() }));
      await assertFails(updateDoc(doc(as("alice"), "lists/movies/movies/m1"), { title: "Z", updatedAt: PAST }));
    });
    it("denies a rename that also changes the kind and an overwrite without kind", async () => {
      await assertFails(updateDoc(doc(as("alice"), "lists/movies"), { name: "X", kind: "books" }));
      await assertFails(setDoc(doc(as("alice"), "lists/movies"), { name: "X", createdAt: PAST }));
    });
    it("allows a book into a list without kind (legacy) and into a book list", async () => {
      await assertSucceeds(setDoc(doc(as("alice"), "lists/legacy/books/b2"), validBook()));
      await assertSucceeds(setDoc(doc(as("alice"), "lists/books/books/b2"), validBook()));
    });
    it("validates list movies as movies", async () => {
      await assertFails(setDoc(doc(as("alice"), "lists/movies/movies/x1"), validMovie({ rating: 11 })));
      await assertFails(setDoc(doc(as("alice"), "lists/movies/movies/x2"), validMovie({ author: "A" })));
      await assertFails(setDoc(doc(as("alice"), "lists/movies/movies/x3"), validMovie({ addedBy: "alice" })));
    });
  });

  describe("membership", () => {
    it("lets a member read and list the movies of a movie list", async () => {
      await assertSucceeds(getDoc(doc(as("alice"), "lists/movies/movies/m1")));
      await assertSucceeds(getDocs(collection(as("alice"), "lists/movies/movies")));
    });
    it("denies a non-member reading, listing, writing and deleting list movies", async () => {
      await assertFails(getDoc(doc(as("carol"), "lists/movies/movies/m1")));
      await assertFails(getDocs(collection(as("carol"), "lists/movies/movies")));
      await assertFails(setDoc(doc(as("carol"), "lists/movies/movies/m2"), validMovie()));
      await assertFails(updateDoc(doc(as("carol"), "lists/movies/movies/m1"), validMovie({ rating: 1 })));
      await assertFails(deleteDoc(doc(as("carol"), "lists/movies/movies/m1")));
    });
    it("denies an unauthenticated read of a list movie", async () => {
      await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), "lists/movies/movies/m1")));
    });
    it("lets a member delete a movie of a movie list and a book of a book list", async () => {
      await assertSucceeds(deleteDoc(doc(as("alice"), "lists/movies/movies/m1")));
      await assertSucceeds(deleteDoc(doc(as("alice"), "lists/books/books/b1")));
    });
  });
});

// Non-vacuity (same pattern as metadata-rate-limits.test.js): against a relaxed in-memory copy whose
// list-movie create/update drops `listKind(listId) == 'movies'`, the "movie into a book list" cases
// succeed, so their deny assertions above fail if the kind check is ever removed.
const KIND_CHECK = /(match \/movies\/\{movieId\} \{\s*allow read, delete: if isMember\(listId\);\s*allow create, update: if isMember\(listId\)) && listKind\(listId\) == 'movies'( && validFinishedMovie\(\);)/;

function relaxedRules() {
  const rules = readFileSync(join(__dirname, "..", "firestore.rules"), "utf8");
  assert.match(rules, KIND_CHECK, "firestore.rules has no kind check on list movies");
  return rules.replace(KIND_CHECK, "$1$2");
}

describe("list kind rules: non-vacuity against a relaxed copy", () => {
  let relaxed;
  before(async () => {
    relaxed = await initializeTestEnvironment({
      projectId: `${PROJECT_ID}-relaxed-kinds`,
      firestore: { rules: relaxedRules() },
    });
  });
  after(async () => {
    if (relaxed) await relaxed.cleanup();
  });
  beforeEach(async () => {
    await relaxed.clearFirestore();
    await seedKindLists(relaxed);
  });

  for (const id of ["books", "legacy"]) {
    it(`allows a movie into the ${id} list once the kind check is relaxed`, async () => {
      await assertSucceeds(setDoc(doc(relaxed.authenticatedContext("alice").firestore(), `lists/${id}/movies/m2`), validMovie()));
    });
  }
});
