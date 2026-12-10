const { describe, it, before, after, beforeEach } = require("node:test");
const { assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { doc, getDoc, getDocs, setDoc, updateDoc, deleteDoc, collection } = require("firebase/firestore");
const { createTestEnv, validBook, seedList } = require("./helpers");

describe("list book rules", () => {
  let env;
  before(async () => {
    env = await createTestEnv();
  });
  after(async () => {
    await env.cleanup();
  });
  beforeEach(async () => {
    await env.clearFirestore();
    await seedList(env, ["alice"], { "lists/l1/books/b1": validBook({ updatedAt: new Date(0) }) });
  });

  const as = (uid) => env.authenticatedContext(uid).firestore();
  const path = (id = "b1") => `lists/l1/books/${id}`;

  it("lets a member read, list, create, update and delete list books", async () => {
    await assertSucceeds(getDoc(doc(as("alice"), path())));
    await assertSucceeds(getDocs(collection(as("alice"), "lists/l1/books")));
    await assertSucceeds(setDoc(doc(as("alice"), path("b2")), validBook()));
    await assertSucceeds(updateDoc(doc(as("alice"), path()), { review: "Edited", updatedAt: validBook().updatedAt }));
    await assertSucceeds(deleteDoc(doc(as("alice"), path())));
  });
  it("denies a non-member every access", async () => {
    await assertFails(getDoc(doc(as("carol"), path())));
    await assertFails(getDocs(collection(as("carol"), "lists/l1/books")));
    await assertFails(setDoc(doc(as("carol"), path("b2")), validBook()));
    await assertFails(deleteDoc(doc(as("carol"), path())));
  });
  it("denies an unauthenticated read", async () => {
    await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), path())));
  });
  it("applies the personal book limits to list copies", async () => {
    const db = as("alice");
    await assertSucceeds(setDoc(doc(db, path("ok")), validBook({ review: "r".repeat(5000) })));
    await assertFails(setDoc(doc(db, path("x1")), validBook({ review: "r".repeat(5001) })));
    await assertFails(setDoc(doc(db, path("x2")), validBook({ title: "t".repeat(301) })));
    await assertFails(setDoc(doc(db, path("x3")), validBook({ author: "a".repeat(301) })));
    await assertFails(setDoc(doc(db, path("x4")), validBook({ rating: 7.5 })));
    await assertFails(setDoc(doc(db, path("x5")), validBook({ rating: 11 })));
    await assertFails(setDoc(doc(db, path("x7")), validBook({ rating: 0 })));
    await assertFails(setDoc(doc(db, path("x8")), validBook({ rating: "7" })));
    await assertFails(setDoc(doc(db, path("x9")), validBook({ rating: null })));
  });
  it("accepts a list copy rated 1, 7 or 10 and an unrated copy", async () => {
    const db = as("alice");
    await assertSucceeds(setDoc(doc(db, path("r1")), validBook({ rating: 1 })));
    await assertSucceeds(setDoc(doc(db, path("r7")), validBook({ rating: 7 })));
    await assertSucceeds(setDoc(doc(db, path("r10")), validBook({ rating: 10 })));
    await assertSucceeds(setDoc(doc(db, path("unrated")), validBook({ rating: undefined })));
  });
  it("denies a field that identifies the adder", async () => {
    await assertFails(setDoc(doc(as("alice"), path("x6")), validBook({ addedBy: "alice" })));
  });
});
