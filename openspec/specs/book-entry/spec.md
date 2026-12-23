## Capability: book-entry

### Purpose
Add and edit a book's rating, review and details, with a manual entry path always available.

### Requirement: Add Book via Metadata Lookup
The system MUST let the user search for metadata and prefill title/author/cover into an editable form.

#### Scenario: Autofill then save
- GIVEN a metadata search returns a result the user picks
- WHEN the result is applied to the form
- THEN title, author and cover are prefilled AND remain editable
- AND the user can set rating/review and save

### Requirement: Add Book Manually

The system MUST allow saving a new book with only manually entered fields, without any lookup and without network connectivity. The save MUST complete without waiting for server acknowledgement and MUST assign the book a String (UUID) id. A new book MUST start with the status of the library tab the form was opened from: "Read" from the Read tab, with today as the date finished, or "Want to read" from the Want to read tab, without a date, a rating or a comment (S4, S7).

#### Scenario: Manual entry, no network
- GIVEN the device has no network connectivity
- WHEN the user fills title, author, rating and date finished manually and saves
- THEN the book is saved, shown in the library and synced when connectivity returns

#### Scenario: Id assigned
- GIVEN a manual save
- WHEN it completes
- THEN the book has a non-empty String id

#### Scenario: Add from the Want to read tab
- GIVEN the Want to read tab of the book library
- WHEN the user taps "Add book", types title "Kindred" and author "Octavia E. Butler" and saves
- THEN "Kindred" is shown in the Want to read tab and not in the Read tab
- AND the stored book has no date finished, no rating and no comment

#### Scenario: Add from the Read tab
- GIVEN the Read tab of the book library
- WHEN the user taps "Add book"
- THEN the form shows the status "Read" selected and today as the date finished

### Requirement: Edit Existing Book

The system MUST allow updating rating, comment and other details of a book identified by its String id, replacing the stored entry (last write wins on concurrent edits).
(Previously: updated a persisted book by numeric id.)

#### Scenario: Edit rating and comment
- GIVEN an existing book
- WHEN the user changes rating and review text and saves
- THEN the stored entry reflects the new values on next load

#### Scenario: Edit keeps id
- GIVEN an existing book
- WHEN the user saves an edit
- THEN the book keeps the same id and no duplicate entry is created

### Requirement: Allow Duplicate Titles

The system MUST NOT block saving a book sharing title/author with an existing entry, since re-reads are valid; each entry MUST have its own distinct id.
(Previously: entries were persisted independently without an explicit id statement.)

#### Scenario: Same title saved twice
- GIVEN a book titled "Dune" already exists
- WHEN the user adds another entry titled "Dune" with a different date finished
- THEN both entries are persisted independently with distinct ids

### Requirement: Render Book Cover in Edit Form
The system MUST render the book's cover in the edit screen via the shared cover-image component, with the same placeholder/fallback behavior as the list screen when `coverUrl` is null or fails to load.

#### Scenario: Cover shown while editing
- GIVEN a persisted book with a valid `coverUrl`
- WHEN the user opens the edit screen
- THEN the cover image is rendered

#### Scenario: Missing cover in edit form
- GIVEN a persisted book with `coverUrl == null`
- WHEN the user opens the edit screen
- THEN the placeholder/fallback cover is shown instead of blank space

### Requirement: Validate 1–10 Rating
The system MUST accept only an integer rating from 1 to 10 inclusive (S1: "rate from 1 to 10 so that all ratings share one scale"), or no rating. A rating of 0, 11 or any value outside 1..10 MUST be rejected and the book MUST NOT be persisted. A fractional rating MUST NOT be representable by the domain rating type.

#### Scenario: Valid value
- GIVEN the user sets rating 7 with the slider
- WHEN the form is saved
- THEN the book is persisted with rating 7

#### Scenario: Boundary values accepted
- GIVEN a save request with rating 1 or rating 10
- WHEN it is saved
- THEN the save succeeds

#### Scenario: Out-of-range value rejected
- GIVEN a save request with rating 0 or rating 11
- WHEN it is saved
- THEN it is rejected as an invalid rating and the book is not persisted

### Requirement: Optional Rating
The system MUST allow saving a new or edited book without a rating (S8: "que arranque vacia y se pueda guardar vacia"). A missing rating MUST NOT be a validation error. Editing a book and clearing its rating MUST store the book without a rating.

#### Scenario: Save unrated new book
- GIVEN a new book with a title and no rating
- WHEN the user saves
- THEN the book is persisted without a rating and no validation message is shown

#### Scenario: Clear on edit
- GIVEN a stored book rated 7
- WHEN the user clears the rating and saves
- THEN the stored book has no rating on next load

### Requirement: Book Status

Every book MUST have exactly one of two statuses: "Read" (finished) or "Want to read" (wishlist) (S3). The personal add and edit forms MUST show a single-choice "Status" control with the options "Read" and "Want to read", each announcing its selected state. While "Want to read" is selected the form MUST NOT show the date finished, the rating or the comment; the title, the author, the cover and the metadata lookup MUST stay. A save MUST accept only these two statuses: any other status MUST be rejected before anything is stored (S2). A "Want to read" book MUST be saved without a date finished, without a rating and with an empty comment; a save request for a "Want to read" book that carries a date, a rating or a non-blank comment MUST be rejected (a whitespace-only comment is cleared to "", D5) with "Want to read items cannot have a date, rating or comment." and nothing persisted (S4). A "Read" book MUST have a date finished; a request without one MUST be rejected with "Date finished is required." and nothing persisted. Saving a book as "Want to read" MUST record when it was added to Want to read (S15): a new want-to-read book, or a read book moved back, gets the time of that save as set by the server, never a time chosen by the device; editing a want-to-read book MUST keep its date added; saving a book as "Read" MUST remove its date added. The date added is not a form field.

#### Scenario: Wishlist form hides finished fields
- GIVEN the add book form with "Want to read" selected
- WHEN the form is shown
- THEN the title, author and lookup are shown and the date finished, rating slider and comment are not

#### Scenario: Status announced
- GIVEN TalkBack is on and the add book form opened from the Read tab
- WHEN the user moves to the status control
- THEN it announces "Read" as selected and "Want to read" as not selected

#### Scenario: Wishlist request with finished fields rejected
- GIVEN a save request with status "Want to read" and rating 7, or with a date finished, or with the comment "Great"
- WHEN it is saved
- THEN it is rejected and no book is stored

#### Scenario: Read request without a date rejected
- GIVEN a save request with status "Read" and no date finished
- WHEN it is saved
- THEN it is rejected with "Date finished is required." and no book is stored

#### Scenario: Wishlist book saved
- GIVEN a save request with status "Want to read", title "Kindred", no date, no rating and an empty comment
- WHEN it is saved
- THEN the book is stored with the status "Want to read", no date, rating or comment, and a date added set by the server

#### Scenario: Edit keeps the date added
- GIVEN a want-to-read book added on 2026-03-01
- WHEN the user changes its title on 2026-03-10 and saves
- THEN its date added is still 2026-03-01

#### Scenario: Marked as read loses the date added
- GIVEN a want-to-read book with a date added
- WHEN it is saved as "Read"
- THEN it has no date added

### Requirement: Choose Date Finished

The book form MUST show a "Date finished" field while "Read" is selected. It MUST show the date as `yyyy-MM-dd` and MUST NOT be typed into; tapping it, or its "Choose date finished" action, MUST open a date picker preset to the current value. Days after today MUST NOT be selectable. Confirming MUST set the field; dismissing MUST keep the previous date. A new read book MUST start with today; an edited read book MUST show its stored date (S5).

#### Scenario: Pick a past date
- GIVEN the add book form with "Read" selected and today's date
- WHEN the user opens the picker, chooses 2025-02-22 and confirms
- THEN the field shows "2025-02-22" and saving stores that date finished

#### Scenario: Future days disabled
- GIVEN the date finished picker is open
- WHEN the user looks at tomorrow
- THEN tomorrow cannot be selected

#### Scenario: Edit shows the stored date
- GIVEN a read book finished on 2024-11-03
- WHEN the user opens it
- THEN the date finished field shows "2024-11-03"

### Requirement: Mark a Book as Read

Each book in the Want to read tab MUST offer "Mark as read". It MUST open the book's edit form with "Read" selected, today's date prefilled in the date finished (changeable with the picker), and the rating and comment empty and editable (S5). Saving MUST store the book as read with the chosen date, rating and comment under the same id, and the book MUST then be shown in the Read tab and no longer in the Want to read tab. "Cancel" MUST leave the book unchanged in the Want to read tab. Selecting "Read" on a "Want to read" book in its edit form MUST behave the same way.

#### Scenario: Mark as read with today
- GIVEN "Kindred" in the Want to read tab and today is 2026-03-10
- WHEN the user taps "Mark as read"
- THEN the edit form shows "Read" selected, the date finished "2026-03-10", "Not rated" and an empty comment

#### Scenario: Change the date and rate
- GIVEN the form opened by "Mark as read" for "Kindred"
- WHEN the user picks 2026-03-01, sets rating 9, types a comment and saves
- THEN "Kindred" is shown in the Read tab finished on 2026-03-01 with "Rating 9 of 10", with the same id, and is not in the Want to read tab

#### Scenario: Cancel keeps it in the wishlist
- GIVEN the form opened by "Mark as read"
- WHEN the user taps "Cancel"
- THEN "Kindred" is still in the Want to read tab without a date

### Requirement: Move a Book Back to Want to Read

Selecting "Want to read" on a read book MUST hide the date finished, the rating and the comment and MUST show the warning "Saving as want to read removes the date finished, the rating and the comment." Saving MUST store the book as "Want to read" under the same id with no date finished, no rating and no comment (S6), and the book MUST then be shown in the Want to read tab. Until the user saves, selecting "Read" again MUST show the previous date, rating and comment unchanged; "Cancel" MUST keep the book as it was.

#### Scenario: Back to the wishlist
- GIVEN a read book "Dune" finished on 2025-01-10, rated 8, with a comment
- WHEN the user opens it, selects "Want to read" and saves
- THEN "Dune" is shown last in the Want to read tab (end of the queue) with the time of that save as its date added, and marking it as read again shows "Not rated", an empty comment and today's date

#### Scenario: Warning shown
- GIVEN a read book with a rating
- WHEN the user selects "Want to read"
- THEN the warning "Saving as want to read removes the date finished, the rating and the comment." is shown

#### Scenario: Toggle back before saving
- GIVEN the user selected "Want to read" on "Dune" (rated 8) without saving
- WHEN the user selects "Read" again
- THEN the date finished, "Rating 8 of 10" and the comment are shown as before

### Requirement: Book Status Tags

The book form MUST carry the tags `book_edit_status_finished`, `book_edit_status_wishlist`, `book_edit_status_warning`, `book_edit_date_field`, `book_edit_date_dialog`, `book_edit_date_confirm_button` and `book_edit_error_status` (status rejections), and `book_edit_error_date_finished`. They MUST be mirrored in `e2e/src/pages/tags.ts`.

#### Scenario: Status and date tagged
- GIVEN the e2e build type showing the add book form
- WHEN the semantics tree is inspected with "Read" selected and then with "Want to read" selected
- THEN `book_edit_status_finished`, `book_edit_status_wishlist` and `book_edit_date_field` are exposed with "Read", and the date field is not exposed with "Want to read"
