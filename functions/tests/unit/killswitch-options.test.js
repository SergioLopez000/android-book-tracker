"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const {
  killSwitchOptions,
  killswitchArmed,
  KILLSWITCH_ARMED_PARAM,
  KILLSWITCH_TOPIC,
  KILLSWITCH_SERVICE_ACCOUNT,
} = require("../../src/options");
const config = require("../../src/config");
const { RESET_VALUE } = require("firebase-functions/v1");

// "No secrets bound" in the deploy manifest: firebase-functions <= 7.4.0 leaves
// secretEnvironmentVariables undefined; >= 7.4.1 sets it to RESET_VALUE (a
// ResetValue that serializes to null, i.e. reset to platform default = none).
// Anything else, in particular an array of secrets, must fail.
function assertNoSecretsBound(value) {
  if (value === undefined) return;
  assert.ok(
    value instanceof RESET_VALUE.constructor,
    `expected no secrets (undefined or RESET_VALUE), got ${JSON.stringify(value)}`,
  );
  assert.equal(value.toJSON(), null);
}

test("killSwitchOptions pin topic, region, maxInstances 1, retry, dedicated service account and NO secrets", () => {
  assert.equal(KILLSWITCH_TOPIC, "billing-budget-alerts");
  assert.equal(KILLSWITCH_SERVICE_ACCOUNT, "billing-killswitch@");
  assert.equal(killSwitchOptions.topic, "billing-budget-alerts");
  assert.equal(killSwitchOptions.region, config.REGION);
  assert.equal(killSwitchOptions.region, "europe-southwest1");
  assert.equal(killSwitchOptions.maxInstances, 1);
  assert.equal(killSwitchOptions.retry, true);
  assert.equal(killSwitchOptions.serviceAccount, "billing-killswitch@");
  assert.equal(killSwitchOptions.secrets, undefined);
});

test("KILLSWITCH_ARMED is a string parameter defaulting to 'false' (unarmed by default)", () => {
  assert.equal(KILLSWITCH_ARMED_PARAM, "KILLSWITCH_ARMED");
  assert.deepEqual(killswitchArmed.toSpec(), {
    name: "KILLSWITCH_ARMED",
    type: "string",
    default: "false",
  });
  const previous = process.env.KILLSWITCH_ARMED;
  delete process.env.KILLSWITCH_ARMED;
  try {
    assert.notEqual(killswitchArmed.value(), "true");
  } finally {
    if (previous !== undefined) process.env.KILLSWITCH_ARMED = previous;
  }
});

test("index exports disableBillingOnBudget as a 2nd-gen Pub/Sub trigger with retry, billing-killswitch SA, no secrets and no side effects", () => {
  const index = require("../../index");
  const endpoint = index.disableBillingOnBudget.__endpoint;
  assert.equal(endpoint.platform, "gcfv2");
  assert.deepEqual(endpoint.region, ["europe-southwest1"]);
  assert.equal(endpoint.maxInstances, 1);
  assert.equal(endpoint.serviceAccountEmail, "billing-killswitch@");
  assertNoSecretsBound(endpoint.secretEnvironmentVariables);
  assert.equal(endpoint.eventTrigger.eventType, "google.cloud.pubsub.topic.v1.messagePublished");
  assert.deepEqual(endpoint.eventTrigger.eventFilters, { topic: "billing-budget-alerts" });
  assert.equal(endpoint.eventTrigger.retry, true);
  assert.equal(endpoint.callableTrigger, undefined);
});
