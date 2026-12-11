const { describe, it, before, after, beforeEach } = require("node:test");
const { assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { doc, getDoc, setDoc, updateDoc, deleteDoc, writeBatch } = require("firebase/firestore");
const { createTestEnv, validList, validMember, seedList } = require("./helpers");

describe("list rules", () => {
  let env;
  before(async () => {
    env = await createTestEnv();
  });
  after(async () => {
    await env.cleanup();
  });
  beforeEach(async () => {
    await env.clearFirestore();
  });

  // The creation batch: the list and the creator's own member entry together.
  const create = (db, uid, listOverrides = {}, listId = "new") => {
    const batch = writeBatch(db);
    batch.set(doc(db, `lists/${listId}`), validList(listOverrides));
    batch.set(doc(db, `lists/${listId}/members/${uid}`), validMember(uid));
    return batch.commit();
  };

  describe("creation", () => {
    it("allows a list with the creator's member entry in one batch", async () => {
      await assertSucceeds(create(env.authenticatedContext("alice").firestore(), "alice"));
    });
    it("allows a name of 1 and of 100 characters", async () => {
      const db = env.authenticatedContext("alice").firestore();
      await assertSucceeds(create(db, "alice", { name: "a" }, "n1"));
      await assertSucceeds(create(db, "alice", { name: "a".repeat(100) }, "n100"));
    });
    it("denies a name of 101 characters, an empty name and a non-string name", async () => {
      const db = env.authenticatedContext("alice").firestore();
      await assertFails(create(db, "alice", { name: "a".repeat(101) }));
      await assertFails(create(db, "alice", { name: "" }));
      await assertFails(create(db, "alice", { name: 7 }));
    });
    it("denies an undeclared field and a missing field", async () => {
      const db = env.authenticatedContext("alice").firestore();
      await assertFails(create(db, "alice", { owner: "alice" }));
      await assertFails(create(db, "alice", { createdAt: undefined }));
    });
    it("denies a client-chosen createdAt", async () => {
      const db = env.authenticatedContext("alice").firestore();
      await assertFails(create(db, "alice", { createdAt: new Date() }));
    });
    it("denies a list without a member entry in the batch", async () => {
      const db = env.authenticatedContext("alice").firestore();
      await assertFails(setDoc(doc(db, "lists/new"), validList()));
    });
    it("denies a batch whose member entry is for another uid", async () => {
      const db = env.authenticatedContext("alice").firestore();
      const batch = writeBatch(db);
      batch.set(doc(db, "lists/new"), validList());
      batch.set(doc(db, "lists/new/members/bob"), validMember("bob"));
      await assertFails(batch.commit());
    });
    it("denies an unauthenticated creation", async () => {
      await assertFails(create(env.unauthenticatedContext().firestore(), "alice"));
    });
    it("allows a creation batch with kind \"books\" and with kind \"movies\"", async () => {
      const db = env.authenticatedContext("alice").firestore();
      await assertSucceeds(create(db, "alice", { kind: "books" }, "kb"));
      await assertSucceeds(create(db, "alice", { kind: "movies" }, "km"));
    });
    it("denies an unknown kind, an empty kind and a numeric kind", async () => {
      const db = env.authenticatedContext("alice").firestore();
      await assertFails(create(db, "alice", { kind: "games" }, "k1"));
      await assertFails(create(db, "alice", { kind: "" }, "k2"));
      await assertFails(create(db, "alice", { kind: 1 }, "k3"));
    });
    it("denies a null kind and a kind with different case", async () => {
      const db = env.authenticatedContext("alice").firestore();
      await assertFails(create(db, "alice", { kind: null }, "k4"));
      await assertFails(create(db, "alice", { kind: "Movies" }, "k5"));
    });
    it("denies re-creating an existing list", async () => {
      await seedList(env, ["bob"]);
      await assertFails(create(env.authenticatedContext("alice").firestore(), "alice", {}, "l1"));
    });
  });

  describe("access by membership", () => {
    beforeEach(async () => {
      await seedList(env, ["alice"]);
    });
    it("lets a member read, rename and delete the list", async () => {
      const db = env.authenticatedContext("alice").firestore();
      await assertSucceeds(getDoc(doc(db, "lists/l1")));
      await assertSucceeds(updateDoc(doc(db, "lists/l1"), { name: "Renamed" }));
      await assertSucceeds(deleteDoc(doc(db, "lists/l1")));
    });
    it("denies a rename to an invalid name", async () => {
      const db = env.authenticatedContext("alice").firestore();
      await assertFails(updateDoc(doc(db, "lists/l1"), { name: "a".repeat(101) }));
      await assertFails(updateDoc(doc(db, "lists/l1"), { name: "" }));
    });
    it("denies a non-member read, update and delete", async () => {
      const db = env.authenticatedContext("carol").firestore();
      await assertFails(getDoc(doc(db, "lists/l1")));
      await assertFails(updateDoc(doc(db, "lists/l1"), { name: "Hijack" }));
      await assertFails(deleteDoc(doc(db, "lists/l1")));
    });
    it("denies an unauthenticated read", async () => {
      await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), "lists/l1")));
    });
  });
});
