"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { validateQuery } = require("../../src/validate");
const { QUERY_MIN_LENGTH, QUERY_MAX_LENGTH } = require("../../src/config");

const rejects = (data) =>
  assert.throws(
    () => validateQuery(data),
    (err) => err.code === "invalid-argument",
  );

test("trims surrounding whitespace", () => {
  assert.equal(validateQuery({ query: "  dune  " }), "dune");
  assert.equal(validateQuery({ query: "\t\ndune\n\t" }), "dune");
});

test("rejects empty and whitespace-only queries", () => {
  rejects({ query: "" });
  rejects({ query: "     " });
});

test("enforces the length bounds after trimming", () => {
  rejects({ query: "a".repeat(QUERY_MIN_LENGTH - 1) });
  assert.equal(validateQuery({ query: "a".repeat(QUERY_MIN_LENGTH) }), "aa");
  assert.equal(validateQuery({ query: "a".repeat(QUERY_MAX_LENGTH) }).length, QUERY_MAX_LENGTH);
  rejects({ query: "a".repeat(QUERY_MAX_LENGTH + 1) });
  assert.equal(validateQuery({ query: ` ${"a".repeat(QUERY_MAX_LENGTH)} ` }).length, QUERY_MAX_LENGTH);
});

test("rejects a missing or non-string query", () => {
  rejects({});
  rejects({ query: 42 });
  rejects({ query: { a: 1 } });
  rejects({ query: ["dune"] });
  rejects({ query: null });
});

test("rejects a non-object payload", () => {
  rejects(null);
  rejects(undefined);
  rejects("dune");
  rejects(["dune"]);
});

test("rejects control characters", () => {
  rejects({ query: "du\u0000ne" });
  rejects({ query: "du\nne" });
  rejects({ query: "du\u007fne" });
});

test("rejects unknown keys, including client-supplied URL material", () => {
  for (const key of ["url", "host", "endpoint", "params", "skipAppCheck"]) {
    rejects({ query: "dune", [key]: "x" });
  }
});
