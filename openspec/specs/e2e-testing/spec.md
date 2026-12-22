# E2E Testing Specification

## Purpose

End-to-end coverage of the real Android app, driven through Appium on an emulator. Defines test tags, debug-only resource-id exposure, Page Objects, the happy-path flow, data isolation, evidence policy and dependency pinning. CI wiring (job, artifacts, permissions) lives in `ci-pipeline`.

## Requirements

### Requirement: Test Tag Naming

Interactive and asserted elements of the book list screen, the book edit screen, the movie list screen, the movie edit screen, the book and movie statistics screens, the bottom navigation bar and their dialogs MUST carry a Compose test tag following `<screen>_<element>[_<id>]`. The rating elements MUST be tagged as a single slider, a readout and a clear action on each edit screen, a badge per list item, and one tag per minimum-rating option on each list screen. The search elements MUST be tagged on the book list screen and on the shared-list detail screen: the magnifier action, the search field, the close action and the no-matches message (`book_list_search_button`, `book_list_search_field`, `book_list_search_close_button`, `book_list_search_empty`; `list_detail_search_button`, `list_detail_search_field`, `list_detail_search_close_button`, `list_detail_search_empty`), and on the movie list screen (`movie_list_search_*`). The bottom bar items MUST be tagged `section_nav_books`, `section_nav_movies` and `section_nav_lists`; the movie list and movie edit tags are those of `movie-library` "Movie Library Tags" and `movie-entry` "Movie Entry Accessibility and Tags"; the statistics tags and the statistics icons (`book_list_stats_button`, `movie_list_stats_button`) are those of `library-statistics` "Statistics Tags". These tags, with the count line tags `book_list_count` and `movie_list_count`, MUST be mirrored in `e2e/src/pages/tags.ts`. The `_<id>` suffix MUST be present only for elements repeated per item, and the id MUST be the book's or movie's String id (for a statistics row, the four-digit year).

#### Scenario: List screen tagged
- GIVEN the e2e build type showing the book list with one book
- WHEN the semantics tree is inspected
- THEN the list container, the add action, the empty state, each minimum-rating option, the book item and its rating badge each expose a tag matching `<screen>_<element>[_<id>]`

#### Scenario: Edit screen tagged
- GIVEN the e2e build type showing the edit screen
- WHEN the semantics tree is inspected
- THEN every input, the rating slider, the rating readout, the clear action (when shown) and the save action expose a tag matching the pattern, and no half-star target tag exists

#### Scenario: Delete dialog tagged
- GIVEN the delete confirmation dialog is open
- WHEN the semantics tree is inspected
- THEN its confirm and cancel actions expose tags matching the pattern

#### Scenario: Per-item tags are unique
- GIVEN the list shows two books
- WHEN item tags are read
- THEN each repeated element, including each rating badge, has a distinct `_<id>` suffix

#### Scenario: String id in tag
- GIVEN a book with a UUID string id
- WHEN its list item tag is read
- THEN the suffix equals that id

#### Scenario: Search elements tagged
- GIVEN the e2e build type showing the book list, then a shared list's detail
- WHEN the semantics tree is inspected before and after opening the search, and with a query that matches nothing
- THEN the magnifier, the field, the close action and the no-matches message expose `book_list_search_*` on the book list and `list_detail_search_*` on the list detail, as resource ids

#### Scenario: Search tags mirrored
- GIVEN `e2e/src/pages/tags.ts`
- WHEN its unit tests run
- THEN each search tag of both screens and the count line tag equal the Kotlin values

#### Scenario: Movie and navigation elements tagged
- GIVEN the e2e build type signed in
- WHEN the semantics tree is inspected on the movie list with one movie, on the add movie screen and with the movie delete dialog open
- THEN the bottom bar items expose `section_nav_*`, and the movie list, item, rating badge, add action, edit fields, slider, save action and dialog actions expose their `movie_list_*` and `movie_edit_*` tags as resource ids

#### Scenario: Movie and navigation tags mirrored
- GIVEN `e2e/src/pages/tags.ts`
- WHEN its unit tests run
- THEN each `section_nav_*`, `movie_list_*` and `movie_edit_*` tag equals the Kotlin value

#### Scenario: Statistics elements tagged
- GIVEN the e2e build type showing the book list with one book
- WHEN the semantics tree is inspected on the book list and on the Book statistics
- THEN `book_list_stats_button` is exposed on the list, and `book_stats`, `book_stats_row_<year>` (with its content description) and `book_stats_back_button` on the statistics, as resource ids

#### Scenario: Statistics tags mirrored
- GIVEN `e2e/src/pages/tags.ts`
- WHEN its unit tests run
- THEN each `book_stats_*`, `movie_stats_*`, `book_list_stats_button` and `movie_list_stats_button` tag equals the Kotlin value

### Requirement: Debug-Only Resource-Id Exposure
Test tags MUST be exposed as Android resource ids (`testTagsAsResourceId`) only in debug builds, at the activity root and inside the delete dialog content. Release builds MUST NOT reference `testTagsAsResourceId` in source or in compiled bytecode.

#### Scenario: Debug exposes tags as resource ids
- GIVEN a debug APK on a device
- WHEN the UI hierarchy is dumped on the list screen and with the delete dialog open
- THEN every tag from the naming requirement appears as a resource id, including the dialog actions

#### Scenario: Release exposes nothing
- GIVEN a release build
- WHEN its bytecode and sources are searched for `testTagsAsResourceId`
- THEN no reference is found

#### Scenario: Release behavior unchanged
- GIVEN a release build
- WHEN the root modifier is applied
- THEN it leaves the element unchanged

### Requirement: Page Objects

The suite MUST access screen elements only through Page Objects: one for the book list screen, one for the book edit screen, one for the movie list screen, one for the movie edit screen, one for the statistics screens and one for the bottom navigation bar (each delete dialog belongs to its list Page Object; the statistics icons belong to the list Page Objects). Test files MUST NOT contain raw selectors; the structure test MUST treat `movie_list_`, `movie_edit_`, `section_nav_`, `book_stats` and `movie_stats` as selector markers.

#### Scenario: Selectors encapsulated
- GIVEN the e2e test sources
- WHEN they are searched for selector strings, including `movie_list_`, `movie_edit_`, `section_nav_`, `book_stats` and `movie_stats`
- THEN selectors appear only inside Page Object files

#### Scenario: Both screens covered
- GIVEN the Page Object folder
- WHEN its contents are listed
- THEN a list Page Object and an edit Page Object exist

#### Scenario: Movie and navigation Page Objects exist
- GIVEN the Page Object folder
- WHEN its contents are listed
- THEN `movieList.page.ts`, `movieEdit.page.ts` and `sectionNav.page.ts` exist

#### Scenario: Statistics Page Object exists
- GIVEN the Page Object folder
- WHEN its contents are listed
- THEN `stats.page.ts` exists

### Requirement: Happy-Path Flow

The suite MUST include one happy-path test that, starting signed in through the in-memory wiring, adds a book by manual entry with a rating set on the slider, sees it in the list with the badge description "Rating N of 10", edits it and clears the rating, sees "Not rated", deletes it through the confirmation dialog and ends on the empty state.

#### Scenario: Full flow passes
- GIVEN a freshly reset app, signed in as the synthetic user, with an empty library
- WHEN the test adds a book rated 7, edits it clearing the rating, then confirms deletion
- THEN the list showed "Rating 7 of 10" after the add, "Not rated" after the edit, and the empty state after the deletion

#### Scenario: Cancel keeps the book
- GIVEN the delete dialog is open for a book
- WHEN the cancel action is used
- THEN the book remains in the list

### Requirement: Isolation and Offline Execution

The app data MUST be reset before each test, including the in-memory store. The suite MUST NOT require or use network access. The APK under test (the e2e build type APK by default) MUST be overridable through an environment variable.
(Previously: reset referred to app data only.)

#### Scenario: Data reset between tests
- GIVEN a prior test left a book in the library
- WHEN the next test starts
- THEN the library is empty

#### Scenario: No network needed
- GIVEN an emulator without network connectivity
- WHEN the happy path runs
- THEN it passes

#### Scenario: APK override
- GIVEN the APK path environment variable is set
- WHEN the suite starts
- THEN that APK is the one installed

### Requirement: Failure Evidence Policy
A screenshot MUST be attached to the Allure results only when a test fails. Passing tests MUST NOT attach screenshots.

#### Scenario: Failure attaches a screenshot
- GIVEN a test forced to fail
- WHEN results are written
- THEN the failed test has a screenshot attachment

#### Scenario: Pass attaches none
- GIVEN a passing test
- WHEN results are written
- THEN it has no screenshot attachment

### Requirement: Synthetic Data Only
Tests, screenshots, page-source dumps and logs MUST contain only synthetic book data and no real personal data or secrets.

#### Scenario: Fixture data synthetic
- GIVEN the e2e test data and generated evidence
- WHEN they are reviewed
- THEN titles, authors and notes are obviously fictional and no credential or personal identifier appears

### Requirement: Pinned Dependencies and Runtime
The `/e2e` project MUST pin exact versions (no ranges) of Appium 3.9.1, appium-uiautomator2-driver 8.7.3 and WebdriverIO 10.2.0 (including its `@wdio/cli`, `@wdio/appium-service` and `@wdio/allure-reporter` packages). It MUST commit `package-lock.json` and be installed with `npm ci`. The Node version MUST be pinned in `.nvmrc` and satisfy the engines of the pinned packages.

#### Scenario: No version ranges
- GIVEN `e2e/package.json`
- WHEN its dependency versions are read
- THEN each is an exact version with no `^`, `~` or range

#### Scenario: Pinned versions match
- GIVEN `e2e/package.json`
- WHEN Appium, the driver and WebdriverIO are read
- THEN they are 3.9.1, 8.7.3 and 10.2.0

#### Scenario: Reproducible install
- GIVEN a clean checkout with the committed lockfile
- WHEN `npm ci` runs with the Node version from `.nvmrc`
- THEN it exits 0 without modifying the lockfile

#### Scenario: Lockfile drift fails
- GIVEN `package.json` and `package-lock.json` disagree
- WHEN `npm ci` runs
- THEN it exits non-zero

### Requirement: Test-Only In-Memory Wiring

The e2e build type (built with `assembleE2e`) MUST replace authentication, book storage and movie storage (personal and per list) with in-memory implementations through test-only wiring, so no Firebase network call is made. Clearing the in-memory cache MUST empty both books and movies. The debug and release build types MUST NOT contain this wiring, and the wiring MUST start the app in a signed-in state as a synthetic user.

#### Scenario: Offline signed-in start
- GIVEN the e2e build type on an emulator without network
- WHEN the app starts
- THEN the library screen is shown without the sign-in screen

#### Scenario: No Firebase traffic
- GIVEN the e2e build type
- WHEN the happy path and the movie section flow run
- THEN no request to a Firebase or Google endpoint is made

#### Scenario: Release and debug exclude wiring
- GIVEN a release build and a debug build
- WHEN their bytecode and sources are searched for the in-memory wiring
- THEN no reference is found in either

### Requirement: Library Search Flow
The suite MUST include one test that, starting signed in through the in-memory wiring with an empty library, adds two books with synthetic data, opens the search on the book list, types a query that matches only one of them in a different letter case, sees only that book and the count line "1 of 2 books matching the search", types a query that matches nothing and sees "No books match your search.", then closes the search and sees both books again. The queries MUST be ASCII (accent folding is covered by JVM tests). Selectors MUST stay inside the list Page Object.

#### Scenario: Search flow passes
- GIVEN a freshly reset app, signed in as the synthetic user, with two added books "The Clockwork Teapot" and "The Velvet Lighthouse"
- WHEN the test searches "LIGHTHOUSE", then "zzz", then closes the search
- THEN it saw only "The Velvet Lighthouse" with the count line "1 of 2 books matching the search", then the no-matches message, then both books again

#### Scenario: Selectors encapsulated in the flow
- GIVEN the search flow test file
- WHEN the structure test scans it
- THEN it contains no selector marker

### Requirement: Movie Section Flow

The suite MUST include one test that, starting signed in through the in-memory wiring with no books and no movies, selects "Movies" in the bottom bar, sees the movie empty state, adds a movie by manual entry with synthetic data (title, director, year and a rating set on the slider, keeping today's date watched), sees it in the movie list with the badge description "Rating N of 10" and the line "director · year", selects "Books" and sees the book empty state (movies are not books), selects "Movies" again and still sees the movie, then deletes it through the confirmation dialog and ends on the movie empty state. Selectors MUST stay inside the Page Objects.

#### Scenario: Movie flow passes
- GIVEN a freshly reset app signed in as the synthetic user
- WHEN the test adds "The Paper Lantern" by "C. Fictional", year 2021, rated 8, switches to Books and back, then confirms its deletion
- THEN it saw "No movies yet. Add one to get started.", then the movie with "Rating 8 of 10" and "C. Fictional · 2021", then the book empty state, then the movie again, then the movie empty state

#### Scenario: Selectors encapsulated in the flow
- GIVEN the movie flow test file
- WHEN the structure test scans it
- THEN it contains no selector marker

### Requirement: Statistics Flow

The suite MUST include tests, each covering one behavior and finishing within the 60 s test timeout, that cover: the empty Book statistics message reached from the statistics icon, with Back returning to the book library; one book added by manual entry (finished today) shown in the Book statistics as the row "<current year>: 1 book" and Back returning to the list; one movie added by manual entry (watched today) shown in the Movie statistics as "<current year>: 1 movie"; and that the movie does not appear in the Book statistics. The flow runs as four tests. The current year MUST be computed when the test runs. Selectors MUST stay inside the Page Objects.

#### Scenario: Empty statistics
- GIVEN a freshly reset app signed in as the synthetic user with no books
- WHEN the test taps the statistics icon on the book library
- THEN it sees "No books to count yet. Add one to see your statistics." and Back shows the book empty state

#### Scenario: Book counted
- GIVEN a freshly reset app
- WHEN the test adds one book and opens the Book statistics
- THEN it sees the row for the current year described "<current year>: 1 book"

#### Scenario: Movie counted
- GIVEN a freshly reset app
- WHEN the test adds one movie and opens the Movie statistics
- THEN it sees the row for the current year described "<current year>: 1 movie"

#### Scenario: Movie not counted as a book
- GIVEN a freshly reset app
- WHEN the test adds one movie, selects "Books" and opens the Book statistics
- THEN the Book statistics show the empty message

#### Scenario: Selectors encapsulated in the flow
- GIVEN the statistics flow test file
- WHEN the structure test scans it
- THEN it contains no selector marker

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
