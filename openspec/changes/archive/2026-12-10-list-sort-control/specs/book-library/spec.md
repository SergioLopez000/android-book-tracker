# Delta for Book Library

## MODIFIED Requirements

### Requirement: Sort Book List
The system MUST allow sorting the list by date finished and by rating. Sorting by date finished MUST order books most recent first. Sorting by rating MUST order rated books from highest to lowest, MUST place unrated books last (L7), and MUST order books with equal rating (or both unrated) by date finished, most recent first. The list screen MUST show a "Sort by" control with exactly two single-select options, "Date" (date finished, the default) and "Rating"; each option MUST announce its selected state. The sort MUST combine with the date-range and minimum-rating filters without changing the count line. Only descending orders are offered (#16).
(Previously: no sort control was rendered on the list screen, so the rating sort could not be reached.)

#### Scenario: Sort by date finished
- GIVEN multiple books with different `dateFinished` values
- WHEN the user selects "sort by date"
- THEN books are ordered by `dateFinished`

#### Scenario: Sort by rating
- GIVEN books rated 3, 9 and 6
- WHEN the user selects "sort by rating"
- THEN they appear in the order 9, 6, 3

#### Scenario: Unrated last
- GIVEN books rated 5 and 8 and one unrated book
- WHEN the list is sorted by rating
- THEN the unrated book appears after the books rated 8 and 5

#### Scenario: Equal ratings by date finished
- GIVEN two books rated 7, finished on 2025-01-10 and 2025-03-02
- WHEN the list is sorted by rating
- THEN the book finished on 2025-03-02 appears first

#### Scenario: Choose the rating sort
- GIVEN the library screen is open with "Date" selected by default
- WHEN the user selects "Rating" in the "Sort by" control
- THEN "Rating" is announced as selected and "Date" as not selected
- AND the books are ordered highest rating first, unrated last
- AND the active date-range and minimum-rating filters and the count line are unchanged
