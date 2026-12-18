# Movie Library Specification

## Purpose

List, sort, filter, search, rate-badge and delete persisted watched movies, mirroring the book library with movie fields.

## Requirements

### Requirement: List Movies

The movie library MUST display all movies of the signed-in user (from cloud storage or its offline cache). Each row MUST show the movie's poster at the start of the row when the movie has a stored poster URL, otherwise a placeholder of the same size (see below); the title; the director and the year joined by " · " (only the parts that are set; the line is omitted when both are empty); "Watched " followed by the date watched as `yyyy-MM-dd`; the `rating-scale` band badge (the unrated badge when there is no rating); and the review when it is not empty. Each row MUST offer "Remove" and MUST open the movie's edit screen when tapped. The movie library MUST offer an "Add movie" action. With no movies, the screen MUST show "No movies yet. Add one to get started." instead of a list, with no error and no endless spinner. The poster image MUST be loaded only when its URL is `https` and its host is exactly `image.tmdb.org`; for any other value (or none) the placeholder MUST be shown and no image request MUST be made. The poster MUST be decorative for TalkBack (the row's text already announces the movie) and a failed load MUST show the placeholder, never an error.

#### Scenario: Movies present
- GIVEN a movie "Past Lives" by "Celine Song", year 2023, rated 8, watched 2025-02-22, with review "Quiet and precise."
- WHEN the user opens the movie library
- THEN its row shows "Past Lives", "Celine Song · 2023", "Watched 2025-02-22", the badge "Rating 8 of 10" and "Quiet and precise."

#### Scenario: Poster shown in the list
- GIVEN a movie with the poster URL `https://image.tmdb.org/t/p/w185/abc.jpg`
- WHEN the movie library is shown
- THEN its row shows that poster AND TalkBack does not announce a separate image for it

#### Scenario: Movie without poster
- GIVEN a movie stored without a poster URL
- WHEN the movie library is shown
- THEN its row shows the placeholder and no image request is made

#### Scenario: Poster from another host ignored
- GIVEN a stored poster URL `http://image.tmdb.org/x.jpg`, `https://evil.example/x.jpg` or `https://image.tmdb.org.evil.example/x.jpg`
- WHEN the movie library is shown
- THEN the row shows the placeholder AND no image request is made for it

#### Scenario: Poster fails to load
- GIVEN a valid poster URL whose image cannot be loaded (offline)
- WHEN the row is shown
- THEN the placeholder is shown and the row stays usable

#### Scenario: Partial secondary line
- GIVEN a movie with director "" and year 1999, and another with director "Agnès Varda" and no year
- WHEN the movie library is shown
- THEN the first row shows "1999" and the second "Agnès Varda"

#### Scenario: Empty movie library
- GIVEN the user has no movies
- WHEN the user opens the movie library
- THEN "No movies yet. Add one to get started." is shown together with the "Add movie" action, and no spinner remains

#### Scenario: Movies separate from books
- GIVEN the user has books and no movies
- WHEN the user opens the movie library
- THEN no book is shown and the empty state is shown

#### Scenario: Offline movie library
- GIVEN movies were synced earlier and the device is offline
- WHEN the user opens the movie library
- THEN the cached movies are shown
(Previously: no poster in the row; "No metadata lookup is involved".)

### Requirement: Sort Movies

The movie library MUST show a "Sort by" control with exactly two single-select options, "Date" (date watched, most recent first, the default) and "Rating". Sorting by rating MUST order rated movies from highest to lowest, MUST place unrated movies last, and MUST order equal ratings (or two unrated movies) by date watched, most recent first. Remaining ties MUST be broken by title ascending, then id ascending. Each option MUST announce its selected state. The sort MUST combine with the filters without changing the count line.

#### Scenario: Default date sort
- GIVEN movies watched on 2025-01-10, 2025-03-02 and 2025-02-01
- WHEN the movie library opens
- THEN they appear 2025-03-02, 2025-02-01, 2025-01-10 and "Date" is announced as selected

#### Scenario: Rating sort with unrated last
- GIVEN movies rated 3, 9 and 6 and one unrated movie
- WHEN the user selects "Rating"
- THEN they appear 9, 6, 3, then the unrated movie

#### Scenario: Equal ratings by date watched
- GIVEN two movies rated 7, watched on 2025-01-10 and 2025-03-02
- WHEN the list is sorted by rating
- THEN the movie watched on 2025-03-02 appears first

### Requirement: Filter Movies by Date Range

The movie library MUST offer three mutually exclusive date-range options on the date watched, "Last Month" (the last 30 days), "Last Year" (the last 365 days) and "All Time" (the default), labelled as the "Date watched" group, exactly as the book library does on the date finished.

#### Scenario: Last month
- GIVEN movies watched 10 days ago and 40 days ago
- WHEN the user selects "Last Month"
- THEN only the movie watched 10 days ago is shown

#### Scenario: All time by default
- GIVEN movies watched 10 days ago and 400 days ago
- WHEN the movie library opens
- THEN both are shown and "All Time" is selected

### Requirement: Filter Movies by Minimum Rating

The movie library MUST show a "Minimum rating" control with exactly "All" (the default), "5+" and "8+" on the 1–10 scale. "5+" MUST keep movies rated 5 or more and "8+" movies rated 8 or more; both MUST hide unrated movies. Each option MUST announce its selected state. The date range and the minimum rating MUST apply together (AND). While the search query is blank, the count line MUST read "M movies" with "All" and "N of M movies rated 5+" (or "8+") otherwise, where M is the number after the date-range filter and N the number shown; when M is 1 the noun MUST be singular ("1 movie", "1 of 1 movie rated 5+"). The count line MUST be a polite live region. When the minimum rating leaves no movie and the search query is blank, the screen MUST show "No movies match this minimum rating. Choose All to see all your movies." instead of the empty-library message.

#### Scenario: Count line
- GIVEN six movies in the current date range, two of them rated 8 or more, and a blank query
- WHEN the user selects "8+"
- THEN the count line reads "2 of 6 movies rated 8+" and TalkBack announces it
- AND WHEN the user selects "All" it reads "6 movies"

#### Scenario: Singular noun
- GIVEN exactly one movie in the current date range
- WHEN the movie library is shown with "All"
- THEN the count line reads "1 movie"

#### Scenario: Filter yields no matches
- GIVEN no movie is rated 8 or more and the query is blank
- WHEN the user selects "8+"
- THEN "No movies match this minimum rating. Choose All to see all your movies." is shown, not the empty-library message

#### Scenario: AND with the date range
- GIVEN "Last Month" is selected and movies watched 10 days ago rated 9 and 40 days ago rated 10
- WHEN the user selects "8+"
- THEN only the movie watched 10 days ago is shown

### Requirement: Search Movies

The movie library MUST offer the top-bar search of `book-search` ("Top-Bar Search Field", "No-Matches Message" behavior) over movies. A movie MUST match when its title or its director contains the trimmed query, with the folding rules of `book-search` "Match by Title or Author" (case- and accent-insensitive, "ñ" distinct from "n", blank query matches all, order kept); the year and the review MUST NOT be searched. The search MUST combine with the date range and the minimum rating (AND) and keep the sort. While the query is not blank, the count line MUST read "N of M movies matching the search", or "N of M movies rated 5+ matching the search" (or "8+") with a minimum, with the singular noun when M is 1; and when no movie matches, the screen MUST show "No movies match your search." instead of any other empty message. Opening a movie MUST close the search first. The magnifier MUST be labelled "Search movies", the field "Search by title or director" (also its placeholder) and the close action "Close search".

#### Scenario: Search by director
- GIVEN movies by "Denis Villeneuve" and "Celine Song"
- WHEN the user opens the search and types "villeneuve"
- THEN only the movie by "Denis Villeneuve" is shown

#### Scenario: Accent-insensitive title
- GIVEN a movie titled "Amélie"
- WHEN the user searches "AMELIE"
- THEN the movie is shown

#### Scenario: Year not searched
- GIVEN a movie from 2023 whose title and director do not contain "2023"
- WHEN the user searches "2023"
- THEN "No movies match your search." is shown

#### Scenario: Count line while searching
- GIVEN six movies in range, two matching "past", and minimum rating "All"
- WHEN the user searches "past"
- THEN the count line reads "2 of 6 movies matching the search"

#### Scenario: Labels announced
- GIVEN TalkBack is on and the movie library is shown
- WHEN the user moves through the bar before and after opening the search
- THEN it announces "Search movies", then "Search by title or director" (edit field) and "Close search"

#### Scenario: Book search unchanged
- GIVEN the book library is shown
- WHEN the user moves to its magnifier
- THEN TalkBack still announces "Search books"

### Requirement: Delete Movie Entry

Tapping "Remove" on a movie MUST open a confirmation titled "Delete movie?" with the text "Remove \"{title}\" from your movies? This cannot be undone." and the actions "Delete" and "Cancel". "Delete" MUST remove the movie; "Cancel" MUST keep it. The delete MUST complete without waiting for the server.

#### Scenario: Delete confirmed
- GIVEN a movie "Napoleon"
- WHEN the user taps "Remove" and confirms "Delete"
- THEN "Napoleon" is no longer shown

#### Scenario: Delete cancelled
- GIVEN the delete confirmation for "Napoleon" is open
- WHEN the user taps "Cancel"
- THEN "Napoleon" is still shown

### Requirement: Movie Library Tags

The movie library MUST carry the tags of `book-library` with the `movie_list` screen prefix: `movie_list` (list), `movie_list_add_button`, `movie_list_loading`, `movie_list_empty_state`, `movie_list_filter_empty`, `movie_list_count`, `movie_list_search_button`, `movie_list_search_field`, `movie_list_search_close_button`, `movie_list_search_empty`, `movie_list_filter_<range>`, `movie_list_min_rating_<option>`, `movie_list_sort_<sort>`, `movie_list_item_<id>`, `movie_list_remove_button_<id>`, `movie_list_rating_badge_<id>`, `movie_list_poster_<id>` (the poster or its placeholder), `movie_list_delete_dialog`, `movie_list_delete_confirm_button` and `movie_list_delete_cancel_button`, where `<id>` is the movie's String id and the option names are the lowercased Kotlin enum names.

#### Scenario: Movie list tagged
- GIVEN the e2e build type showing the movie library with one movie
- WHEN the semantics tree is inspected
- THEN the list, the add action, each filter, sort and minimum-rating option, the count line, the movie item, its rating badge and its poster expose the tags above as resource ids
(Previously: no poster tag.)

### Requirement: Library Controls Scroll With the List

The movie library's controls (the add action, the date-range filter, the sort, the minimum-rating filter and the count line) MUST be the header of the movie list and scroll with it, so that on a small phone the list is never reduced to the space left by fixed controls. The movie rows, the empty state, the no-matches message MUST appear below that header in the same scrolling list, and every control MUST keep its test tag and behavior.

#### Scenario: Controls scroll away
- GIVEN a movie library with enough movies to fill the screen on a 320dp-wide, 640dp-tall display
- WHEN the user scrolls the list up
- THEN the add action, the date range, the sort, the minimum rating and the count line scroll out of view with the list

#### Scenario: First row visible on a small phone
- GIVEN a movie library with one movie on a 320dp-wide, 640dp-tall display and the bottom navigation bar
- WHEN the library is shown
- THEN the first movie row is visible together with the controls

#### Scenario: Empty state below the controls
- GIVEN a movie library with no movies
- WHEN the library is shown
- THEN the controls are shown and the empty state appears below them
