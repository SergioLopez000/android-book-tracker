# Delta for Movie Entry

Issue #13. S1: "As a user, I want a short review box per book or movie so that I remember what I thought."; S2 (multi-line, labeled "Review", with a character limit and counter); S3 ("input stops and the counter shows the limit"); S4 ("this improves it and reuses it for movies"); S8 ("5000, el que ya tienen las reglas"); S9 (domain rejection); S10 ("Por caracteres reales, un emoji = 1"); S11 ("Siempre visible, "123 / 5000" debajo del campo"); S12 ("Se corta en el límite"); S13 ("En la etiqueta, los avisos, los mensajes de error y las specs; los tags de test quedan igual"); S14 ("Mínimo 3 líneas, crece hasta 8 y después scrollea, ancho completo en los dos formularios"). Existing requirements are copied whole with their changes; the labels they inherited from the want-to-read change (issue #19) are qualified as "want-to-read S4" or "want-to-read D5", so that bare S1–S15 and D1–D11 always mean issue #13's.

## ADDED Requirements

### Requirement: Movie Review Field

The movie form MUST show the review in the review field shared with the book form (S4), while "Watched" is selected, with the same behavior as `book-entry` "Review Field": labelled "Review" (S2), full width, at least 3 lines, growing up to 8 lines and scrolling beyond (S14); the counter "N / 5000" always shown below it (S11); characters counted as Unicode code points (S10); input that does not fit keeping only the part that fits, never splitting a character, and the counter showing "5000 / 5000" at the limit (S3, S12); the counter announced as "N of 5000 characters". The field MUST keep the tag `movie_edit_review_field` (S13); the counter MUST carry `movie_edit_review_counter`.

#### Scenario: Field shown with a counter
- GIVEN the add movie form with "Watched" selected
- WHEN the user types "Quiet and precise."
- THEN a full-width field labelled "Review" shows the text and below it "18 / 5000"

#### Scenario: Input stops at the limit
- GIVEN a movie review of 5000 characters
- WHEN the user types or pastes more text
- THEN the review is unchanged and the counter shows "5000 / 5000"

#### Scenario: Same field on both forms
- GIVEN the add book form and the add movie form
- WHEN their review fields are compared
- THEN both have the label "Review", the same minimum and maximum lines, full width and the same counter

### Requirement: Validate Movie Review Length

A movie save request whose review has more than 5000 characters, counted as in `book-entry` "Review Field", MUST be rejected and nothing persisted; the UI limit is not trusted (S9). The form MUST show "Review must be at most 5000 characters." under the review field (tag `movie_edit_error_review`). The check MUST apply to every movie form that saves through the movie save use case: the personal library and shared movie lists. A review of exactly 5000 characters MUST be accepted. A request rejected for an empty title, an invalid year or an invalid rating MUST keep that rejection; a review that is too long MUST be reported before a date error.

#### Scenario: Review at the limit saved
- GIVEN a movie save request with a review of 5000 "😀"
- WHEN it is saved
- THEN the movie is stored with that review

#### Scenario: Review over the limit rejected
- GIVEN a movie save request with a review of 5001 characters
- WHEN it is saved
- THEN it is rejected, no movie is stored, and the form shows "Review must be at most 5000 characters."

#### Scenario: Movie list form rejects alike
- GIVEN the movie save use case of a shared movie list
- WHEN it receives a request with a review of 5001 characters
- THEN it is rejected and nothing is stored in the list

## MODIFIED Requirements

### Requirement: Add Movie Manually

The system MUST let the user add a movie by typing its data in a form with the fields "Title", "Director", "Year", "Date watched", "Rating" (the `rating-scale` stepped slider with its readout and "Clear" action) and "Review", and the actions "Cancel" and "Save". A new movie MUST start with the status of the library tab the form was opened from: "Watched" from the Watched tab, unrated, with empty text fields and today as the date watched; or "Want to watch" from the Want to watch tab, without a date watched, a rating or a review (want-to-read S4, S7). Saving MUST work without network connectivity, MUST NOT wait for server acknowledgement, MUST assign a client-generated UUID String id and MUST return to the movie library, where the movie is shown in the tab of its status.
(Previously: the field was labelled "Comment" (the review); the want-to-read labels were unqualified.)

#### Scenario: Manual entry
- GIVEN the movie library
- WHEN the user taps "Add movie", types title "Past Lives", director "Celine Song", year "2023", sets rating 8, types a review and saves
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
- AND the stored movie has no date watched, no rating and no review

### Requirement: Validate Movie Fields

Saving MUST be blocked, with the message shown under its field and nothing persisted, when: the title is empty or only spaces ("Title is required."); the year is set and is not a whole number from 1888 to the current year ("Year must be a whole number from 1888 to {current year}.", with the current year written out); the rating is outside 1..10 ("Rating must be a whole number from 1 to 10."); the review has more than 5000 characters ("Review must be at most 5000 characters.", "Validate Movie Review Length"); or the date watched is after today ("Date watched cannot be in the future."). The year field MUST accept only digits, at most four. The director and the review MAY be empty. The same title MAY be saved more than once (re-watches), each entry with its own id.
(Previously: no review length rule; "the director and the comment MAY be empty".)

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

### Requirement: Edit Existing Movie

Tapping a movie MUST open the form filled with its stored values. Saving MUST replace the stored movie under the same id (last write wins), with no duplicate. When the movie no longer exists, the screen MUST show "This movie could not be found." and a "Back" action instead of the form.
(Previously: the scenario was named "Edit rating and comment" and changed "the comment".)

#### Scenario: Edit rating and review
- GIVEN a stored movie rated 6
- WHEN the user opens it, sets rating 9, changes the review and saves
- THEN the library shows the movie with "Rating 9 of 10" and the new review, with the same id

#### Scenario: Clear the rating
- GIVEN a stored movie rated 7
- WHEN the user taps "Clear" and saves
- THEN the movie shows "Not rated"

#### Scenario: Movie deleted elsewhere
- GIVEN a movie id that no longer exists
- WHEN its edit screen opens
- THEN "This movie could not be found." and "Back" are shown

### Requirement: Movie Entry Accessibility and Tags

The top app bar MUST read "Add movie" when adding and "Edit movie" when editing. Every field MUST be announced with its label; the year field MUST use a numeric keyboard; the rating slider MUST follow `rating-scale` "Rating Accessibility Text". The review counter MUST be announced as "N of 5000 characters" ("Movie Review Field"). The lookup controls (add screen only) MUST be announced as "Search by title" and "Search"; each result MUST be announced with its title (and year when known); the poster preview MUST be announced as "<title> poster" and its clear action as "Remove poster". The screen MUST carry the tags `movie_edit_title_field`, `movie_edit_director_field`, `movie_edit_year_field`, `movie_edit_date_field`, `movie_edit_date_dialog`, `movie_edit_date_confirm_button`, `movie_edit_rating_slider`, `movie_edit_rating_readout`, `movie_edit_rating_clear_button`, `movie_edit_review_field`, `movie_edit_review_counter`, `movie_edit_cancel_button`, `movie_edit_save_button`, `movie_edit_not_found`, `movie_edit_not_found_back_button` and `movie_edit_error_<field>` (`title`, `year`, `rating`, `date_watched`, `review`), plus the lookup tags `movie_edit_search_field`, `movie_edit_search_button`, `movie_edit_search_status`, `movie_edit_search_result_<index>` (zero-based position), `movie_edit_poster` and `movie_edit_poster_clear_button`. The lookup tags, `movie_edit_review_counter` and `movie_edit_error_review` MUST be mirrored in `e2e/src/pages/tags.ts`.
(Previously: the review field was announced as "Comment"; no review counter or review error tag.)

#### Scenario: Labels announced
- GIVEN TalkBack is on and the add movie screen is shown
- WHEN the user moves through the form
- THEN it announces "Search by title", "Search", "Title", "Director", "Year", "Date watched", the rating slider ("Not rated"), "Review", "0 of 5000 characters", "Cancel" and "Save"

#### Scenario: Edit screen tagged
- GIVEN the e2e build type showing the add movie screen
- WHEN the semantics tree is inspected
- THEN every field, the rating slider and readout, the review counter, the save action and the lookup field and button expose the tags above as resource ids

#### Scenario: Result and status tagged
- GIVEN the e2e build type after a search that returns two results
- WHEN the semantics tree is inspected
- THEN `movie_edit_search_result_0` and `movie_edit_search_result_1` are exposed, and `movie_edit_search_status` is exposed for the loading, empty and unavailable states

#### Scenario: Tags mirrored in e2e
- GIVEN `e2e/src/pages/tags.ts`
- WHEN the lookup tags and the review tags are compared with the app
- THEN each is present with the same value

### Requirement: Movie Status

Every movie MUST have exactly one of two statuses: "Watched" (finished) or "Want to watch" (wishlist) (want-to-read S3). The personal add and edit forms MUST show a single-choice "Status" control with the options "Watched" and "Want to watch", each announcing its selected state. While "Want to watch" is selected the form MUST NOT show the date watched, the rating or the review; the title, director, year, poster and the title lookup (add screen) MUST stay. A save MUST accept only these two statuses: any other status MUST be rejected before anything is stored (want-to-read S2). A "Want to watch" movie MUST be saved without a date watched, without a rating and with an empty review; a request for a "Want to watch" movie that carries a date, a rating or a non-blank review MUST be rejected (a whitespace-only review is cleared to "", want-to-read D5) with "Want to watch items cannot have a date, rating or review." and nothing persisted (want-to-read S4). A "Watched" movie MUST have a date watched; a request without one MUST be rejected with "Date watched is required." and nothing persisted. The other field validations of "Validate Movie Fields" apply to both statuses where the field exists (title, year). Saving a movie as "Want to watch" MUST record when it was added to Want to watch (want-to-read S15): a new want-to-watch movie, or a watched movie moved back, gets the time of that save as set by the server, never a time chosen by the device; editing a want-to-watch movie MUST keep its date added; saving a movie as "Watched" MUST remove its date added. The date added is not a form field.
(Previously: "comment" instead of "review", and the message "Want to watch items cannot have a date, rating or comment."; the want-to-read labels were unqualified.)

#### Scenario: Wishlist form hides finished fields
- GIVEN the add movie form with "Want to watch" selected
- WHEN the form is shown
- THEN title, director, year and the lookup are shown and the date watched, rating slider and review are not

#### Scenario: Wishlist request with finished fields rejected
- GIVEN a save request with status "Want to watch" and rating 6, or with a date watched, or with the review "Loved it"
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

Each movie in the Want to watch tab MUST offer "Mark as watched". It MUST open the movie's edit form with "Watched" selected, today's date prefilled in the date watched (changeable with the picker of "Choose Date Watched"), and the rating and review empty and editable (want-to-read S5). Saving MUST store the movie as watched under the same id, keeping its title, director, year and poster; it MUST then be shown in the Watched tab and no longer in the Want to watch tab. "Cancel" MUST leave the movie unchanged. Selecting "Watched" on a "Want to watch" movie in its edit form MUST behave the same way.
(Previously: "comment" instead of "review"; the want-to-read labels were unqualified.)

#### Scenario: Mark as watched with today
- GIVEN "Perfect Days" (2023) in the Want to watch tab and today is 2026-03-10
- WHEN the user taps "Mark as watched"
- THEN the edit form shows "Watched" selected, the date watched "2026-03-10", "Not rated", an empty review and the year "2023"

#### Scenario: Save as watched
- GIVEN the form opened by "Mark as watched" for "Perfect Days"
- WHEN the user sets rating 8 and saves
- THEN "Perfect Days" is shown in the Watched tab with "Watched 2026-03-10" and "Rating 8 of 10", with the same id

### Requirement: Move a Movie Back to Want to Watch

Selecting "Want to watch" on a watched movie MUST hide the date watched, the rating and the review and MUST show the warning "Saving as want to watch removes the date watched, the rating and the review." Saving MUST store the movie as "Want to watch" under the same id with no date watched, no rating and no review, keeping title, director, year and poster (want-to-read S6). Until the user saves, selecting "Watched" again MUST show the previous values unchanged; "Cancel" MUST keep the movie as it was.
(Previously: "comment" instead of "review", and the warning "Saving as want to watch removes the date watched, the rating and the comment."; the want-to-read labels were unqualified.)

#### Scenario: Back to the wishlist
- GIVEN a watched movie "Napoleon" rated 5 with a review
- WHEN the user opens it, selects "Want to watch" and saves
- THEN "Napoleon" is shown last in the Want to watch tab (end of the queue) without a rating badge or date, with the time of that save as its date added

#### Scenario: Warning shown
- GIVEN a watched movie
- WHEN the user selects "Want to watch"
- THEN the warning "Saving as want to watch removes the date watched, the rating and the review." is shown
