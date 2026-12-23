"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { callableOptions: options, movieCallableOptions: movieOptions, SECRET_NAME, TMDB_SECRET_NAME } = require("../../src/options");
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
  assert.deepEqual(Object.keys(index).sort(), [
    "deleteMetadataRateLimit",
    "disableBillingOnBudget",
    "searchBookMetadata",
    "searchMovieMetadata",
  ]);
  const endpoint = index.searchBookMetadata.__endpoint;
  assert.deepEqual(endpoint.region, ["europe-southwest1"]);
  assert.equal(endpoint.maxInstances, 2);
  assert.equal(endpoint.timeoutSeconds, 10);
  assert.equal(endpoint.availableMemoryMb, 256);
  assert.deepEqual(endpoint.secretEnvironmentVariables.map((s) => s.key), ["GOOGLE_BOOKS_SERVER_API_KEY"]);
  assert.equal(endpoint.callableTrigger !== undefined, true);
});

// The 1st-gen endpoint getter needs a project id; a demo id keeps the test offline.
test("index exports deleteMetadataRateLimit as a 1st-gen Auth onDelete trigger in the 1st-gen region europe-west1", (t) => {
  const previous = process.env.GCLOUD_PROJECT;
  process.env.GCLOUD_PROJECT = "demo-libros";
  t.after(() => {
    if (previous === undefined) delete process.env.GCLOUD_PROJECT;
    else process.env.GCLOUD_PROJECT = previous;
  });
  const endpoint = require("../../index").deleteMetadataRateLimit.__endpoint;
  assert.equal(endpoint.platform, "gcfv1");
  // 1st gen cannot deploy in europe-southwest1 (403 on locations/europe-southwest1, first deploy
  // 2026-12-16), so this trigger uses the nearest 1st-gen region (design D6 fallback).
  assert.deepEqual(endpoint.region, [config.AUTH_TRIGGER_REGION]);
  assert.deepEqual(endpoint.region, ["europe-west1"]);
  assert.equal(endpoint.eventTrigger.eventType, "providers/firebase.auth/eventTypes/user.delete");
  assert.equal(endpoint.callableTrigger, undefined);
});

test("searchMovieMetadata options pin region, App Check, bounds and ONLY the TMDB secret", () => {
  assert.equal(TMDB_SECRET_NAME, "TMDB_READ_ACCESS_TOKEN");
  assert.equal(movieOptions.region, "europe-southwest1");
  assert.equal(movieOptions.enforceAppCheck, true);
  assert.equal(movieOptions.consumeAppCheckToken, false);
  assert.equal(movieOptions.maxInstances, 2);
  assert.equal(movieOptions.timeoutSeconds, 10);
  assert.equal(movieOptions.memory, "256MiB");
  assert.deepEqual(movieOptions.secrets.map((s) => s.name), ["TMDB_READ_ACCESS_TOKEN"]);
  assert.deepEqual(options.secrets.map((s) => s.name), ["GOOGLE_BOOKS_SERVER_API_KEY"]);
});

test("index exports searchMovieMetadata bound only to the TMDB secret", () => {
  const endpoint = require("../../index").searchMovieMetadata.__endpoint;
  assert.deepEqual(endpoint.region, ["europe-southwest1"]);
  assert.equal(endpoint.maxInstances, 2);
  assert.equal(endpoint.timeoutSeconds, 10);
  assert.equal(endpoint.availableMemoryMb, 256);
  assert.deepEqual(endpoint.secretEnvironmentVariables.map((s) => s.key), ["TMDB_READ_ACCESS_TOKEN"]);
  assert.equal(endpoint.callableTrigger !== undefined, true);
  const book = require("../../index").searchBookMetadata.__endpoint;
  assert.deepEqual(book.secretEnvironmentVariables.map((s) => s.key), ["GOOGLE_BOOKS_SERVER_API_KEY"]);
});
