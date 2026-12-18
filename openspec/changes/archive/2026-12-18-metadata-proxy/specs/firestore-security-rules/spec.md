# Delta for Firestore Security Rules

## ADDED Requirements

### Requirement: Metadata Rate Limit Records Are Server-Only
`firestore.rules` MUST deny every client read and write (get, list, create, update and delete) on `metadataRateLimits/{uid}`, including for the signed-in user whose uid is the document id. The records are written only by the server through the Admin SDK, which is not subject to the rules. The default-deny rule MUST NOT be weakened for any other path by this requirement.

#### Scenario: Owner cannot read
- GIVEN a signed-in user A and a document `metadataRateLimits/A`
- WHEN A reads that document
- THEN the request is denied

#### Scenario: Owner cannot write
- GIVEN a signed-in user A
- WHEN A creates, updates or deletes `metadataRateLimits/A`
- THEN each request is denied

#### Scenario: Other user denied
- GIVEN a signed-in user B and a document `metadataRateLimits/A`
- WHEN B reads or writes it
- THEN both are denied

#### Scenario: Unauthenticated denied
- GIVEN an unauthenticated client
- WHEN it reads or writes `metadataRateLimits/A`
- THEN the request is denied

#### Scenario: Listing the collection denied
- GIVEN a signed-in user
- WHEN it queries the `metadataRateLimits` collection
- THEN the query is denied

## MODIFIED Requirements

### Requirement: Emulator Rules Tests
The repository MUST contain a rules test suite run against the Firebase emulator that asserts at least one allow and one deny case for every requirement above except App Check, and it MUST run with no production credentials. A requirement that by definition permits no client access (deny-only), such as Metadata Rate Limit Records Are Server-Only, MUST be exempt from the allow case and MUST be covered by deny cases only, including the owner case. It runs in the CI job `rules-tests`.
(Previously: every requirement except App Check required both an allow and a deny case.)

#### Scenario: Suite passes
- GIVEN the emulator is started
- WHEN the suite runs
- THEN it exits 0

#### Scenario: Weakened rule fails
- GIVEN a rule is relaxed to allow non-members
- WHEN the suite runs
- THEN it exits non-zero

#### Scenario: Deny-only requirement covered by deny cases
- GIVEN the suite for `metadataRateLimits/{uid}`
- WHEN its cases are inspected
- THEN it contains deny cases for owner read, owner write, other-user access and unauthenticated access, and no allow case is required

#### Scenario: Relaxed rate-limit rule fails
- GIVEN a rule is relaxed to let the owner read or write `metadataRateLimits/{uid}`
- WHEN the suite runs
- THEN it exits non-zero

### Requirement: Movie Data Validation

Rules MUST accept a movie write (personal or list copy) only with exactly the fields `title`, `director`, `review`, `dateWatchedEpochDay` and `updatedAt`, plus optionally `year`, `rating` and `posterUrl`, where: `title` and `director` are strings of at most 300 characters; `review` is a string of at most 5000 characters; `year`, when present, is an integer from 1888 to the server's current year plus one; `rating`, when present, is an integer from 1 to 10; `dateWatchedEpochDay` is an integer; `posterUrl`, when present, is a string of at most 300 characters that matches `https://image.tmdb.org/t/p/` followed by one or more letters, digits, `/`, `_`, `.` or `-` and nothing else (HTTPS only, host exactly `image.tmdb.org`, no query, fragment, userinfo, backslash or whitespace); and `updatedAt` equals the request time. Any other field, a missing required field, a null `year`, `rating` or `posterUrl`, or a wrong type MUST be denied.

#### Scenario: Valid movie
- GIVEN a movie with title, director "Celine Song", year 2023, rating 8, review, date and server time
- WHEN its owner writes it
- THEN it is allowed

#### Scenario: Optional fields absent
- GIVEN a movie with every required field, no `year` and no `rating`
- WHEN it is written
- THEN it is allowed

#### Scenario: Invalid rating
- GIVEN a movie with rating 0, 11, 7.5, "7" or null
- WHEN it is written
- THEN each write is denied

#### Scenario: Year bounds
- GIVEN movies with year 1888 and with the current year
- WHEN they are written
- THEN both are allowed
- AND a year of 1887, of the current year plus two, 2023.5, "2023" or null is denied

#### Scenario: Sizes
- GIVEN a title or director of 301 characters, or a review of 5001 characters
- WHEN it is written
- THEN it is denied
- AND a review of exactly 5000 characters is allowed

#### Scenario: Valid poster URL
- GIVEN a movie with `posterUrl` `https://image.tmdb.org/t/p/w185/abc.jpg`
- WHEN its owner writes it as a personal movie, and a member writes it as a list copy in `lists/{listId}/movies`
- THEN both writes are allowed

#### Scenario: Movie without poster stays valid
- GIVEN a movie with every required field and no `posterUrl`
- WHEN it is written or updated
- THEN it is allowed

#### Scenario: Hostile poster URL
- GIVEN a movie whose `posterUrl` is `http://image.tmdb.org/t/p/x.jpg`, `https://evil.example/t/p/x.jpg`, `https://image.tmdb.org.evil.example/t/p/x.jpg`, `https://image.tmdb.org@evil.example/t/p/x.jpg`, `https://image.tmdb.org/t/p/x.jpg?a=1`, `javascript:alert(1)`, or the empty string
- WHEN it is written as a personal movie or as a list copy
- THEN each write is denied

#### Scenario: Poster wrong type or too long
- GIVEN a movie whose `posterUrl` is null, a number, a list, or a 301-character URL that otherwise matches
- WHEN it is written
- THEN each write is denied AND a matching URL of exactly 300 characters is allowed

#### Scenario: Book fields rejected
- GIVEN a movie carrying `author`, `coverUrl` or `dateFinishedEpochDay`
- WHEN it is written
- THEN it is denied

#### Scenario: Missing required field
- GIVEN a movie without `title`, `director`, `review`, `dateWatchedEpochDay` or `updatedAt`
- WHEN it is written
- THEN it is denied

#### Scenario: Client timestamp rejected
- GIVEN a movie whose `updatedAt` is a client time
- WHEN it is written
- THEN it is denied
(Previously: exactly the fields `title`, `director`, `review`, `dateWatchedEpochDay` and `updatedAt`, plus optionally `year` and `rating`; no poster field.)
