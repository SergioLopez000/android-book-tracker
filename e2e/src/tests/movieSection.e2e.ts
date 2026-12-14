import { midnightHarbor, paperLantern, paperLanternRevised } from "../data/movies.ts";
import { bookList } from "../pages/bookList.page.ts";
import { movieEdit } from "../pages/movieEdit.page.ts";
import { movieList } from "../pages/movieList.page.ts";
import { sectionNav } from "../pages/sectionNav.page.ts";

// One behavior per test: each test stays under the 60 s mocha timeout and starts from the
// app data reset, so every test adds the movies it needs.
describe("movie section", () => {
  it("adds a movie manually and keeps books separate", async () => {
    await sectionNav.select("movies");
    await sectionNav.assertSelected("movies");
    await movieList.assertEmptyState();

    await movieList.tapAdd();
    await movieEdit.fillAndSave(paperLantern);
    await movieList.assertMovieShown(paperLantern.title);
    await movieList.assertMovieLine(paperLantern.title, "C. Fictional · 2021");
    await movieList.assertMovieWatched(paperLantern.title);
    // "Rating 8 of 10" after the add.
    await movieList.assertMovieRating(paperLantern.title, paperLantern.rating);

    // Movies are not books: the book library is still empty; the movie is kept when coming back.
    await sectionNav.select("books");
    await sectionNav.assertSelected("books");
    await bookList.assertEmptyState();
    await sectionNav.select("movies");
    await movieList.assertMovieShown(paperLantern.title);
  });

  it("edits a movie", async () => {
    await sectionNav.select("movies");
    await movieList.assertEmptyState();
    await movieList.tapAdd();
    await movieEdit.fillAndSave(paperLantern);

    await movieList.openMovie(paperLantern.title);
    await movieEdit.fillAndSave(paperLanternRevised);
    await movieList.assertMovieShown(paperLanternRevised.title);
    await movieList.assertMovieAbsent(paperLantern.title);
    // The edit cleared the rating: "Not rated".
    await movieList.assertMovieRating(paperLanternRevised.title, paperLanternRevised.rating);
  });

  it("searches movies by title or director", async () => {
    await sectionNav.select("movies");
    await movieList.assertEmptyState();
    await movieList.tapAdd();
    await movieEdit.fillAndSave(paperLantern);
    await movieList.tapAdd();
    await movieEdit.fillAndSave(midnightHarbor);
    await movieList.assertCountLine("2 movies");

    // ASCII query: accent folding is covered by the JVM tests. The search also reads the director.
    await movieList.openSearch();
    await movieList.search("HARBOR");
    await movieList.assertMovieShown(midnightHarbor.title);
    await movieList.assertMovieAbsent(paperLantern.title);
    await movieList.assertCountLine("1 of 2 movies matching the search");
    await movieList.search("zzz");
    await movieList.assertNoMatches();
    await movieList.closeSearch();
    await movieList.assertCountLine("2 movies");
  });

  it("filters movies by minimum rating", async () => {
    await sectionNav.select("movies");
    await movieList.assertEmptyState();
    await movieList.tapAdd();
    await movieEdit.fillAndSave(midnightHarbor);

    // Minimum rating 8+: the harbor movie is rated 6.
    await movieList.selectMinRating("eight_plus");
    await movieList.assertFilterEmpty();
    await movieList.selectMinRating("all");
    await movieList.assertMovieShown(midnightHarbor.title);
  });

  it("deletes a movie ending on the empty state", async () => {
    await sectionNav.select("movies");
    await movieList.assertEmptyState();
    await movieList.tapAdd();
    await movieEdit.fillAndSave(paperLantern);

    await movieList.requestRemove(paperLantern.title);
    await movieList.assertDeleteDialogOpen();
    await movieList.confirmDelete();
    await movieList.assertMovieAbsent(paperLantern.title);
    await movieList.assertEmptyState();

    await sectionNav.select("books");
    await bookList.assertEmptyState();
  });
});
