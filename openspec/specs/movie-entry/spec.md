# Movie Entry Specification

## Purpose

Add and edit a watched movie (title, director, year, rating 1–10, review, date watched) by manual entry, optionally prefilled from a TMDB title lookup through the `metadata-proxy` callable `searchMovieMetadata` (title, year and an optional stored poster URL from `image.tmdb.org`; the director stays manual).

## Requirements

### Requirement: Add Movie Manually

The system MUST let the user add a movie by typing its data in a form with the fields "Title", "Director", "Year", "Date watched", "Rating" (the `rating-scale` stepped slider with its readout and "Clear" action) and "Comment" (the review), and the actions "Cancel" and "Save". A new movie MUST start unrated, with empty text fields and today as the date watched. Saving MUST work without network connectivity, MUST NOT wait for server acknowledgement, MUST assign a client-generated UUID String id and MUST return to the movie library, where the movie is shown.

#### Scenario: Manual entry
- GIVEN the movie library
- WHEN the user taps "Add movie", types title "Past Lives", director "Celine Song", year "2023", sets rating 8, types a comment and saves
- THEN the movie library shows "Past Lives" with "Celine Song · 2023" and "Rating 8 of 10"

#### Scenario: Offline save
- GIVEN the device has no network connectivity
- WHEN the user saves a new movie
- THEN the save returns promptly, the movie is shown, and it syncs when connectivity returns

#### Scenario: Id assigned
- GIVEN a manual save
- WHEN it completes
- THEN the movie has a non-empty String id

#### Scenario: Unrated save
- GIVEN a new movie with a title and no rating set
- WHEN the user saves
- THEN the movie is saved unrated and its row shows "Not rated"

### Requirement: Validate Movie Fields

Saving MUST be blocked, with the message shown under its field and nothing persisted, when: the title is empty or only spaces ("Title is required."); the year is set and is not a whole number from 1888 to the current year ("Year must be a whole number from 1888 to {current year}.", with the current year written out); the rating is outside 1..10 ("Rating must be a whole number from 1 to 10."); or the date watched is after today ("Date watched cannot be in the future."). The year field MUST accept only digits, at most four. The director and the comment MAY be empty. The same title MAY be saved more than once (re-watches), each entry with its own id.

#### Scenario: Blank title
- GIVEN the title is "   "
- WHEN the user saves
- THEN "Title is required." is shown and no movie is saved

#### Scenario: Year boundaries
- GIVEN the current year is 2026
- WHEN the user saves with year 1888, then with year 2026
- THEN both saves succeed
- AND WHEN the user saves with year 1887 or 2027 the message "Year must be a whole number from 1888 to 2026." is shown and nothing is saved

#### Scenario: Empty year and director
- GIVEN a title and empty director and year
- WHEN the user saves
- THEN the movie is saved without a director or a year

#### Scenario: Future date watched
- GIVEN a date watched of tomorrow reaches the save
- WHEN the user saves
- THEN "Date watched cannot be in the future." is shown and nothing is saved

#### Scenario: Same title twice
- GIVEN a movie titled "Dune" exists
- WHEN the user adds another "Dune" with another date watched
- THEN both are stored with distinct ids

### Requirement: Choose Date Watched

The "Date watched" field MUST show the date as `yyyy-MM-dd` and MUST NOT be typed into; tapping it, or its "Choose date watched" action, MUST open a date picker preset to the current value. Days after today MUST NOT be selectable. Confirming MUST set the field; dismissing MUST keep the previous date.

#### Scenario: Pick a past date
- GIVEN the add movie screen with today's date
- WHEN the user opens the picker, chooses 2025-02-22 and confirms
- THEN the field shows "2025-02-22" and saving stores that date

#### Scenario: Future days disabled
- GIVEN the picker is open
- WHEN the user looks at tomorrow
- THEN tomorrow cannot be selected

#### Scenario: Dismiss keeps the date
- GIVEN the field shows "2025-02-22"
- WHEN the user opens the picker and dismisses it
- THEN the field still shows "2025-02-22"

### Requirement: Edit Existing Movie

Tapping a movie MUST open the form filled with its stored values. Saving MUST replace the stored movie under the same id (last write wins), with no duplicate. When the movie no longer exists, the screen MUST show "This movie could not be found." and a "Back" action instead of the form.

#### Scenario: Edit rating and comment
- GIVEN a stored movie rated 6
- WHEN the user opens it, sets rating 9, changes the comment and saves
- THEN the library shows the movie with "Rating 9 of 10" and the new comment, with the same id

#### Scenario: Clear the rating
- GIVEN a stored movie rated 7
- WHEN the user taps "Clear" and saves
- THEN the movie shows "Not rated"

#### Scenario: Movie deleted elsewhere
- GIVEN a movie id that no longer exists
- WHEN its edit screen opens
- THEN "This movie could not be found." and "Back" are shown

### Requirement: Movie Entry Accessibility and Tags

The top app bar MUST read "Add movie" when adding and "Edit movie" when editing. Every field MUST be announced with its label; the year field MUST use a numeric keyboard; the rating slider MUST follow `rating-scale` "Rating Accessibility Text". The lookup controls (add screen only) MUST be announced as "Search by title" and "Search"; each result MUST be announced with its title (and year when known); the poster preview MUST be announced as "<title> poster" and its clear action as "Remove poster". The screen MUST carry the tags `movie_edit_title_field`, `movie_edit_director_field`, `movie_edit_year_field`, `movie_edit_date_field`, `movie_edit_date_dialog`, `movie_edit_date_confirm_button`, `movie_edit_rating_slider`, `movie_edit_rating_readout`, `movie_edit_rating_clear_button`, `movie_edit_review_field`, `movie_edit_cancel_button`, `movie_edit_save_button`, `movie_edit_not_found`, `movie_edit_not_found_back_button` and `movie_edit_error_<field>` (`title`, `year`, `rating`, `date_watched`), plus the lookup tags `movie_edit_search_field`, `movie_edit_search_button`, `movie_edit_search_status`, `movie_edit_search_result_<index>` (zero-based position), `movie_edit_poster` and `movie_edit_poster_clear_button`. The lookup tags MUST be mirrored in `e2e/src/pages/tags.ts`.
(Previously: no lookup tags or lookup announcements.)

#### Scenario: Labels announced
- GIVEN TalkBack is on and the add movie screen is shown
- WHEN the user moves through the form
- THEN it announces "Search by title", "Search", "Title", "Director", "Year", "Date watched", the rating slider ("Not rated"), "Comment", "Cancel" and "Save"

#### Scenario: Edit screen tagged
- GIVEN the e2e build type showing the add movie screen
- WHEN the semantics tree is inspected
- THEN every field, the rating slider and readout, the save action and the lookup field and button expose the tags above as resource ids

#### Scenario: Result and status tagged
- GIVEN the e2e build type after a search that returns two results
- WHEN the semantics tree is inspected
- THEN `movie_edit_search_result_0` and `movie_edit_search_result_1` are exposed, and `movie_edit_search_status` is exposed for the loading, empty and unavailable states

#### Scenario: Tags mirrored in e2e
- GIVEN `e2e/src/pages/tags.ts`
- WHEN the lookup tags are compared with the app
- THEN each lookup tag is present with the same value

### Requirement: Movie Metadata Lookup

The add movie screen MUST offer a title search that mirrors the book lookup: a field labelled "Search by title", a "Search" action, and a status or result list below them. The search MUST go only through the authenticated metadata-proxy callable `searchMovieMetadata`; the app MUST NOT call TMDB directly and MUST NOT contain a TMDB key or token. The search MUST be attempted only when a user is signed in; when signed out, or when the callable fails for any reason (provider failure, rate limit, invalid input, App Check rejection, unauthenticated, timeout, offline), the screen MUST show "Search unavailable. You can still enter the details manually." and manual entry MUST stay usable. An empty result list MUST show "No matches. You can still enter the details manually." While searching it MUST show "Searching…". Each result MUST show its title, its year when known, and its poster when known. Choosing a result MUST prefill "Title" and "Year" (only those the result has) and the movie's poster URL, without locking them, and MUST show the poster as a preview in the form; "Director" is never prefilled (the lookup does not return it) and stays manual; the user MAY edit every field before saving. A poster MUST be loaded only from `https://image.tmdb.org` over HTTPS; any other host or scheme MUST be ignored (no image shown and the URL is not kept). The chosen poster URL is stored with the movie (see "Movie Poster URL"). A query shorter than 2 or longer than 200 characters after trimming MUST NOT call the callable; these client bounds MUST equal the server's configured lower and upper bounds of the metadata-proxy requirement "Input Validation", and a change to either side MUST change both.

#### Scenario: Search prefills the form
- GIVEN a signed-in user on the add movie screen and the proxy returns "Alien" 1979 and a poster
- WHEN the user searches "alien" and chooses the result
- THEN "Title" is "Alien", "Year" is "1979", "Director" keeps its current content, the poster preview is shown, and every field is still editable

#### Scenario: Partial result prefills only what exists
- GIVEN a result with only a title
- WHEN the user chooses it
- THEN only "Title" is prefilled and "Year", "Director" and the poster keep their current content

#### Scenario: Signed out
- GIVEN no user is signed in
- WHEN the user searches
- THEN the callable is not invoked AND "Search unavailable. You can still enter the details manually." is shown AND the form stays usable

#### Scenario: Callable failure degrades
- GIVEN the callable fails with any error or the device is offline
- WHEN the user searches
- THEN "Search unavailable. You can still enter the details manually." is shown AND the user can still save a movie typed by hand

#### Scenario: No matches
- GIVEN the proxy returns no items
- WHEN the search completes
- THEN "No matches. You can still enter the details manually." is shown

#### Scenario: Poster from another host ignored
- GIVEN a result whose poster URL is `http://image.tmdb.org/x.jpg` or `https://evil.example/x.jpg`
- WHEN the result is shown or chosen
- THEN no image is loaded from that URL

#### Scenario: Query bounds
- GIVEN the search field holds one character, or 201 characters
- WHEN the user taps "Search"
- THEN the callable is not invoked

#### Scenario: No key in the app
- GIVEN the release build
- WHEN its contents are inspected
- THEN no TMDB key, token or API host (`api.themoviedb.org`) is present

### Requirement: Movie Poster URL

A movie MAY carry one optional poster URL. The URL MUST be set only by choosing a lookup result and MUST be an `https://image.tmdb.org/` URL; a value that is not (another scheme or host, blank) MUST NOT be stored. When set, the add and edit screens MUST show the poster preview (announced as "<title> poster", tag `movie_edit_poster`) and a "Remove poster" action (tag `movie_edit_poster_clear_button`) that clears it. Saving MUST store the URL with the movie, and saving without one MUST store no poster field. Editing any other field MUST keep the stored poster. Movies saved before this change have no poster and MUST remain valid and editable.

#### Scenario: Poster stored with the movie
- GIVEN the user chose a lookup result with a poster and saves the movie
- WHEN the movie is opened for editing later
- THEN the same poster preview is shown

#### Scenario: Poster cleared
- GIVEN a movie with a poster
- WHEN the user taps "Remove poster" and saves
- THEN the movie has no poster and no poster is shown on its edit screen or in the list

#### Scenario: Poster kept when editing other fields
- GIVEN a movie with a poster
- WHEN the user edits only the review and saves
- THEN the poster is unchanged

#### Scenario: Movie without poster stays valid
- GIVEN a movie stored before this change
- WHEN it is opened, edited and saved
- THEN it saves without a poster and without any error

#### Scenario: Non-allowlisted poster not stored
- GIVEN a result whose poster URL is `https://evil.example/x.jpg`
- WHEN the user chooses it and saves
- THEN no poster is stored
