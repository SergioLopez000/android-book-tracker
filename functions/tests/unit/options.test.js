"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { callableOptions: options, SECRET_NAME } = require("../../src/options");
const config = require("../../src/config");

test("options pin region, App Check enforcement and cost bounds", () => {
  assert.equal(options.region, "europe-southwest1");
  assert.equal(options.enforceAppCheck, true);
  assert.equal(options.consumeAppCheckToken, false);
  assert.equal(options.maxInstances, config.MAX_INSTANCES);
  assert.equal(options.maxInstances, 2);
  assert.equal(options.timeoutSeconds, 10);
  assert.equal(options.memory, "256MiB");
});

test("the secret binding names GOOGLE_BOOKS_SERVER_API_KEY", () => {
  assert.equal(SECRET_NAME, "GOOGLE_BOOKS_SERVER_API_KEY");
  assert.deepEqual(options.secrets.map((s) => s.name), ["GOOGLE_BOOKS_SERVER_API_KEY"]);
});

test("index exports the searchBookMetadata callable with those options and no side effects", () => {
  const index = require("../../index");
  assert.deepEqual(Object.keys(index), ["searchBookMetadata"]);
  const endpoint = index.searchBookMetadata.__endpoint;
  assert.deepEqual(endpoint.region, ["europe-southwest1"]);
  assert.equal(endpoint.maxInstances, 2);
  assert.equal(endpoint.timeoutSeconds, 10);
  assert.equal(endpoint.availableMemoryMb, 256);
  assert.deepEqual(endpoint.secretEnvironmentVariables.map((s) => s.key), ["GOOGLE_BOOKS_SERVER_API_KEY"]);
  assert.equal(endpoint.callableTrigger !== undefined, true);
});
