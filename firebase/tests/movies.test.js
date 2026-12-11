const { describe, it, before, after, beforeEach } = require("node:test");
const { assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { doc, getDoc, setDoc, updateDoc, deleteDoc, collection, collectionGroup, getDocs } = require("firebase/firestore");
const { createTestEnv, validMovie, seed } = require("./helpers");

// Spec FSR "Personal Movie Access": users/{uid}/movies is owner-only, like the books.
describe("users rules: personal movie access", () => {
  let env;
  before(async () => {
    env = await createTestEnv();
  });
  after(async () => {
    await env.cleanup();
  });
  beforeEach(async () => {
    await env.clearFirestore();
    await seed(env, { "users/alice/movies/m1": validMovie({ updatedAt: new Date(0) }) });
  });

  const as = (uid) => env.authenticatedContext(uid).firestore();
  const anon = () => env.unauthenticatedContext().firestore();
  const moviePath = (uid, id = "m1") => `users/${uid}/movies/${id}`;

  describe("owner", () => {
    it("lets the owner read their movie", async () => {
      await assertSucceeds(getDoc(doc(as("alice"), moviePath("alice"))));
    });
    it("lets the owner list their movies", async () => {
      await assertSucceeds(getDocs(collection(as("alice"), "users/alice/movies")));
    });
    it("lets the owner create a valid movie", async () => {
      await assertSucceeds(setDoc(doc(as("alice"), moviePath("alice", "m2")), validMovie()));
    });
    it("lets the owner update their movie", async () => {
      await assertSucceeds(updateDoc(doc(as("alice"), moviePath("alice")), validMovie({ title: "Aftersun" })));
    });
    it("lets the owner delete their movie", async () => {
      await assertSucceeds(deleteDoc(doc(as("alice"), moviePath("alice"))));
    });
  });

  describe("another user", () => {
    it("denies reading the movie", async () => {
      await assertFails(getDoc(doc(as("bob"), moviePath("alice"))));
    });
    it("denies listing the movies", async () => {
      await assertFails(getDocs(collection(as("bob"), "users/alice/movies")));
    });
    it("denies creating a movie", async () => {
      await assertFails(setDoc(doc(as("bob"), moviePath("alice", "m2")), validMovie()));
    });
    it("denies updating a movie", async () => {
      await assertFails(updateDoc(doc(as("bob"), moviePath("alice")), validMovie({ title: "Hijacked" })));
    });
    it("denies deleting a movie", async () => {
      await assertFails(deleteDoc(doc(as("bob"), moviePath("alice"))));
    });
  });

  describe("unauthenticated", () => {
    it("denies reading the movie", async () => {
      await assertFails(getDoc(doc(anon(), moviePath("alice"))));
    });
    it("denies listing the movies", async () => {
      await assertFails(getDocs(collection(anon(), "users/alice/movies")));
    });
    it("denies writing a movie", async () => {
      await assertFails(setDoc(doc(anon(), moviePath("alice", "m2")), validMovie()));
    });
    it("denies deleting a movie", async () => {
      await assertFails(deleteDoc(doc(anon(), moviePath("alice"))));
    });
  });
  it("denies a collection-group query on movies", async () => {
    await assertFails(getDocs(collectionGroup(as("alice"), "movies")));
  });
});
