"use strict";

const BASE64_PATTERN = /^[A-Za-z0-9+/_-]+={0,2}$/;

function isPlainObject(value) {
  return typeof value === "object" && value !== null && !Array.isArray(value);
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

module.exports = { decideKill };
