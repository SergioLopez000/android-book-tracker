"use strict";

const { defineSecret, defineString } = require("firebase-functions/params");
const { REGION, MAX_INSTANCES, KILLSWITCH_MAX_INSTANCES, TIMEOUT_SECONDS, MEMORY } = require("./config");

const SECRET_NAME = "GOOGLE_BOOKS_SERVER_API_KEY";
const googleBooksKey = defineSecret(SECRET_NAME);
const TMDB_SECRET_NAME = "TMDB_READ_ACCESS_TOKEN";
const tmdbToken = defineSecret(TMDB_SECRET_NAME);

const KILLSWITCH_TOPIC = "billing-budget-alerts";
const KILLSWITCH_SERVICE_ACCOUNT = "billing-killswitch@";
const KILLSWITCH_ARMED_PARAM = "KILLSWITCH_ARMED";
const killswitchArmed = defineString(KILLSWITCH_ARMED_PARAM, { default: "false" });

// App Check is enforced by the platform before the handler runs. The token is not consumed:
// replay protection is beta, costs a round trip, and auth plus the per-user limit bound the cost.
const callableOptions = {
  region: REGION,
  enforceAppCheck: true,
  consumeAppCheckToken: false,
  maxInstances: MAX_INSTANCES,
  timeoutSeconds: TIMEOUT_SECONDS,
  memory: MEMORY,
  secrets: [googleBooksKey],
};

// Same bounds; the TMDB token is bound to this callable only, and the book key only to the other.
// Not deployable before the spending cap (slices 4 and 5) and the [USER] setup steps.
const movieCallableOptions = { ...callableOptions, secrets: [tmdbToken] };

// Pub/Sub budget kill switch: dedicated service account, retry on, unarmed by default, NO secrets.
const killSwitchOptions = {
  topic: KILLSWITCH_TOPIC,
  region: REGION,
  maxInstances: KILLSWITCH_MAX_INSTANCES,
  timeoutSeconds: TIMEOUT_SECONDS,
  memory: MEMORY,
  retry: true,
  serviceAccount: KILLSWITCH_SERVICE_ACCOUNT,
};

module.exports = {
  SECRET_NAME,
  googleBooksKey,
  callableOptions,
  TMDB_SECRET_NAME,
  tmdbToken,
  movieCallableOptions,
  KILLSWITCH_TOPIC,
  KILLSWITCH_SERVICE_ACCOUNT,
  KILLSWITCH_ARMED_PARAM,
  killswitchArmed,
  killSwitchOptions,
};
