const { describe, it, before, after, beforeEach } = require("node:test");
const { assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { doc, deleteDoc } = require("firebase/firestore");
const { createTestEnv, validBook, validMovie, validInvite, seedList } = require("./helpers");

// Cascade order from the design: list books, invites, other members, list doc, own member doc last.
describe("list cascade permissions", () => {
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
      "lists/l1/books/b1": validBook({ updatedAt: new Date(0) }),
      "invites/CODE": validInvite("l1"),
    });
  });

  it("allows every step in the cascade order while the caller is still a member", async () => {
    const db = env.authenticatedContext("alice").firestore();
    await assertSucceeds(deleteDoc(doc(db, "lists/l1/books/b1")));
    await assertSucceeds(deleteDoc(doc(db, "invites/CODE")));
    await assertSucceeds(deleteDoc(doc(db, "lists/l1/members/bob")));
    await assertSucceeds(deleteDoc(doc(db, "lists/l1")));
    await assertSucceeds(deleteDoc(doc(db, "lists/l1/members/alice")));
  });
  it("allows deleting the list document while still a member", async () => {
    await assertSucceeds(deleteDoc(doc(env.authenticatedContext("alice").firestore(), "lists/l1")));
  });
  it("denies the remaining steps once the own member entry is gone", async () => {
    const db = env.authenticatedContext("alice").firestore();
    await assertSucceeds(deleteDoc(doc(db, "lists/l1/members/alice")));
    await assertFails(deleteDoc(doc(db, "lists/l1/books/b1")));
    await assertFails(deleteDoc(doc(db, "invites/CODE")));
    await assertFails(deleteDoc(doc(db, "lists/l1/members/bob")));
    await assertFails(deleteDoc(doc(db, "lists/l1")));
  });
});

// The same order for a movie list: the cascade also empties lists/{id}/movies while still a member.
describe("list cascade permissions: movie list", () => {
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
      "lists/l1": { name: "Club", createdAt: new Date(0), kind: "movies" },
      "lists/l1/movies/m1": validMovie({ updatedAt: new Date(0) }),
      "invites/CODE": validInvite("l1"),
    });
  });

  it("allows every step, list movies first, while the caller is still a member", async () => {
    const db = env.authenticatedContext("alice").firestore();
    await assertSucceeds(deleteDoc(doc(db, "lists/l1/books/none")));
    await assertSucceeds(deleteDoc(doc(db, "lists/l1/movies/m1")));
    await assertSucceeds(deleteDoc(doc(db, "invites/CODE")));
    await assertSucceeds(deleteDoc(doc(db, "lists/l1/members/bob")));
    await assertSucceeds(deleteDoc(doc(db, "lists/l1")));
    await assertSucceeds(deleteDoc(doc(db, "lists/l1/members/alice")));
  });
  it("denies deleting list movies once the own member entry is gone", async () => {
    const db = env.authenticatedContext("alice").firestore();
    await assertSucceeds(deleteDoc(doc(db, "lists/l1/members/alice")));
    await assertFails(deleteDoc(doc(db, "lists/l1/movies/m1")));
  });
});
