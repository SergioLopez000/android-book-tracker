const { describe, it, before, after, beforeEach } = require("node:test");
const { assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { doc, getDoc, getDocs, setDoc, updateDoc, deleteDoc, collection, collectionGroup, query, where, writeBatch } =
  require("firebase/firestore");
const { createTestEnv, validList, validMember, validInvite, seedList, joinBatch } = require("./helpers");

describe("member rules", () => {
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

  const creatorBatch = (db, uid, memberOverrides = {}, memberId = uid) => {
    const batch = writeBatch(db);
    batch.set(doc(db, "lists/new"), validList());
    batch.set(doc(db, `lists/new/members/${memberId}`), validMember(uid, memberOverrides));
    return batch.commit();
  };

  describe("creator entry", () => {
    it("allows the creator's own entry with a null invite code", async () => {
      await assertSucceeds(creatorBatch(env.authenticatedContext("alice").firestore(), "alice"));
    });
    it("denies displayName of 0 characters and of 101 characters, allows 100", async () => {
      const db = env.authenticatedContext("alice").firestore();
      await assertFails(creatorBatch(db, "alice", { displayName: "" }));
      await assertFails(creatorBatch(db, "alice", { displayName: "a".repeat(101) }));
      await assertSucceeds(creatorBatch(db, "alice", { displayName: "a".repeat(100) }));
    });
    it("denies an extra field and a missing field", async () => {
      const db = env.authenticatedContext("alice").firestore();
      await assertFails(creatorBatch(db, "alice", { role: "owner" }));
      await assertFails(creatorBatch(db, "alice", { inviteCode: undefined }));
    });
    it("denies a uid field that differs from the document id", async () => {
      const db = env.authenticatedContext("alice").firestore();
      await assertFails(creatorBatch(db, "bob", {}, "alice"));
    });
    it("denies a client-chosen joinedAt", async () => {
      const db = env.authenticatedContext("alice").firestore();
      await assertFails(creatorBatch(db, "alice", { joinedAt: new Date() }));
    });
    it("denies a creator entry that carries an invite code", async () => {
      const db = env.authenticatedContext("alice").firestore();
      await assertFails(creatorBatch(db, "alice", { inviteCode: "ABCDEFGHJKMN" }));
    });
    it("denies a self-add to an existing list without an invite", async () => {
      await seedList(env, ["alice"]);
      const db = env.authenticatedContext("carol").firestore();
      await assertFails(setDoc(doc(db, "lists/l1/members/carol"), validMember("carol")));
    });
  });

  describe("join", () => {
    beforeEach(async () => {
      await seedList(env, ["alice"], { "invites/CODE": validInvite("l1", { uses: 3 }) });
    });
    it("allows joining with a valid invite and one use consumed", async () => {
      await assertSucceeds(joinBatch(env.authenticatedContext("bob").firestore(), "bob", "CODE", { uses: 4 }).commit());
    });
    it("denies a member entry that references another code", async () => {
      const db = env.authenticatedContext("bob").firestore();
      await assertFails(joinBatch(db, "bob", "CODE", { uses: 4, memberOverrides: { inviteCode: "OTHER" } }).commit());
    });
    it("denies adding another user's member entry", async () => {
      const db = env.authenticatedContext("bob").firestore();
      const batch = writeBatch(db);
      batch.set(doc(db, "lists/l1/members/carol"), validMember("carol", { inviteCode: "CODE" }));
      batch.update(doc(db, "invites/CODE"), { uses: 4 });
      await assertFails(batch.commit());
    });
    it("denies joining without incrementing the use count", async () => {
      const db = env.authenticatedContext("bob").firestore();
      const batch = writeBatch(db);
      batch.set(doc(db, "lists/l1/members/bob"), validMember("bob", { inviteCode: "CODE" }));
      await assertFails(batch.commit());
    });
  });

  describe("access", () => {
    beforeEach(async () => {
      await seedList(env, ["alice", "bob"]);
      await seedList(env, ["alice"], { "lists/l2": { name: "Two" } });
      await env.withSecurityRulesDisabled(async (ctx) => {
        await setDoc(doc(ctx.firestore(), "lists/l2/members/bob"), validMember("bob"));
      });
    });
    it("lets a member read the other members and remove any member", async () => {
      const db = env.authenticatedContext("bob").firestore();
      await assertSucceeds(getDoc(doc(db, "lists/l1/members/alice")));
      await assertSucceeds(getDocs(collection(db, "lists/l1/members")));
      await assertSucceeds(deleteDoc(doc(db, "lists/l1/members/alice")));
    });
    it("lets a member remove themselves", async () => {
      await assertSucceeds(deleteDoc(doc(env.authenticatedContext("bob").firestore(), "lists/l1/members/bob")));
    });
    it("denies a non-member reading or removing a member", async () => {
      const db = env.authenticatedContext("carol").firestore();
      await assertFails(getDoc(doc(db, "lists/l1/members/alice")));
      await assertFails(deleteDoc(doc(db, "lists/l1/members/alice")));
    });
    it("denies any member entry update", async () => {
      const db = env.authenticatedContext("bob").firestore();
      await assertFails(updateDoc(doc(db, "lists/l1/members/bob"), { displayName: "Bobby" }));
      await assertFails(updateDoc(doc(db, "lists/l1/members/alice"), { displayName: "Eve" }));
    });
    it("denies a removed member reading the list", async () => {
      await assertSucceeds(deleteDoc(doc(env.authenticatedContext("alice").firestore(), "lists/l1/members/bob")));
      await assertFails(getDoc(doc(env.authenticatedContext("bob").firestore(), "lists/l1")));
    });
    it("returns only the own entries of a collection-group query on uid", async () => {
      const db = env.authenticatedContext("bob").firestore();
      const snap = await assertSucceeds(getDocs(query(collectionGroup(db, "members"), where("uid", "==", "bob"))));
      if (snap.size !== 2) throw new Error(`expected 2 own entries, got ${snap.size}`);
    });
    it("denies a collection-group query that is unfiltered or filtered by another uid", async () => {
      const db = env.authenticatedContext("bob").firestore();
      await assertFails(getDocs(collectionGroup(db, "members")));
      await assertFails(getDocs(query(collectionGroup(db, "members"), where("uid", "==", "alice"))));
    });
    it("denies an unauthenticated collection-group query", async () => {
      const db = env.unauthenticatedContext().firestore();
      await assertFails(getDocs(query(collectionGroup(db, "members"), where("uid", "==", "bob"))));
    });
  });
});
