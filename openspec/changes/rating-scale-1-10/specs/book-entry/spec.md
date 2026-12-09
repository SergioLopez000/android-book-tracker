# Delta for Book Entry

## ADDED Requirements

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

## REMOVED Requirements

### Requirement: Validate Half-Star Rating
(Reason: the 0.5–5.0 half-star scale is replaced by integers 1–10 (S1); see "Validate 1–10 Rating".)

### Requirement: Require Rating on Save
(Reason: the rating is optional (S8: "se pueda guardar vacia"); see "Optional Rating". The "Rating is required." message and the `MISSING_RATING` rejection are removed.)
