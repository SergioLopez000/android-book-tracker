# Delta for Book Library

Issue #17 (S5: "Se suma a los filtros y el contador la refleja"). Matching, field behavior, message text and labels come from `book-search`.

## ADDED Requirements

### Requirement: Search the Library
The library screen MUST offer the `book-search` top-bar search (S4: "Mis libros"). The search MUST apply together with the date-range and minimum-rating filters as an AND combination, and MUST keep the selected sort. While the query is not blank, the count line MUST count only the books shown: it MUST read "N of M books matching the search" with the minimum rating "All", and "N of M books rated 5+ matching the search" (or "8+") with a minimum, where M is the number of books after the date-range filter and N the number shown; when M is 1 the noun MUST be singular ("1 of 1 book matching the search"). The count line MUST stay a polite live region. While the query is not blank and no book is shown, the screen MUST show "No books match your search." (book-search "No-Matches Message") instead of the minimum-rating filter-empty message and the empty-library message. A blank query MUST leave the screen exactly as without a search.

#### Scenario: Search narrows the library
- GIVEN books by "Gabriel García Márquez", "Julio Cortázar" and "Isabel Allende"
- WHEN the user opens the search and types "garcia"
- THEN only the book by "Gabriel García Márquez" is shown

#### Scenario: AND with the date range and minimum rating
- GIVEN "Last Month" and "8+" are selected
- AND books finished within 30 days: "Cien años de soledad" rated 9, "Soledad compartida" rated 6, "Rayuela" rated 10; and "Soledad lejana" rated 10 finished 400 days ago
- WHEN the user searches "soledad"
- THEN only "Cien años de soledad" is shown

#### Scenario: Sort kept
- GIVEN "Rating" is selected in "Sort by" and the matching books are rated 4, 9 and unrated
- WHEN the user searches a query matching those three
- THEN they appear in the order 9, 4, unrated

#### Scenario: Count line with All
- GIVEN five books in the current date range, two of them matching "soledad", and minimum rating "All"
- WHEN the user searches "soledad"
- THEN the count line reads "2 of 5 books matching the search" and TalkBack announces it

#### Scenario: Count line with a minimum rating
- GIVEN five books in the current date range, three rated 5 or more, one of those matching "soledad"
- WHEN "5+" is selected and the user searches "soledad"
- THEN the count line reads "1 of 5 books rated 5+ matching the search"

#### Scenario: Count line restored on close
- GIVEN the count line reads "2 of 5 books matching the search"
- WHEN the user closes the search
- THEN the count line reads "5 books"

#### Scenario: No matches with a minimum rating
- GIVEN "8+" is selected and books rated 8 or more exist, none matching "zzz"
- WHEN the user searches "zzz"
- THEN "No books match your search." is shown, and neither "No books match this minimum rating. Choose All to see your whole library." nor "No books yet. Add one to get started." is shown

#### Scenario: Opening a book keeps the filters and drops the search
- GIVEN five books in the current date range, two of them rated 8 or more ("Cien años de soledad" and "Rayuela"), "8+" selected, and the search showing only "Cien años de soledad" for "soledad"
- WHEN the user opens "Cien años de soledad" and comes back without changes
- THEN the search is closed, "8+" is still selected, "Cien años de soledad" and "Rayuela" are shown and the count line reads "2 of 5 books rated 8+"

#### Scenario: Filters still apply after closing
- GIVEN "Last Month" is selected and the search is open with a query
- WHEN the user closes the search
- THEN the books finished within 30 days are shown and "Last Month" is still selected

## MODIFIED Requirements

### Requirement: Filter by Minimum Rating
The list screen MUST show a "Minimum rating" control with exactly three single-select options, "All", "5+" and "8+", on the 1–10 scale (S3: "when I set a minimum rating, then it uses the 1–10 scale"), with "All" selected by default. "5+" MUST keep books rated 5 or more and "8+" books rated 8 or more; both MUST hide unrated books. "All" MUST show every book, rated or not (L7). Each option MUST announce its selected state. When a date-range filter is also active, both constraints MUST apply simultaneously (AND). When the minimum-rating filter leaves no book and the search query is blank, the screen MUST show "No books match this minimum rating. Choose All to see your whole library." instead of the empty-library message. While the search query is blank and a minimum-rating option other than "All" is selected, the screen MUST show a count line "N of M books rated 5+" (or "8+"), where M is the number of books after the date-range filter and N the number shown, exposed as a polite live region so TalkBack announces it when it changes; with "All" it MUST show "M books". When M is 1 the noun MUST be singular ("1 book", "1 of 1 book rated 5+"). While the search query is not blank, the count line and the empty message follow "Search the Library".
(Previously: the filter-empty message and the count line had no condition on a search query, because no search existed.)

#### Scenario: Default is All
- GIVEN no option has been explicitly selected
- WHEN the library screen opens
- THEN "All" is selected and rated and unrated books are shown

#### Scenario: Filter narrows results
- GIVEN books rated 3, 6 and 9 and one unrated book
- WHEN the user selects "5+"
- THEN only the books rated 6 and 9 are shown

#### Scenario: Eight plus
- GIVEN books rated 7, 8 and 10 and one unrated book
- WHEN the user selects "8+"
- THEN only the books rated 8 and 10 are shown

#### Scenario: Back to All
- GIVEN "8+" is selected
- WHEN the user selects "All"
- THEN every book is shown again, including unrated books

#### Scenario: Filter yields no matches
- GIVEN no book is rated 8 or more and the search query is blank
- WHEN the user selects "8+"
- THEN the message "No books match this minimum rating. Choose All to see your whole library." is shown, not an error and not the empty-library message

#### Scenario: Count line
- GIVEN five books in the current date range, three of them rated 5 or more, and a blank search query
- WHEN the user selects "5+"
- THEN the count line reads "3 of 5 books rated 5+" and TalkBack announces it (polite live region)
- AND WHEN the user selects "All" the count line reads "5 books"
