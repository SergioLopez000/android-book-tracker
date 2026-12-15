# Delta for Section Navigation

Issue #18 (S3: statistics opened from a top-bar icon; the bottom bar belongs to the three section destinations only). Existing requirements are copied whole with their changes.

## MODIFIED Requirements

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
