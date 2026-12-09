"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { Timestamp } = require("firebase-admin/firestore");
const { createUserDeletionHandler } = require("../../src/deletion");
const { emulatorDb, uniqueUid } = require("./helpers");

const seed = (db, uid) =>
  db.collection("metadataRateLimits").doc(uid).set({
    windowStart: 1_700_000_000_000,
    count: 2,
    expiresAt: Timestamp.fromMillis(1_700_000_000_000 + 3_600_000),
  });
const exists = async (db, uid) => (await db.collection("metadataRateLimits").doc(uid).get()).exists;

test("an existing rate-limit record is removed", async (t) => {
  const db = emulatorDb(t);
  const uid = uniqueUid("del");
  const other = uniqueUid("keep");
  await seed(db, uid);
  await seed(db, other);
  await createUserDeletionHandler({ db })({ uid });
  assert.equal(await exists(db, uid), false);
  assert.equal(await exists(db, other), true, "another user's record is untouched");
});

test("a missing record completes without error", async (t) => {
  const db = emulatorDb(t);
  const uid = uniqueUid("never-used");
  await assert.doesNotReject(createUserDeletionHandler({ db })({ uid }));
  assert.equal(await exists(db, uid), false);
});

test("running the handler twice is idempotent", async (t) => {
  const db = emulatorDb(t);
  const uid = uniqueUid("twice");
  await seed(db, uid);
  const handler = createUserDeletionHandler({ db });
  await handler({ uid });
  await assert.doesNotReject(handler({ uid }));
  assert.equal(await exists(db, uid), false);
});
