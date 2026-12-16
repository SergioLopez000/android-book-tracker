"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { decideKill } = require("../../src/killswitch");

test("decideKill returns kill when numeric costAmount strictly exceeds budgetAmount", () => {
  const result = decideKill({ costAmount: 1.2, budgetAmount: 1 });
  assert.deepEqual(result, { action: "kill", costAmount: 1.2, budgetAmount: 1 });
});

test("decideKill returns ignore with reason when costAmount is below or equal to budgetAmount", () => {
  const under = decideKill({ costAmount: 0.4, budgetAmount: 1 });
  assert.equal(under.action, "ignore");
  assert.equal(typeof under.reason, "string");
  assert.ok(under.reason.length > 0);

  const equal = decideKill({ costAmount: 1, budgetAmount: 1 });
  assert.equal(equal.action, "ignore");
  assert.equal(typeof equal.reason, "string");

  const zeroEqual = decideKill({ costAmount: 0, budgetAmount: 0 });
  assert.equal(zeroEqual.action, "ignore");
});

test("decideKill supports zero budget exceeded and huge finite numeric values", () => {
  assert.deepEqual(decideKill({ costAmount: 0.01, budgetAmount: 0 }), {
    action: "kill",
    costAmount: 0.01,
    budgetAmount: 0,
  });
  assert.deepEqual(decideKill({ costAmount: 1e20, budgetAmount: 1 }), {
    action: "kill",
    costAmount: 1e20,
    budgetAmount: 1,
  });
});

test("decideKill decodes parsed objects, JSON strings, raw base64 and Pub/Sub envelopes identically", () => {
  const payload = { costAmount: 1.2, budgetAmount: 1 };
  const json = JSON.stringify(payload);
  const b64 = Buffer.from(json, "utf8").toString("base64");

  const expected = { action: "kill", costAmount: 1.2, budgetAmount: 1 };
  assert.deepEqual(decideKill(payload), expected);
  assert.deepEqual(decideKill(json), expected);
  assert.deepEqual(decideKill(b64), expected);
  assert.deepEqual(decideKill({ data: b64 }), expected);
  assert.deepEqual(decideKill({ message: { data: b64 } }), expected);
  assert.deepEqual(decideKill({ data: { message: { data: b64 } } }), expected);
});

test("decideKill ignores malformed, missing, non-numeric, scientific-string and negative inputs without throwing", () => {
  const badBase64Json = Buffer.from("not-json-at-all", "utf8").toString("base64");
  const throwingPubSubEvent = {
    data: {
      message: {
        data: badBase64Json,
        get json() {
          throw new Error("Message.json getter should not be called");
        },
      },
    },
  };

  const invalidCases = [
    undefined,
    null,
    true,
    42,
    "",
    "   ",
    "not-json",
    "{broken",
    badBase64Json,
    throwingPubSubEvent,
    [],
    [1.2, 1],
    {},
    { costAmount: 1.2 },
    { budgetAmount: 1 },
    { costAmount: "1.2", budgetAmount: 1 },
    { costAmount: 1.2, budgetAmount: "1" },
    { costAmount: "1e2", budgetAmount: 1 },
    { costAmount: 1.2, budgetAmount: "1e0" },
    { costAmount: NaN, budgetAmount: 1 },
    { costAmount: 1.2, budgetAmount: NaN },
    { costAmount: Infinity, budgetAmount: 1 },
    { costAmount: -Infinity, budgetAmount: 1 },
    { costAmount: 1.2, budgetAmount: Infinity },
    { costAmount: 1.2, budgetAmount: -1 },
    { costAmount: 0, budgetAmount: -0.01 },
    { costAmount: -0.5, budgetAmount: 1 },
    { costAmount: null, budgetAmount: 1 },
    { costAmount: 1.2, budgetAmount: null },
    { costAmount: { value: 2 }, budgetAmount: 1 },
  ];

  for (const input of invalidCases) {
    const decision = decideKill(input);
    assert.equal(decision.action, "ignore");
    assert.equal(typeof decision.reason, "string");
    assert.ok(decision.reason.length > 0);
  }
});

test("decideKill never includes projectId or billingAccountName from the message in its result", () => {
  const over = decideKill({
    costAmount: 2.5,
    budgetAmount: 1,
    projectId: "other-project-id",
    billingAccountName: "billingAccounts/012345-6789AB-CDEF01",
  });
  assert.deepEqual(over, { action: "kill", costAmount: 2.5, budgetAmount: 1 });
  assert.equal("projectId" in over, false);
  assert.equal("billingAccountName" in over, false);

  const under = decideKill({
    costAmount: 0.5,
    budgetAmount: 1,
    projectId: "other-project-id",
    billingAccountName: "billingAccounts/012345-6789AB-CDEF01",
  });
  assert.equal(under.action, "ignore");
  assert.equal("projectId" in under, false);
  assert.equal("billingAccountName" in under, false);
});
