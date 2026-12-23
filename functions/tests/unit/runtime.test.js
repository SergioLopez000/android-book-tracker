"use strict";

// The codebase deploys on the engines.node major (1st gen has no nodejs24, see docs/secrets.md),
// so the tests must run on that same major and the entry point must load there.
const test = require("node:test");
const assert = require("node:assert/strict");
const pkg = require("../../package.json");
const lock = require("../../package-lock.json");

test("tests run on the deployed Node major (engines.node)", () => {
  assert.equal(process.versions.node.split(".")[0], pkg.engines.node);
});

test("lockfile root engines match package.json", () => {
  assert.deepEqual(lock.packages[""].engines, pkg.engines);
});

test("index.js loads on this runtime", () => {
  process.env.GCLOUD_PROJECT ??= "demo-libros";
  assert.doesNotThrow(() => require("../../index.js"));
});
