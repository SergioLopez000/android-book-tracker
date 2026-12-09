"use strict";

const { UPSTREAM_TIMEOUT_MS } = require("./config");
const { ProxyError } = require("./errors");
const { validateQuery } = require("./validate");
const { buildVolumesUrl, mapVolumes } = require("./books");

function defaultLogger() {
  return require("firebase-functions/logger");
}

// Resolves the provider key, or fails with a generic unavailable error that hides the reason.
async function resolveApiKey(getApiKey) {
  let apiKey;
  try {
    apiKey = await getApiKey();
  } catch {
    throw new ProxyError("unavailable");
  }
  if (typeof apiKey !== "string" || apiKey === "") throw new ProxyError("unavailable");
  return apiKey;
}

async function fetchVolumes(fetchFn, url) {
  let response;
  try {
    response = await fetchFn(url, { signal: AbortSignal.timeout(UPSTREAM_TIMEOUT_MS) });
  } catch {
    throw new ProxyError("unavailable");
  }
  if (!response.ok) throw new ProxyError("unavailable", response.status);
  try {
    return await response.json();
  } catch {
    throw new ProxyError("unavailable", response.status);
  }
}

// Check order: auth, validation, limiter, then the provider. Rejections never reach later steps.
function createSearchHandler({ fetchFn, getApiKey, limiter, logger = defaultLogger() }) {
  async function search(request) {
    const uid = request.auth && request.auth.uid;
    if (!uid) throw new ProxyError("unauthenticated");
    const query = validateQuery(request.data);
    const { allowed } = await limiter.consume(uid);
    if (!allowed) throw new ProxyError("resource-exhausted");
    const apiKey = await resolveApiKey(getApiKey);
    const payload = await fetchVolumes(fetchFn, buildVolumesUrl(query, apiKey));
    return { items: mapVolumes(payload) };
  }

  // Single exit point: every failure leaves as a ProxyError and only its code is logged.
  return async function handle(request) {
    try {
      return await search(request);
    } catch (err) {
      const error = err instanceof ProxyError ? err : new ProxyError("internal");
      logger.warn("searchBookMetadata failed", { code: error.code, upstreamStatus: error.upstreamStatus });
      throw error;
    }
  };
}

module.exports = { createSearchHandler };
