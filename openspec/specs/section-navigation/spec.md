# Section Navigation Specification

## Purpose

Switch between the Books, Movies and Lists sections of the signed-in app through a bottom navigation bar, keeping each section's state, Back behavior, titles and accessibility.

## Requirements

### Requirement: Bottom Navigation Bar

While signed in, the app MUST show a bottom navigation bar with exactly three items, in this order: "Books", "Movies" and "Lists". The bar MUST be shown on the three section destinations (the book library, the movie library and the lists screen) and MUST NOT be shown on any other screen (book or movie edit, list detail, invite, join, delete account, the book and movie statistics) or while signed out. Selecting an item MUST show its destination and mark that item as selected. The lists screen MUST be reached through the "Lists" item; the "Shared lists" button on the book library MUST be removed. The app MUST open on "Books".

#### Scenario: Switch to Movies
- GIVEN a signed-in user on the book library
- WHEN the user selects "Movies" in the bottom bar
- THEN the movie library is shown and "Movies" is the selected item

#### Scenario: Switch to Lists
- GIVEN a signed-in user on the movie library
- WHEN the user selects "Lists"
- THEN the lists screen is shown and "Lists" is the selected item

#### Scenario: Hidden on other screens
- GIVEN the bottom bar is shown on the movie library
- WHEN the user opens a movie, opens a list's detail, or opens the Movie statistics
- THEN the bottom bar is not shown

#### Scenario: Starts on Books
- GIVEN the user last used the Movies section and the app was closed
- WHEN the app starts signed in
- THEN the book library is shown with "Books" selected

#### Scenario: No shared-lists button
- GIVEN the book library
- WHEN it is shown
- THEN there is no "Shared lists" button on it

### Requirement: Section State Kept

Each section MUST keep its own state while the user switches between sections in the same session: the selected date range, sort, minimum rating, search (open state and query) and scroll position of the book library and of the movie library MUST be unchanged when the user comes back to that section. Changing a filter in one section MUST NOT change the other section.

#### Scenario: Filters kept across a switch
- GIVEN the book library has "Last Month" and "8+" selected
- WHEN the user switches to "Movies" and back to "Books"
- THEN "Last Month" and "8+" are still selected on the book library

#### Scenario: Sections are independent
- GIVEN "8+" is selected on the book library
- WHEN the user switches to "Movies"
- THEN the movie library shows "All" as its minimum rating

#### Scenario: Search kept across a switch
- GIVEN the movie library search is open with the query "dune"
- WHEN the user switches to "Lists" and back to "Movies"
- THEN the movie search is still open with "dune" and only the matching movies are shown

### Requirement: Back Behavior

The system Back from the movie library or from the lists screen MUST return to the book library. The system Back from the book library MUST leave the app. A Back that closes an open search (book-search "Top-Bar Search Field") MUST take priority over leaving the section.

#### Scenario: Back from Movies
- GIVEN the user switched from Books to Movies
- WHEN the user presses the system Back
- THEN the book library is shown with "Books" selected

#### Scenario: Back from Books exits
- GIVEN the book library is shown
- WHEN the user presses the system Back
- THEN the app is left

#### Scenario: Back closes the search first
- GIVEN the movie library search is open
- WHEN the user presses the system Back
- THEN the search closes and the movie library is still shown

### Requirement: Section Titles

The top app bar MUST show "My books" on the book library, "My movies" on the movie library and "Shared lists" on the lists screen. It MUST show "Book statistics" on the Book statistics screen and "Movie statistics" on the Movie statistics screen. Every other screen that exists before this change MUST keep its current title (the app name); the movie edit screen titles come from `movie-entry`.

#### Scenario: Titles follow the section
- GIVEN a signed-in user
- WHEN the user selects "Books", then "Movies", then "Lists"
- THEN the top app bar reads "My books", then "My movies", then "Shared lists"

#### Scenario: Other screens keep the app title
- GIVEN the user opens a book's edit screen
- WHEN the top app bar is shown
- THEN it shows the app name

#### Scenario: Statistics titles
- GIVEN the user opens the statistics from the book library, then from the movie library
- WHEN the top app bar is shown on each statistics screen
- THEN it reads "Book statistics", then "Movie statistics", and the library's title returns after Back

### Requirement: Section Navigation Accessibility

Each bar item MUST be announced by TalkBack with its label and its selected state, as one of three tabs; the item icons MUST be decorative. Every item MUST have a touch target of at least 48dp. The items MUST carry the test tags `section_nav_books`, `section_nav_movies` and `section_nav_lists`.

#### Scenario: Items announced
- GIVEN TalkBack is on and Movies is selected
- WHEN the user moves through the bar
- THEN it announces "Books", then "Movies" as selected, then "Lists", each as a tab

#### Scenario: Items tagged
- GIVEN the e2e build type signed in
- WHEN the semantics tree is inspected
- THEN the three items expose `section_nav_books`, `section_nav_movies` and `section_nav_lists` as resource ids
