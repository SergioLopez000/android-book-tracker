# Delta for Shared Book Lists

Issue #13. S13: "En la etiqueta, los avisos, los mensajes de error y las specs; los tags de test quedan igual (recomendado)": "comment" becomes "review" in one scenario. The requirement is copied whole; the only other change is that its inherited label "(S10)" of the want-to-read change (issue #19) is written "(want-to-read S10)", so that bare S# always mean issue #13's.

## MODIFIED Requirements

### Requirement: Only Finished Entries in Lists

Shared lists MUST hold only finished entries (read books, watched movies); "Want to read" and "Want to watch" entries MUST stay personal (want-to-read S10). The "Copy from my books" and "Copy from my movies" pickers MUST list only the user's finished personal entries (including those stored without a status); when the user has none, the picker MUST show "You have no books to copy." / "You have no movies to copy." even if wishlist entries exist. Copying MUST store the copy as a finished entry. The "Add book" and "Add movie" forms opened inside a list, and the edit forms of list entries, MUST NOT show the status control and MUST save finished entries only; a save request with the wishlist status on a list MUST be rejected ("Lists only hold read books." / "Lists only hold watched movies.") and nothing stored. Moving a personal entry to the wishlist MUST NOT change any list copy of it (copies are independent, "Books Are Copies").
(Previously: the scenario "List form without status" said "rating and comment"; the want-to-read label "(S10)" was unqualified.)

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
- THEN the form shows no status control and the date finished, rating and review are shown

#### Scenario: Wishlist save on a list rejected
- GIVEN the save use case of a list
- WHEN it receives a request with the wishlist status
- THEN it is rejected and nothing is stored in the list

#### Scenario: Personal move leaves the copy
- GIVEN a read book "Dune" copied into a list
- WHEN the user moves the personal "Dune" back to "Want to read"
- THEN the list copy still shows "Dune" with its rating and date
