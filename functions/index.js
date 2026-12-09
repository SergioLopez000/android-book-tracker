"use strict";

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { callableOptions, googleBooksKey } = require("./src/options");
const { createSearchHandler } = require("./src/handler");

// NOT DEPLOYABLE YET: the limiter below is a no-op seam. The Firestore-backed limiter replaces it
// in the next slice, and the function must not be deployed before then.
const noopLimiter = { consume: async () => ({ allowed: true }) };

const search = createSearchHandler({
  fetchFn: (...args) => fetch(...args),
  getApiKey: () => googleBooksKey.value(),
  limiter: noopLimiter,
});

// Converts the typed proxy errors to HttpsError with the same closed code and a fixed message.
exports.searchBookMetadata = onCall(callableOptions, async (request) => {
  try {
    return await search(request);
  } catch (err) {
    throw new HttpsError(err.code, err.message);
  }
});
