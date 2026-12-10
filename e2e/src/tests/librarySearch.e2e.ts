import { clockworkTeapot, velvetLighthouse } from "../data/books.ts";
import { bookEdit } from "../pages/bookEdit.page.ts";
import { bookList } from "../pages/bookList.page.ts";

describe("library search", () => {
  it("finds a book by part of its title in any letter case, then restores the list on close", async () => {
    await bookList.assertEmptyState();
    await bookList.tapAdd();
    await bookEdit.fillAndSave(clockworkTeapot);
    await bookList.assertBookShown(clockworkTeapot.title);
    await bookList.tapAdd();
    await bookEdit.fillAndSave(velvetLighthouse);
    await bookList.assertBookShown(velvetLighthouse.title);

    // ASCII queries: accent folding is covered by the JVM tests.
    await bookList.openSearch();
    await bookList.search("LIGHTHOUSE");
    await bookList.assertBookShown(velvetLighthouse.title);
    await bookList.assertBookAbsent(clockworkTeapot.title);
    await bookList.assertCountLine("1 of 2 books matching the search");

    await bookList.search("zzz");
    await bookList.assertNoMatches();
    await bookList.assertBookAbsent(velvetLighthouse.title);

    await bookList.closeSearch();
    await bookList.assertBookShown(clockworkTeapot.title);
    await bookList.assertBookShown(velvetLighthouse.title);
    await bookList.assertCountLine("2 books");
  });
});
