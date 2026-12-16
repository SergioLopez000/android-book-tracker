# Delta for Movie Entry

## REMOVED Requirements

### Requirement: No Metadata Lookup
(Reason: the lookup arrives through the metadata proxy of #29 now running on Firebase Blaze; the requirement forbade any search, any external movie call and any TMDB key. The no-key rule is kept by "Movie Metadata Lookup" and by the APK check. Migration: "Movie Metadata Lookup" below replaces it.)

## ADDED Requirements

### Requirement: Movie Metadata Lookup
The add movie screen MUST offer a title search that mirrors the book lookup: a field labelled "Search by title", a "Search" action, and a status or result list below them. The search MUST go only through the authenticated metadata-proxy callable `searchMovieMetadata`; the app MUST NOT call TMDB directly and MUST NOT contain a TMDB key or token. The search MUST be attempted only when a user is signed in; when signed out, or when the callable fails for any reason (provider failure, rate limit, invalid input, App Check rejection, unauthenticated, timeout, offline), the screen MUST show "Search unavailable. You can still enter the details manually." and manual entry MUST stay usable. An empty result list MUST show "No matches. You can still enter the details manually." While searching it MUST show "Searching…". Each result MUST show its title, its year and director when known, and its poster when known. Choosing a result MUST prefill "Title", "Year" and "Director" (only those the result has) without locking them, and MUST show its poster as a preview in the form; the user MAY edit every field before saving. A poster MUST be loaded only from `https://image.tmdb.org`; any other host or scheme MUST be ignored (no image shown). The poster is not stored in the movie. A query shorter than 2 or longer than 200 characters after trimming MUST NOT call the callable.

#### Scenario: Search prefills the form
- GIVEN a signed-in user on the add movie screen and the proxy returns "Alien" 1979, director "Ridley Scott" and a poster
- WHEN the user searches "alien" and chooses the result
- THEN "Title" is "Alien", "Year" is "1979", "Director" is "Ridley Scott", the poster preview is shown, and every field is still editable

#### Scenario: Partial result prefills only what exists
- GIVEN a result with only a title
- WHEN the user chooses it
- THEN only "Title" is prefilled and "Year" and "Director" keep their current content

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

## MODIFIED Requirements

### Requirement: Movie Entry Accessibility and Tags
The top app bar MUST read "Add movie" when adding and "Edit movie" when editing. Every field MUST be announced with its label; the year field MUST use a numeric keyboard; the rating slider MUST follow `rating-scale` "Rating Accessibility Text". The lookup controls (add screen only) MUST be announced as "Search by title" and "Search"; each result MUST be announced with its title (and year when known); the poster preview MUST be announced as "<title> poster". The screen MUST carry the tags `movie_edit_title_field`, `movie_edit_director_field`, `movie_edit_year_field`, `movie_edit_date_field`, `movie_edit_date_dialog`, `movie_edit_date_confirm_button`, `movie_edit_rating_slider`, `movie_edit_rating_readout`, `movie_edit_rating_clear_button`, `movie_edit_review_field`, `movie_edit_cancel_button`, `movie_edit_save_button`, `movie_edit_not_found`, `movie_edit_not_found_back_button` and `movie_edit_error_<field>` (`title`, `year`, `rating`, `date_watched`), plus the lookup tags `movie_edit_search_field`, `movie_edit_search_button`, `movie_edit_search_status`, `movie_edit_search_result_<index>` (zero-based position) and `movie_edit_poster`. The lookup tags MUST be mirrored in `e2e/src/pages/tags.ts`.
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
