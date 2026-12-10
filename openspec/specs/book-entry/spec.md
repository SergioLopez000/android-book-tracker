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

The system MUST allow saving a new book with only manually entered fields, without any lookup and without network connectivity. The save MUST complete without waiting for server acknowledgement and MUST assign the book a String (UUID) id.
(Previously: persisted to the local database with a numeric id.)

#### Scenario: Manual entry, no network
- GIVEN the device has no network connectivity
- WHEN the user fills title, author, rating and date finished manually and saves
- THEN the book is saved, shown in the library and synced when connectivity returns

#### Scenario: Id assigned
- GIVEN a manual save
- WHEN it completes
- THEN the book has a non-empty String id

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
