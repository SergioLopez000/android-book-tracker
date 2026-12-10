# Delta for E2E Testing

Issue #17 (S6: "English copy, TalkBack labels for the search icon and field, and stable test tags mirrored in `e2e/src/pages/tags.ts`").

## MODIFIED Requirements

### Requirement: Test Tag Naming

Interactive and asserted elements of the book list screen, the book edit screen and the delete confirmation dialog MUST carry a Compose test tag following `<screen>_<element>[_<id>]`. The rating elements MUST be tagged as a single slider, a readout and a clear action on the edit screen, a badge per list item, and one tag per minimum-rating option on the list screen. The search elements MUST be tagged on the book list screen and on the shared-list detail screen: the magnifier action, the search field, the close action and the no-matches message (`book_list_search_button`, `book_list_search_field`, `book_list_search_close_button`, `book_list_search_empty`; `list_detail_search_button`, `list_detail_search_field`, `list_detail_search_close_button`, `list_detail_search_empty`), and these tags, with the count line tag `book_list_count`, MUST be mirrored in `e2e/src/pages/tags.ts`. The `_<id>` suffix MUST be present only for elements repeated per item, and the id MUST be the book's String id.
(Previously: no search elements existed; the list-detail tags were not mirrored in the e2e suite.)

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

## ADDED Requirements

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
