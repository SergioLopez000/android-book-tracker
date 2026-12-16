const { describe, it, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const { readFileSync } = require("node:fs");
const { join } = require("node:path");
const { assertFails, assertSucceeds, initializeTestEnvironment } = require("@firebase/rules-unit-testing");
const { doc, setDoc, updateDoc, deleteField, serverTimestamp } = require("firebase/firestore");
const { PROJECT_ID, createTestEnv, validMovie, validMember, seed, Timestamp } = require("./helpers");

// Spec FSR "Movie Data Validation" (poster URL) and design D16. validMovie() is shared by the personal
// path and the movie-list copies, so every case runs against both. alice owns users/alice and is a
// member of the movies list `l1`; bob is a signed-in non-member.
const RULES_PATH = join(__dirname, "..", "firestore.rules");
const RELAXED_PROJECT_ID = `${PROJECT_ID}-poster-relaxed`;
const PAST = Timestamp.fromMillis(0);
const PREFIX = "https://image.tmdb.org/t/p/";
const GOOD = `${PREFIX}w185/abc.jpg`;
const padded = (length) => PREFIX + "a".repeat(length - PREFIX.length);

const TARGETS = [
  { name: "personal movie", path: "users/alice/movies/m1", lists: false },
  { name: "list movie copy", path: "lists/l1/movies/m1", lists: true },
];

// Hostile strings: each must be denied by the real rules.
const HOSTILE = [
  ["http scheme", "http://image.tmdb.org/t/p/x.jpg"],
  ["other host", "https://evil.example/t/p/x.jpg"],
  ["look-alike suffix host", "https://image.tmdb.org.evil.example/t/p/x.jpg"],
  ["look-alike prefix host", "https://evilimage.tmdb.org/t/p/x.jpg"],
  ["userinfo trick", "https://image.tmdb.org@evil.example/t/p/x.jpg"],
  ["userinfo trick without path", "https://image.tmdb.org@evil.com"],
  ["query string", "https://image.tmdb.org/t/p/x.jpg?a=1"],
  ["fragment", "https://image.tmdb.org/t/p/x.jpg#f"],
  ["space inside", "https://image.tmdb.org/t/p/x y.jpg"],
  ["leading space", ` ${GOOD}`],
  ["trailing space", `${GOOD} `],
  ["trailing newline", `${GOOD}\n`],
  ["backslash", "https://image.tmdb.org/t/p/x\\y.jpg"],
  ["javascript scheme", "javascript:alert(1)"],
  ["host only", "https://image.tmdb.org"],
  ["empty path under /t/p/", PREFIX],
  ["empty string", ""],
  ["unescaped-dot look-alike host", "https://imagextmdb.org/t/p/x.jpg"],
  ["unescaped-dot look-alike TLD", "https://image.tmdbxorg/t/p/x.jpg"],
  ["explicit port", "https://image.tmdb.org:443/t/p/x.jpg"],
  ["percent-encoded path", "https://image.tmdb.org/t/p/%2e%2e/x.jpg"],
  ["percent-encoded host", "https://image.tmdb.org%2eevil.com/t/p/x.jpg"],
  ["unicode look-alike host", "https://\u0456mage.tmdb.org/t/p/x.jpg"],
  ["non-ASCII in path", "https://image.tmdb.org/t/p/x\u0430.jpg"],
  ["userinfo before host", "https://u:p@image.tmdb.org/t/p/x.jpg"],
  ["second line with another host", "https://image.tmdb.org/t/p/x.jpg\nhttps://evil.example/x.jpg"],
  ["scheme-relative", "//image.tmdb.org/t/p/x.jpg"],
];

// Wrong types: denied by the real rules (and by any relaxed copy that keeps the type check).
const WRONG_TYPES = [["null", null], ["number", 42], ["list", [GOOD]], ["map", { url: GOOD }], ["boolean", true]];

async function seedAll(env) {
  await seed(env, {
    "lists/l1": { name: "Club", createdAt: PAST, kind: "movies" },
    "lists/l1/members/alice": validMember("alice", { joinedAt: PAST }),
  });
}

for (const target of TARGETS) {
  describe(`poster rules: ${target.name}`, () => {
    let env;
    before(async () => {
      env = await createTestEnv();
    });
    after(async () => {
      await env.cleanup();
    });
    beforeEach(async () => {
      await env.clearFirestore();
      await seedAll(env);
    });

    const as = (uid) => env.authenticatedContext(uid).firestore();
    const write = (movie, db = as("alice")) => setDoc(doc(db, target.path), movie);
    const seedMovie = (extra = {}) => seed(env, { [target.path]: validMovie({ updatedAt: new Date(0), ...extra }) });

    it("accepts a movie with a TMDB poster", () => assertSucceeds(write(validMovie({ posterUrl: GOOD }))));
    it("accepts a poster of exactly 300 characters", () =>
      assertSucceeds(write(validMovie({ posterUrl: padded(300) }))));
    it("accepts a movie without posterUrl (installed-app compatible)", () => assertSucceeds(write(validMovie())));

    it("accepts an update that adds a posterUrl", async () => {
      await seedMovie();
      await assertSucceeds(updateDoc(doc(as("alice"), target.path), { posterUrl: GOOD, updatedAt: serverTimestamp() }));
    });
    it("accepts an update that changes the posterUrl", async () => {
      await seedMovie({ posterUrl: GOOD });
      await assertSucceeds(updateDoc(doc(as("alice"), target.path), { posterUrl: `${PREFIX}w92/other.png`, updatedAt: serverTimestamp() }));
    });
    it("accepts an update that removes the posterUrl", async () => {
      await seedMovie({ posterUrl: GOOD });
      await assertSucceeds(updateDoc(doc(as("alice"), target.path), { posterUrl: deleteField(), updatedAt: serverTimestamp() }));
    });

    for (const [name, url] of HOSTILE) {
      it(`rejects a posterUrl with ${name}`, () => assertFails(write(validMovie({ posterUrl: url }))));
    }
    for (const [name, value] of WRONG_TYPES) {
      it(`rejects a ${name} posterUrl`, () => assertFails(write(validMovie({ posterUrl: value }))));
    }
    it("rejects a 301 character posterUrl", () => assertFails(write(validMovie({ posterUrl: padded(301) }))));
    it("rejects an update that sets a hostile posterUrl", async () => {
      await seedMovie({ posterUrl: GOOD });
      await assertFails(updateDoc(doc(as("alice"), target.path), { posterUrl: HOSTILE[2][1], updatedAt: serverTimestamp() }));
    });
    it("still rejects another unknown key next to a valid posterUrl", () =>
      assertFails(write(validMovie({ posterUrl: GOOD, extra: "x" }))));
    it("still rejects an unknown key without posterUrl", () => assertFails(write(validMovie({ extra: "x" }))));

    it("denies a non-member or an unauthenticated write of a valid poster", async () => {
      await assertFails(write(validMovie({ posterUrl: GOOD }), as("bob")));
      await assertFails(write(validMovie({ posterUrl: GOOD }), env.unauthenticatedContext().firestore()));
    });
  });
}

describe("poster rules: a book list copy is still denied a movie poster", () => {
  let env;
  before(async () => {
    env = await createTestEnv();
  });
  after(async () => {
    await env.cleanup();
  });
  it("keeps the list kind check", async () => {
    await env.clearFirestore();
    await seed(env, {
      "lists/l2": { name: "Club", createdAt: PAST, kind: "books" },
      "lists/l2/members/alice": validMember("alice", { joinedAt: PAST }),
    });
    const db = env.authenticatedContext("alice").firestore();
    await assertFails(setDoc(doc(db, "lists/l2/movies/m1"), validMovie({ posterUrl: GOOD })));
  });
});

// Non-vacuity: relaxed in-memory copies of the real rules (host/path check removed, or length limit
// removed) accept the hostile cases, so the deny assertions above fail if the poster rule is weakened.
const MATCHES_CLAUSE = /data\.posterUrl\.matches\('[^']*'\)/;
const SIZE_CLAUSE = "data.posterUrl.size() <= 300";

function relaxedRules(clause, replacement) {
  const rules = readFileSync(RULES_PATH, "utf8");
  const found = typeof clause === "string" ? rules.includes(clause) : clause.test(rules);
  assert.ok(found, `firestore.rules has no ${clause}`);
  return rules.replace(clause, replacement);
}

const RELAXATIONS = [
  { name: "host check removed", rules: () => relaxedRules(MATCHES_CLAUSE, "true"), cases: HOSTILE },
  { name: "length limit removed", rules: () => relaxedRules(SIZE_CLAUSE, "true"), cases: [["301 characters", padded(301)]] },
];

for (const relaxation of RELAXATIONS) {
  describe(`poster rules: non-vacuity, ${relaxation.name}`, () => {
    let relaxed;
    before(async () => {
      relaxed = await initializeTestEnvironment({
        projectId: RELAXED_PROJECT_ID,
        firestore: { rules: relaxation.rules() },
      });
    });
    after(async () => {
      if (relaxed) await relaxed.cleanup();
    });

    for (const target of TARGETS) {
      for (const [name, url] of relaxation.cases) {
        it(`accepts ${name} on a ${target.name} once relaxed`, async () => {
          await relaxed.clearFirestore();
          await seedAll(relaxed);
          const db = relaxed.authenticatedContext("alice").firestore();
          await assertSucceeds(setDoc(doc(db, target.path), validMovie({ posterUrl: url })));
        });
      }
    }
  });
}
