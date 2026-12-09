# Delta for E2E Testing

## MODIFIED Requirements

### Requirement: Test Tag Naming

Interactive and asserted elements of the book list screen, the book edit screen and the delete confirmation dialog MUST carry a Compose test tag following `<screen>_<element>[_<id>]`. The rating elements MUST be tagged as a single slider, a readout and a clear action on the edit screen, a badge per list item, and one tag per minimum-rating option on the list screen. The `_<id>` suffix MUST be present only for elements repeated per item, and the id MUST be the book's String id.
(Previously: tagged ten half-star `StarRating` targets with a rating-value suffix.)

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

### Requirement: Happy-Path Flow

The suite MUST include one happy-path test that, starting signed in through the in-memory wiring, adds a book by manual entry with a rating set on the slider, sees it in the list with the badge description "Rating N of 10", edits it and clears the rating, sees "Not rated", deletes it through the confirmation dialog and ends on the empty state.
(Previously: set half-star ratings and asserted "Rating x.x out of 5".)

#### Scenario: Full flow passes
- GIVEN a freshly reset app, signed in as the synthetic user, with an empty library
- WHEN the test adds a book rated 7, edits it clearing the rating, then confirms deletion
- THEN the list showed "Rating 7 of 10" after the add, "Not rated" after the edit, and the empty state after the deletion

#### Scenario: Cancel keeps the book
- GIVEN the delete dialog is open for a book
- WHEN the cancel action is used
- THEN the book remains in the list
