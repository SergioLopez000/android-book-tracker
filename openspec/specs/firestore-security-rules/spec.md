# Firestore Security Rules Specification

## Purpose

Server-side access control, validation and abuse limits, verified by emulator tests that gate CI.

## Requirements

### Requirement: Default Deny and Authentication

`firestore.rules` MUST deny every read and write that no rule explicitly allows, and MUST deny all access to unauthenticated requests.

#### Scenario: Unauthenticated denied
- GIVEN an unauthenticated client
- WHEN it reads or writes any path
- THEN the request is denied

#### Scenario: Unknown path denied
- GIVEN a signed-in user
- WHEN it accesses a path with no rule
- THEN the request is denied

### Requirement: Personal Book Access

A user MUST be able to read, create, update and delete only their own personal books.

#### Scenario: Owner allowed
- GIVEN user A
- WHEN A writes and reads A's book
- THEN both are allowed

#### Scenario: Other user denied
- GIVEN user B
- WHEN B reads or writes A's book
- THEN both are denied

### Requirement: List Access by Membership

Only members MUST be able to read or write a list, its books and its member entries; any member MUST be able to update or delete the list and remove any member. A member entry MUST NOT be updatable. A user MUST be able to query, across all lists, the member entries whose `uid` is their own, and MUST NOT be able to read other users' entries through that query.

#### Scenario: Member allowed
- GIVEN B is a member
- WHEN B edits a list book and removes A
- THEN both are allowed

#### Scenario: Non-member denied
- GIVEN C is not a member
- WHEN C reads a list book
- THEN it is denied

#### Scenario: Removed member denied
- GIVEN B was removed
- WHEN B reads the list
- THEN it is denied

#### Scenario: Own memberships collection-group query
- GIVEN user B is a member of two lists
- WHEN B runs a collection-group query on `members` filtered by `uid == B`
- THEN both of B's member entries are returned

#### Scenario: Unfiltered collection-group query denied
- GIVEN user B
- WHEN B runs a collection-group query on `members` without the own-`uid` filter, or filtered by another user's `uid`
- THEN it is denied

#### Scenario: Member entry cannot be updated
- GIVEN B is a member
- WHEN B updates any field of a member entry
- THEN it is denied

### Requirement: List Creation Rules

Rules MUST allow a signed-in user to create a list only with a `name` of at most 100 characters, a `createdAt` equal to the request time and optionally a `kind` equal to `books` or `movies`, with no other field, and MUST require the creator's own member entry to be created in the same batch (the list does not exist before and both exist after the batch). A list created without that member entry MUST be denied. A list update MUST change only `name`, so the `kind` can never be added, changed or removed after creation.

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

### Requirement: Member Entry Validation

Rules MUST accept a member entry only when its document id equals its `uid` field and `uid` equals the requester, and its fields are exactly `uid`, `displayName`, `joinedAt` and `inviteCode` (`inviteCode` being a string or null) with the correct types. Any other field MUST be rejected.

#### Scenario: Valid member entry
- GIVEN a creator or joining user
- WHEN they write their own member entry with exactly the allowed fields
- THEN it is allowed (subject to the creation or join rule)

#### Scenario: Extra field rejected
- GIVEN a member entry with an undeclared field
- WHEN it is written
- THEN it is denied

#### Scenario: Id and uid mismatch
- GIVEN a member entry whose document id differs from its `uid`
- WHEN it is written
- THEN it is denied

### Requirement: Invite Code Enforcement

Rules MUST allow a user to add only themselves as a member and only by consuming a code that is unexpired and has remaining uses, incrementing the use count by exactly one in the same batch; they MUST deny any other membership self-add. A member entry created through a code MUST reference that code. A user already a member MUST NOT be able to consume a use again.

#### Scenario: Valid join
- GIVEN an unexpired code with uses remaining
- WHEN a user adds themselves and increments uses by 1
- THEN the write is allowed

#### Scenario: Expired or exhausted
- GIVEN an expired code, or one at its maximum uses
- WHEN a user attempts to join
- THEN it is denied

#### Scenario: Adding another user
- GIVEN a non-member
- WHEN they add a different user id as member
- THEN it is denied

#### Scenario: Tampered counter
- GIVEN a code
- WHEN a client decrements uses or raises its maximum without being a member
- THEN it is denied

#### Scenario: Replay by existing member
- GIVEN a user who is already a member of the list
- WHEN they increment the code's uses again
- THEN it is denied

### Requirement: Invite Field Validation

Rules MUST accept an invite only when it has exactly the fields `listId`, `expiresAt`, `maxUses` and `uses`, with `uses` equal to 0 on creation, `maxUses` between 1 and 50 inclusive, and `expiresAt` no later than 7 days after the request time. An invite MUST NOT carry a `createdBy` field. Only a member of the referenced list MUST be able to create or delete an invite for it.

#### Scenario: Valid invite
- GIVEN a member
- WHEN they create an invite with `uses` 0, `maxUses` 10 and expiry in 7 days
- THEN it is allowed

#### Scenario: Default boundaries accepted
- GIVEN a member
- WHEN they create invites with `maxUses` 1 and 50 and expiry exactly 7 days out
- THEN each is allowed

#### Scenario: Too many uses
- GIVEN a member
- WHEN they create an invite with `maxUses` 51 or 0
- THEN it is denied

#### Scenario: Expiry too far
- GIVEN a member
- WHEN they create an invite expiring more than 7 days from now
- THEN it is denied

#### Scenario: Creator field rejected
- GIVEN a member
- WHEN they create an invite containing `createdBy`
- THEN it is denied

#### Scenario: Non-member creates invite
- GIVEN a user who is not a member of the list
- WHEN they create an invite for it
- THEN it is denied

### Requirement: Data Validation and Size Limits

Rules MUST accept a finished book write (without `status` or with `status` `"finished"`) without a `rating` field, and when `rating` is present MUST accept it only if it is an integer from 1 to 10 inclusive (rating rule carried over from the rating-scale change; the status clauses come from S4, S11 and S12). Rules MUST reject book writes whose rating is 0, greater than 10, fractional, a string or null, whose fields have the wrong type, whose `title` or `author` exceed 300 characters, whose `review` exceeds 5000 characters, that miss any required field of their status other than `rating` (a finished book requires `title`, `author`, `coverUrl`, `review`, `dateFinishedEpochDay` and `updatedAt`; a wishlist book follows "Entry Status Validation"), or that contain unexpected fields. These limits MUST apply identically to personal books and list copies; a list copy is always a finished book ("List Copies Are Finished").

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
- GIVEN a title or author of 301 characters, on a finished or a wishlist book
- WHEN it is written
- THEN it is denied

#### Scenario: Unexpected field
- GIVEN a book with an undeclared field
- WHEN it is written
- THEN it is denied

#### Scenario: Missing required field
- GIVEN a finished book without `title`, `author`, `coverUrl`, `review`, `dateFinishedEpochDay` or `updatedAt`
- WHEN it is written
- THEN it is denied

#### Scenario: List copy validated alike
- GIVEN a member writing a list copy with an oversized review, or with rating 11, or with rating 7.5
- WHEN it is written
- THEN it is denied
- AND a list copy with rating 7 or with no `rating` field is allowed

### Requirement: App Check Enforcement

Firestore and Authentication requests MUST be accepted only with a valid App Check token (Play Integrity in release); requests without one MUST be rejected. Enforcement is a Firebase console setting, not part of `firestore.rules`, and MUST therefore be covered by a manual checklist in the repository documentation.

#### Scenario: Missing token
- GIVEN enforcement is enabled in the Firebase project
- WHEN a request lacks an App Check token
- THEN it is rejected

#### Scenario: Debug builds
- GIVEN a debug build
- WHEN it uses the debug provider
- THEN requests are accepted and release builds never register the debug provider

#### Scenario: Manual checklist exists
- GIVEN the repository documentation
- WHEN it is read
- THEN it contains a checklist step to enable App Check enforcement for Firestore and Authentication in the Firebase console and to verify it

### Requirement: Emulator Rules Tests

The repository MUST contain a rules test suite run against the Firebase emulator that asserts at least one allow and one deny case for every requirement above except App Check, and it MUST run with no production credentials. A requirement that by definition permits no client access (deny-only), such as Metadata Rate Limit Records Are Server-Only, MUST be exempt from the allow case and MUST be covered by deny cases only, including the owner case. The status rules MUST be covered on all four entry paths (personal books, personal movies, list books, list movies), and the suite MUST fail against a relaxed rules copy that accepts a wishlist entry carrying `rating`, a wishlist list copy, or any timestamp as `addedAt`. It runs in the CI job `rules-tests`.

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

#### Scenario: Relaxed wishlist rule fails
- GIVEN a rules copy whose wishlist book shape also allows `rating`, whose list book path accepts the wishlist shape, or whose `addedAt` check accepts any timestamp
- WHEN the suite runs against it
- THEN it exits non-zero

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

Rules MUST accept a finished movie write (personal or list copy; without `status` or with `status` `"finished"`) only with exactly the fields `title`, `director`, `review`, `dateWatchedEpochDay` and `updatedAt`, plus optionally `year`, `rating`, `posterUrl` and `status`, where: `title` and `director` are strings of at most 300 characters; `review` is a string of at most 5000 characters; `year`, when present, is an integer from 1888 to the server's current year plus one; `rating`, when present, is an integer from 1 to 10; `dateWatchedEpochDay` is an integer; `posterUrl`, when present, is a string of at most 300 characters that matches `https://image.tmdb.org/t/p/` followed by one or more letters, digits, `/`, `_`, `.` or `-` and nothing else (HTTPS only, host exactly `image.tmdb.org`, no query, fragment, userinfo, backslash or whitespace); and `updatedAt` equals the request time. A wishlist movie (personal only) follows "Entry Status Validation" with the same `title`, `director`, `year`, `posterUrl` and `updatedAt` checks. Any other field, a missing required field of its status, a null `year`, `rating` or `posterUrl`, or a wrong type MUST be denied.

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
- AND a year of 1887, of the current year plus two, 2023.5, "2023" or null is denied, on a finished or a wishlist movie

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
- WHEN it is written as a personal movie (finished or wishlist) or as a list copy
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
- GIVEN a finished movie without `title`, `director`, `review`, `dateWatchedEpochDay` or `updatedAt`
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

### Requirement: Entry Status Validation

On `users/{uid}/books/{bookId}` and `users/{uid}/movies/{movieId}`, rules MUST accept a `status` field only with the value `"wishlist"` or `"finished"` (S12); any other string, a different case, an empty string, null or a non-string MUST be denied. A write without `status` MUST be validated as a finished entry, exactly as before this change (S11). A write with `status` `"finished"` MUST be validated as a finished entry. A write with `status` `"wishlist"` MUST be accepted only in the wishlist shape (S4): for a book, exactly `title`, `author`, `coverUrl`, `status`, `addedAt` and `updatedAt`; for a movie, exactly `title`, `director`, `status`, `addedAt` and `updatedAt` plus optionally `year` and `posterUrl`; with the same type, size, `year`, `posterUrl` and `updatedAt == request.time` checks as a finished entry. A wishlist write carrying `dateFinishedEpochDay`, `dateWatchedEpochDay`, `rating` or `review` (even an empty `review`) MUST be denied. Owner-only access is unchanged.

`addedAt` (S15) MUST be required on a wishlist write and MUST be a timestamp equal to the request time, or, when the document already exists, equal to its stored `addedAt` (an unchanged value on update). A client-chosen time (past or future), a string, a number, null or a missing `addedAt` on a wishlist write MUST be denied. A finished write (with or without `status`) carrying `addedAt` MUST be denied.

#### Scenario: Wishlist book allowed
- GIVEN user A and a book with `title`, `author`, `coverUrl` null, `status` "wishlist", `addedAt` and `updatedAt` at server time
- WHEN A writes it to `users/A/books/b1`
- THEN it is allowed

#### Scenario: Wishlist movie allowed
- GIVEN user A and a movie with `title`, `director`, `year` 2023, a valid `posterUrl`, `status` "wishlist", `addedAt` and `updatedAt` at server time
- WHEN A writes it to `users/A/movies/m1`
- THEN it is allowed, and the same movie without `year` and `posterUrl` is allowed

#### Scenario: Wishlist with finished fields denied
- GIVEN a wishlist book carrying `dateFinishedEpochDay`, or `rating` 7, or `review` "Great", or `review` ""
- WHEN its owner writes it
- THEN each write is denied
- AND a wishlist movie carrying `dateWatchedEpochDay`, `rating` or `review` is denied

#### Scenario: Unknown status denied
- GIVEN a book or movie with `status` "reading", "WISHLIST", "", null or 1, otherwise valid as finished or as wishlist
- WHEN its owner writes it
- THEN each write is denied

#### Scenario: Explicit finished allowed
- GIVEN a valid finished book and a valid finished movie, each with `status` "finished"
- WHEN their owner writes them
- THEN both are allowed

#### Scenario: Finished without date denied
- GIVEN a book with `status` "finished" or without `status`, missing `dateFinishedEpochDay`
- WHEN its owner writes it
- THEN it is denied

#### Scenario: Legacy document updated
- GIVEN a stored book and a stored movie without `status`
- WHEN the owner updates them with today's field set and no `status`
- THEN both updates are allowed

#### Scenario: Date added from the client denied
- GIVEN a wishlist book whose `addedAt` is a client timestamp one hour ago, one hour ahead, the string "2026-03-01", the number 1, null, or absent
- WHEN its owner creates it
- THEN each write is denied

#### Scenario: Date added kept on update
- GIVEN a stored wishlist movie with `addedAt` T
- WHEN the owner updates its year sending `addedAt` T
- THEN it is allowed

#### Scenario: Date added re-stamped on update
- GIVEN a stored wishlist book with `addedAt` T
- WHEN the owner updates it sending `addedAt` equal to the server time of the update
- THEN it is allowed
- AND an update sending any other client timestamp is denied

#### Scenario: Back to the wishlist stamps a new date
- GIVEN a stored finished book without `addedAt`
- WHEN the owner rewrites it as a wishlist book with `addedAt` at server time
- THEN it is allowed, and the same write with a client `addedAt` is denied

#### Scenario: Finished entry with date added denied
- GIVEN a valid finished book and a valid finished movie, each carrying `addedAt` at server time
- WHEN their owner writes them
- THEN both writes are denied

#### Scenario: Other user still denied
- GIVEN user B and a valid wishlist book
- WHEN B writes it to `users/A/books/b1`
- THEN it is denied

### Requirement: List Copies Are Finished

On `lists/{listId}/books/{bookId}` and `lists/{listId}/movies/{movieId}`, rules MUST accept only the finished shape (S10): without `status` or with `status` `"finished"`, validated as today ("Data Validation and Size Limits", "Movie Data Validation", "List Kind Enforcement"). A list copy with `status` `"wishlist"` (in any shape), any other status, or an `addedAt` field MUST be denied. Read and delete stay membership-only.

#### Scenario: Wishlist copy denied
- GIVEN member B of a book list and of a movie list
- WHEN B writes a valid wishlist book (with `addedAt` at server time) to the book list and a valid wishlist movie to the movie list
- THEN both writes are denied
- AND a finished copy carrying `addedAt` is denied

#### Scenario: Finished copy allowed
- GIVEN member B of a book list
- WHEN B writes a valid finished book copy without `status`, and another with `status` "finished"
- THEN both are allowed

## Open Questions

- Resolved by design (revision 2): member entry `displayName` is a string of 1–100 characters; `coverUrl` is null or a string of at most 2048 characters.
