const { describe, it, before, after, beforeEach } = require("node:test");
const { assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { doc, getDoc, getDocs, collection, deleteDoc, writeBatch } = require("firebase/firestore");
const { createTestEnv, validBook, validMovie, validInvite, seed, seedList } = require("./helpers");

// Design "Account Deletion": own invites while still a member, then each membership, then users/{uid}/**.
describe("account deletion permissions", () => {
  let env;
  before(async () => {
    env = await createTestEnv();
  });
  after(async () => {
    await env.cleanup();
  });
  beforeEach(async () => {
    await env.clearFirestore();
    await seedList(env, ["alice", "bob"], {
      "invites/CODE": validInvite("l1"),
      "users/alice/invites/CODE": { listId: "l1" },
      "users/alice/books/b1": validBook({ updatedAt: new Date(0) }),
      "lists/l1/books/shared": validBook({ updatedAt: new Date(0) }),
    });
  });

  const as = (uid) => env.authenticatedContext(uid).firestore();
  const invitePath = (uid, code = "CODE") => `users/${uid}/invites/${code}`;

  describe("the private invite index", () => {
    it("is readable and deletable by its owner", async () => {
      await assertSucceeds(getDoc(doc(as("alice"), invitePath("alice"))));
      await assertSucceeds(getDocs(collection(as("alice"), "users/alice/invites")));
      await assertSucceeds(deleteDoc(doc(as("alice"), invitePath("alice"))));
    });
    it("is neither readable nor deletable by another user or an unauthenticated one", async () => {
      const anon = env.unauthenticatedContext().firestore();
      await assertFails(getDoc(doc(as("bob"), invitePath("alice"))));
      await assertFails(getDocs(collection(as("bob"), "users/alice/invites")));
      await assertFails(deleteDoc(doc(as("bob"), invitePath("alice"))));
      await assertFails(getDoc(doc(anon, invitePath("alice"))));
      await assertFails(deleteDoc(doc(anon, invitePath("alice"))));
    });
  });

  describe("the deletion order", () => {
    it("deletes an own invite and its index entry in one batch while still a member", async () => {
      const db = as("alice");
      const batch = writeBatch(db);
      batch.delete(doc(db, "invites/CODE"));
      batch.delete(doc(db, invitePath("alice")));
      await assertSucceeds(batch.commit());
    });
    it("lets a member delete the own member entry and leaves the list to the others", async () => {
      await assertSucceeds(deleteDoc(doc(as("alice"), "lists/l1/members/alice")));
      await assertSucceeds(getDoc(doc(as("bob"), "lists/l1")));
      await assertSucceeds(getDoc(doc(as("bob"), "lists/l1/books/shared")));
    });
    it("denies deleting the invite after the own member entry is gone", async () => {
      await assertSucceeds(deleteDoc(doc(as("alice"), "lists/l1/members/alice")));
      await assertFails(deleteDoc(doc(as("alice"), "invites/CODE")));
    });
    it("still lets the owner delete the personal tree after leaving every list", async () => {
      await assertSucceeds(deleteDoc(doc(as("alice"), "lists/l1/members/alice")));
      await assertSucceeds(deleteDoc(doc(as("alice"), "users/alice/books/b1")));
      await assertSucceeds(deleteDoc(doc(as("alice"), invitePath("alice"))));
    });
    it("still lets the owner delete the personal movies after leaving every list", async () => {
      await seed(env, { "users/alice/movies/m1": validMovie({ updatedAt: new Date(0) }) });
      await assertSucceeds(deleteDoc(doc(as("alice"), "lists/l1/members/alice")));
      await assertSucceeds(getDocs(collection(as("alice"), "users/alice/movies")));
      await assertSucceeds(deleteDoc(doc(as("alice"), "users/alice/movies/m1")));
    });
    it("denies deleting another user's personal movies", async () => {
      await seed(env, { "users/alice/movies/m1": validMovie({ updatedAt: new Date(0) }) });
      await assertFails(deleteDoc(doc(as("bob"), "users/alice/movies/m1")));
    });
    it("denies deleting another user's personal tree", async () => {
      await assertFails(deleteDoc(doc(as("bob"), "users/alice/books/b1")));
    });
  });
});
