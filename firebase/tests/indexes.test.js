const { describe, it } = require("node:test");
const assert = require("node:assert/strict");
const { readFileSync } = require("node:fs");
const { join } = require("node:path");

// Design D14: the TTL policy on metadataRateLimits.expiresAt is declared in fieldOverrides.
const config = JSON.parse(readFileSync(join(__dirname, "..", "firestore.indexes.json"), "utf8"));

describe("firestore.indexes.json", () => {
  it("declares the TTL override on metadataRateLimits.expiresAt with no indexes", () => {
    const hits = config.fieldOverrides.filter(
      (o) => o.collectionGroup === "metadataRateLimits" && o.fieldPath === "expiresAt",
    );
    assert.equal(hits.length, 1);
    assert.equal(hits[0].ttl, true);
    assert.deepEqual(hits[0].indexes, []);
  });

  it("keeps the members.uid collection-group override", () => {
    const hit = config.fieldOverrides.find((o) => o.collectionGroup === "members" && o.fieldPath === "uid");
    assert.deepEqual(hit.indexes, [{ order: "ASCENDING", queryScope: "COLLECTION_GROUP" }]);
  });
});
