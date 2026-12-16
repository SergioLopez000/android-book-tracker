"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { createLimiter } = require("../../src/limiter");
const { createSearchHandler, createMovieSearchHandler } = require("../../src/handler");
const { emulatorDb, uniqueUid } = require("./helpers");

const ok = (body) => ({ ok: true, status: 200, json: async () => body });

test("books and movies draw on one per-user allowance in metadataRateLimits/{uid}", async (t) => {
  const db = emulatorDb(t);
  const limiter = createLimiter({ db, maxCalls: 3, windowSeconds: 60 });
  const logger = { warn() {}, error() {} };
  let upstream = 0;
  const fetchFn = async () => (upstream++, ok({}));
  const books = createSearchHandler({ fetchFn, getApiKey: () => "k", limiter, logger });
  const movies = createMovieSearchHandler({ fetchFn, getToken: () => "t", limiter, logger });
  const uid = uniqueUid("shared");
  const request = { auth: { uid }, data: { query: "dune" } };

  await books(request);
  await movies(request);
  await books(request);
  await assert.rejects(movies(request), (err) => err.code === "resource-exhausted");
  await assert.rejects(books(request), (err) => err.code === "resource-exhausted");
  assert.equal(upstream, 3);
  assert.equal((await db.collection("metadataRateLimits").doc(uid).get()).data().count, 3);
});
