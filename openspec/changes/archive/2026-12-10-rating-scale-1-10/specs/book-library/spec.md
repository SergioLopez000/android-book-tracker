# Delta for Book Library

## MODIFIED Requirements

### Requirement: List Read Books

The system MUST display all books of the signed-in user (from cloud storage or its offline cache), rendering each entry's cover via the shared cover-image component and its rating via the `rating-scale` band badge (unrated books show the unrated badge).
(Previously: rendered the rating via the graphical star-rating component.)

#### Scenario: Books present
- GIVEN one or more books belong to the signed-in user
- WHEN the user opens the library screen
- THEN each book's title, author, cover image, rating badge and date finished are shown

#### Scenario: Empty library
- GIVEN the user has no books
- WHEN the user opens the library screen
- THEN an empty-state message is shown instead of a list
- AND no crash or indefinite loading spinner occurs

#### Scenario: Missing or failed cover image
- GIVEN a book has `coverUrl == null`, or a non-null `coverUrl` that fails to load
- WHEN rendered in the list
- THEN a placeholder/fallback cover is shown instead of a broken image or blank space

#### Scenario: Offline library
- GIVEN books were synced earlier and the device is offline
- WHEN the user opens the library screen
- THEN the cached books are shown and no indefinite loading spinner occurs

### Requirement: Sort Book List
The system MUST allow sorting the list by date finished and by rating. Sorting by rating MUST order rated books from highest to lowest, MUST place unrated books last (L7), and MUST order books with equal rating (or both unrated) by date finished, most recent first.
(Previously: "by date finished and by rating, ascending or descending", with no rule for unrated books or ties.)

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

### Requirement: Filter by Minimum Rating
The list screen MUST show a "Minimum rating" control with exactly three single-select options, "All", "5+" and "8+", on the 1–10 scale (S3: "when I set a minimum rating, then it uses the 1–10 scale"), with "All" selected by default. "5+" MUST keep books rated 5 or more and "8+" books rated 8 or more; both MUST hide unrated books. "All" MUST show every book, rated or not (L7). Each option MUST announce its selected state. When a date-range filter is also active, both constraints MUST apply simultaneously (AND). When the minimum-rating filter leaves no book, the screen MUST show "No books match this minimum rating. Choose All to see your whole library." instead of the empty-library message. While a minimum-rating option other than "All" is selected, the screen MUST show a count line "N of M books rated 5+" (or "8+"), where M is the number of books after the date-range filter and N the number shown, exposed as a polite live region so TalkBack announces it when it changes; with "All" it MUST show "M books". When M is 1 the noun MUST be singular ("1 book", "1 of 1 book rated 5+").
(Previously: `rating >= selectedMinimum` on the 0.5–5 scale, with no control rendered on the list screen.)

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
- GIVEN no book is rated 8 or more
- WHEN the user selects "8+"
- THEN the message "No books match this minimum rating. Choose All to see your whole library." is shown, not an error and not the empty-library message

#### Scenario: Count line
- GIVEN five books in the current date range, three of them rated 5 or more
- WHEN the user selects "5+"
- THEN the count line reads "3 of 5 books rated 5+" and TalkBack announces it (polite live region)
- AND WHEN the user selects "All" the count line reads "5 books"

### Requirement: Combine Date-Range and Minimum-Rating Filters
The system MUST apply the date-range filter and minimum-rating filter as an AND combination when both are active.
(Previously: example values on the 0.5–5 scale.)

#### Scenario: Both filters narrow results together
- GIVEN books with varying ratings and dates
- WHEN the user selects "8+" AND "último mes"
- THEN only books rated 8 or more AND finished within 30 days are shown

#### Scenario: Combination yields zero results
- GIVEN no persisted book satisfies both active constraints
- WHEN both filters are applied
- THEN an empty-result message is shown, not an error
