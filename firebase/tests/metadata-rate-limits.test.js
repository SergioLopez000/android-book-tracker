const { describe, it, before, after } = require("node:test");
const assert = require("node:assert/strict");
const { readFileSync } = require("node:fs");
const { join } = require("node:path");
const { assertFails, assertSucceeds, initializeTestEnvironment } = require("@firebase/rules-unit-testing");
const { doc, getDoc, getDocs, setDoc, updateDoc, deleteDoc, collection } = require("firebase/firestore");
const { PROJECT_ID, createTestEnv, seed, inDays, Timestamp } = require("./helpers");

// Spec FSR "Metadata Rate Limit Records Are Server-Only" (deny-only: no allow case, design D11).
// The records are written only by the server through the Admin SDK, which bypasses the rules.
const RULES_PATH = join(__dirname, "..", "firestore.rules");
const RELAXED_PROJECT_ID = `${PROJECT_ID}-relaxed`;
const EXPLICIT_DENY = /match \/metadataRateLimits\/\{uid\} \{\s*allow read, write: if false;\s*\}/;
const CATCH_ALL = "match /{document=**}";

// A deliberately relaxed in-memory copy of the real rules: the explicit deny becomes an allow for
// any signed-in user, so the owner cases must succeed against it. Throws if the rule is missing.
function relaxedRules() {
  const rules = readFileSync(RULES_PATH, "utf8");
  assert.match(rules, EXPLICIT_DENY, "firestore.rules has no explicit metadataRateLimits deny rule");
  return rules.replace(EXPLICIT_DENY, "match /metadataRateLimits/{uid} { allow read, write: if request.auth != null; }");
}

const record = () => ({ windowStart: Timestamp.fromMillis(Date.now()), count: 1, expiresAt: inDays(1) });
const recordPath = (uid) => `metadataRateLimits/${uid}`;

// Owner cases shared by the real rules (must be denied) and the relaxed copy (must succeed).
// `seeded` says whether `metadataRateLimits/alice` exists before the request.
const ownerCases = [
  { name: "owner get", seeded: true, run: (db) => getDoc(doc(db, recordPath("alice"))) },
  { name: "owner list of the collection", seeded: true, run: (db) => getDocs(collection(db, "metadataRateLimits")) },
  { name: "owner create", seeded: false, run: (db) => setDoc(doc(db, recordPath("alice")), record()) },
  { name: "owner update", seeded: true, run: (db) => updateDoc(doc(db, recordPath("alice")), { count: 0 }) },
  { name: "owner delete", seeded: true, run: (db) => deleteDoc(doc(db, recordPath("alice"))) },
];

async function reset(env, seeded) {
  await env.clearFirestore();
  if (seeded) await seed(env, { [recordPath("alice")]: record() });
}

describe("metadataRateLimits rules: server-only records", () => {
  let env;
  before(async () => {
    env = await createTestEnv();
  });
  after(async () => {
    await env.cleanup();
  });

  it("declares an explicit deny before the catch-all", () => {
    const rules = readFileSync(RULES_PATH, "utf8");
    const match = EXPLICIT_DENY.exec(rules);
    assert.ok(match, "explicit metadataRateLimits deny rule not found");
    assert.ok(match.index < rules.indexOf(CATCH_ALL), "metadataRateLimits rule must precede the catch-all");
  });

  describe("the owner", () => {
    for (const c of ownerCases) {
      it(`denies the ${c.name}`, async () => {
        await reset(env, c.seeded);
        await assertFails(c.run(env.authenticatedContext("alice").firestore()));
      });
    }
  });

  describe("another signed-in user", () => {
    const bob = () => env.authenticatedContext("bob").firestore();
    it("denies reading and listing the owner's record", async () => {
      await reset(env, true);
      await assertFails(getDoc(doc(bob(), recordPath("alice"))));
      await assertFails(getDocs(collection(bob(), "metadataRateLimits")));
    });
    it("denies writing the owner's record", async () => {
      await reset(env, true);
      await assertFails(setDoc(doc(bob(), recordPath("alice")), record()));
      await assertFails(updateDoc(doc(bob(), recordPath("alice")), { count: 0 }));
      await assertFails(deleteDoc(doc(bob(), recordPath("alice"))));
    });
    it("denies creating a record for another uid", async () => {
      await reset(env, false);
      await assertFails(setDoc(doc(bob(), recordPath("alice")), record()));
    });
  });

  describe("an unauthenticated client", () => {
    const anon = () => env.unauthenticatedContext().firestore();
    it("denies reading and listing", async () => {
      await reset(env, true);
      await assertFails(getDoc(doc(anon(), recordPath("alice"))));
      await assertFails(getDocs(collection(anon(), "metadataRateLimits")));
    });
    it("denies writing", async () => {
      await reset(env, true);
      await assertFails(setDoc(doc(anon(), recordPath("alice")), record()));
      await assertFails(updateDoc(doc(anon(), recordPath("alice")), { count: 0 }));
      await assertFails(deleteDoc(doc(anon(), recordPath("alice"))));
    });
  });
});

// Non-vacuity (spec scenario "Relaxed rate-limit rule fails"): the same owner cases succeed against
// the relaxed copy, so the deny assertions above fail if the rule is ever relaxed for the owner.
describe("metadataRateLimits rules: non-vacuity against a relaxed copy", () => {
  let relaxed;
  before(async () => {
    relaxed = await initializeTestEnvironment({
      projectId: RELAXED_PROJECT_ID,
      firestore: { rules: relaxedRules() },
    });
  });
  after(async () => {
    if (relaxed) await relaxed.cleanup();
  });

  for (const c of ownerCases) {
    it(`allows the ${c.name} once the rule is relaxed`, async () => {
      await reset(relaxed, c.seeded);
      await assertSucceeds(c.run(relaxed.authenticatedContext("alice").firestore()));
    });
  }
});
