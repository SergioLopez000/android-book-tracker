"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { decideKill, createKillSwitchHandler, createBillingClient } = require("../../src/killswitch");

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

function createLoggerSpy() {
  const entries = [];
  const record = (level) => (msg, meta) => entries.push({ level, msg, meta });
  return {
    entries,
    info: record("info"),
    warn: record("warn"),
    error: record("error"),
  };
}

function createFakeBillingClient({ billingEnabled = true, getThrows = null, disableThrows = null } = {}) {
  const getCalls = [];
  const disableCalls = [];
  return {
    getCalls,
    disableCalls,
    async getBillingInfo(projectId) {
      getCalls.push(projectId);
      if (getThrows) throw getThrows;
      return { billingEnabled };
    },
    async disableBilling(projectId) {
      disableCalls.push(projectId);
      if (disableThrows) throw disableThrows;
    },
  };
}

test("handler armed and over budget checks billingInfo and calls disableBilling once with configured projectId", async () => {
  const billingClient = createFakeBillingClient({ billingEnabled: true });
  const logger = createLoggerSpy();
  const handler = createKillSwitchHandler({
    billingClient,
    projectId: "rincon-de-lectura-b22af",
    armed: true,
    logger,
  });

  await handler({
    costAmount: 1.2,
    budgetAmount: 1.0,
    projectId: "attacker-project-id",
    billingAccountName: "billingAccounts/SECRET-ACC",
  });

  assert.deepEqual(billingClient.getCalls, ["rincon-de-lectura-b22af"]);
  assert.deepEqual(billingClient.disableCalls, ["rincon-de-lectura-b22af"]);
  const serializedLogs = JSON.stringify(logger.entries);
  assert.equal(serializedLogs.includes("attacker-project-id"), false);
  assert.equal(serializedLogs.includes("SECRET-ACC"), false);
});

test("handler accepts getter functions for projectId and KILLSWITCH_ARMED string 'true'", async () => {
  const billingClient = createFakeBillingClient({ billingEnabled: true });
  const logger = createLoggerSpy();
  const handler = createKillSwitchHandler({
    billingClient,
    projectId: () => "demo-libros",
    armed: () => "true",
    logger,
  });

  const b64 = Buffer.from(JSON.stringify({ costAmount: 2, budgetAmount: 1 }), "utf8").toString("base64");
  await handler({ data: { message: { data: b64 } } });

  assert.deepEqual(billingClient.disableCalls, ["demo-libros"]);
});

test("handler unarmed logs 'would disable billing' and makes zero billing calls", async () => {
  for (const unarmedValue of [false, "false", "", "TRUE", "1", undefined, () => "false"]) {
    const billingClient = createFakeBillingClient({ billingEnabled: true });
    const logger = createLoggerSpy();
    const handler = createKillSwitchHandler({
      billingClient,
      projectId: "demo-libros",
      armed: unarmedValue,
      logger,
    });

    await handler({ costAmount: 1.5, budgetAmount: 1.0, rawSecret: "never-log-me" });

    assert.deepEqual(billingClient.getCalls, []);
    assert.deepEqual(billingClient.disableCalls, []);
    const serializedLogs = JSON.stringify(logger.entries);
    assert.equal(serializedLogs.includes("would disable billing"), true);
    assert.equal(serializedLogs.includes("never-log-me"), false);
  }
});

test("handler ignores under-budget, equal-budget and malformed messages with zero billing calls", async () => {
  const billingClient = createFakeBillingClient({ billingEnabled: true });
  const logger = createLoggerSpy();
  const handler = createKillSwitchHandler({
    billingClient,
    projectId: "demo-libros",
    armed: true,
    logger,
  });

  await handler({ costAmount: 0.4, budgetAmount: 1.0 });
  await handler({ costAmount: 1.0, budgetAmount: 1.0 });
  await handler("not-json-at-all");
  await handler({ costAmount: "1.5", budgetAmount: 1.0, rawField: "raw-secret-payload" });

  assert.deepEqual(billingClient.getCalls, []);
  assert.deepEqual(billingClient.disableCalls, []);
  assert.equal(JSON.stringify(logger.entries).includes("raw-secret-payload"), false);
});

test("handler makes zero disableBilling calls and completes without error when billingEnabled is already false", async () => {
  const billingClient = createFakeBillingClient({ billingEnabled: false });
  const logger = createLoggerSpy();
  const handler = createKillSwitchHandler({
    billingClient,
    projectId: "demo-libros",
    armed: true,
    logger,
  });

  await handler({ costAmount: 5.0, budgetAmount: 1.0 });

  assert.deepEqual(billingClient.getCalls, ["demo-libros"]);
  assert.deepEqual(billingClient.disableCalls, []);
});

test("handler rethrows on billing API failure after logging only generic message and status without credentials", async () => {
  const sensitiveError = Object.assign(
    new Error("HTTP 403 at https://cloudbilling.googleapis.com?key=AIzaSecret Bearer ya29.super-secret-token"),
    { status: 403 },
  );
  const billingClient = createFakeBillingClient({ disableThrows: sensitiveError });
  const logger = createLoggerSpy();
  const handler = createKillSwitchHandler({
    billingClient,
    projectId: "demo-libros",
    armed: true,
    logger,
  });

  await assert.rejects(
    () => handler({ costAmount: 2.0, budgetAmount: 1.0, extra: "raw-body-marker" }),
    (err) => {
      assert.equal(err.message.includes("ya29.super-secret-token"), false);
      assert.equal(err.message.includes("AIzaSecret"), false);
      assert.equal(err.message.includes("raw-body-marker"), false);
      return true;
    },
  );

  const serializedLogs = JSON.stringify(logger.entries);
  assert.equal(serializedLogs.includes("403"), true);
  assert.equal(serializedLogs.includes("ya29.super-secret-token"), false);
  assert.equal(serializedLogs.includes("AIzaSecret"), false);
  assert.equal(serializedLogs.includes("raw-body-marker"), false);
});

test("handler throws when projectId is missing, empty or malformed (never defaults)", async () => {
  for (const badProject of [undefined, null, "", "   ", "UPPERCASE", "ab", "../evil", () => undefined, () => ""]) {
    const billingClient = createFakeBillingClient();
    const logger = createLoggerSpy();
    const handler = createKillSwitchHandler({
      billingClient,
      projectId: badProject,
      armed: true,
      logger,
    });

    await assert.rejects(() => handler({ costAmount: 2.0, budgetAmount: 1.0 }));
    assert.deepEqual(billingClient.getCalls, []);
    assert.deepEqual(billingClient.disableCalls, []);
  }
});

test("createBillingClient calls only the fixed Cloud Billing v1 billingInfo URL with GET and PUT", async () => {
  const requests = [];
  const fakeAuth = {
    async getAccessToken() {
      return "ya29.fake-token";
    },
  };
  const fakeFetch = async (url, init) => {
    requests.push({ url: String(url), init });
    if (init.method === "GET") {
      return {
        ok: true,
        status: 200,
        async json() {
          return { name: "projects/demo-libros/billingInfo", billingEnabled: true };
        },
      };
    }
    return {
      ok: true,
      status: 200,
      async json() {
        return { name: "projects/demo-libros/billingInfo", billingAccountName: "", billingEnabled: false };
      },
    };
  };

  const client = createBillingClient({ authClient: fakeAuth, fetchFn: fakeFetch });
  const info = await client.getBillingInfo("demo-libros");
  assert.deepEqual(info, { billingEnabled: true });

  await client.disableBilling("demo-libros");

  assert.equal(requests.length, 2);
  assert.equal(requests[0].url, "https://cloudbilling.googleapis.com/v1/projects/demo-libros/billingInfo");
  assert.equal(requests[0].init.method, "GET");
  assert.equal(requests[0].init.headers.Authorization, "Bearer ya29.fake-token");
  assert.equal(requests[0].init.body, undefined);
  assert.ok(requests[0].init.signal);

  assert.equal(requests[1].url, "https://cloudbilling.googleapis.com/v1/projects/demo-libros/billingInfo");
  assert.equal(requests[1].init.method, "PUT");
  assert.equal(requests[1].init.headers.Authorization, "Bearer ya29.fake-token");
  assert.equal(requests[1].init.headers["Content-Type"], "application/json");
  assert.equal(requests[1].init.body, JSON.stringify({ billingAccountName: "" }));
  assert.ok(requests[1].init.signal);
});

test("createBillingClient rejects hostile projectIds before touching authClient or fetchFn", async () => {
  let authCalled = 0;
  let fetchCalled = 0;
  const client = createBillingClient({
    authClient: {
      async getAccessToken() {
        authCalled += 1;
        return "token";
      },
    },
    fetchFn: async () => {
      fetchCalled += 1;
      throw new Error("should not fetch");
    },
  });

  const hostileIds = [
    "",
    "short",
    "1starts-with-digit",
    "-starts-with-dash",
    "ends-with-dash-",
    "UpperCaseId",
    "a".repeat(31),
    "demo-libros/../../other",
    "demo-libros?key=1",
    "demo-libros#frag",
    "demo@evil.example",
  ];

  for (const badId of hostileIds) {
    await assert.rejects(() => client.getBillingInfo(badId));
    await assert.rejects(() => client.disableBilling(badId));
  }
  assert.equal(authCalled, 0);
  assert.equal(fetchCalled, 0);
});

test("createBillingClient surfaces HTTP and token failures without leaking tokens", async () => {
  const clientNon2xx = createBillingClient({
    authClient: { async getAccessToken() { return "ya29.secret"; } },
    fetchFn: async () => ({ ok: false, status: 403, async json() { return {}; } }),
  });

  await assert.rejects(
    () => clientNon2xx.disableBilling("demo-libros"),
    (err) => {
      assert.equal(err.status, 403);
      assert.equal(err.message.includes("ya29.secret"), false);
      return true;
    },
  );

  const clientEmptyToken = createBillingClient({
    authClient: { async getAccessToken() { return ""; } },
    fetchFn: async () => ({ ok: true, status: 200, async json() { return {}; } }),
  });
  await assert.rejects(() => clientEmptyToken.getBillingInfo("demo-libros"));
});

test("decideKill ignores amounts inherited from the prototype chain", () => {
  const inherited = Object.create({ costAmount: 10, budgetAmount: 1 });
  const decision = decideKill(inherited);
  assert.equal(decision.action, "ignore");
});

test("createBillingClient rejects non-object 200 OK payload on getBillingInfo so Pub/Sub retries", async () => {
  for (const badJson of [null, [], "text", 123]) {
    const client = createBillingClient({
      authClient: { async getAccessToken() { return "token"; } },
      fetchFn: async () => ({ ok: true, status: 200, async json() { return badJson; } }),
    });
    await assert.rejects(() => client.getBillingInfo("demo-libros"));
  }
});
