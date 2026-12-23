# Delta for E2E Testing

Issue #13 (S2, S11: the counter "123 / 5000" below the field; S13: the tags `*_review_field` stay and "comment" becomes "review" in the specs; repo convention: stable test tags mirrored in e2e, selectors only in Page Objects).

## ADDED Requirements

### Requirement: Review Box Tags and Flow

The review tags of `book-entry` "Review Field" and "Validate Review Length" and of `movie-entry` "Movie Review Field" and "Validate Movie Review Length" (`book_edit_review_counter`, `book_edit_error_review`, `movie_edit_review_counter`, `movie_edit_error_review`) MUST be mirrored in `e2e/src/pages/tags.ts` and checked against the Kotlin values by its unit tests; `book_edit_review_field` and `movie_edit_review_field` MUST keep their values. The counter MUST be read through the edit Page Objects (`bookEdit.page.ts`, `movieEdit.page.ts`). The suite MUST include tests, each covering one behavior, starting from a freshly reset app signed in through the in-memory wiring and finishing within the 60 s test timeout, that cover: on the add book form the counter reads "0 / 5000", typing a review updates it to that review's length and saving shows the review in the Read row; and the same counter on the add movie form. Data MUST be synthetic.

#### Scenario: Review tags mirrored
- GIVEN `e2e/src/pages/tags.ts`
- WHEN its unit tests run
- THEN each `*_review_counter` and `*_error_review` tag equals the Kotlin value and each `*_review_field` tag is unchanged

#### Scenario: Book counter
- GIVEN a freshly reset app on the add book form
- WHEN the test reads the counter, types "Quiet and precise." and saves
- THEN the counter read "0 / 5000" and then "18 / 5000", and the Read row shows "Quiet and precise."

#### Scenario: Movie counter
- GIVEN a freshly reset app on the add movie form
- WHEN the test types "Quiet and precise."
- THEN the counter reads "18 / 5000"

## MODIFIED Requirements

### Requirement: Want-to-Read Flow

The suite MUST include tests, each covering one behavior, starting from a freshly reset app signed in through the in-memory wiring and finishing within the 60 s test timeout, that cover: adding a book from the Want to read tab and seeing it there and not in the Read tab; adding a second book and seeing it listed after the first one (oldest added first, a queue); marking it as read, seeing today's date (computed when the test runs) prefilled, saving with a rating and seeing it in the Read tab with that rating; moving a read book back to Want to read and, on marking it as read again, seeing "Not rated"; adding a movie to Want to watch and marking it as watched; and that the Book statistics do not count want-to-read books. Data MUST be synthetic.
(Previously: the scenario "Back to the wishlist clears the rating" said "an empty comment".)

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
- THEN the form shows "Not rated" and an empty review

#### Scenario: Movie marked as watched
- GIVEN a freshly reset app
- WHEN the test adds a movie on the Want to watch tab, taps "Mark as watched" and saves
- THEN the Watched tab shows the movie with "Watched <today>"

#### Scenario: Statistics ignore the wishlist
- GIVEN a freshly reset app with one want-to-read book
- WHEN the test opens the Book statistics
- THEN it sees "No books to count yet. Add one to see your statistics."
