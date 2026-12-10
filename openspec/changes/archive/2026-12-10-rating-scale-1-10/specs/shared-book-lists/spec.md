# Delta for Shared Book Lists

## MODIFIED Requirements

### Requirement: Books Are Copies

Adding a book to a list MUST copy it; the copy MUST be independent of the source book in the user's personal library, and the copy's `review` MUST be visible to all members. The copy MUST carry the source book's 1–10 rating, or no rating when the source is unrated (S8). A copy MUST NOT carry data that identifies the user who added it.
(Previously: did not state how the rating is copied.)

#### Scenario: Copy independence
- GIVEN a personal book was copied into a list
- WHEN the user edits or deletes the personal book
- THEN the list copy is unchanged

#### Scenario: Edit copy only
- GIVEN a member edits the list copy
- WHEN the owner's personal book is read
- THEN it is unchanged

#### Scenario: Review visible
- GIVEN a list copy with a review
- WHEN another member opens it
- THEN the review text is shown

#### Scenario: Copy has no adder identity
- GIVEN a book copied into a list by user A
- WHEN the stored copy is inspected
- THEN it contains no field identifying A

#### Scenario: Unrated copy
- GIVEN an unrated personal book
- WHEN it is copied into a list
- THEN the copy is unrated and the list detail shows the unrated badge
