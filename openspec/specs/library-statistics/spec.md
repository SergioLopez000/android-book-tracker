# Library Statistics Specification

## Purpose

Show, per section (books and movies, counted separately), how many entries were finished or watched in each year, as a count with a proportional bar, opened from a top-bar icon; years without entries are hidden.

## Requirements

### Requirement: Per-Year Count

The Statistics screen of a section MUST show one row per year in which the section has at least one entry. A row MUST show the year, the number of entries of that year and a bar. The year of an entry MUST be the year of its date finished (books) or its date watched (movies). Rows MUST be ordered from the most recent year to the oldest. A year with no entries MUST NOT be shown, including years between the oldest and the most recent shown year and the current year when it has no entries.

#### Scenario: Counts per year
- GIVEN three books finished on 2024-01-05, 2024-12-31 and 2023-06-01
- WHEN the user opens the Book statistics
- THEN two rows are shown: 2024 with 2, then 2023 with 1

#### Scenario: Years without entries hidden
- GIVEN movies watched in 2024 and in 2020 only
- WHEN the user opens the Movie statistics
- THEN only the rows 2024 and 2020 are shown, and none for 2021, 2022, 2023 or the current year if it is not among them

#### Scenario: Year boundary
- GIVEN a book finished on 2024-12-31 and another on 2025-01-01
- WHEN the user opens the Book statistics
- THEN the rows are 2025 with 1 and 2024 with 1

#### Scenario: Most recent year first
- GIVEN books finished in 2021, 2024 and 2022 in that order of entry
- WHEN the user opens the Book statistics
- THEN the rows read 2024, 2022, 2021 from top to bottom

### Requirement: Statistics Count All Entries of the Section

The statistics of a section MUST count every finished entry of that section (read books, watched movies), including entries stored without a status, and MUST NOT count "Want to read" or "Want to watch" entries (S8). The count MUST be independent of the selected tab and of the date range, minimum rating, sort and search currently selected on its list. Changing the list's controls or tab MUST NOT change the statistics. Entries added, edited, removed, marked as finished or moved back to the wishlist MUST be reflected the next time the screen is shown and while it is shown.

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

### Requirement: Separate Book and Movie Statistics

Books and movies MUST be counted separately: the Book statistics MUST count only books and the Movie statistics MUST count only movies, and no screen MUST show a combined total.

#### Scenario: Movie not in book statistics
- GIVEN one book finished in 2024 and two movies watched in 2024
- WHEN the user opens the Book statistics and then the Movie statistics
- THEN the Book statistics show 2024 with 1 and the Movie statistics show 2024 with 2

#### Scenario: No combined total
- GIVEN books and movies exist
- WHEN either Statistics screen is shown
- THEN no total mixing both sections is shown

### Requirement: Proportional Bars

Each row's bar MUST have a width proportional to the row's count relative to the busiest year of the same section: the row with the highest count MUST have the longest bar, a row with half that count MUST have a bar half as long, and every shown row MUST have a visible bar (a small minimum width).

#### Scenario: Bar proportions
- GIVEN 2024 with 12 entries and 2023 with 6 entries
- WHEN the statistics are shown
- THEN the 2024 bar fills the bar track and the 2023 bar is half as wide

#### Scenario: Single year
- GIVEN only 2024 with 3 entries
- WHEN the statistics are shown
- THEN the 2024 bar fills the bar track

#### Scenario: Smallest year visible
- GIVEN 2024 with 100 entries and 2020 with 1 entry
- WHEN the statistics are shown
- THEN the 2020 bar is still visible

### Requirement: Empty Statistics

When a section has no entries, its Statistics screen MUST show no rows and an English message saying there is nothing to count yet: "No books to count yet. Add one to see your statistics." for books and "No movies to count yet. Add one to see your statistics." for movies. While the entries are loading the screen MUST show a progress indicator and neither rows nor the message.

#### Scenario: No books
- GIVEN no books
- WHEN the user opens the Book statistics
- THEN "No books to count yet. Add one to see your statistics." is shown and no row is shown

#### Scenario: No movies
- GIVEN movies exist but no books
- WHEN the user opens the Book statistics
- THEN the books message is shown

#### Scenario: Loading
- GIVEN the entries have not loaded yet
- WHEN the screen is shown
- THEN a progress indicator is shown and the empty message is not

### Requirement: Statistics Top-Bar Action

The top bar of the book library and of the movie library MUST show a statistics icon next to the search magnifier, placed before (to the left of) the magnifier, with the accessibility label "Show book statistics" and "Show movie statistics" respectively. It MUST be shown even when the section is empty. While the library's search is open the icon MUST NOT be shown (only "Close search" is). Activating it MUST open the Statistics screen of that section. No other screen MUST show the icon.

#### Scenario: Icon in the book library
- GIVEN the book library
- WHEN it is shown
- THEN the top bar shows the statistics icon labeled "Show book statistics" before the search magnifier

#### Scenario: Open book statistics
- GIVEN the book library
- WHEN the user taps the statistics icon
- THEN the Book statistics screen is shown with the top bar title "Book statistics"

#### Scenario: Open movie statistics
- GIVEN the movie library
- WHEN the user taps the statistics icon
- THEN the Movie statistics screen is shown with the top bar title "Movie statistics"

#### Scenario: Icon with an empty section
- GIVEN no books
- WHEN the book library is shown
- THEN the statistics icon is shown

#### Scenario: Icon hidden while searching
- GIVEN the book library
- WHEN the user opens the search
- THEN the statistics icon is not shown and "Close search" is

#### Scenario: Icon not on other screens
- GIVEN the lists screen or an edit screen
- WHEN the top bar is shown
- THEN no statistics icon is shown

### Requirement: Statistics Navigation

The Statistics screens MUST NOT show the bottom navigation bar. The system Back and a visible "Back" button on the screen MUST return to the library the user came from, with that library's date range, sort, minimum rating, search and scroll position unchanged.

#### Scenario: No bottom bar
- GIVEN the book library with the bottom bar
- WHEN the user opens the Book statistics
- THEN the bottom bar is not shown

#### Scenario: Back keeps the library state
- GIVEN the book library has "8+" selected
- WHEN the user opens the Book statistics and presses the system Back
- THEN the book library is shown with "8+" still selected and the bottom bar is back

#### Scenario: Back button
- GIVEN the Movie statistics
- WHEN the user taps "Back"
- THEN the movie library is shown

#### Scenario: Sort kept
- GIVEN the book library is sorted by "Rating"
- WHEN the user opens the Book statistics and taps "Back"
- THEN the book library is shown still sorted by "Rating"

### Requirement: Statistics Accessibility

Each row MUST be announced by TalkBack as a single item in the form "<year>: <count> <noun>", with "book"/"books" or "movie"/"movies" chosen by whether the count is 1, for example "2024: 12 books", "2023: 1 book", "2024: 3 movies". The row MUST be exposed as one accessibility node that carries both its test tag and this description (its children are cleared), so the label reaches TalkBack and UI automation. Bars MUST be decorative (no separate announcement). The statistics icon, the "Back" button and the empty message MUST be reachable and announced with their text. The statistics screens MUST remain usable at a 320 dp width: year, bar and count MUST fit one line without clipping.

#### Scenario: Plural
- GIVEN 12 books finished in 2024
- WHEN TalkBack reaches the 2024 row
- THEN it announces "2024: 12 books"

#### Scenario: Singular
- GIVEN 1 book finished in 2023
- WHEN TalkBack reaches the 2023 row
- THEN it announces "2023: 1 book"

#### Scenario: Movies
- GIVEN 3 movies watched in 2024
- WHEN TalkBack reaches the 2024 row
- THEN it announces "2024: 3 movies"

#### Scenario: One announcement per row
- GIVEN a row with its bar
- WHEN TalkBack moves through the screen
- THEN the year, bar and count are not announced separately

### Requirement: Statistics Tags

The Book statistics MUST carry the tags `book_stats` (list), `book_stats_loading`, `book_stats_empty_state`, `book_stats_row_<year>`, `book_stats_bar_<year>`, `book_stats_count_<year>` and `book_stats_back_button`; the Movie statistics the same with the `movie_stats` prefix. The top-bar icons MUST carry `book_list_stats_button` and `movie_list_stats_button`. `<year>` is the four-digit year. Because each row is one merged accessibility node, only the row tag is exposed to the device as a resource id; the bar and count tags live in the Compose tree and are asserted in JVM tests. All of them MUST be mirrored in `e2e/src/pages/tags.ts`.

#### Scenario: Rows tagged
- GIVEN the e2e build type showing the Book statistics with books in 2024 and 2023
- WHEN the semantics tree is inspected
- THEN `book_stats`, `book_stats_row_2024`, `book_stats_row_2023` and `book_stats_back_button` are exposed as resource ids, each row node carries its content description, and `book_stats_bar_2024` and `book_stats_count_2024` exist in the unmerged Compose tree

#### Scenario: Empty and entry tags
- GIVEN no movies
- WHEN the Movie statistics are shown from the library whose icon is `movie_list_stats_button`
- THEN `movie_stats_empty_state` is exposed

#### Scenario: Tags mirrored
- GIVEN `e2e/src/pages/tags.ts`
- WHEN its unit tests run
- THEN every statistics tag equals the Kotlin value
