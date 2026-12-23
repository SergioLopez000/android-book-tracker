const { describe, it, before, after, beforeEach } = require("node:test");
const assert = require("node:assert");
const { assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { doc, setDoc, getDoc, serverTimestamp } = require("firebase/firestore");
const { createTestEnv, seed, Timestamp } = require("./helpers");

// The wishlist book maps the app writes (BookMapper.toFields, slice 4a), checked against the deployed
// rules: the server-time marker is used for updatedAt and, when the book has no date added yet, for
// addedAt; otherwise addedAt is a Timestamp of the stored instant. Spec CBS "Stored Date Added".
const STAMP = new Timestamp(1772359200, 123456000);
const wish = (addedAt) => ({
  title: "Kindred", author: "Octavia E. Butler", coverUrl: null,
  status: "wishlist", addedAt, updatedAt: serverTimestamp(),
});

describe("app-encoded wishlist book", () => {
  let env;
  before(async () => {
    env = await createTestEnv();
  });
  after(async () => {
    await env.cleanup();
  });
  beforeEach(async () => {
    await env.clearFirestore();
  });

  const ref = () => doc(env.authenticatedContext("alice").firestore(), "users/alice/books/b1");
  const stored = async () => {
    let data;
    await env.withSecurityRulesDisabled(async (ctx) => {
      data = (await getDoc(doc(ctx.firestore(), "users/alice/books/b1"))).data();
    });
    return data;
  };
  const seeded = (addedAt) => ({ ...wish(addedAt), updatedAt: Timestamp.fromMillis(0) });

  it("an unstamped write stores addedAt equal to updatedAt", async () => {
    await assertSucceeds(setDoc(ref(), wish(serverTimestamp())));
    const data = await stored();
    assert.ok(data.addedAt.isEqual(data.updatedAt));
  });
  it("a stamped write-back keeps the microsecond-exact value", async () => {
    await seed(env, { "users/alice/books/b1": seeded(STAMP) });
    await assertSucceeds(setDoc(ref(), wish(STAMP)));
    assert.strictEqual((await stored()).addedAt.nanoseconds, 123456000);
  });
  it("a stamped write-back over a different stored value is denied", async () => {
    await seed(env, { "users/alice/books/b1": seeded(new Timestamp(1772359200, 123457000)) });
    await assertFails(setDoc(ref(), wish(STAMP)));
  });
});
