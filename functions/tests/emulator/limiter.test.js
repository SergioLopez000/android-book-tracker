"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { Timestamp } = require("firebase-admin/firestore");
const { createLimiter } = require("../../src/limiter");
const { RATE_LIMIT_RETENTION_SECONDS } = require("../../src/config");
const { emulatorDb, uniqueUid } = require("./helpers");

const MAX = 3;
const WINDOW_SECONDS = 60;
const T0 = 1_700_000_000_000;

// A limiter on a controllable clock.
function setup(t, { maxCalls = MAX, windowSeconds = WINDOW_SECONDS } = {}) {
  const db = emulatorDb(t);
  const clock = { now: T0 };
  const limiter = createLimiter({ db, now: () => clock.now, maxCalls, windowSeconds });
  const record = async (uid) => {
    const snap = await db.collection("metadataRateLimits").doc(uid).get();
    return snap.exists ? snap.data() : undefined;
  };
  return { db, clock, limiter, record };
}

test("the first call creates metadataRateLimits/{uid} with windowStart, count 1 and expiresAt", async (t) => {
  const { limiter, record } = setup(t);
  const uid = uniqueUid("first");
  assert.deepEqual(await limiter.consume(uid), { allowed: true });
  const data = await record(uid);
  assert.deepEqual(Object.keys(data).sort(), ["count", "expiresAt", "windowStart"]);
  assert.equal(data.windowStart, T0);
  assert.equal(data.count, 1);
  assert.ok(data.expiresAt instanceof Timestamp, "expiresAt is a Timestamp so the TTL policy applies");
  assert.equal(data.expiresAt.toMillis(), T0 + WINDOW_SECONDS * 1000 + RATE_LIMIT_RETENTION_SECONDS * 1000);
});

test("calls up to the max are allowed and increment; the call above the max is denied", async (t) => {
  const { limiter, record, clock } = setup(t);
  const uid = uniqueUid("max");
  for (let i = 1; i <= MAX; i++) {
    clock.now = T0 + i;
    assert.deepEqual(await limiter.consume(uid), { allowed: true });
    assert.equal((await record(uid)).count, i);
  }
  clock.now = T0 + 100;
  assert.deepEqual(await limiter.consume(uid), { allowed: false });
  assert.equal((await record(uid)).count, MAX);
});

test("a denied call does not write the record", async (t) => {
  const { limiter, record, clock } = setup(t);
  const uid = uniqueUid("denied");
  for (let i = 0; i < MAX; i++) await limiter.consume(uid);
  const before = await record(uid);
  clock.now = T0 + 1000;
  assert.deepEqual(await limiter.consume(uid), { allowed: false });
  assert.deepEqual(await limiter.consume(uid), { allowed: false });
  const after = await record(uid);
  assert.equal(after.count, before.count);
  assert.equal(after.windowStart, before.windowStart);
  assert.equal(after.expiresAt.toMillis(), before.expiresAt.toMillis());
});

test("after the window the counter resets", async (t) => {
  const { limiter, record, clock } = setup(t);
  const uid = uniqueUid("reset");
  for (let i = 0; i < MAX; i++) await limiter.consume(uid);
  assert.deepEqual(await limiter.consume(uid), { allowed: false });
  clock.now = T0 + WINDOW_SECONDS * 1000;
  assert.deepEqual(await limiter.consume(uid), { allowed: true });
  const data = await record(uid);
  assert.equal(data.count, 1);
  assert.equal(data.windowStart, clock.now);
});

test("an expired stored document resets to a new window", async (t) => {
  const { db, limiter, record } = setup(t);
  const uid = uniqueUid("expired");
  const oldStart = T0 - 10 * WINDOW_SECONDS * 1000;
  await db.collection("metadataRateLimits").doc(uid).set({
    windowStart: oldStart,
    count: MAX,
    expiresAt: Timestamp.fromMillis(oldStart + WINDOW_SECONDS * 1000),
  });
  assert.deepEqual(await limiter.consume(uid), { allowed: true });
  const data = await record(uid);
  assert.equal(data.windowStart, T0);
  assert.equal(data.count, 1);
});

test("only the caller's document changes; another uid's document is untouched", async (t) => {
  const { limiter, record } = setup(t);
  const a = uniqueUid("user-a");
  const b = uniqueUid("user-b");
  await limiter.consume(b);
  const bBefore = await record(b);
  for (let i = 0; i < MAX; i++) await limiter.consume(a);
  assert.deepEqual(await limiter.consume(a), { allowed: false });
  const bAfter = await record(b);
  assert.equal(bAfter.count, bBefore.count);
  assert.equal(bAfter.windowStart, bBefore.windowStart);
  assert.equal(bAfter.expiresAt.toMillis(), bBefore.expiresAt.toMillis());
  // User A over the limit does not reduce B's allowance.
  assert.deepEqual(await limiter.consume(b), { allowed: true });
  assert.equal((await record(b)).count, 2);
});

test("N concurrent calls for one uid against max M allow exactly M", async (t) => {
  const maxCalls = 5;
  const n = 12;
  const { limiter, record } = setup(t, { maxCalls });
  const uid = uniqueUid("concurrent");
  const results = await Promise.all(Array.from({ length: n }, () => limiter.consume(uid)));
  assert.equal(results.filter((r) => r.allowed).length, maxCalls);
  assert.equal(results.filter((r) => !r.allowed).length, n - maxCalls);
  assert.equal((await record(uid)).count, maxCalls);
});
