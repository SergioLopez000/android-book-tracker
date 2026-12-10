# Delta for Firestore Security Rules

## MODIFIED Requirements

### Requirement: Data Validation and Size Limits

Rules MUST accept a book write without a `rating` field, and when `rating` is present MUST accept it only if it is an integer from 1 to 10 inclusive (S1, S8). Rules MUST reject book writes whose rating is 0, greater than 10, fractional, a string or null, whose fields have the wrong type, whose `title` or `author` exceed 300 characters, whose `review` exceeds 5000 characters, that miss any required field other than `rating`, or that contain unexpected fields. These limits MUST apply identically to personal books and list copies.
(Previously: `rating` was required, between 0.5 and 5.0, in 0.5 steps.)

#### Scenario: Valid book
- GIVEN a book with allowed fields and rating 7
- WHEN it is written by its owner
- THEN it is allowed

#### Scenario: Rating boundaries
- GIVEN books with rating 1 and rating 10
- WHEN they are written
- THEN both are allowed

#### Scenario: Unrated book
- GIVEN a book with every required field and no `rating` field
- WHEN it is written
- THEN it is allowed

#### Scenario: Invalid rating
- GIVEN a book with rating 0, 11, 7.5, the string "7" or null
- WHEN it is written
- THEN each write is denied

#### Scenario: Oversized review
- GIVEN a review of 5001 characters
- WHEN it is written
- THEN it is denied

#### Scenario: Review at the limit
- GIVEN a review of exactly 5000 characters
- WHEN it is written
- THEN it is allowed

#### Scenario: Oversized title or author
- GIVEN a title or author of 301 characters
- WHEN it is written
- THEN it is denied

#### Scenario: Unexpected field
- GIVEN a book with an undeclared field
- WHEN it is written
- THEN it is denied

#### Scenario: Missing required field
- GIVEN a book without `title`, `author`, `coverUrl`, `review`, `dateFinishedEpochDay` or `updatedAt`
- WHEN it is written
- THEN it is denied

#### Scenario: List copy validated alike
- GIVEN a member writing a list copy with an oversized review, or with rating 11, or with rating 7.5
- WHEN it is written
- THEN it is denied
- AND a list copy with rating 7 or with no `rating` field is allowed
