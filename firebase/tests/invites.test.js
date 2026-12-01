const { describe, it, before, after, beforeEach } = require("node:test");
const { assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { doc, getDoc, getDocs, updateDoc, deleteDoc, collection, query, where, setDoc, Timestamp } = require("firebase/firestore");
const { createTestEnv, validInvite, seedList, joinBatch, inDays } = require("./helpers");

describe("invite rules", () => {
  let env;
  before(async () => {
    env = await createTestEnv();
  });
  after(async () => {
    await env.cleanup();
  });
  beforeEach(async () => {
    await env.clearFirestore();
    await seedList(env, ["alice"], { "invites/CODE": validInvite("l1", { uses: 3 }) });
  });

  const as = (uid) => env.authenticatedContext(uid).firestore();
  const create = (uid, overrides, code = "NEW") => setDoc(doc(as(uid), `invites/${code}`), validInvite("l1", overrides));

  describe("read", () => {
    it("lets any signed-in user get an invite", async () => {
      await assertSucceeds(getDoc(doc(as("carol"), "invites/CODE")));
    });
    it("denies an unauthenticated get", async () => {
      await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), "invites/CODE")));
    });
    it("lets a member list the invites of their list", async () => {
      await assertSucceeds(getDocs(query(collection(as("alice"), "invites"), where("listId", "==", "l1"))));
    });
    it("denies a non-member list and an unfiltered list", async () => {
      await assertFails(getDocs(query(collection(as("carol"), "invites"), where("listId", "==", "l1"))));
      await assertFails(getDocs(collection(as("alice"), "invites")));
    });
  });

  describe("creation", () => {
    it("allows a valid invite by a member", async () => {
      await assertSucceeds(create("alice", {}));
    });
    it("allows maxUses 1 and 50 and expiry exactly 7 days out", async () => {
      await assertSucceeds(create("alice", { maxUses: 1 }, "A1"));
      await assertSucceeds(create("alice", { maxUses: 50, expiresAt: inDays(7) }, "A50"));
    });
    it("denies maxUses 0, 51 and non-integer", async () => {
      await assertFails(create("alice", { maxUses: 0 }));
      await assertFails(create("alice", { maxUses: 51 }));
      await assertFails(create("alice", { maxUses: 2.5 }));
    });
    it("denies uses other than 0 on creation", async () => {
      await assertFails(create("alice", { uses: 1 }));
    });
    it("denies an expiry beyond 7 days", async () => {
      await assertFails(create("alice", { expiresAt: inDays(8) }));
    });
    it("denies a createdBy field and a missing field", async () => {
      await assertFails(create("alice", { createdBy: "alice" }));
      await assertFails(create("alice", { maxUses: undefined }));
    });
    it("denies a non-member creating an invite", async () => {
      await assertFails(create("carol", {}));
    });
  });

  describe("join and tampering", () => {
    it("allows a join that increments uses by exactly 1", async () => {
      await assertSucceeds(joinBatch(as("bob"), "bob", "CODE", { uses: 4 }).commit());
    });
    it("denies a join that increments by 2 or leaves uses unchanged", async () => {
      await assertFails(joinBatch(as("bob"), "bob", "CODE", { uses: 5 }).commit());
      await assertFails(joinBatch(as("bob"), "bob", "CODE", { uses: 3 }).commit());
    });
    it("denies an expired invite", async () => {
      await env.withSecurityRulesDisabled(async (ctx) => {
        await setDoc(doc(ctx.firestore(), "invites/OLD"), validInvite("l1", { expiresAt: Timestamp.fromMillis(1000) }));
      });
      await assertFails(joinBatch(as("bob"), "bob", "OLD").commit());
    });
    it("denies an exhausted invite", async () => {
      await env.withSecurityRulesDisabled(async (ctx) => {
        await setDoc(doc(ctx.firestore(), "invites/FULL"), validInvite("l1", { maxUses: 2, uses: 2 }));
      });
      await assertFails(joinBatch(as("bob"), "bob", "FULL", { uses: 3 }).commit());
    });
    it("denies using an invite of another list", async () => {
      await seedList(env, ["alice"], { "invites/OTHER": validInvite("l2") });
      await assertFails(joinBatch(as("bob"), "bob", "OTHER").commit());
    });
    it("denies a replay by an existing member", async () => {
      await assertFails(updateDoc(doc(as("alice"), "invites/CODE"), { uses: 4 }));
    });
    it("denies a non-member decrementing uses or raising maxUses", async () => {
      await assertFails(updateDoc(doc(as("carol"), "invites/CODE"), { uses: 2 }));
      await assertFails(updateDoc(doc(as("carol"), "invites/CODE"), { maxUses: 50 }));
    });
    it("denies a non-member incrementing uses without joining", async () => {
      await assertFails(updateDoc(doc(as("carol"), "invites/CODE"), { uses: 4 }));
    });
    it("lets only one of two joins on the last use succeed", async () => {
      await env.withSecurityRulesDisabled(async (ctx) => {
        await setDoc(doc(ctx.firestore(), "invites/LAST"), validInvite("l1", { maxUses: 2, uses: 1 }));
      });
      await assertSucceeds(joinBatch(as("bob"), "bob", "LAST", { uses: 2 }).commit());
      await assertFails(joinBatch(as("carol"), "carol", "LAST", { uses: 3 }).commit());
    });
  });

  describe("deletion", () => {
    it("lets a member delete an invite", async () => {
      await assertSucceeds(deleteDoc(doc(as("alice"), "invites/CODE")));
    });
    it("denies a non-member deleting an invite", async () => {
      await assertFails(deleteDoc(doc(as("carol"), "invites/CODE")));
    });
  });
});
