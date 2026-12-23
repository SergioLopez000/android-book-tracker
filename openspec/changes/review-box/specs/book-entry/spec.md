# Delta for Book Entry

Issue #13. S1: "As a user, I want a short review box per book or movie so that I remember what I thought."; S2 (multi-line, labeled "Review", with a character limit and counter); S3 ("input stops and the counter shows the limit"); S4 (the existing field, label "Comment", is improved and reused for movies); S8 ("5000, el que ya tienen las reglas"); S9 (domain rejection); S10 ("Por caracteres reales, un emoji = 1"); S11 ("Siempre visible, "123 / 5000" debajo del campo"); S12 ("Se corta en el límite"); S13 ("En la etiqueta, los avisos, los mensajes de error y las specs; los tags de test quedan igual"); S14 ("Mínimo 3 líneas, crece hasta 8 y después scrollea, ancho completo en los dos formularios"). Existing requirements are copied whole with their changes; the only changes in the MODIFIED blocks are the word "comment" → "review" (S13) and the qualification of the labels they inherited from the want-to-read change (issue #19): those blocks write "want-to-read S4" or "want-to-read D5" for that change's specs and design decisions, so that bare S1–S15 and D1–D11 always mean issue #13's.

## ADDED Requirements

### Requirement: Review Field

The book form MUST show the review as one multi-line text field labelled "Review" while "Read" is selected (S2). It MUST be the review field shared with the movie form (S4), MUST span the full width of the form, MUST show at least 3 lines, MUST grow with its text up to 8 lines and MUST scroll inside the field beyond 8 lines (S14). Below the field a counter MUST always be shown, also when the review is empty, in the form "N / 5000", where N is the number of characters of the review and 5000 is the limit (S8, S11), for example "0 / 5000" and "123 / 5000". Characters MUST be counted as Unicode code points: an emoji made of one code point (for example "😀") counts 1, as does any letter (S10). The review MUST NOT hold more than 5000 characters: when it holds 5000, typing more MUST NOT change it, and pasting or typing text that does not fit MUST keep only the part of the inserted text that fits, in order, at the insertion point, without removing any existing text; the counter then MUST show "5000 / 5000" (S3, S12). Input MUST never split a character: the kept text MUST end on a whole code point. The counter MUST be announced by TalkBack as "N of 5000 characters" and MUST NOT be announced on every keystroke. The field MUST keep the tag `book_edit_review_field` (S13); the counter MUST carry `book_edit_review_counter`.

#### Scenario: Field shown with an empty counter
- GIVEN the add book form with "Read" selected
- WHEN the form is shown
- THEN a full-width field labelled "Review" with at least 3 lines is shown, and below it "0 / 5000"

#### Scenario: Counter follows the text
- GIVEN the add book form
- WHEN the user types "Quiet and precise."
- THEN the counter shows "18 / 5000"

#### Scenario: Emoji counts one
- GIVEN the review "Loved it 😀"
- WHEN the counter is shown
- THEN it shows "10 / 5000"

#### Scenario: Input stops at the limit
- GIVEN a review of 5000 characters
- WHEN the user types another character at the end or in the middle
- THEN the review is unchanged and the counter shows "5000 / 5000"

#### Scenario: Paste cut at the limit
- GIVEN a review of 4990 characters
- WHEN the user pastes a text of 30 characters at the end
- THEN only the first 10 pasted characters are added and the counter shows "5000 / 5000"

#### Scenario: Emoji never split
- GIVEN a review of 4999 characters
- WHEN the user pastes "😀😀"
- THEN the review ends with one whole "😀" and the counter shows "5000 / 5000"

#### Scenario: Grows to 8 lines, then scrolls
- GIVEN the review field
- WHEN the review has 1, 3, 5, 8 and then 20 lines
- THEN the field has the same height for 1 and 3 lines, is taller for 5 and for 8, and has the same height for 20 lines as for 8, scrolling its text

#### Scenario: Counter announced
- GIVEN TalkBack is on and the review "Quiet and precise."
- WHEN the user moves past the review field to the counter
- THEN it announces "18 of 5000 characters"

#### Scenario: Shared-list form
- GIVEN a book list
- WHEN a member taps "Add book"
- THEN the form shows the same "Review" field and counter

### Requirement: Validate Review Length

A book save request whose review has more than 5000 characters, counted as in "Review Field", MUST be rejected and nothing persisted; the UI limit is not trusted (S9). The form MUST show "Review must be at most 5000 characters." under the review field (tag `book_edit_error_review`). The check MUST apply to every book form that saves through the book save use case: the personal library and shared lists. A review of exactly 5000 characters MUST be accepted. A request rejected for an empty title or an invalid rating MUST keep that rejection; a review that is too long MUST be reported before a date error.

#### Scenario: Review at the limit saved
- GIVEN a save request with a review of 5000 characters, or of 5000 "😀"
- WHEN it is saved
- THEN the book is stored with that review

#### Scenario: Review over the limit rejected
- GIVEN a save request with a review of 5001 characters, or of 5001 "😀"
- WHEN it is saved
- THEN it is rejected, no book is stored, and the form shows "Review must be at most 5000 characters."

#### Scenario: List form rejects alike
- GIVEN the book save use case of a shared list
- WHEN it receives a request with a review of 5001 characters
- THEN it is rejected and nothing is stored in the list

## MODIFIED Requirements

### Requirement: Add Book Manually

The system MUST allow saving a new book with only manually entered fields, without any lookup and without network connectivity. The save MUST complete without waiting for server acknowledgement and MUST assign the book a String (UUID) id. A new book MUST start with the status of the library tab the form was opened from: "Read" from the Read tab, with today as the date finished, or "Want to read" from the Want to read tab, without a date, a rating or a review (want-to-read S4, S7).
(Previously: the wishlist start state said "without a date, a rating or a comment"; the want-to-read labels were unqualified.)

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
- AND the stored book has no date finished, no rating and no review

#### Scenario: Add from the Read tab
- GIVEN the Read tab of the book library
- WHEN the user taps "Add book"
- THEN the form shows the status "Read" selected and today as the date finished

### Requirement: Edit Existing Book

The system MUST allow updating rating, review and other details of a book identified by its String id, replacing the stored entry (last write wins on concurrent edits).
(Previously: "rating, comment and other details"; before that, updated a persisted book by numeric id.)

#### Scenario: Edit rating and review
- GIVEN an existing book
- WHEN the user changes rating and review text and saves
- THEN the stored entry reflects the new values on next load

#### Scenario: Edit keeps id
- GIVEN an existing book
- WHEN the user saves an edit
- THEN the book keeps the same id and no duplicate entry is created

### Requirement: Book Status

Every book MUST have exactly one of two statuses: "Read" (finished) or "Want to read" (wishlist) (want-to-read S3). The personal add and edit forms MUST show a single-choice "Status" control with the options "Read" and "Want to read", each announcing its selected state. While "Want to read" is selected the form MUST NOT show the date finished, the rating or the review; the title, the author, the cover and the metadata lookup MUST stay. A save MUST accept only these two statuses: any other status MUST be rejected before anything is stored (want-to-read S2). A "Want to read" book MUST be saved without a date finished, without a rating and with an empty review; a save request for a "Want to read" book that carries a date, a rating or a non-blank review MUST be rejected (a whitespace-only review is cleared to "", want-to-read D5) with "Want to read items cannot have a date, rating or review." and nothing persisted (want-to-read S4). A "Read" book MUST have a date finished; a request without one MUST be rejected with "Date finished is required." and nothing persisted. Saving a book as "Want to read" MUST record when it was added to Want to read (want-to-read S15): a new want-to-read book, or a read book moved back, gets the time of that save as set by the server, never a time chosen by the device; editing a want-to-read book MUST keep its date added; saving a book as "Read" MUST remove its date added. The date added is not a form field.
(Previously: "comment" instead of "review", and the message "Want to read items cannot have a date, rating or comment."; the want-to-read labels were unqualified.)

#### Scenario: Wishlist form hides finished fields
- GIVEN the add book form with "Want to read" selected
- WHEN the form is shown
- THEN the title, author and lookup are shown and the date finished, rating slider and review are not

#### Scenario: Status announced
- GIVEN TalkBack is on and the add book form opened from the Read tab
- WHEN the user moves to the status control
- THEN it announces "Read" as selected and "Want to read" as not selected

#### Scenario: Wishlist request with finished fields rejected
- GIVEN a save request with status "Want to read" and rating 7, or with a date finished, or with the review "Great"
- WHEN it is saved
- THEN it is rejected and no book is stored

#### Scenario: Read request without a date rejected
- GIVEN a save request with status "Read" and no date finished
- WHEN it is saved
- THEN it is rejected with "Date finished is required." and no book is stored

#### Scenario: Wishlist book saved
- GIVEN a save request with status "Want to read", title "Kindred", no date, no rating and an empty review
- WHEN it is saved
- THEN the book is stored with the status "Want to read", no date, rating or review, and a date added set by the server

#### Scenario: Edit keeps the date added
- GIVEN a want-to-read book added on 2026-03-01
- WHEN the user changes its title on 2026-03-10 and saves
- THEN its date added is still 2026-03-01

#### Scenario: Marked as read loses the date added
- GIVEN a want-to-read book with a date added
- WHEN it is saved as "Read"
- THEN it has no date added

### Requirement: Mark a Book as Read

Each book in the Want to read tab MUST offer "Mark as read". It MUST open the book's edit form with "Read" selected, today's date prefilled in the date finished (changeable with the picker), and the rating and review empty and editable (want-to-read S5). Saving MUST store the book as read with the chosen date, rating and review under the same id, and the book MUST then be shown in the Read tab and no longer in the Want to read tab. "Cancel" MUST leave the book unchanged in the Want to read tab. Selecting "Read" on a "Want to read" book in its edit form MUST behave the same way.
(Previously: "comment" instead of "review"; the want-to-read labels were unqualified.)

#### Scenario: Mark as read with today
- GIVEN "Kindred" in the Want to read tab and today is 2026-03-10
- WHEN the user taps "Mark as read"
- THEN the edit form shows "Read" selected, the date finished "2026-03-10", "Not rated" and an empty review

#### Scenario: Change the date and rate
- GIVEN the form opened by "Mark as read" for "Kindred"
- WHEN the user picks 2026-03-01, sets rating 9, types a review and saves
- THEN "Kindred" is shown in the Read tab finished on 2026-03-01 with "Rating 9 of 10", with the same id, and is not in the Want to read tab

#### Scenario: Cancel keeps it in the wishlist
- GIVEN the form opened by "Mark as read"
- WHEN the user taps "Cancel"
- THEN "Kindred" is still in the Want to read tab without a date

### Requirement: Move a Book Back to Want to Read

Selecting "Want to read" on a read book MUST hide the date finished, the rating and the review and MUST show the warning "Saving as want to read removes the date finished, the rating and the review." Saving MUST store the book as "Want to read" under the same id with no date finished, no rating and no review (want-to-read S6), and the book MUST then be shown in the Want to read tab. Until the user saves, selecting "Read" again MUST show the previous date, rating and review unchanged; "Cancel" MUST keep the book as it was.
(Previously: "comment" instead of "review", and the warning "Saving as want to read removes the date finished, the rating and the comment."; the want-to-read labels were unqualified.)

#### Scenario: Back to the wishlist
- GIVEN a read book "Dune" finished on 2025-01-10, rated 8, with a review
- WHEN the user opens it, selects "Want to read" and saves
- THEN "Dune" is shown last in the Want to read tab (end of the queue) with the time of that save as its date added, and marking it as read again shows "Not rated", an empty review and today's date

#### Scenario: Warning shown
- GIVEN a read book with a rating
- WHEN the user selects "Want to read"
- THEN the warning "Saving as want to read removes the date finished, the rating and the review." is shown

#### Scenario: Toggle back before saving
- GIVEN the user selected "Want to read" on "Dune" (rated 8) without saving
- WHEN the user selects "Read" again
- THEN the date finished, "Rating 8 of 10" and the review are shown as before
