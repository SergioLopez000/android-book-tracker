"use strict";

const { UPSTREAM_TIMEOUT_MS, BILLING_SCOPE } = require("./config");

const BASE64_PATTERN = /^[A-Za-z0-9+/_-]+={0,2}$/;
const PROJECT_ID_PATTERN = /^[a-z][a-z0-9-]{4,28}[a-z0-9]$/;
const BILLING_API_ORIGIN = "https://cloudbilling.googleapis.com";

class BillingApiError extends Error {
  constructor(status) {
    super("Cloud Billing API request failed");
    this.name = "BillingApiError";
    this.status = status;
  }
}

function defaultLogger() {
  return require("firebase-functions/logger");
}

function defaultAuthClient() {
  const { GoogleAuth } = require("google-auth-library");
  return new GoogleAuth({ scopes: [BILLING_SCOPE] });
}

function isPlainObject(value) {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

function validateProjectId(projectId) {
  if (typeof projectId !== "string" || !PROJECT_ID_PATTERN.test(projectId)) {
    throw new Error("Invalid or missing runtime projectId");
  }
  return projectId;
}

function buildBillingInfoUrl(projectId) {
  const validId = validateProjectId(projectId);
  const url = new URL(`/v1/projects/${encodeURIComponent(validId)}/billingInfo`, BILLING_API_ORIGIN);
  if (url.origin !== BILLING_API_ORIGIN || url.pathname !== `/v1/projects/${validId}/billingInfo`) {
    throw new Error("Invalid billing info URL");
  }
  return url.toString();
}

// Extracts raw payload from CloudEvent, Pub/Sub Message, or direct string/object without touching
// firebase-functions' Message.json getter (which throws on non-JSON base64 payloads).
function unwrapMessagePayload(input) {
  if (!isPlainObject(input)) return input;
  if (isPlainObject(input.data) && isPlainObject(input.data.message) && typeof input.data.message.data === "string") {
    return input.data.message.data;
  }
  if (isPlainObject(input.message) && typeof input.message.data === "string") {
    return input.message.data;
  }
  if (typeof input.data === "string" && !("costAmount" in input) && !("budgetAmount" in input)) {
    return input.data;
  }
  return input;
}

function parseBudgetObject(raw) {
  if (isPlainObject(raw)) return raw;
  if (typeof raw !== "string") return null;
  const trimmed = raw.trim();
  if (trimmed === "") return null;

  try {
    const parsed = JSON.parse(trimmed);
    return isPlainObject(parsed) ? parsed : null;
  } catch {
    // Fall through to base64 Pub/Sub payload decoding.
  }

  if (!BASE64_PATTERN.test(trimmed)) return null;
  try {
    const decoded = Buffer.from(trimmed, "base64").toString("utf8");
    const parsed = JSON.parse(decoded);
    return isPlainObject(parsed) ? parsed : null;
  } catch {
    return null;
  }
}

// Pure budget alert decision. Never copies projectId, billingAccountName or any raw field from the message.
function decideKill(message) {
  const payload = parseBudgetObject(unwrapMessagePayload(message));
  if (!payload) {
    return { action: "ignore", reason: "malformed_message" };
  }

  if (!Object.hasOwn(payload, "costAmount") || !Object.hasOwn(payload, "budgetAmount")) {
    return { action: "ignore", reason: "non_numeric_amounts" };
  }
  const { costAmount, budgetAmount } = payload;
  if (typeof costAmount !== "number" || typeof budgetAmount !== "number") {
    return { action: "ignore", reason: "non_numeric_amounts" };
  }
  if (!Number.isFinite(costAmount) || !Number.isFinite(budgetAmount) || costAmount < 0 || budgetAmount < 0) {
    return { action: "ignore", reason: "invalid_amounts" };
  }

  if (costAmount > budgetAmount) {
    return { action: "kill", costAmount, budgetAmount };
  }
  return { action: "ignore", reason: "within_budget", costAmount, budgetAmount };
}

async function resolveAccessToken(getAuth) {
  let raw;
  try {
    raw = await getAuth().getAccessToken();
  } catch {
    throw new BillingApiError(undefined);
  }
  const token = typeof raw === "string" ? raw : raw && raw.token;
  if (typeof token !== "string" || token === "") {
    throw new BillingApiError(undefined);
  }
  return token;
}

function createBillingClient({ authClient, fetchFn = (...args) => fetch(...args) } = {}) {
  let cachedAuth = authClient || null;
  const getAuth = () => {
    if (!cachedAuth) cachedAuth = defaultAuthClient();
    return cachedAuth;
  };

  async function requestBillingInfo(projectId, init) {
    const url = buildBillingInfoUrl(projectId);
    const token = await resolveAccessToken(getAuth);
    let response;
    try {
      response = await fetchFn(url, {
        ...init,
        headers: {
          Authorization: `Bearer ${token}`,
          Accept: "application/json",
          ...init.headers,
        },
        signal: AbortSignal.timeout(UPSTREAM_TIMEOUT_MS),
      });
    } catch {
      throw new BillingApiError(undefined);
    }
    if (!response.ok) {
      throw new BillingApiError(response.status);
    }
    return response;
  }

  return {
    async getBillingInfo(projectId) {
      const response = await requestBillingInfo(projectId, { method: "GET" });
      let payload;
      try {
        payload = await response.json();
      } catch {
        throw new BillingApiError(response.status);
      }
      if (!isPlainObject(payload)) {
        throw new BillingApiError(response.status);
      }
      return { billingEnabled: payload.billingEnabled === true };
    },
    async disableBilling(projectId) {
      await requestBillingInfo(projectId, {
        method: "PUT",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ billingAccountName: "" }),
      });
    },
  };
}

function createKillSwitchHandler({ billingClient, projectId, armed, logger = defaultLogger() }) {
  return async function handleBudgetAlert(event) {
    const rawProjectId = typeof projectId === "function" ? projectId() : projectId;
    const targetProjectId = validateProjectId(rawProjectId);

    const decision = decideKill(event);
    if (decision.action !== "kill") {
      logger.info("disableBillingOnBudget ignored message", {
        projectId: targetProjectId,
        reason: decision.reason,
      });
      return;
    }

    const rawArmed = typeof armed === "function" ? armed() : armed;
    const isArmed = rawArmed === true || rawArmed === "true";
    if (!isArmed) {
      logger.warn("disableBillingOnBudget unarmed: would disable billing", {
        projectId: targetProjectId,
        costAmount: decision.costAmount,
        budgetAmount: decision.budgetAmount,
      });
      return;
    }

    try {
      const info = await billingClient.getBillingInfo(targetProjectId);
      if (!info || info.billingEnabled === false) {
        logger.info("disableBillingOnBudget: billing already disabled", {
          projectId: targetProjectId,
        });
        return;
      }
      await billingClient.disableBilling(targetProjectId);
      logger.warn("disableBillingOnBudget: disabled billing", {
        projectId: targetProjectId,
        costAmount: decision.costAmount,
        budgetAmount: decision.budgetAmount,
      });
    } catch (err) {
      const upstreamStatus = typeof err?.status === "number" ? err.status : undefined;
      logger.error("disableBillingOnBudget failed", {
        projectId: targetProjectId,
        upstreamStatus,
      });
      throw new BillingApiError(upstreamStatus);
    }
  };
}

module.exports = { decideKill, createBillingClient, createKillSwitchHandler };
