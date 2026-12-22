# Delta for Book Library

Issue #19. S1 (wishlist separate from finished items); S7 ("Pestañas Leídos / Pendientes dentro de cada sección: Libros y Películas"); S9 ("Busca en la pestaña actual"); S11 (no status = finished); S14 (texts "Read" / "Want to read", "Mark as read": "Sí, así"); S15 (wishlist ordered by date added: "Por fecha de alta", replacing the title order); S16 ("Más antiguo primero (cola)": oldest first). Existing requirements are copied whole with their changes.

## MODIFIED Requirements

### Requirement: List Read Books

The Read tab of the book library MUST display all read (finished) books of the signed-in user (from cloud storage or its offline cache), rendering each entry's cover via the shared cover-image component and its rating via the `rating-scale` band badge (unrated books show the unrated badge). A book stored without a status MUST be shown as a read book (S11). "Want to read" books MUST NOT be shown in the Read tab. Every other requirement of this capability (sort, date range, minimum rating, delete, search, controls) applies to the Read tab unchanged.
(Previously: the library displayed all books; there was no status.)

#### Scenario: Books present
- GIVEN one or more read books belong to the signed-in user
- WHEN the user opens the library screen
- THEN each book's title, author, cover image, rating badge and date finished are shown in the Read tab

#### Scenario: Empty library
- GIVEN the user has no read books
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

#### Scenario: Existing books stay read
- GIVEN books stored before this change (no status field)
- WHEN the user opens the library screen
- THEN they are shown in the Read tab exactly as before

#### Scenario: Wishlist books not in Read
- GIVEN a read book "Dune" and a want-to-read book "Kindred"
- WHEN the Read tab is shown
- THEN "Dune" is shown and "Kindred" is not

## ADDED Requirements

### Requirement: Library Tabs

The book library MUST show two tabs at the top of its content, below the top app bar: "Read" and "Want to read", in this order (S7). "Read" MUST be selected when the app starts. Each tab MUST announce its label, the tab role and whether it is selected. Selecting a tab MUST show only the books of that status. The selected tab MUST be kept when the user opens a book, the statistics or another section and comes back. The tabs MUST stay visible while the list scrolls. On a 320dp-wide, 640dp-tall display with the bottom navigation bar, the first book row MUST stay visible together with the tabs and the controls.

#### Scenario: Switch to Want to read
- GIVEN a read book "Dune" and a want-to-read book "Kindred"
- WHEN the user selects "Want to read"
- THEN "Kindred" is shown and "Dune" is not, and "Want to read" is announced as selected

#### Scenario: Starts on Read
- GIVEN the user left the app on the Want to read tab
- WHEN the app starts again
- THEN the Read tab is selected

#### Scenario: Tab kept after editing
- GIVEN the Want to read tab is selected
- WHEN the user opens "Kindred" and comes back
- THEN the Want to read tab is still selected

#### Scenario: Small phone
- GIVEN one read book on a 320dp-wide, 640dp-tall display with the bottom navigation bar
- WHEN the library is shown
- THEN the tabs, the controls and the first book row are visible

### Requirement: Want to Read Tab

The Want to read tab MUST list the user's want-to-read books as a queue, ordered by the date they were added to Want to read, oldest first (S15, S16); books with the same date added MUST be ordered by title ascending ignoring case, then by id. A book whose date added is not yet known (saved but not yet confirmed by the server, for example while offline) or whose stored date added is missing or invalid MUST be shown last, as just added, after every book with a known date added; several such books MUST be ordered among themselves by title ascending ignoring case, then by id. The date added MUST only order the tab and MUST NOT be shown. Editing a want-to-read book MUST NOT change its position; a book moved back from Read MUST count as added at that moment and therefore go to the end of the queue. Each row MUST show the cover (or its placeholder), the title, the author, a "Mark as read" action (`book-entry` "Mark a Book as Read") and "Remove" (the confirmation of "Delete Book Entry"); it MUST NOT show a rating badge or a date. Tapping a row MUST open the book's edit form. The tab MUST offer "Add book" (which starts the form with "Want to read" selected) and the count line, and MUST NOT show the date-range, sort or minimum-rating controls; their selections MUST be kept for the Read tab. The count line MUST read "N books" (singular "1 book"). With no want-to-read books the tab MUST show "Nothing in Want to read yet. Add a book you plan to read." instead of a list.

#### Scenario: Oldest added first
- GIVEN "Annihilation" was added to Want to read on Monday, "kindred" on Tuesday and "Beloved" on Wednesday
- WHEN the Want to read tab is shown
- THEN they appear as "Annihilation", "kindred", "Beloved"

#### Scenario: Same instant ordered by title
- GIVEN "Beloved" and "Annihilation" with the same date added
- WHEN the Want to read tab is shown
- THEN "Annihilation" appears before "Beloved"

#### Scenario: Edit keeps the position
- GIVEN "Annihilation" (added Monday) above "Beloved" (added Wednesday)
- WHEN the user edits the author of "Annihilation" on Thursday and saves
- THEN "Annihilation" is still above "Beloved"

#### Scenario: Back from Read goes to the end of the queue
- GIVEN want-to-read books added before today and a read book "Dune"
- WHEN the user moves "Dune" back to Want to read
- THEN "Dune" is shown last in the Want to read tab

#### Scenario: Added offline shows last
- GIVEN the device is offline and the Want to read tab shows two books
- WHEN the user adds "Kindred" to Want to read
- THEN "Kindred" is shown last, and stays last after the device reconnects

#### Scenario: Unknown date added shows last
- GIVEN want-to-read books "Beloved" (added Monday), "Zami" and "Anansi" (date added missing or invalid)
- WHEN the Want to read tab is shown
- THEN they appear as "Beloved", "Anansi", "Zami"

#### Scenario: No rating or date
- GIVEN a want-to-read book "Kindred"
- WHEN its row is shown
- THEN it shows the cover, "Kindred", the author, "Mark as read" and "Remove", and no rating badge or date

#### Scenario: Controls hidden and kept
- GIVEN "8+" and "Last Year" are selected on the Read tab
- WHEN the user selects "Want to read" and then "Read" again
- THEN the Want to read tab showed no date-range, sort or minimum-rating control, and the Read tab still has "8+" and "Last Year" selected

#### Scenario: Empty wishlist
- GIVEN read books and no want-to-read book
- WHEN the user selects "Want to read"
- THEN "Nothing in Want to read yet. Add a book you plan to read." is shown together with "Add book"

#### Scenario: Count line
- GIVEN three want-to-read books
- WHEN the Want to read tab is shown
- THEN the count line reads "3 books"

#### Scenario: Remove from the wishlist
- GIVEN a want-to-read book "Kindred"
- WHEN the user taps "Remove" and confirms "Delete"
- THEN "Kindred" is no longer shown

### Requirement: Search Within the Current Tab

The library search ("Search the Library") MUST search only the books of the selected tab (S9). On the Want to read tab, while the query is not blank, the count line MUST read "N of M books matching the search", where M is the number of want-to-read books and N the number shown, and when nothing matches the tab MUST show "No books match your search.". Switching tabs while the search is open MUST keep the query and apply it to the newly selected tab.

#### Scenario: Read tab search ignores the wishlist
- GIVEN a read book "Dune" and a want-to-read book "Dune Messiah"
- WHEN the user searches "dune" on the Read tab
- THEN only "Dune" is shown

#### Scenario: Wishlist search
- GIVEN want-to-read books "Kindred" and "Beloved"
- WHEN the user searches "kind" on the Want to read tab
- THEN only "Kindred" is shown and the count line reads "1 of 2 books matching the search"

#### Scenario: Query kept across tabs
- GIVEN the search is open with "dune" on the Read tab
- WHEN the user selects "Want to read"
- THEN the query "dune" is still in the field and only "Dune Messiah" is shown

### Requirement: Book Tab Tags

The tabs MUST carry `book_list_tab_finished` and `book_list_tab_wishlist`, and each "Mark as read" action `book_list_mark_finished_button_<id>` with the book's String id. The rows, the remove action, the empty state and the count line keep their existing tags on both tabs. These tags MUST be mirrored in `e2e/src/pages/tags.ts`.

#### Scenario: Tabs and action tagged
- GIVEN the e2e build type showing the Want to read tab with one book
- WHEN the semantics tree is inspected
- THEN `book_list_tab_finished`, `book_list_tab_wishlist`, `book_list_item_<id>` and `book_list_mark_finished_button_<id>` are exposed as resource ids
