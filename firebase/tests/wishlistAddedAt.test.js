const { describe, it, before, after, beforeEach } = require("node:test");
const { assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { doc, setDoc, updateDoc, serverTimestamp, deleteField } = require("firebase/firestore");
const {
  createTestEnv, validBook, validMovie, validWishlistBook, validWishlistMovie, validMember, seed, Timestamp,
} = require("./helpers");

// Spec FSR "Entry Status Validation" (date-added scenarios) and "List Copies Are Finished"; CBS "Stored
// Date Added"; design D6, D9. A wishlist entry requires `addedAt`: on create the server time of the write;
// on update either the stored value (unchanged) or the server time of the update (re-stamp). A finished
// entry or a list copy never carries `addedAt`. Also pins the status transitions on update (review
// advisory R3-001): update rules see the merged document, so a partial status change is denied.
describe("wishlist date added rules", () => {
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

  const as = (uid) => env.authenticatedContext(uid).firestore();
  const bookRef = () => doc(as("alice"), "users/alice/books/b1");
  const movieRef = () => doc(as("alice"), "users/alice/movies/m1");
  const HOUR_MS = 60 * 60 * 1000;
  // Whole milliseconds, so the stored value compares equal after the round trip.
  const STORED = Timestamp.fromMillis(1_700_000_000_000);
  const OLD = new Date(0);

  const clientAddedAt = () => [
    ["a client time one hour ago", Timestamp.fromMillis(Date.now() - HOUR_MS)],
    ["a client time one hour ahead", Timestamp.fromMillis(Date.now() + HOUR_MS)],
    ["the string 2026-03-01", "2026-03-01"],
    ["the number 1", 1],
    ["null", null],
    ["no addedAt", undefined],
  ];

  describe("create", () => {
    it("allows a wishlist book with addedAt at server time", async () => {
      await assertSucceeds(setDoc(bookRef(), validWishlistBook()));
    });
    it("allows a wishlist movie with addedAt at server time", async () => {
      await assertSucceeds(setDoc(movieRef(), validWishlistMovie()));
    });
    for (const [label, addedAt] of clientAddedAt()) {
      it(`denies a wishlist book with ${label}`, async () => {
        await assertFails(setDoc(bookRef(), validWishlistBook({ addedAt })));
      });
      it(`denies a wishlist movie with ${label}`, async () => {
        await assertFails(setDoc(movieRef(), validWishlistMovie({ addedAt })));
      });
    }
    it("denies a finished book carrying addedAt", async () => {
      await assertFails(setDoc(bookRef(), validBook({ addedAt: serverTimestamp() })));
    });
    it("denies a finished movie carrying addedAt", async () => {
      await assertFails(setDoc(movieRef(), validMovie({ addedAt: serverTimestamp() })));
    });
    it("denies a finished book with status finished carrying addedAt", async () => {
      await assertFails(setDoc(bookRef(), validBook({ status: "finished", addedAt: serverTimestamp() })));
    });
  });

  describe("update of a stored wishlist entry", () => {
    beforeEach(async () => {
      await seed(env, {
        "users/alice/books/b1": validWishlistBook({ addedAt: STORED, updatedAt: OLD }),
        "users/alice/movies/m1": validWishlistMovie({ addedAt: STORED, updatedAt: OLD }),
      });
    });

    it("allows keeping the stored addedAt", async () => {
      await assertSucceeds(setDoc(movieRef(), validWishlistMovie({ year: 2023, addedAt: STORED })));
    });
    it("allows re-stamping addedAt with the server time", async () => {
      await assertSucceeds(setDoc(bookRef(), validWishlistBook({ title: "Dune Messiah" })));
    });
    it("denies another client addedAt", async () => {
      await assertFails(setDoc(bookRef(), validWishlistBook({ addedAt: Timestamp.fromMillis(1_600_000_000_000) })));
    });
    it("denies dropping addedAt", async () => {
      await assertFails(setDoc(bookRef(), validWishlistBook({ addedAt: undefined })));
    });
    it("allows marking the book as finished (full rewrite without addedAt)", async () => {
      await assertSucceeds(setDoc(bookRef(), validBook()));
    });
    it("allows marking the movie as finished with status finished", async () => {
      await assertSucceeds(setDoc(movieRef(), validMovie({ status: "finished" })));
    });
    it("denies a partial update to finished that keeps addedAt", async () => {
      await assertFails(updateDoc(bookRef(), {
        status: "finished", review: "", dateFinishedEpochDay: 19800, updatedAt: serverTimestamp(),
      }));
    });
    it("denies a partial update adding a watch date while still on the wishlist", async () => {
      await assertFails(updateDoc(movieRef(), { dateWatchedEpochDay: 19800, updatedAt: serverTimestamp() }));
    });
  });

  describe("update of a wishlist entry stored without addedAt (slice 1a)", () => {
    beforeEach(async () => {
      await seed(env, {
        "users/alice/books/b1": validWishlistBook({ addedAt: undefined, updatedAt: OLD }),
        "users/alice/movies/m1": validWishlistMovie({ addedAt: undefined, updatedAt: OLD }),
      });
    });
    it("allows stamping a book with the server time", async () => {
      await assertSucceeds(setDoc(bookRef(), validWishlistBook({ title: "Dune Messiah" })));
    });
    it("allows stamping a movie with the server time", async () => {
      await assertSucceeds(setDoc(movieRef(), validWishlistMovie({ year: 2023 })));
    });
    it("denies keeping addedAt absent", async () => {
      await assertFails(setDoc(bookRef(), validWishlistBook({ addedAt: undefined })));
    });
    it("denies a client addedAt", async () => {
      await assertFails(setDoc(bookRef(), validWishlistBook({ addedAt: STORED })));
    });
    it("denies a partial title update that leaves addedAt absent", async () => {
      await assertFails(updateDoc(bookRef(), { title: "X", updatedAt: serverTimestamp() }));
    });
  });

  describe("partial updates of a stored wishlist entry", () => {
    beforeEach(async () => {
      await seed(env, {
        "users/alice/books/b1": validWishlistBook({ addedAt: STORED, updatedAt: OLD }),
        "users/alice/movies/m1": validWishlistMovie({ addedAt: STORED, updatedAt: OLD }),
      });
    });
    it("allows a title-only update (stored addedAt kept)", async () => {
      await assertSucceeds(updateDoc(bookRef(), { title: "X", updatedAt: serverTimestamp() }));
    });
    it("denies deleting addedAt", async () => {
      await assertFails(updateDoc(bookRef(), { addedAt: deleteField(), updatedAt: serverTimestamp() }));
    });
    it("denies a movie update with another client addedAt", async () => {
      await assertFails(setDoc(movieRef(), validWishlistMovie({ addedAt: Timestamp.fromMillis(1_600_000_000_000) })));
    });
    it("allows re-stamping a movie with the server time", async () => {
      await assertSucceeds(setDoc(movieRef(), validWishlistMovie()));
    });
  });

  describe("back to the wishlist", () => {
    beforeEach(async () => {
      await seed(env, {
        "users/alice/books/b1": validBook({ updatedAt: OLD }),
        "users/alice/movies/m1": validMovie({ updatedAt: OLD }),
      });
    });

    it("allows rewriting a finished book as wishlist with addedAt at server time", async () => {
      await assertSucceeds(setDoc(bookRef(), validWishlistBook()));
    });
    it("allows rewriting a finished movie as wishlist with addedAt at server time", async () => {
      await assertSucceeds(setDoc(movieRef(), validWishlistMovie()));
    });
    it("denies the rewrite with a client addedAt", async () => {
      await assertFails(setDoc(bookRef(), validWishlistBook({ addedAt: STORED })));
    });
    it("denies a partial update that only sets status wishlist and keeps the date and review", async () => {
      await assertFails(updateDoc(bookRef(), {
        status: "wishlist", addedAt: serverTimestamp(), updatedAt: serverTimestamp(),
      }));
    });
  });

  describe("list copies", () => {
    beforeEach(async () => {
      const past = Timestamp.fromMillis(0);
      await seed(env, {
        "lists/books1": { name: "Club", createdAt: past, kind: "books" },
        "lists/books1/members/alice": validMember("alice", { joinedAt: past }),
        "lists/movies1": { name: "Cine", createdAt: past, kind: "movies" },
        "lists/movies1/members/alice": validMember("alice", { joinedAt: past }),
      });
    });
    const listBook = () => doc(as("alice"), "lists/books1/books/b1");
    const listMovie = () => doc(as("alice"), "lists/movies1/movies/m1");

    it("denies a finished book copy carrying addedAt", async () => {
      await assertFails(setDoc(listBook(), validBook({ addedAt: serverTimestamp() })));
    });
    it("denies a finished movie copy carrying addedAt", async () => {
      await assertFails(setDoc(listMovie(), validMovie({ addedAt: serverTimestamp() })));
    });
    it("denies a wishlist book copy with addedAt", async () => {
      await assertFails(setDoc(listBook(), validWishlistBook()));
    });
    it("denies a wishlist movie copy with addedAt", async () => {
      await assertFails(setDoc(listMovie(), validWishlistMovie()));
    });
  });
});
