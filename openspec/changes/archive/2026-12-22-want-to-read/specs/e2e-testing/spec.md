# Delta for E2E Testing

Issue #19 (S5, S6, S7, S8, S13, S15, S16; repo convention: stable test tags mirrored in e2e, selectors only in Page Objects).

## ADDED Requirements

### Requirement: Want-to-Read Tags and Page Objects

The tags of `book-library` "Book Tab Tags", `movie-library` "Movie Tab Tags", `book-entry` "Book Status Tags" and `movie-entry` "Movie Status Tags" MUST be mirrored in `e2e/src/pages/tags.ts` and checked against the Kotlin values by its unit tests. The tabs and the "Mark as read/watched" actions MUST be reached through the list Page Objects (`bookList.page.ts`, `movieList.page.ts`), and the status control and the book date picker through the edit Page Objects (`bookEdit.page.ts`, `movieEdit.page.ts`). The structure test MUST keep treating `book_list_`, `book_edit_`, `movie_list_` and `movie_edit_` as selector markers, so no test file contains them.

#### Scenario: Tags mirrored
- GIVEN `e2e/src/pages/tags.ts`
- WHEN its unit tests run
- THEN each `*_tab_*`, `*_mark_finished_button_*`, `*_edit_status_*` and `book_edit_date_*` tag equals the Kotlin value

#### Scenario: Selectors encapsulated
- GIVEN the want-to-read flow test file
- WHEN the structure test scans it
- THEN it contains no selector marker

### Requirement: Want-to-Read Flow

The suite MUST include tests, each covering one behavior, starting from a freshly reset app signed in through the in-memory wiring and finishing within the 60 s test timeout, that cover: adding a book from the Want to read tab and seeing it there and not in the Read tab; adding a second book and seeing it listed after the first one (oldest added first, a queue); marking it as read, seeing today's date (computed when the test runs) prefilled, saving with a rating and seeing it in the Read tab with that rating; moving a read book back to Want to read and, on marking it as read again, seeing "Not rated"; adding a movie to Want to watch and marking it as watched; and that the Book statistics do not count want-to-read books. Data MUST be synthetic.

#### Scenario: Add to the wishlist
- GIVEN a freshly reset app
- WHEN the test selects "Want to read", adds "The Paper Lantern" and selects "Read"
- THEN the book was shown on the Want to read tab and is not shown on the Read tab

#### Scenario: Oldest added first
- GIVEN a want-to-read book "The Paper Lantern"
- WHEN the test adds "A Quiet Harbor" to Want to read
- THEN "The Paper Lantern" is the first row and "A Quiet Harbor" the second (the later addition goes last although its title sorts first)

#### Scenario: Mark as read
- GIVEN a want-to-read book
- WHEN the test taps "Mark as read", reads the date finished, sets rating 8 and saves
- THEN the date finished was today's date, and the Read tab shows the book with "Rating 8 of 10"

#### Scenario: Back to the wishlist clears the rating
- GIVEN a read book rated 7
- WHEN the test opens it, selects "Want to read", saves, then taps "Mark as read"
- THEN the form shows "Not rated" and an empty comment

#### Scenario: Movie marked as watched
- GIVEN a freshly reset app
- WHEN the test adds a movie on the Want to watch tab, taps "Mark as watched" and saves
- THEN the Watched tab shows the movie with "Watched <today>"

#### Scenario: Statistics ignore the wishlist
- GIVEN a freshly reset app with one want-to-read book
- WHEN the test opens the Book statistics
- THEN it sees "No books to count yet. Add one to see your statistics."
