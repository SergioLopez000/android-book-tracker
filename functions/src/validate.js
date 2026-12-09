"use strict";

const { QUERY_MIN_LENGTH, QUERY_MAX_LENGTH } = require("./config");
const { ProxyError } = require("./errors");

const CONTROL_CHARACTERS = /[\u0000-\u001f\u007f-\u009f]/;

const invalid = () => new ProxyError("invalid-argument");

// Returns the trimmed query or throws invalid-argument. `query` is the only accepted key.
function validateQuery(data) {
  if (data === null || typeof data !== "object" || Array.isArray(data)) throw invalid();
  const keys = Object.keys(data);
  if (keys.length !== 1 || keys[0] !== "query") throw invalid();
  if (typeof data.query !== "string") throw invalid();
  const query = data.query.trim();
  if (query.length < QUERY_MIN_LENGTH || query.length > QUERY_MAX_LENGTH) throw invalid();
  if (CONTROL_CHARACTERS.test(query)) throw invalid();
  return query;
}

module.exports = { validateQuery };
