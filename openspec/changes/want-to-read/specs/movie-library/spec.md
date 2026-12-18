# Delta for Movie Library

Issue #19. S1 (wishlist separate from finished items); S7 ("Pestañas Leídos / Pendientes dentro de cada sección: Libros y Películas"); S9 ("Busca en la pestaña actual"); S11 (no status = finished); S14 (texts "Watched" / "Want to watch", "Mark as watched": "Sí, así"); S15 (wishlist ordered by date added: "Por fecha de alta", replacing the title order); S16 ("Más antiguo primero (cola)": oldest first). Existing requirements are copied whole with their changes.

## MODIFIED Requirements

### Requirement: List Movies

The Watched tab of the movie library MUST display all watched (finished) movies of the signed-in user (from cloud storage or its offline cache); a movie stored without a status MUST be shown as watched (S11) and "Want to watch" movies MUST NOT be shown in it. Each row MUST show the movie's poster at the start of the row when the movie has a stored poster URL, otherwise a placeholder of the same size (see below); the title; the director and the year joined by " · " (only the parts that are set; the line is omitted when both are empty); "Watched " followed by the date watched as `yyyy-MM-dd`; the `rating-scale` band badge (the unrated badge when there is no rating); and the review when it is not empty. Each row MUST offer "Remove" and MUST open the movie's edit screen when tapped. The movie library MUST offer an "Add movie" action. With no watched movies, the Watched tab MUST show "No movies yet. Add one to get started." instead of a list, with no error and no endless spinner. The poster image MUST be loaded only when its URL is `https` and its host is exactly `image.tmdb.org`; for any other value (or none) the placeholder MUST be shown and no image request MUST be made. The poster MUST be decorative for TalkBack (the row's text already announces the movie) and a failed load MUST show the placeholder, never an error. Every other requirement of this capability (sort, filters, search, delete, controls) applies to the Watched tab unchanged.
(Previously: the movie library displayed all movies; there was no status.)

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

#### Scenario: Existing movies stay watched
- GIVEN movies stored before this change (no status field)
- WHEN the user opens the movie library
- THEN they are shown in the Watched tab exactly as before

#### Scenario: Wishlist movies not in Watched
- GIVEN a watched movie "Past Lives" and a want-to-watch movie "Perfect Days"
- WHEN the Watched tab is shown
- THEN "Past Lives" is shown and "Perfect Days" is not

## ADDED Requirements

### Requirement: Movie Library Tabs

The movie library MUST show two tabs at the top of its content, below the top app bar: "Watched" and "Want to watch", in this order (S7). "Watched" MUST be selected when the app starts. Each tab MUST announce its label, the tab role and whether it is selected. Selecting a tab MUST show only the movies of that status. The selected tab MUST be kept when the user opens a movie, the statistics or another section and comes back. The tabs MUST stay visible while the list scrolls. On a 320dp-wide, 640dp-tall display with the bottom navigation bar, the first movie row MUST stay visible together with the tabs and the controls.

#### Scenario: Switch to Want to watch
- GIVEN a watched movie "Past Lives" and a want-to-watch movie "Perfect Days"
- WHEN the user selects "Want to watch"
- THEN "Perfect Days" is shown and "Past Lives" is not

#### Scenario: Tab kept after switching sections
- GIVEN the Want to watch tab is selected
- WHEN the user selects "Books" and then "Movies" in the bottom bar
- THEN the Want to watch tab is still selected

### Requirement: Want to Watch Tab

The Want to watch tab MUST list the user's want-to-watch movies as a queue, ordered by the date they were added to Want to watch, oldest first (S15, S16); movies with the same date added MUST be ordered by title ascending ignoring case, then by id. A movie whose date added is not yet known (saved but not yet confirmed by the server, for example while offline) or whose stored date added is missing or invalid MUST be shown last, as just added, after every movie with a known date added; several such movies MUST be ordered among themselves by title ascending ignoring case, then by id. The date added MUST only order the tab and MUST NOT be shown. Editing a want-to-watch movie MUST NOT change its position; a movie moved back from Watched MUST count as added at that moment and therefore go to the end of the queue. Each row MUST show the poster (or its placeholder, under the poster rules of "List Movies"), the title, the "director · year" line (only the parts that are set), a "Mark as watched" action (`movie-entry` "Mark a Movie as Watched") and "Remove" (the confirmation of "Delete Movie Entry"); it MUST NOT show a rating badge, a date or a review. Tapping a row MUST open the movie's edit form. The tab MUST offer "Add movie" (which starts the form with "Want to watch" selected) and the count line, and MUST NOT show the date-range, sort or minimum-rating controls; their selections MUST be kept for the Watched tab. The count line MUST read "N movies" (singular "1 movie"). With no want-to-watch movies the tab MUST show "Nothing in Want to watch yet. Add a movie you plan to watch." instead of a list.

#### Scenario: Wishlist row
- GIVEN a want-to-watch movie "Perfect Days" by "Wim Wenders", 2023
- WHEN the Want to watch tab is shown
- THEN its row shows the poster or placeholder, "Perfect Days", "Wim Wenders · 2023", "Mark as watched" and "Remove", and no badge or date

#### Scenario: Oldest added first
- GIVEN "Tár" was added to Want to watch first, then "aftersun", then "Monster"
- WHEN the tab is shown
- THEN they appear as "Tár", "aftersun", "Monster"

#### Scenario: Edit keeps the position
- GIVEN "Tár" is first in the tab
- WHEN the user sets its year to 2022 and saves
- THEN "Tár" is still first

#### Scenario: Back from Watched goes to the end of the queue
- GIVEN a watched movie "Napoleon" and want-to-watch movies added earlier
- WHEN the user moves "Napoleon" back to Want to watch
- THEN "Napoleon" is shown last in the Want to watch tab

#### Scenario: Not yet stamped shows last
- GIVEN the device is offline and the Want to watch tab shows two movies
- WHEN the user adds "Perfect Days" to Want to watch
- THEN "Perfect Days" is shown last, and stays last after the device reconnects

#### Scenario: Empty wishlist
- GIVEN no want-to-watch movie
- WHEN the user selects "Want to watch"
- THEN "Nothing in Want to watch yet. Add a movie you plan to watch." is shown together with "Add movie"

### Requirement: Search Movies Within the Current Tab

The movie search ("Search Movies") MUST search only the movies of the selected tab (S9). On the Want to watch tab, while the query is not blank, the count line MUST read "N of M movies matching the search", where M is the number of want-to-watch movies, and when nothing matches it MUST show "No movies match your search.". Switching tabs while the search is open MUST keep the query and apply it to the newly selected tab.

#### Scenario: Wishlist search by director
- GIVEN want-to-watch movies by "Wim Wenders" and "Céline Sciamma", and a watched movie by "Wim Wenders"
- WHEN the user searches "wenders" on the Want to watch tab
- THEN only the want-to-watch movie by "Wim Wenders" is shown and the count line reads "1 of 2 movies matching the search"

### Requirement: Movie Tab Tags

The tabs MUST carry `movie_list_tab_finished` and `movie_list_tab_wishlist`, and each "Mark as watched" action `movie_list_mark_finished_button_<id>` with the movie's String id. The other tags of "Movie Library Tags" keep their meaning on both tabs. These tags MUST be mirrored in `e2e/src/pages/tags.ts`.

#### Scenario: Tabs tagged
- GIVEN the e2e build type showing the Want to watch tab with one movie
- WHEN the semantics tree is inspected
- THEN `movie_list_tab_finished`, `movie_list_tab_wishlist`, `movie_list_item_<id>` and `movie_list_mark_finished_button_<id>` are exposed as resource ids
