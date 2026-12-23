# Delta for Firestore Security Rules

Issue #13. S5 (reworded by the user: "Reescribir el criterio así y no agregar UI nueva: con la validación en la app no debería pasar (recomendado)"): the Firestore rules deny a longer review with `permission-denied`; no new UI. S8: "5000, el que ya tienen las reglas (recomendado: no cambia reglas ni datos existentes)". S10: "Por caracteres reales, un emoji = 1 (recomendado; lo verifico contra el emulador para que coincida con las reglas)". The status-clause labels inherited from the want-to-read change (issue #19) are qualified as "want-to-read S4, S11 and S12", so that bare S# always mean issue #13's. The rules file does not change; the requirements state the unit and the outcome, and the tests prove them. If the emulator shows that `string.size()` does not count code points, this delta is revised with the user before any app change (design D2).

## ADDED Requirements

### Requirement: Review Length Counts Characters

The `review` limit of 5000 MUST count Unicode code points, the unit the app counts (`book-entry` "Review Field"), so that every review the app accepts is accepted by the rules and every longer one is denied. A write whose `review` is longer MUST be denied with `permission-denied`, on `users/{uid}/books`, `users/{uid}/movies`, `lists/{listId}/books` and `lists/{listId}/movies`; no other outcome and no app message is defined (S5). The emulator rules tests MUST cover non-ASCII text on all four paths: 5000 emoji "😀" (one code point, two UTF-16 units each) allowed, 5001 denied; 4999 "a" followed by one "😀" allowed; 5000 "a" followed by one "😀" denied; 5000 "é" allowed. Each test MUST assert the code-point length of its fixture.

#### Scenario: Emoji at the limit
- GIVEN a finished book whose review is 5000 "😀"
- WHEN its owner writes it, and a member writes it as a list copy
- THEN both writes are allowed

#### Scenario: Emoji over the limit
- GIVEN a finished movie whose review is 5001 "😀"
- WHEN it is written as a personal movie or as a list copy
- THEN each write is denied with `permission-denied`

#### Scenario: Mixed text counted by code points
- GIVEN reviews of 4999 "a" plus one "😀", and of 5000 "a" plus one "😀"
- WHEN they are written on each of the four entry paths
- THEN the first is allowed and the second is denied

#### Scenario: Two-byte letters
- GIVEN a review of 5000 "é"
- WHEN it is written
- THEN it is allowed

## MODIFIED Requirements

### Requirement: Data Validation and Size Limits

Rules MUST accept a finished book write (without `status` or with `status` `"finished"`) without a `rating` field, and when `rating` is present MUST accept it only if it is an integer from 1 to 10 inclusive (rating rule carried over from the rating-scale change; the status clauses come from want-to-read S4, S11 and S12). Rules MUST reject book writes whose rating is 0, greater than 10, fractional, a string or null, whose fields have the wrong type, whose `title` or `author` exceed 300 characters, whose `review` exceeds 5000 characters (Unicode code points, "Review Length Counts Characters"; denied with `permission-denied`), that miss any required field of their status other than `rating` (a finished book requires `title`, `author`, `coverUrl`, `review`, `dateFinishedEpochDay` and `updatedAt`; a wishlist book follows "Entry Status Validation"), or that contain unexpected fields. These limits MUST apply identically to personal books and list copies; a list copy is always a finished book ("List Copies Are Finished").
(Previously: the unit of the 5000-character review limit and the denial outcome were not stated; the want-to-read label "S4, S11 and S12" was unqualified.)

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
- THEN it is denied with `permission-denied`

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

### Requirement: Movie Data Validation

Rules MUST accept a finished movie write (personal or list copy; without `status` or with `status` `"finished"`) only with exactly the fields `title`, `director`, `review`, `dateWatchedEpochDay` and `updatedAt`, plus optionally `year`, `rating`, `posterUrl` and `status`, where: `title` and `director` are strings of at most 300 characters; `review` is a string of at most 5000 characters (Unicode code points, "Review Length Counts Characters"; a longer one is denied with `permission-denied`); `year`, when present, is an integer from 1888 to the server's current year plus one; `rating`, when present, is an integer from 1 to 10; `dateWatchedEpochDay` is an integer; `posterUrl`, when present, is a string of at most 300 characters that matches `https://image.tmdb.org/t/p/` followed by one or more letters, digits, `/`, `_`, `.` or `-` and nothing else (HTTPS only, host exactly `image.tmdb.org`, no query, fragment, userinfo, backslash or whitespace); and `updatedAt` equals the request time. A wishlist movie (personal only) follows "Entry Status Validation" with the same `title`, `director`, `year`, `posterUrl` and `updatedAt` checks. Any other field, a missing required field of its status, a null `year`, `rating` or `posterUrl`, or a wrong type MUST be denied.
(Previously: the unit of the 5000-character review limit and the denial outcome were not stated.)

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
