"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { createUserDeletionHandler } = require("../../src/deletion");

// Records every document reference built and every operation issued on it.
function fakeDb() {
  const ops = [];
  const db = {
    collection: (name) => ({
      doc: (id) => {
        const path = `${name}/${id}`;
        return {
          path,
          delete: async () => ops.push(["delete", path]),
          set: async () => ops.push(["set", path]),
          update: async () => ops.push(["update", path]),
          get: async () => ops.push(["get", path]),
        };
      },
    }),
    doc: (path) => ({
      path,
      delete: async () => ops.push(["delete", path]),
      set: async () => ops.push(["set", path]),
    }),
  };
  return { db, ops };
}

test("deleting user u1 deletes metadataRateLimits/u1 and no other path", async () => {
  const { db, ops } = fakeDb();
  await createUserDeletionHandler({ db })({ uid: "u1" });
  assert.deepEqual(ops, [["delete", "metadataRateLimits/u1"]]);
});

test("the deleted path follows the uid of the deleted user", async () => {
  const { db, ops } = fakeDb();
  const handler = createUserDeletionHandler({ db });
  await handler({ uid: "other-user" });
  assert.deepEqual(ops, [["delete", "metadataRateLimits/other-user"]]);
});
