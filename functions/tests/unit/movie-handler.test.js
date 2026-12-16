"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { createMovieSearchHandler } = require("../../src/handler");
const { CODES } = require("../../src/errors");

const TOKEN = "test-tmdb-token-value";
const AUTHED = { auth: { uid: "u1" }, data: { query: "alien" } };
const BODY = { results: [{ title: "Alien", release_date: "1979-05-25", poster_path: "/abc.jpg", id: 1 }] };
const okResponse = (body = BODY) => ({ ok: true, status: 200, json: async () => body });

function setup(overrides = {}) {
  const fetchCalls = [];
  const limiterCalls = [];
  const logs = [];
  const deps = {
    fetchFn: async (url, init) => (fetchCalls.push({ url, init }), okResponse()),
    getToken: () => TOKEN,
    limiter: { consume: async (uid) => (limiterCalls.push(uid), { allowed: true }) },
    logger: { warn: (...a) => logs.push(a), error: (...a) => logs.push(a) },
    ...overrides,
  };
  return { handler: createMovieSearchHandler(deps), fetchCalls, limiterCalls, logs };
}

const rejectsWith = (promise, code) => assert.rejects(promise, (err) => (assert.equal(err.code, code), true));

test("serves a signed-in valid request with exactly one upstream request", async () => {
  const { handler, fetchCalls } = setup();
  const result = await handler(AUTHED);
  assert.deepEqual(result, { items: [{ title: "Alien", year: 1979, posterUrl: "https://image.tmdb.org/t/p/w185/abc.jpg" }] });
  assert.equal(fetchCalls.length, 1);
  assert.match(fetchCalls[0].url, /^https:\/\/api\.themoviedb\.org\/3\/search\/movie\?/);
  assert.ok(fetchCalls[0].init.signal instanceof AbortSignal);
});

test("sends the token only as a Bearer header, never in the URL", async () => {
  const { handler, fetchCalls } = setup();
  await handler(AUTHED);
  assert.equal(fetchCalls[0].init.headers.Authorization, `Bearer ${TOKEN}`);
  assert.equal(fetchCalls[0].url.includes(TOKEN), false);
});

test("unauthenticated is checked first, with no accounting or provider call", async () => {
  const { handler, fetchCalls, limiterCalls } = setup();
  await rejectsWith(handler({ data: { query: "" } }), "unauthenticated");
  assert.equal(fetchCalls.length + limiterCalls.length, 0);
});

test("invalid input consumes nothing and calls no provider", async () => {
  const { handler, fetchCalls, limiterCalls } = setup();
  for (const data of [{ query: "" }, { query: 5 }, { query: "alien", host: "x" }, null]) {
    await rejectsWith(handler({ auth: { uid: "u1" }, data }), "invalid-argument");
  }
  assert.equal(fetchCalls.length + limiterCalls.length, 0);
});

test("over the limit is resource-exhausted without a provider call; the uid is consumed once per call", async () => {
  const denied = setup({ limiter: { consume: async () => ({ allowed: false }) } });
  await rejectsWith(denied.handler(AUTHED), "resource-exhausted");
  assert.equal(denied.fetchCalls.length, 0);
  const ok = setup();
  await ok.handler({ auth: { uid: "u42" }, data: { query: "alien" } });
  assert.deepEqual(ok.limiterCalls, ["u42"]);
});

const failures = {
  "non-2xx": { fetchFn: async () => ({ ok: false, status: 401, json: async () => ({}) }) },
  "network": { fetchFn: async () => Promise.reject(new TypeError("fetch failed")) },
  "timeout": { fetchFn: async () => Promise.reject(Object.assign(new Error("t"), { name: "TimeoutError" })) },
  "unparseable": { fetchFn: async () => ({ ok: true, status: 200, json: async () => Promise.reject(new SyntaxError("x")) }) },
  "token empty": { getToken: () => "" },
  "token undefined": { getToken: () => undefined },
  "token throws": { getToken: () => { throw new Error(`cannot read ${TOKEN}`); } },
};

for (const [name, override] of Object.entries(failures)) {
  test(`maps ${name} to unavailable with a generic message`, async () => {
    const { handler } = setup(override);
    await assert.rejects(handler(AUTHED), (err) => {
      assert.equal(err.code, "unavailable");
      assert.doesNotMatch(err.message, new RegExp(TOKEN));
      assert.doesNotMatch(err.message, /cannot read/);
      return true;
    });
  });
}

test("an unexpected exception is internal without detail, and every code is in the closed set", async () => {
  const { handler } = setup({ limiter: { consume: async () => { throw new Error("hunter2"); } } });
  await assert.rejects(handler(AUTHED), (err) => {
    assert.equal(err.code, "internal");
    assert.doesNotMatch(err.message, /hunter2/);
    return true;
  });
  for (const override of Object.values(failures)) {
    await assert.rejects(setup(override).handler(AUTHED), (err) => (assert.ok(CODES.includes(err.code)), true));
  }
});

test("the token never appears in responses or logs; logs name the callable, code and status only", async () => {
  const ok = await setup().handler(AUTHED);
  assert.equal(JSON.stringify(ok).includes(TOKEN), false);
  const { handler, logs } = setup({ fetchFn: async () => ({ ok: false, status: 401, json: async () => ({}) }) });
  await assert.rejects(handler({ auth: { uid: "u1" }, data: { query: "secret-title" } }));
  const text = JSON.stringify(logs);
  assert.match(text, /searchMovieMetadata/);
  assert.match(text, /unavailable/);
  assert.match(text, /401/);
  for (const bad of [TOKEN, "themoviedb", "secret-title", "Bearer"]) assert.equal(text.includes(bad), false);
  const leak = setup({ getToken: () => { throw new Error(`leak ${TOKEN}`); } });
  await assert.rejects(leak.handler(AUTHED));
  assert.equal(JSON.stringify(leak.logs).includes(TOKEN), false);
});

test("alternating books and movies cannot exceed one shared allowance", async () => {
  const { createSearchHandler } = require("../../src/handler");
  let calls = 0;
  let upstream = 0;
  const limiter = { consume: async () => ({ allowed: ++calls <= 4 }) };
  const fetchFn = async () => (upstream++, { ok: true, status: 200, json: async () => ({}) });
  const logger = { warn() {}, error() {} };
  const movies = createMovieSearchHandler({ fetchFn, getToken: () => TOKEN, limiter, logger });
  const books = createSearchHandler({ fetchFn, getApiKey: () => "k", limiter, logger });
  const codes = [];
  for (let i = 0; i < 8; i++) {
    codes.push(await (i % 2 ? movies : books)(AUTHED).then(() => "ok", (e) => e.code));
  }
  assert.deepEqual(codes, ["ok", "ok", "ok", "ok", ...Array(4).fill("resource-exhausted")]);
  assert.equal(upstream, 4);
});

test("the unavailable message is the documented neutral text shared by both callables", () => {
  const { ProxyError } = require("../../src/errors");
  assert.equal(new ProxyError("unavailable").message, "The metadata search is temporarily unavailable.");
});
