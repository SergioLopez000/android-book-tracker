"use strict";

const { UPSTREAM_TIMEOUT_MS } = require("./config");
const { ProxyError } = require("./errors");
const { validateQuery } = require("./validate");
const { buildVolumesUrl, mapVolumes } = require("./books");
const { buildSearchUrl, mapMovies } = require("./tmdb");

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

async function fetchJson(fetchFn, url, init = {}) {
  let response;
  try {
    response = await fetchFn(url, { ...init, signal: AbortSignal.timeout(UPSTREAM_TIMEOUT_MS) });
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

// Single exit point shared by both callables: every failure leaves as a ProxyError and only its
// callable name, code and upstream status are logged.
function withSingleExit(callable, logger, run) {
  return async function handle(request) {
    try {
      return await run(request);
    } catch (err) {
      const error = err instanceof ProxyError ? err : new ProxyError("internal");
      logger.warn(`${callable} failed`, { code: error.code, upstreamStatus: error.upstreamStatus });
      throw error;
    }
  };
}

// Check order: auth, validation, limiter, then the provider. Rejections never reach later steps.
async function admit(request, limiter) {
  const uid = request.auth && request.auth.uid;
  if (!uid) throw new ProxyError("unauthenticated");
  const query = validateQuery(request.data);
  const { allowed } = await limiter.consume(uid);
  if (!allowed) throw new ProxyError("resource-exhausted");
  return query;
}

function createSearchHandler({ fetchFn, getApiKey, limiter, logger = defaultLogger() }) {
  return withSingleExit("searchBookMetadata", logger, async (request) => {
    const query = await admit(request, limiter);
    const apiKey = await resolveApiKey(getApiKey);
    const payload = await fetchJson(fetchFn, buildVolumesUrl(query, apiKey));
    return { items: mapVolumes(payload) };
  });
}

// The token is sent only in the Authorization header; one upstream request per call.
function createMovieSearchHandler({ fetchFn, getToken, limiter, logger = defaultLogger() }) {
  return withSingleExit("searchMovieMetadata", logger, async (request) => {
    const query = await admit(request, limiter);
    const token = await resolveApiKey(getToken);
    const headers = { Authorization: `Bearer ${token}`, Accept: "application/json" };
    const payload = await fetchJson(fetchFn, buildSearchUrl(query), { headers });
    return { items: mapMovies(payload) };
  });
}

module.exports = { createSearchHandler, createMovieSearchHandler };
