# Delta for Movie Library

## MODIFIED Requirements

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

### Requirement: Movie Library Tags

The movie library MUST carry the tags of `book-library` with the `movie_list` screen prefix: `movie_list` (list), `movie_list_add_button`, `movie_list_loading`, `movie_list_empty_state`, `movie_list_filter_empty`, `movie_list_count`, `movie_list_search_button`, `movie_list_search_field`, `movie_list_search_close_button`, `movie_list_search_empty`, `movie_list_filter_<range>`, `movie_list_min_rating_<option>`, `movie_list_sort_<sort>`, `movie_list_item_<id>`, `movie_list_remove_button_<id>`, `movie_list_rating_badge_<id>`, `movie_list_poster_<id>` (the poster or its placeholder), `movie_list_delete_dialog`, `movie_list_delete_confirm_button` and `movie_list_delete_cancel_button`, where `<id>` is the movie's String id and the option names are the lowercased Kotlin enum names.

#### Scenario: Movie list tagged
- GIVEN the e2e build type showing the movie library with one movie
- WHEN the semantics tree is inspected
- THEN the list, the add action, each filter, sort and minimum-rating option, the count line, the movie item, its rating badge and its poster expose the tags above as resource ids
(Previously: no poster tag.)
