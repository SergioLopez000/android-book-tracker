# Delta for Cloud Book Sync

Issue #11 (S4, user: "Colección movies aparte"; AC: "they are stored in a separate Firestore `movies` collection scoped to that user, with the same owner filtering, offline persistence and security-rules tests as books"; "Given existing books and book lists, when this ships, then they keep working unchanged (no data migration)").

## ADDED Requirements

### Requirement: Per-User Movie Storage

The system MUST store each signed-in user's movies in their own cloud collection `users/{uid}/movies`, separate from the books, and MUST NOT expose one user's movies to another user. Movies MUST follow every guarantee this capability gives books: client-generated UUID string ids created without network access, multi-device sync, offline reads from the local cache, saves and deletes that return without waiting for the server and upload when connectivity returns, last-write-wins on the whole entry, and client-side filter and sort with the same deterministic tie-breaks (date watched in place of date finished). A user switch MUST never show the previous user's movies; signed out there are none. Signing out MUST clear the cached movies with the rest of the local cache.

#### Scenario: Own movies only
- GIVEN users A and B each have movies
- WHEN A opens the movie library
- THEN only A's movies are shown

#### Scenario: Offline create and read
- GIVEN the device is offline
- WHEN the user saves a new movie and reopens the movie library
- THEN the movie has a non-empty UUID string id and is shown from the cache

#### Scenario: Save propagates
- GIVEN the same account on devices 1 and 2, both online
- WHEN device 1 saves a movie
- THEN device 2 shows it without manual refresh

#### Scenario: Concurrent edits
- GIVEN two devices edit the same movie offline, device 2 reconnecting last
- WHEN both writes are applied
- THEN all devices show the movie exactly as device 2 wrote it

#### Scenario: Separate from books
- GIVEN a user saves a movie
- WHEN the stored data is inspected
- THEN the movie is under `users/{uid}/movies` and nothing was written under `users/{uid}/books`

#### Scenario: Sign-out clears movies
- GIVEN the user has cached movies
- WHEN the user signs out and another user signs in on the device
- THEN none of the first user's movies is shown

### Requirement: Stored Movie Fields

A stored movie MUST hold exactly `title`, `director`, `review`, `dateWatchedEpochDay` and the server-written `updatedAt`, plus `year` when set (an integer) and `rating` when rated (an integer from 1 to 10). The app MUST omit `year` and `rating` (never write null) when they are unset, so clearing either removes the field. On read, an absent or null `year` or `rating` MUST mean unset; a stored `year` or `rating` that is not an integer, a `rating` outside 1..10, or a missing required field MUST cause that one document to be skipped without breaking the rest of the list.

#### Scenario: Rated movie with a year
- GIVEN a movie rated 8 from 2023
- WHEN it is saved
- THEN the stored document has `rating` 8 and `year` 2023 as integers

#### Scenario: Unset fields omitted
- GIVEN a stored movie with rating 7 and year 2020
- WHEN it is saved again without rating and year
- THEN the stored document has neither field

#### Scenario: Malformed document skipped
- GIVEN stored movies with `rating` 3.5, with `year` "2023", without `title`, and one valid movie
- WHEN the movie library is loaded
- THEN only the valid movie is shown

### Requirement: Existing Data Unchanged

Adding movies MUST NOT migrate, rewrite or reshape any stored book or list. Books MUST stay at `users/{uid}/books` and `lists/{listId}/books` with the same fields, and a list stored without a kind MUST keep working as a book list.

#### Scenario: Upgrade keeps books
- GIVEN a user with books and a book list created before this change
- WHEN the new version is installed and the user signs in
- THEN the same books and the same list with its books are shown, and no document was rewritten
