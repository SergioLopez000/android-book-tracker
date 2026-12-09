"use strict";

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { callableOptions, googleBooksKey } = require("./src/options");
const { createSearchHandler } = require("./src/handler");
const { createLimiter } = require("./src/limiter");
const { RATE_LIMIT_MAX_CALLS, RATE_LIMIT_WINDOW_SECONDS } = require("./src/config");

// Wiring only. The Admin SDK connects lazily, so requiring this module opens no connection.
const db = getFirestore(initializeApp());

const search = createSearchHandler({
  fetchFn: (...args) => fetch(...args),
  getApiKey: () => googleBooksKey.value(),
  limiter: createLimiter({ db, maxCalls: RATE_LIMIT_MAX_CALLS, windowSeconds: RATE_LIMIT_WINDOW_SECONDS }),
});

// Converts the typed proxy errors to HttpsError with the same closed code and a fixed message.
exports.searchBookMetadata = onCall(callableOptions, async (request) => {
  try {
    return await search(request);
  } catch (err) {
    throw new HttpsError(err.code, err.message);
  }
});

