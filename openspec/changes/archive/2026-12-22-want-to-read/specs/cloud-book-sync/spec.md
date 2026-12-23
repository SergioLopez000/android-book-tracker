# Delta for Cloud Book Sync

Issue #19. S2: "Given the status field, when an item is saved locally, then only the defined status values are accepted and stored; anything else is rejected before it reaches the database."; S4 (no date, rating or review on the wishlist); S11: "Sin campo status = terminado; no se migra nada (recomendado)"; S15: wishlist ordered by date added ("Requiere guardar un campo nuevo (addedAt) y ampliar las reglas."); S16: oldest first ("Más antiguo primero (cola)"). Existing requirements are copied whole with their changes.

## ADDED Requirements

### Requirement: Stored Entry Status

A stored book or movie MAY hold a `status` field. Its only defined values are `"wishlist"` and `"finished"` (S2, S3). The app MUST write `status: "wishlist"` for a want-to-read book or want-to-watch movie and MUST write a finished entry without the `status` field, exactly as before this change. A stored wishlist book MUST hold exactly `title`, `author`, `coverUrl`, `status`, `addedAt` and the server-written `updatedAt`; a stored wishlist movie MUST hold exactly `title`, `director`, `status`, `addedAt` and `updatedAt`, plus `year` and `posterUrl` when set. A wishlist entry MUST NOT be written with `dateFinishedEpochDay` / `dateWatchedEpochDay`, `rating` or `review` (S4). Because writes replace the whole document, marking a wishlist entry as finished MUST remove `status` and `addedAt`, and moving a finished entry back to the wishlist MUST remove the date, `rating` and `review`. The app MUST NOT write any other status value: the status is a closed type in the app, so an undefined value cannot be built or sent (S2).

#### Scenario: Wishlist book written
- GIVEN a want-to-read book "Kindred" by "Octavia E. Butler" without a cover
- WHEN it is saved
- THEN the stored document holds exactly `title`, `author`, `coverUrl` (null), `status` "wishlist", `addedAt` and `updatedAt`

#### Scenario: Wishlist movie written
- GIVEN a want-to-watch movie "Perfect Days", director "Wim Wenders", year 2023, with a TMDB poster
- WHEN it is saved
- THEN the stored document holds exactly `title`, `director`, `year` 2023, `posterUrl`, `status` "wishlist", `addedAt` and `updatedAt`

#### Scenario: Finished entry written as before
- GIVEN a read book rated 7 finished on 2025-01-10
- WHEN it is saved
- THEN the stored document has no `status` field and the same fields as before this change

#### Scenario: Marked as finished
- GIVEN a stored wishlist book
- WHEN it is saved as read with a date and a rating
- THEN the stored document has no `status` or `addedAt` field and holds `dateFinishedEpochDay`, `rating` and `review`

#### Scenario: Back to the wishlist
- GIVEN a stored read book with a rating and a review
- WHEN it is saved as want to read
- THEN the stored document has `status` "wishlist", an `addedAt` equal to the server time of that write, and no `dateFinishedEpochDay`, `rating` or `review`

### Requirement: Stored Date Added

A stored wishlist entry MUST hold `addedAt`, a Firestore timestamp set by the server (the server-timestamp marker), never a device clock value (S15). The app MUST write the marker when the entry enters the wishlist (a new wishlist entry, or a finished entry moved back) and whenever the entry it saves has no confirmed `addedAt` yet (for example an entry created and edited offline before its first sync); otherwise it MUST write back the stored value unchanged, so an edit never moves the entry. A finished entry MUST NOT hold `addedAt`. On read, `addedAt` MUST be read only for wishlist entries: a timestamp is the date added; an absent value, a pending server timestamp or a value of another type MUST be read as "not yet known" and the entry MUST still be shown (sorted last, as just added, at the end of the queue; S16) and stamped by its next save. An `addedAt` on a finished document MUST be ignored.

#### Scenario: Stamped by the server
- GIVEN a device whose clock is a day ahead
- WHEN the user adds a want-to-read book online
- THEN the stored `addedAt` is the server time of the write, not the device time

#### Scenario: Edit writes it back
- GIVEN a stored wishlist book with `addedAt` 2026-03-01T10:00:00.123456Z
- WHEN the user changes its author and saves
- THEN the stored `addedAt` is still 2026-03-01T10:00:00.123456Z

#### Scenario: Offline create then edit
- GIVEN the device is offline
- WHEN the user adds a want-to-watch movie, edits its year, and the device reconnects
- THEN both writes are accepted and the stored movie has an `addedAt` set by the server

#### Scenario: Missing or invalid date added still shown
- GIVEN a stored wishlist book whose `addedAt` is missing or the string "yesterday"
- WHEN the library loads
- THEN the book is shown last in the Want to read tab

### Requirement: Reading the Entry Status

On read, a book or movie without a `status` field, or with `status` null or `"finished"`, MUST be read as finished; `"wishlist"` MUST be read as a wishlist entry (S11). A document whose `status` is any other value or type MUST be skipped (not shown and never rewritten by the app) without breaking the rest of the list. A finished document missing its date or `review` MUST be skipped as before; a wishlist document carrying a date, `rating` or `review` MUST be skipped. The same rules MUST apply to personal entries and to list copies.

#### Scenario: Missing status is finished
- GIVEN stored books and movies written before this change (no `status`)
- WHEN the libraries load
- THEN they are shown as read and watched, with their dates and ratings

#### Scenario: Unknown status skipped
- GIVEN stored books with `status` "reading", `status` 1, and one valid book
- WHEN the library loads
- THEN only the valid book is shown in either tab, and the other documents are unchanged

#### Scenario: Malformed wishlist skipped
- GIVEN a stored book with `status` "wishlist" and `rating` 7, and one valid wishlist book
- WHEN the library loads
- THEN only the valid wishlist book is shown

### Requirement: No Status Migration

Adding the status MUST NOT migrate, rewrite or reshape any stored book, movie or list copy (S11). Documents without `status` MUST stay as they are and MUST keep being accepted when the user edits them as finished entries.

#### Scenario: Upgrade keeps data
- GIVEN a user with books, movies and list copies stored before this change
- WHEN the new version is installed and the user signs in
- THEN the same entries are shown as read or watched, and no document was rewritten

#### Scenario: Legacy entry edited
- GIVEN a book stored before this change
- WHEN the user changes its rating and saves
- THEN the stored document is written without a `status` field and is shown as read

## MODIFIED Requirements

### Requirement: Stored Movie Fields

A stored watched movie MUST hold exactly `title`, `director`, `review`, `dateWatchedEpochDay` and the server-written `updatedAt`, plus `year` when set (an integer), `rating` when rated (an integer from 1 to 10) and `posterUrl` when set; a stored want-to-watch movie MUST follow "Stored Entry Status". The app MUST omit `year` and `rating` (never write null) when they are unset, so clearing either removes the field. On read, an absent or null `year` or `rating` MUST mean unset; a stored `year` or `rating` that is not an integer, a `rating` outside 1..10, or a missing required field of its status MUST cause that one document to be skipped without breaking the rest of the list.
(Previously: every stored movie required `review` and `dateWatchedEpochDay`; there was no status.)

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

#### Scenario: Wishlist movie without date or review
- GIVEN a stored movie with `status` "wishlist", `title`, `director` and no `review` or `dateWatchedEpochDay`
- WHEN the movie library is loaded
- THEN it is shown in the Want to watch tab

#### Scenario: Wishlist movie with date added
- GIVEN a stored want-to-watch movie with `addedAt`
- WHEN the movie is marked as watched and saved
- THEN the stored document has neither `status` nor `addedAt`
