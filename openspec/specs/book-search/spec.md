# Book Search Specification

## Purpose

Local search of the shown books by title or author: a magnifier in the top app bar opens a search field; matching is a substring match ignoring case and accents, with "ñ" kept distinct from "n"; a dedicated no-matches message; and the accessibility labels. Used by `book-library` ("Search the Library") and `shared-book-lists` ("Search a List's Books"). Issue #17 (S1: "As a user, I want to search my list by title or author so that I find an item quickly."). All copy is English (S6).

## Requirements

### Requirement: Match by Title or Author
A book MUST match a query when its title or its author contains the query as a substring, ignoring case and accents (S3: "Parte del texto, sin importar mayúsculas ni tildes"). The letter "ñ" MUST NOT count as an accented "n": "ñ" and "Ñ" MUST match each other and MUST NOT match "n" or "N", in either direction (user: "No, la ñ es distinta"). Text MUST match the same way whether its accents are stored precomposed or decomposed. Leading and trailing spaces of the query MUST be ignored; spaces inside the query MUST be kept. An empty or blank query MUST match every book. Only the title and the author MUST be searched (not the review). Searching MUST NOT change the relative order of the books it keeps.

#### Scenario: Accent-insensitive author
- GIVEN a book by "Gabriel García Márquez"
- WHEN the query is "garcia"
- THEN the book matches

#### Scenario: Substring of the title
- GIVEN a book titled "Cien años de soledad"
- WHEN the query is "soledad"
- THEN the book matches

#### Scenario: Case-insensitive
- GIVEN a book titled "Cien años de soledad"
- WHEN the query is "SOLEDAD"
- THEN the book matches

#### Scenario: Accented query on unaccented data
- GIVEN a book by "Jose Saramago"
- WHEN the query is "José"
- THEN the book matches

#### Scenario: Ñ is not an accented n
- GIVEN a book titled "Cien años de soledad"
- WHEN the query is "anos"
- THEN the book does not match

#### Scenario: N does not match Ñ
- GIVEN a book by "Ana Nuñez" and a book by "Ana Nunez"
- WHEN the query is "nunez"
- THEN only the book by "Ana Nunez" matches
- AND WHEN the query is "nuñez" only the book by "Ana Nuñez" matches

#### Scenario: Ñ is case-insensitive
- GIVEN books titled "Años de luz" and "AÑOS DE LUZ"
- WHEN the query is "años"
- THEN both books match
- AND WHEN the query is "AÑOS" both books match

#### Scenario: Ñ and other accents together
- GIVEN a book titled "El año de García"
- WHEN the query is "ano de garcia"
- THEN the book does not match
- AND WHEN the query is "año de garcia" the book matches

#### Scenario: Trimmed query
- GIVEN a book titled "Cien años de soledad"
- WHEN the query is "  soledad  "
- THEN the book matches

#### Scenario: Inner spaces kept
- GIVEN books titled "Cien años de soledad" and "Soledad y cien"
- WHEN the query is "cien años"
- THEN only "Cien años de soledad" matches

#### Scenario: Empty or blank query
- GIVEN three books
- WHEN the query is "" or "   "
- THEN all three books are kept, in the same order

#### Scenario: Review is not searched
- GIVEN a book whose review contains "dragon" and whose title and author do not
- WHEN the query is "dragon"
- THEN the book does not match

#### Scenario: Order kept
- GIVEN books A, B and C in that order, where A and C match the query
- WHEN the search is applied
- THEN the result is A then C

### Requirement: Top-Bar Search Field
A screen that offers search MUST show a magnifier action in the top app bar (S2: "Ícono de lupa en la barra superior"). Activating it MUST replace the bar's title with a single-line search field that takes focus and opens the keyboard, plus a close action. Typing MUST narrow the shown books on every change, with no submit step; the keyboard's search action MUST only hide the keyboard. Closing the search, through the close action or the system Back while the field is open, MUST clear the query, hide the field, restore the title and the magnifier, and show the books as they were before the search. Opening a book from the shown books MUST close the search the same way before the book opens, so returning shows the books without a search (user: "La búsqueda se cierra"). The query MUST NOT be persisted across app restarts. Screens that do not offer search MUST keep the bar as it is today (title only).

#### Scenario: Open the search
- GIVEN the screen shows its books and the bar shows the title and the magnifier
- WHEN the user taps the magnifier
- THEN a search field replaces the title, has focus, and a close action is shown

#### Scenario: Live narrowing
- GIVEN the search is open on a screen with "Cien años de soledad" and "Rayuela"
- WHEN the user types "ray"
- THEN only "Rayuela" is shown, without pressing any submit action

#### Scenario: Close clears and restores
- GIVEN the search is open with the query "ray" and only "Rayuela" shown
- WHEN the user taps the close action
- THEN the field is gone, the query is empty, the title and the magnifier are back, and every book is shown again

#### Scenario: System Back closes the search
- GIVEN the search is open with a query
- WHEN the user presses the system Back
- THEN the search closes exactly as with the close action and the screen is not left

#### Scenario: Keyboard search action
- GIVEN the search is open with the query "ray" and the keyboard shown
- WHEN the user presses the keyboard's search action
- THEN the keyboard hides, the query stays "ray" and only "Rayuela" is still shown

#### Scenario: Other screens unchanged
- GIVEN the user is on a screen without search (for example the edit screen)
- WHEN the top app bar is shown
- THEN it shows the app title and no magnifier

#### Scenario: Opening a book closes the search
- GIVEN the search is open with the query "ray" and only "Rayuela" shown
- WHEN the user opens "Rayuela" and then comes back from its edit screen
- THEN the search is closed, the query is empty, the title and the magnifier are shown, and every book is shown again

#### Scenario: Reopen starts empty
- GIVEN the user closed the search after typing "ray"
- WHEN the user taps the magnifier again
- THEN the field is empty

### Requirement: No-Matches Message
When the query is not blank and no book is shown, the screen MUST show the message "No books match your search." instead of any other empty-state message, and MUST NOT show an error.

#### Scenario: Nothing matches
- GIVEN a screen with books, none of them matching "zzz"
- WHEN the user searches "zzz"
- THEN "No books match your search." is shown and no empty-library message is shown

#### Scenario: Blank query is not a search
- GIVEN the search is open with the query "   "
- WHEN the screen is shown
- THEN every book is shown and the no-matches message is not

### Requirement: Search Accessibility
The magnifier MUST have the TalkBack label "Search books". The search field MUST have the label "Search by title or author", also shown as its placeholder while empty. The close action MUST have the label "Close search".

#### Scenario: Labels announced
- GIVEN TalkBack is on
- WHEN the user moves through the bar before and after opening the search
- THEN it announces "Search books", then "Search by title or author" (edit field) and "Close search"
