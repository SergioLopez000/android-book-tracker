"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { createSearchHandler } = require("../../src/handler");
const { CODES } = require("../../src/errors");

const SECRET = "test-secret-key-value";
const AUTHED = { auth: { uid: "u1" }, data: { query: "dune" } };

const okResponse = (body = { items: [{ volumeInfo: { title: "Dune", authors: ["Frank Herbert"] } }] }) => ({
  ok: true,
  status: 200,
  json: async () => body,
});

function setup(overrides = {}) {
  const fetchCalls = [];
  const limiterCalls = [];
  const logs = [];
  const deps = {
    fetchFn: async (url, init) => {
      fetchCalls.push({ url, init });
      return okResponse();
    },
    getApiKey: () => SECRET,
    limiter: {
      consume: async (uid) => {
        limiterCalls.push(uid);
        return { allowed: true };
      },
    },
    logger: { warn: (...args) => logs.push(args), error: (...args) => logs.push(args) },
    ...overrides,
  };
  return { handler: createSearchHandler(deps), fetchCalls, limiterCalls, logs };
}

const rejectsWith = (promise, code) =>
  assert.rejects(promise, (err) => {
    assert.equal(err.code, code);
    return true;
  });

test("serves a signed-in valid request", async () => {
  const { handler, fetchCalls } = setup();
  const result = await handler(AUTHED);
  assert.deepEqual(result, { items: [{ title: "Dune", author: "Frank Herbert" }] });
  assert.equal(fetchCalls.length, 1);
  assert.ok(fetchCalls[0].init.signal instanceof AbortSignal);
  assert.match(fetchCalls[0].url, /^https:\/\/www\.googleapis\.com\/books\/v1\/volumes\?/);
});

test("rejects a request without auth and does no accounting", async () => {
  const { handler, fetchCalls, limiterCalls } = setup();
  await rejectsWith(handler({ data: { query: "dune" } }), "unauthenticated");
  assert.equal(fetchCalls.length, 0);
  assert.equal(limiterCalls.length, 0);
});

test("checks auth before validation", async () => {
  const { handler, limiterCalls } = setup();
  await rejectsWith(handler({ data: { query: "" } }), "unauthenticated");
  assert.equal(limiterCalls.length, 0);
});

test("rejects invalid input with no limiter and no provider call", async () => {
  const { handler, fetchCalls, limiterCalls } = setup();
  for (const data of [{ query: "" }, { query: 5 }, { query: "dune", url: "https://evil.example" }]) {
    await rejectsWith(handler({ auth: { uid: "u1" }, data }), "invalid-argument");
  }
  assert.equal(fetchCalls.length, 0);
  assert.equal(limiterCalls.length, 0);
});

test("rejects over the limit without calling the provider", async () => {
  const { handler, fetchCalls } = setup({ limiter: { consume: async () => ({ allowed: false }) } });
  await rejectsWith(handler(AUTHED), "resource-exhausted");
  assert.equal(fetchCalls.length, 0);
});

test("accounts per caller uid and keeps users independent", async () => {
  const { handler, fetchCalls } = setup({
    limiter: { consume: async (uid) => ({ allowed: uid !== "a" }) },
  });
  await rejectsWith(handler({ auth: { uid: "a" }, data: { query: "dune" } }), "resource-exhausted");
  const served = await handler({ auth: { uid: "b" }, data: { query: "dune" } });
  assert.equal(served.items.length, 1);
  assert.equal(fetchCalls.length, 1);
});

test("passes the caller uid to the limiter", async () => {
  const calls = [];
  const { handler } = setup({ limiter: { consume: async (uid) => (calls.push(uid), { allowed: true }) } });
  await handler({ auth: { uid: "u42" }, data: { query: "dune" } });
  assert.deepEqual(calls, ["u42"]);
});

const failures = {
  "provider non-2xx": { fetchFn: async () => ({ ok: false, status: 503, json: async () => ({}) }) },
  "provider 4xx": { fetchFn: async () => ({ ok: false, status: 403, json: async () => ({}) }) },
  "network failure": { fetchFn: async () => Promise.reject(new TypeError("fetch failed")) },
  "abort": { fetchFn: async () => Promise.reject(Object.assign(new Error("aborted"), { name: "AbortError" })) },
  "timeout": { fetchFn: async () => Promise.reject(Object.assign(new Error("timeout"), { name: "TimeoutError" })) },
  "unparseable JSON": {
    fetchFn: async () => ({ ok: true, status: 200, json: async () => Promise.reject(new SyntaxError("bad json")) }),
  },
  "non-object payload": { fetchFn: async () => okResponse(null) },
  "key empty": { getApiKey: () => "" },
  "key undefined": { getApiKey: () => undefined },
  "key throws": { getApiKey: () => { throw new Error(`cannot read ${SECRET}`); } },
};

for (const [name, override] of Object.entries(failures)) {
  test(`maps ${name} to unavailable with a generic message`, async () => {
    const { handler } = setup(override);
    await assert.rejects(handler(AUTHED), (err) => {
      assert.equal(err.code, "unavailable");
      assert.doesNotMatch(err.message, new RegExp(SECRET));
      assert.doesNotMatch(err.message, /cannot read/);
      return true;
    });
  });
}

test("maps an unexpected exception to internal without leaking detail", async () => {
  const { handler } = setup({ limiter: { consume: async () => { throw new Error("db password hunter2"); } } });
  await assert.rejects(handler(AUTHED), (err) => {
    assert.equal(err.code, "internal");
    assert.doesNotMatch(err.message, /hunter2/);
    assert.equal(err.details, undefined);
    return true;
  });
});

test("every failure path stays inside the closed set of codes", async () => {
  const cases = [
    [{ data: { query: "dune" } }, {}],
    [AUTHED, { limiter: { consume: async () => ({ allowed: false }) } }],
    [{ auth: { uid: "u" }, data: {} }, {}],
    [AUTHED, { limiter: { consume: async () => { throw new Error("boom"); } } }],
    ...Object.values(failures).map((override) => [AUTHED, override]),
  ];
  assert.equal(CODES.length, 5);
  for (const [request, override] of cases) {
    const { handler } = setup(override);
    await assert.rejects(handler(request), (err) => {
      assert.ok(CODES.includes(err.code), `unexpected code ${err.code}`);
      return true;
    });
  }
});

test("never exposes the key in the response", async () => {
  const { handler } = setup();
  const result = await handler(AUTHED);
  assert.equal(JSON.stringify(result).includes(SECRET), false);
});

test("logs only the code and upstream status, never key, URL or query", async () => {
  const { handler, logs } = setup({
    fetchFn: async () => ({ ok: false, status: 503, json: async () => ({}) }),
  });
  await assert.rejects(handler({ auth: { uid: "u1" }, data: { query: "secret-title" } }));
  assert.ok(logs.length > 0);
  const text = JSON.stringify(logs);
  assert.equal(text.includes(SECRET), false);
  assert.equal(text.includes("googleapis"), false);
  assert.equal(text.includes("secret-title"), false);
  assert.match(text, /unavailable/);
  assert.match(text, /503/);
});

test("logs nothing sensitive when the key lookup throws", async () => {
  const { handler, logs } = setup({ getApiKey: () => { throw new Error(`leak ${SECRET}`); } });
  await assert.rejects(handler(AUTHED));
  assert.equal(JSON.stringify(logs).includes(SECRET), false);
  assert.equal(JSON.stringify(logs).includes("leak"), false);
});
