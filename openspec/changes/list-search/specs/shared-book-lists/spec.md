# Delta for Shared Book Lists

Issue #17 (S4: "Mis libros y el detalle de listas compartidas"). Matching, field behavior, message text and labels come from `book-search`.

## ADDED Requirements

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
