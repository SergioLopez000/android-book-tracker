# Shared Book Lists Specification

## Purpose

Named lists of book copies shared by equal members, joined through in-app invite codes.

## Requirements

### Requirement: Create List

The system MUST let a signed-in user create a list with a non-blank name of at most 100 characters and a kind, and the creator MUST become its first member with the same rights as any other member. The create dialog MUST offer the kind as a radio group "List of" with "Books" and "Movies" (tags `lists_create_kind_books`, `lists_create_kind_movies`), preselected with the library section the user visited last (Books when none), and MUST say "The type cannot change later.". The list, its kind and the creator's membership MUST be created together atomically.

#### Scenario: Create
- GIVEN a signed-in user
- WHEN the user creates a list named "Club"
- THEN the list exists and the user is listed as a member

#### Scenario: Create a movie list
- GIVEN a signed-in user who last visited the Movies section
- WHEN the user opens "New list", sees "Movies" selected, types "Friday film club" and creates it
- THEN "Friday film club" appears under "Movie lists" and the user is its only member

#### Scenario: Default kind is Books
- GIVEN a signed-in user who has only visited the Books section
- WHEN the user opens "New list"
- THEN "Books" is selected

#### Scenario: Blank name
- GIVEN the name is empty or whitespace
- WHEN the user submits
- THEN creation is blocked with a validation message

#### Scenario: Name too long
- GIVEN a name longer than 100 characters
- WHEN the user submits
- THEN creation is blocked with a validation message

### Requirement: Equal Members

Every member, including the creator, MUST be able to add, edit and delete the list's books, generate invite codes, remove any member (including themselves and the creator) and delete the list. No role or ownership distinction SHALL exist.

#### Scenario: Non-creator manages
- GIVEN member B joined a list created by A
- WHEN B edits a book, removes A and generates an invite code
- THEN each action succeeds

#### Scenario: Non-member denied
- GIVEN user C is not a member
- WHEN C opens, edits or deletes the list
- THEN access is denied and the list is not shown to C

### Requirement: Books Are Copies

Adding a book to a list MUST copy it; the copy MUST be independent of the source book in the user's personal library, and the copy's `review` MUST be visible to all members. The copy MUST carry the source book's 1–10 rating, or no rating when the source is unrated (S8). A copy MUST NOT carry data that identifies the user who added it.

#### Scenario: Copy independence
- GIVEN a personal book was copied into a list
- WHEN the user edits or deletes the personal book
- THEN the list copy is unchanged

#### Scenario: Edit copy only
- GIVEN a member edits the list copy
- WHEN the owner's personal book is read
- THEN it is unchanged

#### Scenario: Review visible
- GIVEN a list copy with a review
- WHEN another member opens it
- THEN the review text is shown

#### Scenario: Copy has no adder identity
- GIVEN a book copied into a list by user A
- WHEN the stored copy is inspected
- THEN it contains no field identifying A

#### Scenario: Unrated copy
- GIVEN an unrated personal book
- WHEN it is copied into a list
- THEN the copy is unrated and the list detail shows the unrated badge

### Requirement: Invite Codes

A member MUST be able to generate an invite code. A code MUST expire 7 days after creation and allow 10 uses by default; a code MUST NOT be creatable with an expiry later than 7 days or more than 50 uses. A user MUST join by entering a valid code in the app. Joining MUST require connectivity, MUST validate the code on the server, and MUST apply the membership and the use count in a single atomic batch. The creator of a code MUST NOT be recorded on it.

#### Scenario: Default code
- GIVEN a member generates a code without choosing limits
- WHEN the code is created
- THEN it expires in 7 days and allows 10 uses

#### Scenario: Limits capped
- GIVEN a member requests a code with 51 uses or an expiry beyond 7 days
- WHEN creation is attempted
- THEN it is rejected

#### Scenario: Join with valid code
- GIVEN an unexpired code with remaining uses
- WHEN a signed-in non-member enters it
- THEN the user becomes a member and one use is consumed

#### Scenario: Expired code
- GIVEN a code past its expiry
- WHEN a user enters it
- THEN joining is rejected with a message and membership is unchanged

#### Scenario: Exhausted code
- GIVEN a code whose uses equal its maximum
- WHEN a user enters it
- THEN joining is rejected

#### Scenario: Unknown code
- GIVEN a code that does not exist
- WHEN a user enters it
- THEN joining is rejected with a message and no information about lists is revealed

#### Scenario: Last use race
- GIVEN a code with one use left and two users joining simultaneously
- WHEN both attempt
- THEN exactly one becomes a member and the other sees a user-facing error stating the code can no longer be used

#### Scenario: Existing member re-enters code
- GIVEN a user is already a member
- WHEN the user enters a valid code of that list
- THEN the user remains a single member, no use is consumed and the join is a no-op

#### Scenario: Join offline
- GIVEN the device is offline
- WHEN a user enters a code
- THEN a message states that joining needs connectivity and membership is unchanged

### Requirement: Remove Member

Any member MUST be able to remove any member; a removed member MUST immediately lose access to the list and its books, while personal books are unaffected. When the last remaining member leaves or is removed, the list MUST be deleted automatically, including its copies, invite codes and member entries.

#### Scenario: Removed loses access
- GIVEN B is a member and A removes B
- WHEN B opens the list
- THEN access is denied

#### Scenario: Leave
- GIVEN B is a member
- WHEN B removes themselves
- THEN B no longer sees the list

#### Scenario: Last member leaves
- GIVEN B is the only member of a list
- WHEN B leaves
- THEN the list, its copies, its invite codes and its member entries are deleted

#### Scenario: Last member removed
- GIVEN a list with one remaining member
- WHEN that member is removed
- THEN the list and everything under it is deleted

### Requirement: Delete List

Any member MUST be able to delete the list after confirmation; deletion MUST remove the list, its copies (books or movies), its invite codes and all member entries for all members, and MUST NOT affect any member's personal books or movies.

#### Scenario: Confirmed
- GIVEN a list with members A and B
- WHEN B confirms deletion
- THEN A no longer sees the list and A's personal books remain

#### Scenario: Cascade removes everything
- GIVEN a list with copies, invite codes and two member entries
- WHEN a member confirms deletion
- THEN no copy, invite code or member entry of that list remains

#### Scenario: Movie list cascade
- GIVEN a movie list with three movie copies and an invite code
- WHEN a member confirms deletion
- THEN no movie copy, invite code or member entry of that list remains and the members' personal movies remain

#### Scenario: Cancelled
- GIVEN the delete confirmation is open
- WHEN the user cancels
- THEN the list remains

### Requirement: Offline Behavior of Lists

List book reads and edits MUST follow the offline and last-write-wins semantics of `cloud-book-sync`.

#### Scenario: Offline list read
- GIVEN a list was synced earlier and the device is offline
- WHEN a member opens it
- THEN cached books are shown

### Requirement: Search a List's Books
A shared list's detail screen MUST offer the `book-search` top-bar search (icon, matching rules and no-matches message) over that list's books. The search MUST narrow only the list's book rows; the list name, the members and the actions (Add book, Copy from my books, Invite) MUST stay shown. The books kept MUST stay in the order the screen shows without a search (date finished, most recent first). While the query is not blank and no book of the list matches, the screen MUST show "No books match your search." (book-search "No-Matches Message") in place of the book rows. Closing the search MUST show all of the list's books again. Opening one of the list's books MUST close the search first (book-search "Top-Bar Search Field"), so returning shows all of the list's books.

#### Scenario: Search narrows the list's books
- GIVEN a list with "Cien años de soledad" by "Gabriel García Márquez" and "Rayuela" by "Julio Cortázar"
- WHEN a member opens the search on the list detail and types "garcia"
- THEN only "Cien años de soledad" is shown among the list's books
- AND the members and the list actions are still shown

#### Scenario: Accent- and case-insensitive on the list
- GIVEN the same list
- WHEN the member searches "CORTAZAR"
- THEN only "Rayuela" is shown

#### Scenario: Order kept on the list
- GIVEN a list whose books finished on 2025-03-02, 2025-02-01 and 2025-01-10 all match "a"
- WHEN the member searches "a"
- THEN they appear newest first, as without a search

#### Scenario: No matches on the list
- GIVEN a list whose books do not match "zzz"
- WHEN the member searches "zzz"
- THEN "No books match your search." is shown and no book row is shown

#### Scenario: Opening a list book closes the search
- GIVEN the search on the list detail shows only "Rayuela" for "cortazar"
- WHEN the member opens "Rayuela" and comes back from its edit screen
- THEN the search is closed and every book of the list is shown

#### Scenario: Close restores the list's books
- GIVEN the search on the list detail is open with the query "garcia"
- WHEN the member closes the search
- THEN every book of the list is shown again and the magnifier is back in the top app bar

### Requirement: List Kind

Every list MUST be either a book list or a movie list. The kind MUST be chosen when the list is created and MUST NOT change afterwards. A list created before this change (stored without a kind) MUST be treated as a book list, with its books, members and invites unchanged. A book list MUST hold only books and a movie list only movies. A user who joins a list by invite code MUST join it with its kind; the invite flow MUST NOT ask for or change the kind.

#### Scenario: Existing list is a book list
- GIVEN a list created before this change, holding two books
- WHEN a member opens the Lists destination
- THEN the list appears under "Book lists" and its detail shows its two books

#### Scenario: Join a movie list
- GIVEN a movie list and a valid invite code for it
- WHEN a non-member joins with the code
- THEN the user becomes a member and the list appears under "Movie lists"

#### Scenario: Kind cannot change
- GIVEN a movie list
- WHEN any member renames it or uses it
- THEN it is still a movie list

### Requirement: Lists Destination Sections

The lists screen MUST show the user's book lists under the header "Book lists · N" and the movie lists under "Movie lists · N", where N is the number of lists of that kind, book lists first. An empty kind MUST show "No book lists yet." or "No movie lists yet." under its header. When the user has no list at all, the screen MUST show "No lists yet. Create one to share books or movies.". The "New list" and "Join a list" actions MUST stay. The headers MUST carry the tags `lists_section_books` and `lists_section_movies`.

#### Scenario: Split by kind
- GIVEN the user belongs to book lists "Thursday book club" and "Summer reads" and the movie list "Friday film club"
- WHEN the user selects "Lists"
- THEN "Book lists · 2" is followed by the two book lists and "Movie lists · 1" by "Friday film club"

#### Scenario: One kind empty
- GIVEN the user belongs only to book lists
- WHEN the lists screen is shown
- THEN "Movie lists · 0" is followed by "No movie lists yet."

#### Scenario: No lists
- GIVEN the user belongs to no list
- WHEN the lists screen is shown
- THEN "No lists yet. Create one to share books or movies." is shown

### Requirement: Movies Are Copies

Adding a movie to a movie list MUST copy it, with the same rules as `Books Are Copies`: the copy is independent of the user's personal movie, carries its 1–10 rating or no rating, its review is visible to all members, and it carries no data identifying the user who added it. A movie list's detail MUST offer "Add movie" (a new movie typed into the list with the `movie-entry` form) and "Copy from my movies" (a picker titled "Copy a movie into this list" listing only the user's personal movies, or "You have no movies to copy." when there is none).

#### Scenario: Copy a movie
- GIVEN the user has a personal movie "Perfect Days" rated 7 and opens a movie list
- WHEN the user taps "Copy from my movies" and picks "Perfect Days"
- THEN the list shows "Perfect Days" with "Rating 7 of 10"
- AND editing the personal movie later does not change the copy

#### Scenario: Picker offers only movies
- GIVEN the user has personal books and personal movies
- WHEN the user opens "Copy from my movies" on a movie list
- THEN only the personal movies are offered

#### Scenario: Add a movie into the list
- GIVEN a movie list
- WHEN a member taps "Add movie", fills the form and saves
- THEN the movie appears in the list and not in the member's personal movies

### Requirement: Movie List Detail

A movie list's detail MUST show the list name, the members (with Leave/Remove), the actions "Add movie", "Copy from my movies" and "Invite", and the list's movies newest watched first, each with its title, "director · year" (only the parts that are set) and rating badge; tapping a movie MUST open it in the `movie-entry` form. It MUST NOT show any book. It MUST offer the top-bar search of `movie-library` "Search Movies" (title or director, "Search movies", "No movies match your search.") over the list's movies, with the same behavior as "Search a List's Books". While the list's kind is not yet known the detail MUST show a progress indicator (tag `list_detail_loading`); if the list is not among the user's lists, it MUST show "This list is not available." (tag `list_detail_unavailable`). Movie rows MUST carry `list_detail_movie_<id>` and `list_detail_movie_rating_<id>`, and "Add movie" `list_detail_add_movie_button`.

#### Scenario: Only movies shown
- GIVEN a movie list with "Dune: Part Two" (Denis Villeneuve, 2024, rated 9)
- WHEN a member opens it
- THEN "Dune: Part Two", "Denis Villeneuve · 2024" and "Rating 9 of 10" are shown, with "Add movie", "Copy from my movies" and "Invite"

#### Scenario: Search the list's movies
- GIVEN a movie list with movies by "Denis Villeneuve" and "Celine Song"
- WHEN the member searches "song"
- THEN only the movie by "Celine Song" is shown and the members and actions stay

#### Scenario: Book list detail unchanged
- GIVEN a book list
- WHEN a member opens it
- THEN it shows "Add book", "Copy from my books" and its books exactly as before this change

#### Scenario: Unavailable list
- GIVEN a list id the user is not a member of
- WHEN its detail is opened
- THEN "This list is not available." is shown and no list content

### Requirement: Only Finished Entries in Lists

Shared lists MUST hold only finished entries (read books, watched movies); "Want to read" and "Want to watch" entries MUST stay personal (S10). The "Copy from my books" and "Copy from my movies" pickers MUST list only the user's finished personal entries (including those stored without a status); when the user has none, the picker MUST show "You have no books to copy." / "You have no movies to copy." even if wishlist entries exist. Copying MUST store the copy as a finished entry. The "Add book" and "Add movie" forms opened inside a list, and the edit forms of list entries, MUST NOT show the status control and MUST save finished entries only; a save request with the wishlist status on a list MUST be rejected ("Lists only hold read books." / "Lists only hold watched movies.") and nothing stored. Moving a personal entry to the wishlist MUST NOT change any list copy of it (copies are independent, "Books Are Copies").

#### Scenario: Picker hides the wishlist
- GIVEN the user has a read book "Dune" and a want-to-read book "Kindred"
- WHEN the user opens "Copy from my books" on a book list
- THEN "Dune" is offered and "Kindred" is not

#### Scenario: Only wishlist entries to copy
- GIVEN the user has only want-to-watch movies
- WHEN the user opens "Copy from my movies" on a movie list
- THEN "You have no movies to copy." is shown

#### Scenario: List form without status
- GIVEN a book list
- WHEN a member taps "Add book"
- THEN the form shows no status control and the date finished, rating and comment are shown

#### Scenario: Wishlist save on a list rejected
- GIVEN the save use case of a list
- WHEN it receives a request with the wishlist status
- THEN it is rejected and nothing is stored in the list

#### Scenario: Personal move leaves the copy
- GIVEN a read book "Dune" copied into a list
- WHEN the user moves the personal "Dune" back to "Want to read"
- THEN the list copy still shows "Dune" with its rating and date

## Out of Scope

- Invite-code revoke UI: no way to revoke a code in this change; expiry (maximum 7 days) suffices.
- Member cap, roles and ownership.

## Open Questions

- The concurrent-leave case (two last members leaving at the same instant) may leave an inaccessible orphan list; the design accepts this best-effort cascade and the spec does not require atomic cascade across clients.
