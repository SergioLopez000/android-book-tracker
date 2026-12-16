"use strict";

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onMessagePublished } = require("firebase-functions/v2/pubsub");
const functionsV1 = require("firebase-functions/v1");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const {
  callableOptions,
  movieCallableOptions,
  googleBooksKey,
  tmdbToken,
  killSwitchOptions,
  killswitchArmed,
} = require("./src/options");
const { createSearchHandler, createMovieSearchHandler } = require("./src/handler");
const { createLimiter } = require("./src/limiter");
const { createUserDeletionHandler } = require("./src/deletion");
const { createBillingClient, createKillSwitchHandler } = require("./src/killswitch");
const { AUTH_TRIGGER_REGION, RATE_LIMIT_MAX_CALLS, RATE_LIMIT_WINDOW_SECONDS } = require("./src/config");

// Wiring only. The Admin SDK connects lazily, so requiring this module opens no connection.
const db = getFirestore(initializeApp());

// One limiter for both callables: they share one allowance per user.
const limiter = createLimiter({ db, maxCalls: RATE_LIMIT_MAX_CALLS, windowSeconds: RATE_LIMIT_WINDOW_SECONDS });
const fetchFn = (...args) => fetch(...args);
const billingClient = createBillingClient({ fetchFn });

const search = createSearchHandler({ fetchFn, getApiKey: () => googleBooksKey.value(), limiter });
const searchMovies = createMovieSearchHandler({ fetchFn, getToken: () => tmdbToken.value(), limiter });
const handleBudgetAlert = createKillSwitchHandler({
  billingClient,
  projectId: () => process.env.GCLOUD_PROJECT,
  armed: () => killswitchArmed.value(),
});

// Converts the typed proxy errors to HttpsError with the same closed code and a fixed message.
exports.searchBookMetadata = onCall(callableOptions, async (request) => {
  try {
    return await search(request);
  } catch (err) {
    throw new HttpsError(err.code, err.message);
  }
});

exports.searchMovieMetadata = onCall(movieCallableOptions, async (request) => {
  try {
    return await searchMovies(request);
  } catch (err) {
    throw new HttpsError(err.code, err.message);
  }
});

exports.disableBillingOnBudget = onMessagePublished(killSwitchOptions, handleBudgetAlert);

// 2nd gen has no Auth user-deletion trigger, so this one is 1st gen.
exports.deleteMetadataRateLimit = functionsV1
  .region(AUTH_TRIGGER_REGION)
  .auth.user()
  .onDelete(createUserDeletionHandler({ db }));
