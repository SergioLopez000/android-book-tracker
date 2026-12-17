import { paperLantern } from "../data/movies.ts";
import { editedYear, failingQuery, lookupQuery, lookupResults } from "../data/movieLookup.ts";
import { movieEdit } from "../pages/movieEdit.page.ts";
import { movieList } from "../pages/movieList.page.ts";
import { sectionNav } from "../pages/sectionNav.page.ts";

// The e2e build answers the title lookup with an offline fake (data/movieLookup.ts): it never reaches
// the network. One behavior per test, each from the app data reset (60 s mocha timeout).
const [chosen, other] = lookupResults;

describe("movie title lookup", () => {
  it("prefills title, year and poster from a result and saves them", async () => {
    await sectionNav.select("movies");
    await movieList.assertEmptyState();
    await movieList.tapAdd();

    await movieEdit.searchTitle(lookupQuery);
    await movieEdit.assertSearchResult(0, `${chosen.title} (${chosen.year})`);
    await movieEdit.assertSearchResult(1, `${other.title} (${other.year})`);
    await movieEdit.chooseSearchResult(0);

    await movieEdit.assertTitle(chosen.title);
    await movieEdit.assertYear(chosen.year);
    await movieEdit.assertPosterShown(chosen.title);
    // The prefilled fields stay editable.
    await movieEdit.typeYear(editedYear);
    await movieEdit.save();

    await movieList.assertMovieShown(chosen.title);
    // The lookup never brings a director: the row line holds the year alone.
    await movieList.assertMovieLine(chosen.title, String(editedYear));
    await movieList.assertMoviePoster(chosen.title);
  });

  it("reopens a looked-up movie with its stored poster and removes it", async () => {
    await sectionNav.select("movies");
    await movieList.assertEmptyState();
    await movieList.tapAdd();
    await movieEdit.searchTitle(lookupQuery);
    await movieEdit.chooseSearchResult(0);
    await movieEdit.save();

    await movieList.openMovie(chosen.title);
    await movieEdit.assertPosterShown(chosen.title);
    await movieEdit.removePoster();
    await movieEdit.save();

    // Saved without a poster: reopening shows no preview.
    await movieList.openMovie(chosen.title);
    await movieEdit.assertTitle(chosen.title);
    await movieEdit.assertNoPoster();
  });

  it("reports the lookup as unavailable and still saves a movie entered manually", async () => {
    await sectionNav.select("movies");
    await movieList.assertEmptyState();
    await movieList.tapAdd();

    await movieEdit.searchTitle(failingQuery);
    await movieEdit.assertSearchStatus("Search unavailable. You can still enter the details manually.");
    await movieEdit.assertNoPoster();

    await movieEdit.fillAndSave(paperLantern);
    await movieList.assertMovieShown(paperLantern.title);
    await movieList.assertMovieLine(paperLantern.title, "C. Fictional · 2021");
  });
});
