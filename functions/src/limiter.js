"use strict";

const { Timestamp } = require("firebase-admin/firestore");
const { RATE_LIMIT_RETENTION_SECONDS } = require("./config");

const COLLECTION = "metadataRateLimits";

const isCount = (value) => Number.isInteger(value) && value >= 0;

// Stored state is trusted only when both fields are well-formed; anything else counts as no state.
function readState(state) {
  if (state === null || typeof state !== "object") return null;
  if (!Number.isFinite(state.windowStart) || !isCount(state.count)) return null;
  return state;
}

function windowState(windowStart, count, windowSeconds) {
  const expiresAt = windowStart + (windowSeconds + RATE_LIMIT_RETENTION_SECONDS) * 1000;
  return { windowStart, count, expiresAt };
}

// Pure fixed-window decision. Times are epoch milliseconds. A `now` before `windowStart`
// (clock skew) is treated as inside the window. A denied call returns the state unchanged.
function decide(state, now, { maxCalls, windowSeconds }) {
  const current = readState(state);
  if (current === null || now >= current.windowStart + windowSeconds * 1000) {
    return { allowed: true, state: windowState(now, 1, windowSeconds) };
  }
  if (current.count >= maxCalls) return { allowed: false, state };
  return { allowed: true, state: windowState(current.windowStart, current.count + 1, windowSeconds) };
}

// Transactional per-user limiter on metadataRateLimits/{uid}, written only through the Admin SDK.
// expiresAt is stored as a Timestamp so the TTL policy on it can remove stale records.
function createLimiter({ db, now = Date.now, maxCalls, windowSeconds }) {
  return {
    async consume(uid) {
      const ref = db.collection(COLLECTION).doc(uid);
      return db.runTransaction(async (tx) => {
        const snap = await tx.get(ref);
        const { allowed, state } = decide(snap.exists ? snap.data() : null, now(), { maxCalls, windowSeconds });
        if (allowed) {
          tx.set(ref, {
            windowStart: state.windowStart,
            count: state.count,
            expiresAt: Timestamp.fromMillis(state.expiresAt),
          });
        }
        return { allowed };
      });
    },
  };
}

module.exports = { COLLECTION, decide, createLimiter };
