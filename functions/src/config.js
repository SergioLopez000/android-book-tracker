"use strict";

// Single source of truth for the limits and deployment options of the metadata callables.
module.exports = Object.freeze({
  REGION: "europe-southwest1",
  RATE_LIMIT_MAX_CALLS: 60,
  RATE_LIMIT_WINDOW_SECONDS: 3600,
  // Extra time a rate-limit record lives after its window ends before the TTL backstop removes it.
  RATE_LIMIT_RETENTION_SECONDS: 86400,
  QUERY_MIN_LENGTH: 2,
  QUERY_MAX_LENGTH: 200,
  MAX_RESULTS: 20,
  MAX_MOVIE_RESULTS: 5,
  TMDB_LANGUAGE: "es-ES",
  MAX_TEXT_LENGTH: 300,
  UPSTREAM_TIMEOUT_MS: 5000,
  MAX_INSTANCES: 2,
  KILLSWITCH_MAX_INSTANCES: 1,
  TIMEOUT_SECONDS: 10,
  MEMORY: "256MiB",
  BILLING_SCOPE: "https://www.googleapis.com/auth/cloud-billing",
});
