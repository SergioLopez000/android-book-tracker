# Delta for Cloud Book Sync

## ADDED Requirements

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

## MODIFIED Requirements

### Requirement: Client-Side Filter and Sort

The system MUST apply minimum-rating, date-range filters and date/rating sorts on the client over the synced data. The minimum-rating filter uses the 1–10 scale and excludes unrated books whenever a minimum is set. The rating sort places unrated books last.

The sort MUST be deterministic. Under the date sort, ties are broken by title ascending, then id ascending. Under the rating sort, ties on rating (including two unrated books) are broken by date finished descending, then title ascending, then id ascending, so equal books keep a stable order across devices and reloads.
(Previously: ratings on the 0.5–5 scale; rating-sort ties broken by title then id; "the same results as the previous local implementation".)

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
