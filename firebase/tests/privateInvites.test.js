const { describe, it, before, after, beforeEach } = require("node:test");
const { assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { doc, getDoc, setDoc, updateDoc, deleteDoc, writeBatch } = require("firebase/firestore");
const { createTestEnv, validInvite, seedList } = require("./helpers");

// Design D14: the creator batch also writes a private users/{uid}/invites/{code} {listId}.
describe("private invite rules", () => {
  let env;
  before(async () => {
    env = await createTestEnv();
  });
  after(async () => {
    await env.cleanup();
  });
  beforeEach(async () => {
    await env.clearFirestore();
    await seedList(env, ["alice"]);
  });

  const as = (uid) => env.authenticatedContext(uid).firestore();
  const path = (uid, code = "CODE") => `users/${uid}/invites/${code}`;

  it("lets the owner create {listId}", async () => {
    await assertSucceeds(setDoc(doc(as("alice"), path("alice")), { listId: "l1" }));
  });
  it("denies another uid and an unauthenticated user", async () => {
    await assertFails(setDoc(doc(as("bob"), path("alice")), { listId: "l1" }));
    await assertFails(setDoc(doc(env.unauthenticatedContext().firestore(), path("alice")), { listId: "l1" }));
  });
  it("denies extra, missing and non-string fields", async () => {
    await assertFails(setDoc(doc(as("alice"), path("alice")), { listId: "l1", createdBy: "alice" }));
    await assertFails(setDoc(doc(as("alice"), path("alice")), {}));
    await assertFails(setDoc(doc(as("alice"), path("alice")), { listId: 7 }));
  });
  it("denies update, read and delete (account deletion owns those)", async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), path("alice")), { listId: "l1" });
    });
    await assertFails(updateDoc(doc(as("alice"), path("alice")), { listId: "l2" }));
    await assertFails(getDoc(doc(as("alice"), path("alice"))));
    await assertFails(deleteDoc(doc(as("alice"), path("alice"))));
  });
  it("allows the whole creator batch: the invite and the private document together", async () => {
    const db = as("alice");
    const batch = writeBatch(db);
    batch.set(doc(db, "invites/CODE"), validInvite("l1"));
    batch.set(doc(db, path("alice")), { listId: "l1" });
    await assertSucceeds(batch.commit());
  });
});
