# Delta for Shared Book Lists

Issue #11 (S6, user: "distintas listas, separadas"; AC: "Given the Lists destination, when I open it, then book lists and movie lists are separate: a list holds only books or only movies, and a movie list shows only movies."). Existing lists keep working unchanged, with no migration (AC). All copy is English (S7).

## ADDED Requirements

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

## MODIFIED Requirements

### Requirement: Create List

The system MUST let a signed-in user create a list with a non-blank name of at most 100 characters and a kind, and the creator MUST become its first member with the same rights as any other member. The create dialog MUST offer the kind as a radio group "List of" with "Books" and "Movies" (tags `lists_create_kind_books`, `lists_create_kind_movies`), preselected with the library section the user visited last (Books when none), and MUST say "The type cannot change later.". The list, its kind and the creator's membership MUST be created together atomically.
(Previously: a list had no kind and the dialog asked only for the name.)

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

### Requirement: Delete List

Any member MUST be able to delete the list after confirmation; deletion MUST remove the list, its copies (books or movies), its invite codes and all member entries for all members, and MUST NOT affect any member's personal books or movies.
(Previously: only book copies existed.)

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
