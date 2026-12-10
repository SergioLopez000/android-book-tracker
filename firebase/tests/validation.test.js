const { describe, it, before, after, beforeEach } = require("node:test");
const { assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { doc, setDoc, Timestamp } = require("firebase/firestore");
const { createTestEnv, validBook } = require("./helpers");

describe("users rules: book validation", () => {
  let env;
  let db;
  before(async () => {
    env = await createTestEnv();
  });
  after(async () => {
    await env.cleanup();
  });
  beforeEach(async () => {
    await env.clearFirestore();
    db = env.authenticatedContext("alice").firestore();
  });

  const write = (book, id = "b1") => setDoc(doc(db, `users/alice/books/${id}`), book);

  it("accepts the valid book", () => assertSucceeds(write(validBook())));

  describe("title and author length", () => {
    for (const field of ["title", "author"]) {
      it(`accepts a 300 character ${field}`, () => assertSucceeds(write(validBook({ [field]: "a".repeat(300) }))));
      it(`rejects a 301 character ${field}`, () => assertFails(write(validBook({ [field]: "a".repeat(301) }))));
      it(`rejects a non-string ${field}`, () => assertFails(write(validBook({ [field]: 42 }))));
    }
  });

  describe("review length", () => {
    it("accepts a 5000 character review", () => assertSucceeds(write(validBook({ review: "r".repeat(5000) }))));
    it("rejects a 5001 character review", () => assertFails(write(validBook({ review: "r".repeat(5001) }))));
    it("rejects a non-string review", () => assertFails(write(validBook({ review: 7 }))));
  });

  describe("coverUrl", () => {
    it("accepts null", () => assertSucceeds(write(validBook({ coverUrl: null }))));
    it("accepts a 2048 character url", () => assertSucceeds(write(validBook({ coverUrl: "u".repeat(2048) }))));
    it("rejects a 2049 character url", () => assertFails(write(validBook({ coverUrl: "u".repeat(2049) }))));
    it("rejects a non-string coverUrl", () => assertFails(write(validBook({ coverUrl: 5 }))));
  });

  describe("rating", () => {
    for (const rating of [1, 7, 10]) {
      it(`accepts ${rating}`, () => assertSucceeds(write(validBook({ rating }))));
    }
    it("accepts a book without a rating (unrated)", () => assertSucceeds(write(validBook({ rating: undefined }))));
    for (const rating of [0, 11, -1, 7.5]) {
      it(`rejects ${rating}`, () => assertFails(write(validBook({ rating }))));
    }
    it("rejects a string rating", () => assertFails(write(validBook({ rating: "7" }))));
    it("rejects a null rating", () => assertFails(write(validBook({ rating: null }))));
  });

  describe("dateFinishedEpochDay", () => {
    it("accepts an integer", () => assertSucceeds(write(validBook({ dateFinishedEpochDay: 19800 }))));
    it("rejects a fractional number", () => assertFails(write(validBook({ dateFinishedEpochDay: 19800.5 }))));
    it("rejects a string", () => assertFails(write(validBook({ dateFinishedEpochDay: "19800" }))));
  });

  describe("fields", () => {
    it("rejects an extra field", () => assertFails(write(validBook({ extra: "x" }))));
    for (const field of ["title", "author", "coverUrl", "review", "dateFinishedEpochDay", "updatedAt"]) {
      it(`rejects a book without ${field}`, () => assertFails(write(validBook({ [field]: undefined }))));
    }
  });

  describe("updatedAt", () => {
    it("rejects a client supplied timestamp that is not the request time", () =>
      assertFails(write(validBook({ updatedAt: Timestamp.fromMillis(1000) }))));
    it("rejects a non-timestamp value", () => assertFails(write(validBook({ updatedAt: "now" }))));
    it("accepts the server timestamp", () => assertSucceeds(write(validBook())));
  });
});
