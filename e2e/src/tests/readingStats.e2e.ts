import { clockworkTeapot } from "../data/books.ts";
import { paperLantern } from "../data/movies.ts";
import { bookEdit } from "../pages/bookEdit.page.ts";
import { bookList } from "../pages/bookList.page.ts";
import { movieEdit } from "../pages/movieEdit.page.ts";
import { movieList } from "../pages/movieList.page.ts";
import { sectionNav } from "../pages/sectionNav.page.ts";
import { stats } from "../pages/stats.page.ts";

// One behavior per test (each under the 60 s mocha timeout); the app data is reset before each test.
// Entries created here take today's date, so the expected year is computed when the test runs.
describe("reading statistics", () => {
  it("shows the empty message and goes back to the book library", async () => {
    await bookList.assertEmptyState();
    await bookList.openStatistics();
    await stats.assertEmpty("books");
    await stats.back("books");
    await bookList.assertEmptyState();
  });

  it("counts a book finished today and goes back to the list", async () => {
    await bookList.tapAdd();
    await bookEdit.fillAndSave(clockworkTeapot);
    await bookList.assertBookShown(clockworkTeapot.title);

    await bookList.openStatistics();
    await stats.assertRow("books", new Date().getFullYear(), 1);
    await stats.back("books");
    await bookList.assertBookShown(clockworkTeapot.title);
  });

  it("counts a movie watched today in the Movie statistics", async () => {
    await sectionNav.select("movies");
    await movieList.assertEmptyState();
    await movieList.tapAdd();
    await movieEdit.fillAndSave(paperLantern);
    await movieList.assertMovieShown(paperLantern.title);

    await movieList.openStatistics();
    await stats.assertRow("movies", new Date().getFullYear(), 1);
  });

  it("does not count a movie in the Book statistics", async () => {
    await sectionNav.select("movies");
    await movieList.assertEmptyState();
    await movieList.tapAdd();
    await movieEdit.fillAndSave(paperLantern);
    await movieList.assertMovieShown(paperLantern.title);

    await sectionNav.select("books");
    await bookList.openStatistics();
    await stats.assertEmpty("books");
  });
});
