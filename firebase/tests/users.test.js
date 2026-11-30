const { describe, it, before, after, beforeEach } = require("node:test");
const { assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { doc, getDoc, setDoc, updateDoc, deleteDoc, collection, getDocs } = require("firebase/firestore");
const { createTestEnv, validBook } = require("./helpers");

describe("users rules: access", () => {
  let env;
  before(async () => {
    env = await createTestEnv();
  });
  after(async () => {
    await env.cleanup();
  });
  beforeEach(async () => {
    await env.clearFirestore();
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), "users/alice/books/b1"), validBook({ updatedAt: new Date(0) }));
    });
  });

  const bookPath = (uid, id = "b1") => `users/${uid}/books/${id}`;

  describe("default deny and authentication", () => {
    it("denies an unauthenticated read", async () => {
      const db = env.unauthenticatedContext().firestore();
      await assertFails(getDoc(doc(db, bookPath("alice"))));
    });
    it("denies an unauthenticated write", async () => {
      const db = env.unauthenticatedContext().firestore();
      await assertFails(setDoc(doc(db, bookPath("alice", "b2")), validBook()));
    });
    it("denies an unauthenticated list of the books collection", async () => {
      const db = env.unauthenticatedContext().firestore();
      await assertFails(getDocs(collection(db, "users/alice/books")));
    });
    it("denies a signed-in user an unknown top-level path", async () => {
      const db = env.authenticatedContext("alice").firestore();
      await assertFails(getDoc(doc(db, "unknown/x")));
      await assertFails(setDoc(doc(db, "unknown/x"), { a: 1 }));
    });
    it("denies a signed-in user an unknown path under their own user", async () => {
      const db = env.authenticatedContext("alice").firestore();
      await assertFails(setDoc(doc(db, "users/alice/notes/n1"), { a: 1 }));
    });
  });

  describe("personal book access", () => {
    it("lets the owner read their book", async () => {
      const db = env.authenticatedContext("alice").firestore();
      await assertSucceeds(getDoc(doc(db, bookPath("alice"))));
    });
    it("lets the owner list their books", async () => {
      const db = env.authenticatedContext("alice").firestore();
      await assertSucceeds(getDocs(collection(db, "users/alice/books")));
    });
    it("lets the owner create a valid book", async () => {
      const db = env.authenticatedContext("alice").firestore();
      await assertSucceeds(setDoc(doc(db, bookPath("alice", "b2")), validBook()));
    });
    it("lets the owner update their book", async () => {
      const db = env.authenticatedContext("alice").firestore();
      await assertSucceeds(updateDoc(doc(db, bookPath("alice")), validBook({ title: "Dune Messiah" })));
    });
    it("lets the owner delete their book", async () => {
      const db = env.authenticatedContext("alice").firestore();
      await assertSucceeds(deleteDoc(doc(db, bookPath("alice"))));
    });
    it("denies another user reading the book", async () => {
      const db = env.authenticatedContext("bob").firestore();
      await assertFails(getDoc(doc(db, bookPath("alice"))));
    });
    it("denies another user listing the books", async () => {
      const db = env.authenticatedContext("bob").firestore();
      await assertFails(getDocs(collection(db, "users/alice/books")));
    });
    it("denies another user creating a book", async () => {
      const db = env.authenticatedContext("bob").firestore();
      await assertFails(setDoc(doc(db, bookPath("alice", "b2")), validBook()));
    });
    it("denies another user updating a book", async () => {
      const db = env.authenticatedContext("bob").firestore();
      await assertFails(updateDoc(doc(db, bookPath("alice")), validBook({ title: "Hijacked" })));
    });
    it("denies another user deleting a book", async () => {
      const db = env.authenticatedContext("bob").firestore();
      await assertFails(deleteDoc(doc(db, bookPath("alice"))));
    });
  });
});
