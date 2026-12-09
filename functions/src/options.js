"use strict";

const { defineSecret } = require("firebase-functions/params");
const { REGION, MAX_INSTANCES, TIMEOUT_SECONDS, MEMORY } = require("./config");

const SECRET_NAME = "GOOGLE_BOOKS_SERVER_API_KEY";
const googleBooksKey = defineSecret(SECRET_NAME);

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

module.exports = { SECRET_NAME, googleBooksKey, callableOptions };
