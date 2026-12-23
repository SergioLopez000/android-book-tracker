import { clockworkTeapot, paperLanternBook, quietHarborBook } from "../data/books.ts";
import { paperLantern } from "../data/movies.ts";
import { bookEdit } from "../pages/bookEdit.page.ts";
import { bookList } from "../pages/bookList.page.ts";
import { movieEdit } from "../pages/movieEdit.page.ts";
import { movieList } from "../pages/movieList.page.ts";
import { sectionNav } from "../pages/sectionNav.page.ts";
import { stats } from "../pages/stats.page.ts";
import { deviceToday } from "../support/deviceDate.ts";

// One behavior per test (each under the 60 s mocha timeout); the app data is reset before each test, so every
// test adds what it needs. "Today" is the device's day, read when the test runs, before and after the check: a
// test straddling midnight accepts either day. The in-memory wiring stamps the date added on save (slice 2b.4);
// the order against the real server is covered by the local adapter IT (slice 4b).
describe("want to read", () => {
  it("adds a book to Want to read and keeps it out of Read", async () => {
    await bookList.selectTab("wishlist");
    await bookList.assertEmptyState();
    await bookList.tapAdd();
    await bookEdit.assertStatusSelected("wishlist");
    await bookEdit.fillWishlistAndSave(paperLanternBook);
    await bookList.assertBookShown(paperLanternBook.title);

    await bookList.selectTab("finished");
    await bookList.assertBookAbsent(paperLanternBook.title);
    await bookList.assertEmptyState();
  });

  it("lists a later want-to-read book after the first one although its title sorts first", async () => {
    await bookList.selectTab("wishlist");
    await bookList.tapAdd();
    await bookEdit.fillWishlistAndSave(paperLanternBook);
    await bookList.assertBookShown(paperLanternBook.title);
    await bookList.tapAdd();
    await bookEdit.fillWishlistAndSave(quietHarborBook);
    await bookList.assertBookShown(quietHarborBook.title);

    await expect(await bookList.rowTitles()).toEqual([paperLanternBook.title, quietHarborBook.title]);
  });

  it("marks a want-to-read book as read with today prefilled and a rating", async () => {
    await bookList.selectTab("wishlist");
    await bookList.tapAdd();
    await bookEdit.fillWishlistAndSave(paperLanternBook);

    const before = await deviceToday();
    await bookList.markFinished(paperLanternBook.title);
    await bookEdit.assertStatusSelected("finished");
    const prefilled = await bookEdit.readDate();
    const after = await deviceToday();
    await expect([before, after]).toContain(prefilled);
    await bookEdit.setRating(8);
    await bookEdit.save();

    await bookList.assertBookAbsent(paperLanternBook.title);
    await bookList.selectTab("finished");
    await bookList.assertBookShown(paperLanternBook.title);
    // "Rating 8 of 10".
    await bookList.assertBookRating(paperLanternBook.title, 8);
  });

  it("clears the rating and the comment of a read book moved back to Want to read", async () => {
    await bookList.tapAdd();
    await bookEdit.fillAndSave(clockworkTeapot);
    await bookList.assertBookRating(clockworkTeapot.title, clockworkTeapot.rating);

    await bookList.openBook(clockworkTeapot.title);
    await bookEdit.selectStatus("wishlist");
    await bookEdit.assertStatusWarning();
    await bookEdit.save();
    await bookList.assertBookAbsent(clockworkTeapot.title);

    await bookList.selectTab("wishlist");
    await bookList.markFinished(clockworkTeapot.title);
    // The form shows "Not rated": the 7 did not come back.
    await bookEdit.assertNotRated();
    await bookEdit.save();
    await bookList.selectTab("finished");
    await bookList.assertBookRating(clockworkTeapot.title, null);
    await bookList.assertNoComment(clockworkTeapot.title, clockworkTeapot.review);
  });

  it("adds a movie to Want to watch and marks it as watched today", async () => {
    await sectionNav.select("movies");
    await movieList.selectTab("wishlist");
    await movieList.assertEmptyState();
    await movieList.tapAdd();
    await movieEdit.assertStatusSelected("wishlist");
    await movieEdit.fillWishlistAndSave(paperLantern);
    await movieList.assertMovieShown(paperLantern.title);

    const before = await deviceToday();
    await movieList.markFinished(paperLantern.title);
    await movieEdit.assertStatusSelected("finished");
    await movieEdit.save();
    await movieList.assertMovieAbsent(paperLantern.title);

    await movieList.selectTab("finished");
    const after = await deviceToday();
    await movieList.assertMovieWatchedOn(paperLantern.title, [before, after]);
  });

  it("does not count a want-to-read book in the Book statistics", async () => {
    await bookList.selectTab("wishlist");
    await bookList.tapAdd();
    await bookEdit.fillWishlistAndSave(paperLanternBook);
    await bookList.assertBookShown(paperLanternBook.title);

    await bookList.openStatistics();
    await stats.assertEmpty("books");
  });
});
