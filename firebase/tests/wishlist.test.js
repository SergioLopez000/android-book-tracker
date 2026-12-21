const { describe, it, before, after, beforeEach } = require("node:test");
const { assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { doc, setDoc, updateDoc } = require("firebase/firestore");
const {
  createTestEnv, validBook, validMovie, validWishlistBook, validWishlistMovie, validMember, seed, Timestamp,
} = require("./helpers");

// Spec FSR "Entry Status Validation", "Data Validation and Size Limits", "Movie Data Validation" and
// "List Copies Are Finished"; SBL "Only Finished Entries in Lists". A wishlist entry carries
// `status: "wishlist"` and no date, rating or review; a finished entry is today's shape, with or without
// `status: "finished"`. List copies are always finished.
describe("wishlist status rules", () => {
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
  const bookPath = (uid, id = "b1") => `users/${uid}/books/${id}`;
  const moviePath = (uid, id = "m1") => `users/${uid}/movies/${id}`;
  const writeBook = (data, uid = "alice") => setDoc(doc(as(uid), bookPath("alice")), data);
  const writeMovie = (data, uid = "alice") => setDoc(doc(as(uid), moviePath("alice")), data);

  const BAD_STATUSES = ["reading", "WISHLIST", "", null, 1];

  describe("personal books", () => {
    it("allows a wishlist book", async () => {
      await assertSucceeds(writeBook(validWishlistBook()));
    });
    it("denies a wishlist book with a finish date", async () => {
      await assertFails(writeBook(validWishlistBook({ dateFinishedEpochDay: 19800 })));
    });
    it("denies a wishlist book with a rating", async () => {
      await assertFails(writeBook(validWishlistBook({ rating: 7 })));
    });
    it("denies a wishlist book with a review", async () => {
      await assertFails(writeBook(validWishlistBook({ review: "Great" })));
    });
    it("denies a wishlist book with an empty review", async () => {
      await assertFails(writeBook(validWishlistBook({ review: "" })));
    });
    for (const status of BAD_STATUSES) {
      it(`denies status ${JSON.stringify(status)} on the wishlist shape`, async () => {
        await assertFails(writeBook(validWishlistBook({ status })));
      });
      it(`denies status ${JSON.stringify(status)} on the finished shape`, async () => {
        await assertFails(writeBook(validBook({ status })));
      });
    }
    it("allows a finished book with status finished", async () => {
      await assertSucceeds(writeBook(validBook({ status: "finished" })));
    });
    it("denies a finished book without a date", async () => {
      await assertFails(writeBook(validBook({ dateFinishedEpochDay: undefined })));
    });
    it("denies a finished book with status finished and without a date", async () => {
      await assertFails(writeBook(validBook({ status: "finished", dateFinishedEpochDay: undefined })));
    });
    it("allows updating a legacy book without status", async () => {
      await seed(env, { [bookPath("alice")]: validBook({ updatedAt: new Date(0) }) });
      await assertSucceeds(updateDoc(doc(as("alice"), bookPath("alice")), validBook({ title: "Children of Dune" })));
    });
    it("denies a wishlist book with a 301-character title", async () => {
      await assertFails(writeBook(validWishlistBook({ title: "x".repeat(301) })));
    });
    it("denies another user writing the owner's wishlist book", async () => {
      await assertFails(writeBook(validWishlistBook(), "bob"));
    });
    it("denies a wishlist book without coverUrl", async () => {
      await assertFails(writeBook(validWishlistBook({ coverUrl: undefined })));
    });
    it("denies a full finished book sent with status wishlist", async () => {
      await assertFails(writeBook(validBook({ status: "wishlist" })));
    });
  });

  describe("personal movies", () => {
    it("allows a wishlist movie", async () => {
      await assertSucceeds(writeMovie(validWishlistMovie()));
    });
    it("allows a wishlist movie with a year and a poster", async () => {
      await assertSucceeds(writeMovie(validWishlistMovie({
        year: 2023, posterUrl: "https://image.tmdb.org/t/p/w342/abc.jpg",
      })));
    });
    it("denies a wishlist movie with a watch date", async () => {
      await assertFails(writeMovie(validWishlistMovie({ dateWatchedEpochDay: 19800 })));
    });
    it("denies a wishlist movie with a rating", async () => {
      await assertFails(writeMovie(validWishlistMovie({ rating: 7 })));
    });
    it("denies a wishlist movie with a review", async () => {
      await assertFails(writeMovie(validWishlistMovie({ review: "Great" })));
    });
    it("denies a wishlist movie with an empty review", async () => {
      await assertFails(writeMovie(validWishlistMovie({ review: "" })));
    });
    for (const status of BAD_STATUSES) {
      it(`denies status ${JSON.stringify(status)} on the wishlist shape`, async () => {
        await assertFails(writeMovie(validWishlistMovie({ status })));
      });
      it(`denies status ${JSON.stringify(status)} on the finished shape`, async () => {
        await assertFails(writeMovie(validMovie({ status })));
      });
    }
    it("allows a finished movie with status finished", async () => {
      await assertSucceeds(writeMovie(validMovie({ status: "finished" })));
    });
    it("denies a finished movie without a date", async () => {
      await assertFails(writeMovie(validMovie({ dateWatchedEpochDay: undefined })));
    });
    it("denies a finished movie with status finished and without a date", async () => {
      await assertFails(writeMovie(validMovie({ status: "finished", dateWatchedEpochDay: undefined })));
    });
    it("allows updating a legacy movie without status", async () => {
      await seed(env, { [moviePath("alice")]: validMovie({ updatedAt: new Date(0) }) });
      await assertSucceeds(updateDoc(doc(as("alice"), moviePath("alice")), validMovie({ title: "Aftersun" })));
    });
    it("denies a wishlist movie with a 301-character title", async () => {
      await assertFails(writeMovie(validWishlistMovie({ title: "x".repeat(301) })));
    });
    it("denies a wishlist movie with a hostile poster URL", async () => {
      await assertFails(writeMovie(validWishlistMovie({ posterUrl: "https://image.tmdb.org@evil.example/t/p/x.jpg" })));
    });
    for (const year of [1887, new Date().getUTCFullYear() + 2, null, "2023", 2023.5]) {
      it(`denies a wishlist movie with year ${JSON.stringify(year)}`, async () => {
        await assertFails(writeMovie(validWishlistMovie({ year })));
      });
    }
    for (const posterUrl of [null, "", "http://image.tmdb.org/t/p/x.jpg", "https://image.tmdb.org/t/p/x.jpg?a=1"]) {
      it(`denies a wishlist movie with posterUrl ${JSON.stringify(posterUrl)}`, async () => {
        await assertFails(writeMovie(validWishlistMovie({ posterUrl })));
      });
    }
    it("denies a full finished movie sent with status wishlist", async () => {
      await assertFails(writeMovie(validMovie({ status: "wishlist" })));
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
    const listBook = (data) => setDoc(doc(as("alice"), "lists/books1/books/b1"), data);
    const listMovie = (data) => setDoc(doc(as("alice"), "lists/movies1/movies/m1"), data);

    it("denies a wishlist book in a book list", async () => {
      await assertFails(listBook(validWishlistBook()));
    });
    it("denies a wishlist movie in a movie list", async () => {
      await assertFails(listMovie(validWishlistMovie()));
    });
    it("allows a finished book copy without status", async () => {
      await assertSucceeds(listBook(validBook()));
    });
    it("allows a finished book copy with status finished", async () => {
      await assertSucceeds(listBook(validBook({ status: "finished" })));
    });
    it("allows a finished movie copy without status", async () => {
      await assertSucceeds(listMovie(validMovie()));
    });
    it("allows a finished movie copy with status finished", async () => {
      await assertSucceeds(listMovie(validMovie({ status: "finished" })));
    });
    for (const status of ["reading", null, "wishlist"]) {
      it(`denies a finished book copy with status ${JSON.stringify(status)}`, async () => {
        await assertFails(listBook(validBook({ status })));
      });
      it(`denies a finished movie copy with status ${JSON.stringify(status)}`, async () => {
        await assertFails(listMovie(validMovie({ status })));
      });
    }
  });
});
