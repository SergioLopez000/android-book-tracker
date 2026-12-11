# Delta for Firestore Security Rules

Issue #11 (S4, user: "Colección movies aparte"; S6: "distintas listas, separadas"; AC: "they are stored in a separate Firestore `movies` collection scoped to that user, with the same owner filtering, offline persistence and security-rules tests as books"). The rules MUST keep accepting everything the already-installed app writes (one shared Firebase project).

## ADDED Requirements

### Requirement: Personal Movie Access

A user MUST be able to read, create, update and delete only their own personal movies at `users/{uid}/movies/{movieId}`. Every other user and every unauthenticated client MUST be denied, including listing the collection.

#### Scenario: Owner allowed
- GIVEN user A
- WHEN A writes, reads, lists and deletes A's movies
- THEN each request is allowed

#### Scenario: Other user denied
- GIVEN user B
- WHEN B reads, lists, writes or deletes A's movie
- THEN each request is denied

#### Scenario: Unauthenticated denied
- GIVEN an unauthenticated client
- WHEN it reads or writes `users/A/movies/m1`
- THEN the request is denied

### Requirement: Movie Data Validation

Rules MUST accept a movie write (personal or list copy) only with exactly the fields `title`, `director`, `review`, `dateWatchedEpochDay` and `updatedAt`, plus optionally `year` and `rating`, where: `title` and `director` are strings of at most 300 characters; `review` is a string of at most 5000 characters; `year`, when present, is an integer from 1888 to the server's current year plus one; `rating`, when present, is an integer from 1 to 10; `dateWatchedEpochDay` is an integer; and `updatedAt` equals the request time. Any other field, a missing required field, a null `year` or `rating`, or a wrong type MUST be denied.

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

### Requirement: List Kind Enforcement

A list's kind is `books` when its document has no `kind` field. Only a member MUST be able to read or write a list's items, and: a book copy at `lists/{listId}/books/{bookId}` MUST be created or updated only in a list of kind `books`, validated as a book; a movie copy at `lists/{listId}/movies/{movieId}` MUST be created or updated only in a list of kind `movies`, validated as a movie (Movie Data Validation). Members MUST be able to read and delete the items of either subcollection, so the cascade can empty them.

#### Scenario: Movie into a movie list
- GIVEN member B of a list with `kind` "movies"
- WHEN B writes a valid movie copy
- THEN it is allowed

#### Scenario: Movie into a book list denied
- GIVEN member B of a list with no `kind` field, or with `kind` "books"
- WHEN B writes a valid movie copy to its `movies` subcollection
- THEN it is denied

#### Scenario: Book into a movie list denied
- GIVEN member B of a list with `kind` "movies"
- WHEN B writes a valid book copy to its `books` subcollection
- THEN it is denied

#### Scenario: Legacy list keeps accepting books
- GIVEN a list stored without `kind`
- WHEN a member writes a valid book copy
- THEN it is allowed

#### Scenario: Non-member denied
- GIVEN user C is not a member of a movie list
- WHEN C reads or writes one of its movies
- THEN it is denied

#### Scenario: Members delete either kind
- GIVEN member B of a movie list and of a book list
- WHEN B deletes a movie of the movie list and a book of the book list
- THEN both are allowed

## MODIFIED Requirements

### Requirement: List Creation Rules

Rules MUST allow a signed-in user to create a list only with a `name` of at most 100 characters, a `createdAt` equal to the request time and optionally a `kind` equal to `books` or `movies`, with no other field, and MUST require the creator's own member entry to be created in the same batch (the list does not exist before and both exist after the batch). A list created without that member entry MUST be denied. A list update MUST change only `name`, so the `kind` can never be added, changed or removed after creation.
(Previously: only `name` and `createdAt` were accepted; there was no kind.)

#### Scenario: Valid creation batch
- GIVEN a signed-in user
- WHEN they create a list named "Club" and their own member entry in one batch
- THEN the batch is allowed

#### Scenario: Creation with a kind
- GIVEN a signed-in user
- WHEN they create a list with `kind` "movies", or "books", and their member entry in one batch
- THEN the batch is allowed

#### Scenario: Unknown kind
- GIVEN a signed-in user
- WHEN they create a list with `kind` "games", an empty string or a number
- THEN it is denied

#### Scenario: Kind is immutable
- GIVEN a member of a list
- WHEN they update its `kind`, or add a `kind` to a list stored without one
- THEN it is denied
- AND renaming the list is still allowed

#### Scenario: Name too long
- GIVEN a list name of 101 characters
- WHEN the creation batch is written
- THEN it is denied

#### Scenario: Missing creator member entry
- GIVEN a signed-in user
- WHEN they create a list document without a member entry in the batch
- THEN it is denied

#### Scenario: Creator entry for someone else
- GIVEN a signed-in user
- WHEN the batch creates the list with a member entry for a different `uid`
- THEN it is denied
