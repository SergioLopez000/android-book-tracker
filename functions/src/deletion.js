"use strict";

const { COLLECTION } = require("./limiter");

// Removes the deleted user's rate-limit record. Deleting a missing document is not an error,
// so the handler is idempotent. The TTL on expiresAt is the backstop if this never runs.
function createUserDeletionHandler({ db }) {
  return async function onUserDeleted(user) {
    await db.collection(COLLECTION).doc(user.uid).delete();
  };
}

module.exports = { createUserDeletionHandler };
