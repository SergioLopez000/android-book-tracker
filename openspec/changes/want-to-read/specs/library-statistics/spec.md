# Delta for Library Statistics

Issue #19. S8: "Excluyen los pendientes (recomendado: solo cuenta lo terminado)". Existing requirements are copied whole with their changes.

## MODIFIED Requirements

### Requirement: Statistics Count All Entries of the Section

The statistics of a section MUST count every finished entry of that section (read books, watched movies), including entries stored without a status, and MUST NOT count "Want to read" or "Want to watch" entries (S8). The count MUST be independent of the selected tab and of the date range, minimum rating, sort and search currently selected on its list. Changing the list's controls or tab MUST NOT change the statistics. Entries added, edited, removed, marked as finished or moved back to the wishlist MUST be reflected the next time the screen is shown and while it is shown.
(Previously: every entry of the section was counted; there was no status.)

#### Scenario: Filters do not apply
- GIVEN the Books list has "8+" selected and shows 1 of 5 read books
- WHEN the user opens the Book statistics
- THEN the rows add up to 5 books

#### Scenario: Search does not apply
- GIVEN the Books search is open with a query that matches 1 of 5 read books
- WHEN the user opens the Book statistics
- THEN the rows add up to 5 books

#### Scenario: Entry added while open
- GIVEN the Book statistics show 2024 with 2
- WHEN a book finished in 2024 is added
- THEN the 2024 row shows 3

#### Scenario: Wishlist not counted
- GIVEN 3 read books finished in 2025 and 4 want-to-read books
- WHEN the user opens the Book statistics
- THEN the only row is 2025 with 3

#### Scenario: Only wishlist entries
- GIVEN no watched movie and 2 want-to-watch movies
- WHEN the user opens the Movie statistics
- THEN "No movies to count yet. Add one to see your statistics." is shown and no row is shown

#### Scenario: Marking as finished counts
- GIVEN the Book statistics show 2026 with 1 and a want-to-read book "Kindred"
- WHEN "Kindred" is marked as read with a date in 2026
- THEN the 2026 row shows 2

#### Scenario: Moving back to the wishlist uncounts
- GIVEN the Movie statistics show 2025 with 2
- WHEN one of those movies is moved back to "Want to watch"
- THEN the 2025 row shows 1
