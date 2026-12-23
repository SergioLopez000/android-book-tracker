## Capability: book-library

### Purpose
List, sort, filter and delete persisted read books.

### Requirement: List Read Books

The Read tab of the book library MUST display all read (finished) books of the signed-in user (from cloud storage or its offline cache), rendering each entry's cover via the shared cover-image component and its rating via the `rating-scale` band badge (unrated books show the unrated badge). A book stored without a status MUST be shown as a read book (S11). "Want to read" books MUST NOT be shown in the Read tab. Every other requirement of this capability (sort, date range, minimum rating, delete, search, controls) applies to the Read tab unchanged.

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

### Requirement: Sort Book List
The system MUST allow sorting the list by date finished and by rating. Sorting by date finished MUST order books most recent first. Sorting by rating MUST order rated books from highest to lowest, MUST place unrated books last (L7), and MUST order books with equal rating (or both unrated) by date finished, most recent first. The list screen MUST show a "Sort by" control with exactly two single-select options, "Date" (date finished, the default) and "Rating"; each option MUST announce its selected state. The sort MUST combine with the date-range and minimum-rating filters without changing the count line. Only descending orders are offered (#16).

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

#### Scenario: Choose the rating sort
- GIVEN the library screen is open with "Date" selected by default
- WHEN the user selects "Rating" in the "Sort by" control
- THEN "Rating" is announced as selected and "Date" as not selected
- AND the books are ordered highest rating first, unrated last
- AND the active date-range and minimum-rating filters and the count line are unchanged

### Requirement: Filter by Minimum Rating
The list screen MUST show a "Minimum rating" control with exactly three single-select options, "All", "5+" and "8+", on the 1–10 scale (S3: "when I set a minimum rating, then it uses the 1–10 scale"), with "All" selected by default. "5+" MUST keep books rated 5 or more and "8+" books rated 8 or more; both MUST hide unrated books. "All" MUST show every book, rated or not (L7). Each option MUST announce its selected state. When a date-range filter is also active, both constraints MUST apply simultaneously (AND). When the minimum-rating filter leaves no book and the search query is blank, the screen MUST show "No books match this minimum rating. Choose All to see your whole library." instead of the empty-library message. While the search query is blank and a minimum-rating option other than "All" is selected, the screen MUST show a count line "N of M books rated 5+" (or "8+"), where M is the number of books after the date-range filter and N the number shown, exposed as a polite live region so TalkBack announces it when it changes; with "All" it MUST show "M books". When M is 1 the noun MUST be singular ("1 book", "1 of 1 book rated 5+"). While the search query is not blank, the count line and the empty message follow "Search the Library".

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
- GIVEN no book is rated 8 or more and the search query is blank
- WHEN the user selects "8+"
- THEN the message "No books match this minimum rating. Choose All to see your whole library." is shown, not an error and not the empty-library message

#### Scenario: Count line
- GIVEN five books in the current date range, three of them rated 5 or more, and a blank search query
- WHEN the user selects "5+"
- THEN the count line reads "3 of 5 books rated 5+" and TalkBack announces it (polite live region)
- AND WHEN the user selects "All" the count line reads "5 books"

### Requirement: Delete Book Entry

The system MUST permanently remove a selected book from the user's cloud storage on confirmed delete, without waiting for server acknowledgement when offline.
(Previously: removed the book from Room.)

#### Scenario: Delete confirmed
- GIVEN a book is selected for deletion
- WHEN the user confirms delete
- THEN the book is removed from the user's storage and no longer appears in the list

#### Scenario: Delete cancelled
- GIVEN a delete action is requested
- WHEN the user cancels the confirmation
- THEN the book remains unchanged in the list

#### Scenario: Delete offline
- GIVEN the device is offline
- WHEN the user confirms delete
- THEN the book disappears from the list immediately and the deletion syncs on reconnect

### Requirement: Filter by Date Range
The system MUST offer three mutually exclusive buckets over `dateFinished` — "último mes" (last 30 days, inclusive), "último año" (last 365 days, inclusive), "histórico" (no bound, all books) — with "histórico" as the default.

#### Scenario: Default is histórico
- GIVEN no bucket has been explicitly selected
- WHEN the library screen opens
- THEN "histórico" is active and books are not date-filtered

#### Scenario: Último mes narrows results
- GIVEN books finished 10, 40 and 400 days ago
- WHEN the user selects "último mes"
- THEN only the book finished 10 days ago is shown

#### Scenario: Buckets are mutually exclusive
- GIVEN "último mes" is active
- WHEN the user selects "último año"
- THEN "último mes" is deselected and only the "último año" bound applies

### Requirement: Combine Date-Range and Minimum-Rating Filters
The system MUST apply the date-range filter and minimum-rating filter as an AND combination when both are active.

#### Scenario: Both filters narrow results together
- GIVEN books with varying ratings and dates
- WHEN the user selects "8+" AND "último mes"
- THEN only books rated 8 or more AND finished within 30 days are shown

#### Scenario: Combination yields zero results
- GIVEN no persisted book satisfies both active constraints
- WHEN both filters are applied
- THEN an empty-result message is shown, not an error

### Requirement: String Book Identifier

A `Book` MUST be identified by a non-empty String id (UUID) everywhere: domain, navigation arguments and UI element tags.

#### Scenario: Navigate by string id
- GIVEN a book with id "7f3c-example-uuid"
- WHEN the user opens it from the list
- THEN the edit screen loads that exact book

#### Scenario: Unknown id
- GIVEN navigation to an id that does not exist
- WHEN the edit screen loads
- THEN a not-found state is shown without crashing

### Requirement: Search the Library
The library screen MUST offer the `book-search` top-bar search (S4: "Mis libros"). The search MUST apply together with the date-range and minimum-rating filters as an AND combination, and MUST keep the selected sort. While the query is not blank, the count line MUST count only the books shown: it MUST read "N of M books matching the search" with the minimum rating "All", and "N of M books rated 5+ matching the search" (or "8+") with a minimum, where M is the number of books after the date-range filter and N the number shown; when M is 1 the noun MUST be singular ("1 of 1 book matching the search"). The count line MUST stay a polite live region. While the query is not blank and no book is shown, the screen MUST show "No books match your search." (book-search "No-Matches Message") instead of the minimum-rating filter-empty message and the empty-library message. A blank query MUST leave the screen exactly as without a search.

#### Scenario: Search narrows the library
- GIVEN books by "Gabriel García Márquez", "Julio Cortázar" and "Isabel Allende"
- WHEN the user opens the search and types "garcia"
- THEN only the book by "Gabriel García Márquez" is shown

#### Scenario: AND with the date range and minimum rating
- GIVEN "Last Month" and "8+" are selected
- AND books finished within 30 days: "Cien años de soledad" rated 9, "Soledad compartida" rated 6, "Rayuela" rated 10; and "Soledad lejana" rated 10 finished 400 days ago
- WHEN the user searches "soledad"
- THEN only "Cien años de soledad" is shown

#### Scenario: Sort kept
- GIVEN "Rating" is selected in "Sort by" and the matching books are rated 4, 9 and unrated
- WHEN the user searches a query matching those three
- THEN they appear in the order 9, 4, unrated

#### Scenario: Count line with All
- GIVEN five books in the current date range, two of them matching "soledad", and minimum rating "All"
- WHEN the user searches "soledad"
- THEN the count line reads "2 of 5 books matching the search" and TalkBack announces it

#### Scenario: Count line with a minimum rating
- GIVEN five books in the current date range, three rated 5 or more, one of those matching "soledad"
- WHEN "5+" is selected and the user searches "soledad"
- THEN the count line reads "1 of 5 books rated 5+ matching the search"

#### Scenario: Count line restored on close
- GIVEN the count line reads "2 of 5 books matching the search"
- WHEN the user closes the search
- THEN the count line reads "5 books"

#### Scenario: No matches with a minimum rating
- GIVEN "8+" is selected and books rated 8 or more exist, none matching "zzz"
- WHEN the user searches "zzz"
- THEN "No books match your search." is shown, and neither "No books match this minimum rating. Choose All to see your whole library." nor "No books yet. Add one to get started." is shown

#### Scenario: Opening a book keeps the filters and drops the search
- GIVEN five books in the current date range, two of them rated 8 or more ("Cien años de soledad" and "Rayuela"), "8+" selected, and the search showing only "Cien años de soledad" for "soledad"
- WHEN the user opens "Cien años de soledad" and comes back without changes
- THEN the search is closed, "8+" is still selected, "Cien años de soledad" and "Rayuela" are shown and the count line reads "2 of 5 books rated 8+"

#### Scenario: Filters still apply after closing
- GIVEN "Last Month" is selected and the search is open with a query
- WHEN the user closes the search
- THEN the books finished within 30 days are shown and "Last Month" is still selected

### Requirement: Library Controls Scroll With the List

The book library's controls (the add action, the date-range filter, the sort, the minimum-rating filter and the count line) MUST be the header of the book list and scroll with it, so that on a small phone the list is never reduced to the space left by fixed controls. The book rows, the empty state, the no-matches message MUST appear below that header in the same scrolling list, and every control MUST keep its test tag and behavior.

#### Scenario: Controls scroll away
- GIVEN a book library with enough books to fill the screen on a 320dp-wide, 640dp-tall display
- WHEN the user scrolls the list up
- THEN the add action, the date range, the sort, the minimum rating and the count line scroll out of view with the list

#### Scenario: First row visible on a small phone
- GIVEN a book library with one book on a 320dp-wide, 640dp-tall display and the bottom navigation bar
- WHEN the library is shown
- THEN the first book row is visible together with the controls

#### Scenario: Empty state below the controls
- GIVEN a book library with no books
- WHEN the library is shown
- THEN the controls are shown and the empty state appears below them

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
