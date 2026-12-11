const { describe, it, before, after, beforeEach } = require("node:test");
const { assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { doc, setDoc, Timestamp } = require("firebase/firestore");
const { createTestEnv, validMovie } = require("./helpers");

// Spec FSR "Movie Data Validation". The rules compare the year with the server time (UTC).
const CURRENT_YEAR = new Date().getUTCFullYear();

describe("users rules: movie validation", () => {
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

  const write = (movie, id = "m1") => setDoc(doc(db, `users/alice/movies/${id}`), movie);

  it("accepts the valid movie", () => assertSucceeds(write(validMovie())));
  it("accepts a movie without year and without rating", () =>
    assertSucceeds(write(validMovie({ year: undefined, rating: undefined }))));
  it("accepts an empty director", () => assertSucceeds(write(validMovie({ director: "" }))));

  describe("rating", () => {
    for (const rating of [1, 10]) {
      it(`accepts ${rating}`, () => assertSucceeds(write(validMovie({ rating }))));
    }
    for (const rating of [0, 11, 7.5, "7", null]) {
      it(`rejects ${JSON.stringify(rating)}`, () => assertFails(write(validMovie({ rating }))));
    }
  });

  describe("year", () => {
    for (const year of [1888, CURRENT_YEAR, CURRENT_YEAR + 1]) {
      it(`accepts ${year}`, () => assertSucceeds(write(validMovie({ year }))));
    }
    for (const year of [1887, CURRENT_YEAR + 2, 2023.5, "2023", null]) {
      it(`rejects ${JSON.stringify(year)}`, () => assertFails(write(validMovie({ year }))));
    }
  });

  describe("sizes and types", () => {
    for (const field of ["title", "director"]) {
      it(`accepts a 300 character ${field}`, () => assertSucceeds(write(validMovie({ [field]: "a".repeat(300) }))));
      it(`rejects a 301 character ${field}`, () => assertFails(write(validMovie({ [field]: "a".repeat(301) }))));
      it(`rejects a non-string ${field}`, () => assertFails(write(validMovie({ [field]: 42 }))));
    }
    it("accepts a 5000 character review", () => assertSucceeds(write(validMovie({ review: "r".repeat(5000) }))));
    it("rejects a 5001 character review", () => assertFails(write(validMovie({ review: "r".repeat(5001) }))));
    it("rejects a non-string review", () => assertFails(write(validMovie({ review: 7 }))));
    it("rejects a fractional dateWatchedEpochDay", () =>
      assertFails(write(validMovie({ dateWatchedEpochDay: 19800.5 }))));
    it("rejects a string dateWatchedEpochDay", () =>
      assertFails(write(validMovie({ dateWatchedEpochDay: "19800" }))));
  });

  describe("fields", () => {
    it("rejects an extra field", () => assertFails(write(validMovie({ extra: "x" }))));
    for (const [field, value] of [["author", "Frank Herbert"], ["coverUrl", null], ["dateFinishedEpochDay", 19800]]) {
      it(`rejects the book field ${field}`, () => assertFails(write(validMovie({ [field]: value }))));
    }
    for (const field of ["title", "director", "review", "dateWatchedEpochDay", "updatedAt"]) {
      it(`rejects a movie without ${field}`, () => assertFails(write(validMovie({ [field]: undefined }))));
    }
  });

  describe("updatedAt", () => {
    it("rejects a client supplied timestamp", () =>
      assertFails(write(validMovie({ updatedAt: Timestamp.fromMillis(1000) }))));
    it("rejects a non-timestamp value", () => assertFails(write(validMovie({ updatedAt: "now" }))));
  });
});
