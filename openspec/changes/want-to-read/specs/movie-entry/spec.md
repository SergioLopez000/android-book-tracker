# Delta for Movie Entry

Issue #19. S1 (wishlist separate from finished items); S2 (only defined status values saved); S3 (two statuses); S4 (no date, rating or review on the wishlist); S5 (mark as finished opens the edit form with today's date prefilled); S6 (back to wishlist clears date, rating and review); S10 (wishlist stays personal); S14 (texts "Sí, así"); S15 (wishlist ordered by date added, "Por fecha de alta"); S16 (oldest first, "Más antiguo primero (cola)"). Existing requirements are copied whole with their changes.

## MODIFIED Requirements

### Requirement: Add Movie Manually

The system MUST let the user add a movie by typing its data in a form with the fields "Title", "Director", "Year", "Date watched", "Rating" (the `rating-scale` stepped slider with its readout and "Clear" action) and "Comment" (the review), and the actions "Cancel" and "Save". A new movie MUST start with the status of the library tab the form was opened from: "Watched" from the Watched tab, unrated, with empty text fields and today as the date watched; or "Want to watch" from the Want to watch tab, without a date watched, a rating or a comment (S4, S7). Saving MUST work without network connectivity, MUST NOT wait for server acknowledgement, MUST assign a client-generated UUID String id and MUST return to the movie library, where the movie is shown in the tab of its status.
(Previously: every new movie was a watched movie starting with today as the date watched.)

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

#### Scenario: Add from the Want to watch tab
- GIVEN the Want to watch tab of the movie library
- WHEN the user taps "Add movie", types title "Perfect Days", year "2023" and saves
- THEN "Perfect Days" is shown in the Want to watch tab with "2023" and not in the Watched tab
- AND the stored movie has no date watched, no rating and no comment

## ADDED Requirements

### Requirement: Movie Status

Every movie MUST have exactly one of two statuses: "Watched" (finished) or "Want to watch" (wishlist) (S3). The personal add and edit forms MUST show a single-choice "Status" control with the options "Watched" and "Want to watch", each announcing its selected state. While "Want to watch" is selected the form MUST NOT show the date watched, the rating or the comment; the title, director, year, poster and the title lookup (add screen) MUST stay. A save MUST accept only these two statuses: any other status MUST be rejected before anything is stored (S2). A "Want to watch" movie MUST be saved without a date watched, without a rating and with an empty comment; a request for a "Want to watch" movie that carries a date, a rating or a non-blank comment MUST be rejected (a whitespace-only comment is cleared to "", D5) with "Want to watch items cannot have a date, rating or comment." and nothing persisted (S4). A "Watched" movie MUST have a date watched; a request without one MUST be rejected with "Date watched is required." and nothing persisted. The other field validations of "Validate Movie Fields" apply to both statuses where the field exists (title, year). Saving a movie as "Want to watch" MUST record when it was added to Want to watch (S15): a new want-to-watch movie, or a watched movie moved back, gets the time of that save as set by the server, never a time chosen by the device; editing a want-to-watch movie MUST keep its date added; saving a movie as "Watched" MUST remove its date added. The date added is not a form field.

#### Scenario: Wishlist form hides finished fields
- GIVEN the add movie form with "Want to watch" selected
- WHEN the form is shown
- THEN title, director, year and the lookup are shown and the date watched, rating slider and comment are not

#### Scenario: Wishlist request with finished fields rejected
- GIVEN a save request with status "Want to watch" and rating 6, or with a date watched, or with the comment "Loved it"
- WHEN it is saved
- THEN it is rejected and no movie is stored

#### Scenario: Watched request without a date rejected
- GIVEN a save request with status "Watched" and no date watched
- WHEN it is saved
- THEN it is rejected with "Date watched is required." and no movie is stored

#### Scenario: Edit keeps the date added
- GIVEN a want-to-watch movie with a date added
- WHEN the user changes its director and saves
- THEN its date added is unchanged

#### Scenario: Year still validated on the wishlist
- GIVEN the current year is 2026 and a "Want to watch" movie with year 2027
- WHEN the user saves
- THEN "Year must be a whole number from 1888 to 2026." is shown and nothing is saved

### Requirement: Mark a Movie as Watched

Each movie in the Want to watch tab MUST offer "Mark as watched". It MUST open the movie's edit form with "Watched" selected, today's date prefilled in the date watched (changeable with the picker of "Choose Date Watched"), and the rating and comment empty and editable (S5). Saving MUST store the movie as watched under the same id, keeping its title, director, year and poster; it MUST then be shown in the Watched tab and no longer in the Want to watch tab. "Cancel" MUST leave the movie unchanged. Selecting "Watched" on a "Want to watch" movie in its edit form MUST behave the same way.

#### Scenario: Mark as watched with today
- GIVEN "Perfect Days" (2023) in the Want to watch tab and today is 2026-03-10
- WHEN the user taps "Mark as watched"
- THEN the edit form shows "Watched" selected, the date watched "2026-03-10", "Not rated", an empty comment and the year "2023"

#### Scenario: Save as watched
- GIVEN the form opened by "Mark as watched" for "Perfect Days"
- WHEN the user sets rating 8 and saves
- THEN "Perfect Days" is shown in the Watched tab with "Watched 2026-03-10" and "Rating 8 of 10", with the same id

### Requirement: Move a Movie Back to Want to Watch

Selecting "Want to watch" on a watched movie MUST hide the date watched, the rating and the comment and MUST show the warning "Saving as want to watch removes the date watched, the rating and the comment." Saving MUST store the movie as "Want to watch" under the same id with no date watched, no rating and no comment, keeping title, director, year and poster (S6). Until the user saves, selecting "Watched" again MUST show the previous values unchanged; "Cancel" MUST keep the movie as it was.

#### Scenario: Back to the wishlist
- GIVEN a watched movie "Napoleon" rated 5 with a comment
- WHEN the user opens it, selects "Want to watch" and saves
- THEN "Napoleon" is shown last in the Want to watch tab (end of the queue) without a rating badge or date, with the time of that save as its date added

#### Scenario: Warning shown
- GIVEN a watched movie
- WHEN the user selects "Want to watch"
- THEN the warning "Saving as want to watch removes the date watched, the rating and the comment." is shown

### Requirement: Movie Status Tags

The movie form MUST carry the tags `movie_edit_status_finished`, `movie_edit_status_wishlist`, `movie_edit_status_warning` and `movie_edit_error_status`, in addition to those of "Movie Entry Accessibility and Tags". They MUST be mirrored in `e2e/src/pages/tags.ts`.

#### Scenario: Status tagged
- GIVEN the e2e build type showing the add movie form
- WHEN the semantics tree is inspected
- THEN `movie_edit_status_finished` and `movie_edit_status_wishlist` are exposed as resource ids
