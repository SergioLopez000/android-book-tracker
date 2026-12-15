# Delta for E2E Testing

Issue #18 (S6: "English copy, TalkBack labels, stable test tags mirrored in e2e (repo convention)"). Existing requirements are copied whole with their changes.

## MODIFIED Requirements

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
- THEN `book_list_stats_button` is exposed on the list, and `book_stats`, `book_stats_row_<year>`, `book_stats_bar_<year>`, `book_stats_count_<year>` and `book_stats_back_button` on the statistics, as resource ids

#### Scenario: Statistics tags mirrored
- GIVEN `e2e/src/pages/tags.ts`
- WHEN its unit tests run
- THEN each `book_stats_*`, `movie_stats_*`, `book_list_stats_button` and `movie_list_stats_button` tag equals the Kotlin value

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

## ADDED Requirements

### Requirement: Statistics Flow
The suite MUST include tests, each covering one behavior and finishing within the 60 s test timeout, that cover: the empty Book statistics message reached from the statistics icon, with Back returning to the book library; one book added by manual entry (finished today) shown in the Book statistics as the row "<current year>: 1 book" and Back returning to the list; one movie added by manual entry (watched today) shown in the Movie statistics as "<current year>: 1 movie"; and that the movie does not appear in the Book statistics. The current year MUST be computed when the test runs. Selectors MUST stay inside the Page Objects.

#### Scenario: Empty statistics
- GIVEN a freshly reset app signed in as the synthetic user with no books
- WHEN the test taps the statistics icon on the book library
- THEN it sees "No books to count yet. Add one to see your statistics." and Back shows the book empty state

#### Scenario: Book counted
- GIVEN a freshly reset app
- WHEN the test adds one book and opens the Book statistics
- THEN it sees the row for the current year described "<current year>: 1 book"

#### Scenario: Movie counted apart
- GIVEN a freshly reset app
- WHEN the test adds one movie, opens the Movie statistics, goes Back, selects "Books" and opens the Book statistics
- THEN the Movie statistics show "<current year>: 1 movie" and the Book statistics show the empty message

#### Scenario: Selectors encapsulated in the flow
- GIVEN the statistics flow test file
- WHEN the structure test scans it
- THEN it contains no selector marker
