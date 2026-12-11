# Delta for E2E Testing

Issue #11 (S7: "English copy, TalkBack labels, stable test tags mirrored in e2e (repo convention)"; AC: "All UI copy is in English, with TalkBack labels and stable test tags mirrored in e2e.").

## MODIFIED Requirements

### Requirement: Test Tag Naming

Interactive and asserted elements of the book list screen, the book edit screen, the movie list screen, the movie edit screen, the bottom navigation bar and their dialogs MUST carry a Compose test tag following `<screen>_<element>[_<id>]`. The rating elements MUST be tagged as a single slider, a readout and a clear action on each edit screen, a badge per list item, and one tag per minimum-rating option on each list screen. The search elements MUST be tagged on the book list screen and on the shared-list detail screen: the magnifier action, the search field, the close action and the no-matches message (`book_list_search_button`, `book_list_search_field`, `book_list_search_close_button`, `book_list_search_empty`; `list_detail_search_button`, `list_detail_search_field`, `list_detail_search_close_button`, `list_detail_search_empty`), and on the movie list screen (`movie_list_search_*`). The bottom bar items MUST be tagged `section_nav_books`, `section_nav_movies` and `section_nav_lists`; the movie list and movie edit tags are those of `movie-library` "Movie Library Tags" and `movie-entry` "Movie Entry Accessibility and Tags". These tags, with the count line tags `book_list_count` and `movie_list_count`, MUST be mirrored in `e2e/src/pages/tags.ts`. The `_<id>` suffix MUST be present only for elements repeated per item, and the id MUST be the book's or movie's String id.
(Previously: only book screens, the delete dialog and the list-detail search were covered.)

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

### Requirement: Page Objects
The suite MUST access screen elements only through Page Objects: one for the book list screen, one for the book edit screen, one for the movie list screen, one for the movie edit screen and one for the bottom navigation bar (each delete dialog belongs to its list Page Object). Test files MUST NOT contain raw selectors; the structure test MUST treat `movie_list_`, `movie_edit_` and `section_nav_` as selector markers.
(Previously: only the book list and book edit Page Objects existed.)

#### Scenario: Selectors encapsulated
- GIVEN the e2e test sources
- WHEN they are searched for selector strings, including `movie_list_`, `movie_edit_` and `section_nav_`
- THEN selectors appear only inside Page Object files

#### Scenario: Both screens covered
- GIVEN the Page Object folder
- WHEN its contents are listed
- THEN a list Page Object and an edit Page Object exist

#### Scenario: Movie and navigation Page Objects exist
- GIVEN the Page Object folder
- WHEN its contents are listed
- THEN `movieList.page.ts`, `movieEdit.page.ts` and `sectionNav.page.ts` exist

### Requirement: Test-Only In-Memory Wiring

The e2e build type (built with `assembleE2e`) MUST replace authentication, book storage and movie storage (personal and per list) with in-memory implementations through test-only wiring, so no Firebase network call is made. Clearing the in-memory cache MUST empty both books and movies. The debug and release build types MUST NOT contain this wiring, and the wiring MUST start the app in a signed-in state as a synthetic user.
(Previously: movie storage did not exist.)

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

## ADDED Requirements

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
