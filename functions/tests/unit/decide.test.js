"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { decide } = require("../../src/limiter");
const { RATE_LIMIT_RETENTION_SECONDS } = require("../../src/config");

const LIMITS = { maxCalls: 3, windowSeconds: 60 };
const WINDOW_MS = LIMITS.windowSeconds * 1000;
const T0 = 1_700_000_000_000;
const expiresFor = (windowStart, windowSeconds = LIMITS.windowSeconds) =>
  windowStart + windowSeconds * 1000 + RATE_LIMIT_RETENTION_SECONDS * 1000;

test("no state starts a new window with count 1", () => {
  assert.deepEqual(decide(null, T0, LIMITS), {
    allowed: true,
    state: { windowStart: T0, count: 1, expiresAt: expiresFor(T0) },
  });
  assert.deepEqual(decide(undefined, T0, LIMITS).state, { windowStart: T0, count: 1, expiresAt: expiresFor(T0) });
});

test("within the window and below the max is allowed with count + 1", () => {
  const state = { windowStart: T0, count: 1, expiresAt: expiresFor(T0) };
  assert.deepEqual(decide(state, T0 + 1000, LIMITS), {
    allowed: true,
    state: { windowStart: T0, count: 2, expiresAt: expiresFor(T0) },
  });
  assert.deepEqual(decide({ ...state, count: 2 }, T0 + WINDOW_MS - 1, LIMITS).state.count, 3);
});

test("count at the max is denied and the state is unchanged", () => {
  const state = { windowStart: T0, count: 3, expiresAt: expiresFor(T0) };
  const result = decide(state, T0 + 1000, LIMITS);
  assert.equal(result.allowed, false);
  assert.deepEqual(result.state, state);
  assert.deepEqual(state, { windowStart: T0, count: 3, expiresAt: expiresFor(T0) });
});

test("an elapsed window resets to count 1, exactly at the boundary and after", () => {
  const state = { windowStart: T0, count: 3, expiresAt: expiresFor(T0) };
  for (const now of [T0 + WINDOW_MS, T0 + WINDOW_MS + 1, T0 + 10 * WINDOW_MS]) {
    assert.deepEqual(decide(state, now, LIMITS), {
      allowed: true,
      state: { windowStart: now, count: 1, expiresAt: expiresFor(now) },
    });
  }
});

test("expiresAt is windowStart plus the window length plus the retention margin", () => {
  assert.ok(RATE_LIMIT_RETENTION_SECONDS > 0);
  const { expiresAt } = decide(null, T0, LIMITS).state;
  assert.equal(expiresAt, T0 + WINDOW_MS + RATE_LIMIT_RETENTION_SECONDS * 1000);
  const longer = decide(null, T0, { maxCalls: 3, windowSeconds: 3600 }).state.expiresAt;
  assert.equal(longer, T0 + 3600 * 1000 + RATE_LIMIT_RETENTION_SECONDS * 1000);
});

test("injected limits change the outcome without a code change", () => {
  const state = { windowStart: T0, count: 1, expiresAt: expiresFor(T0) };
  assert.equal(decide(state, T0 + 1, { maxCalls: 2, windowSeconds: 60 }).allowed, true);
  assert.equal(decide(state, T0 + 1, { maxCalls: 1, windowSeconds: 60 }).allowed, false);
  // A shorter window makes the same instant fall after the window.
  assert.equal(decide({ ...state, count: 1 }, T0 + 30_000, { maxCalls: 1, windowSeconds: 10 }).allowed, true);
  assert.equal(decide({ ...state, count: 1 }, T0 + 30_000, { maxCalls: 1, windowSeconds: 60 }).allowed, false);
});

test("clock skew (now before windowStart) is treated as inside the window", () => {
  const state = { windowStart: T0, count: 2, expiresAt: expiresFor(T0) };
  assert.deepEqual(decide(state, T0 - 5000, LIMITS), {
    allowed: true,
    state: { windowStart: T0, count: 3, expiresAt: expiresFor(T0) },
  });
  assert.equal(decide({ ...state, count: 3 }, T0 - 5000, LIMITS).allowed, false);
});

test("malformed stored state is treated as no state", () => {
  const fresh = { allowed: true, state: { windowStart: T0, count: 1, expiresAt: expiresFor(T0) } };
  const malformed = [
    {},
    { count: 3 },
    { windowStart: T0 - 1000 },
    { windowStart: String(T0 - 1000), count: 3 },
    { windowStart: T0 - 1000, count: "3" },
    { windowStart: Number.NaN, count: 3 },
    { windowStart: T0 - 1000, count: Number.POSITIVE_INFINITY },
    { windowStart: T0 - 1000, count: -1 },
    { windowStart: T0 - 1000, count: 1.5 },
    "garbage",
    42,
    [],
  ];
  for (const state of malformed) {
    assert.deepEqual(decide(state, T0, LIMITS), fresh, `state ${JSON.stringify(state)}`);
  }
});
