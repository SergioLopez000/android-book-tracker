# Cloud Book Sync Specification

## Purpose

Per-user cloud storage of books in Firestore with offline persistence and last-write-wins, replacing the Room database.

## Requirements

### Requirement: Per-User Book Storage

The system MUST store each signed-in user's books in cloud storage scoped to that user, and MUST NOT expose one user's books to another user.

#### Scenario: Own books only
- GIVEN users A and B each have books
- WHEN A opens the library
- THEN only A's books are shown

### Requirement: Client-Generated String Identifiers

The system MUST assign each new book a UUID string identifier on the client, without network access.

#### Scenario: Offline create
- GIVEN the device is offline
- WHEN the user saves a new book
- THEN the book gets a non-empty UUID string id and appears in the library

#### Scenario: Ids are unique
- GIVEN two books are saved
- WHEN their ids are compared
- THEN they differ

### Requirement: Multi-Device Sync

The system MUST make a book saved, edited or deleted on one device appear on another device signed in to the same account.

#### Scenario: Save propagates
- GIVEN the same account on devices 1 and 2, both online
- WHEN device 1 saves a book
- THEN device 2 shows it without manual refresh

#### Scenario: Delete propagates
- GIVEN both devices show a book
- WHEN device 1 deletes it
- THEN device 2 no longer shows it

### Requirement: Offline Read and Non-Blocking Write

The system MUST serve reads from the local cache when offline, and a save or delete MUST complete for the caller without waiting for server acknowledgement. Pending writes MUST be sent when connectivity returns.

#### Scenario: Offline read
- GIVEN books were synced earlier and the device is offline
- WHEN the user opens the library
- THEN the cached books are shown

#### Scenario: Offline save does not hang
- GIVEN the device is offline
- WHEN the user saves a book
- THEN save returns promptly and the UI leaves the edit screen

#### Scenario: Reconnect uploads
- GIVEN a book was saved offline
- WHEN connectivity returns
- THEN the book appears on the user's other devices

### Requirement: Last-Write-Wins

When the same book is changed concurrently, the system MUST resolve the conflict by keeping the write the server applies last, replacing the whole book entry, with no merge and no conflict prompt.

#### Scenario: Concurrent edits
- GIVEN two devices edit the same book offline, device 1 then device 2 reconnects after
- WHEN both writes are applied
- THEN all devices show the book exactly as written by the last-applied write

#### Scenario: Edit versus delete
- GIVEN device 1 deletes a book and device 2 edits it, applied in that order
- WHEN both are applied
- THEN the book exists as device 2 wrote it

### Requirement: Client-Side Filter and Sort

The system MUST apply minimum-rating, date-range filters and date/rating sorts on the client over the synced data. The minimum-rating filter uses the 1–10 scale and excludes unrated books whenever a minimum is set. The rating sort places unrated books last.

The sort MUST be deterministic. Under the date sort, ties are broken by title ascending, then id ascending. Under the rating sort, ties on rating (including two unrated books) are broken by date finished descending, then title ascending, then id ascending, so equal books keep a stable order across devices and reloads.

#### Scenario: Filter and sort combined
- GIVEN books rated 2, 6 and 9, one unrated book, and varied dates
- WHEN minimum rating 5 and sort by date are applied
- THEN only the books rated 6 and 9 appear, ordered by `dateFinished`

#### Scenario: Tie-break by title then id
- GIVEN three books with the same `dateFinished`, where two share the same title
- WHEN the list is sorted by date
- THEN they appear by title ascending and, for equal titles, by id ascending, identically on every device

#### Scenario: Tie-break under rating sort
- GIVEN books with equal rating and different `dateFinished`, and two with equal rating and equal `dateFinished`
- WHEN the list is sorted by rating
- THEN equal-rated books appear by `dateFinished` descending, then title ascending, then id ascending

#### Scenario: Unrated last under rating sort
- GIVEN rated and unrated books
- WHEN the list is sorted by rating
- THEN every unrated book appears after every rated book

### Requirement: Room Removed Without Import

The system MUST NOT depend on Room and MUST NOT import or migrate books from any previous local database.

#### Scenario: Upgrade
- GIVEN a device holding a legacy local database
- WHEN the new version is installed and the user signs in
- THEN the library starts empty and no import is offered

### Requirement: Storage Behind a Port

The domain MUST access books only through the `BookRepository` port, with a Firestore adapter and a JVM-testable thin remote interface, and MUST NOT depend on Android or Firebase types.

#### Scenario: Domain isolation
- GIVEN the `domain` package
- WHEN its imports are inspected
- THEN none reference `android.*`, `com.google.firebase.*` or `data.*`

### Requirement: Stored Rating Field

A stored book MUST hold `rating` as an integer from 1 to 10, or MUST NOT contain the `rating` field when the book is unrated (S8). The app MUST write the rating as an integer and MUST omit the field (never write null) for an unrated book. On read, an absent or null `rating` MUST mean unrated. A stored `rating` that is not an integer or is outside 1..10 MUST cause that one document to be skipped without breaking the rest of the list. The system MUST NOT migrate previously stored half-star ratings (S9: "no real data exists yet, so no data migration is needed").

#### Scenario: Rated book written as an integer
- GIVEN a book rated 7
- WHEN it is saved
- THEN the stored document has `rating` equal to the integer 7

#### Scenario: Unrated book written without the field
- GIVEN a book without a rating
- WHEN it is saved
- THEN the stored document has no `rating` field

#### Scenario: Clearing removes the field
- GIVEN a stored book rated 7
- WHEN it is saved again without a rating
- THEN the stored document has no `rating` field

#### Scenario: Absent or null read as unrated
- GIVEN stored documents with no `rating` field and with `rating` null
- WHEN the library is loaded
- THEN both books appear unrated

#### Scenario: Invalid stored rating skipped
- GIVEN stored documents with `rating` 3.5, 0 or 11 and another valid document
- WHEN the library is loaded
- THEN the invalid documents are not shown AND the valid book is shown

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

## Open Questions

- Behavior when a first-ever sign-in on a device is offline is undefined.
