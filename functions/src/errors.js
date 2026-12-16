"use strict";

// The closed set of error codes a client can ever see from the metadata callables.
const CODES = Object.freeze([
  "unauthenticated",
  "invalid-argument",
  "resource-exhausted",
  "unavailable",
  "internal",
]);

const GENERIC_MESSAGES = Object.freeze({
  unauthenticated: "Authentication is required.",
  "invalid-argument": "The request is invalid.",
  "resource-exhausted": "Too many requests. Try again later.",
  unavailable: "The metadata search is temporarily unavailable.",
  internal: "Internal error.",
});

// A typed failure. Messages are fixed strings so no internal detail can leak.
class ProxyError extends Error {
  constructor(code, upstreamStatus) {
    super(GENERIC_MESSAGES[code]);
    this.name = "ProxyError";
    this.code = code;
    this.upstreamStatus = upstreamStatus;
  }
}

module.exports = { CODES, ProxyError };
