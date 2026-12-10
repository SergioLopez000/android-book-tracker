# Proposal: List Search

Issue: #17. Inputs: `exploration.md`, `odd/tasks/list-search.md` (S1–S6, L2 user answers), the issue's acceptance criteria (owner decisions, 2026-12-10).

## Intent

"As a user, I want to search my list by title or author so that I find an item quickly." (S1)

User decisions (L2, verbatim):
1. "Ícono de lupa en la barra superior" (S2): a magnifier in the top app bar opens a search field.
2. "Parte del texto, sin importar mayúsculas ni tildes" (S3): substring of the title or the author, case- and accent-insensitive.
3. "Mis libros y el detalle de listas compartidas" (S4): both screens.
4. "Se suma a los filtros y el contador la refleja" (S5): AND with the date range and the minimum rating, the sort is kept, the count line counts the matches, and a dedicated no-matches message is shown.

Repo convention (S6): English copy, TalkBack labels for the icon and the field, stable test tags mirrored in `e2e/src/pages/tags.ts`.

## Scope

### In Scope
- Domain: a pure search function over `Book.title` and `Book.author`: trimmed query, substring, case- and accent-insensitive, empty query matches all (S3).
- My books (S2, S4, S5): magnifier in the top app bar; search field in the bar; closing clears the query and restores the list; AND with date range and minimum rating; sort kept; count line counts matches with a search wording; dedicated no-matches message.
- Shared-list detail (S4): the same icon, matching rules and no-matches message for the list's books.
- Accessibility and tags (S6): labels "Search books", "Search by title or author", "Close search"; tags `book_list_search_*` and `list_detail_search_*`, mirrored in `e2e/src/pages/tags.ts`; an e2e search flow on My books.
- README feature bullet (Spanish text stays Spanish).

### Out of Scope
- Searching the review text.
- Online metadata search (the edit screen's existing "Search by title" lookup is untouched).
- Persisting the query across app restarts (or process death).
- Search history and suggestions.
- A count line, filters or sort control on the shared-list detail (it has none today; S4 asks for the same search only).

## Capabilities

### New Capabilities
- `book-search`: the matching rules and the top-bar search interaction (open, type, close, no-matches message, accessibility). Justification: the same rules must hold on two screens owned by two capabilities (`book-library`, `shared-book-lists`); defining them once and referencing them avoids two copies drifting apart, as `rating-scale` does for the badge used by both.

### Modified Capabilities
- `book-library`: a new requirement "Search the Library" (AND with filters, sort kept, count line wording, message precedence); "Filter by Minimum Rating" reworded so its count-line and filter-empty rules defer to the search while a query is active.
- `shared-book-lists`: a new requirement "Search a List's Books".
- `e2e-testing`: "Test Tag Naming" covers the search elements on both screens; a new "Library Search Flow" requirement.

## Approach

Hexagonal layering is unchanged. A pure `searchBooks(books, query)` in `domain/model` (JDK `java.text.Normalizer` only, no Android) folds title, author and query (NFD, drop combining marks, `lowercase(Locale.ROOT)`) and keeps the matches in their incoming order, so the active sort is preserved. Both ViewModels apply it to the list they already observe, so typing never re-subscribes the Firestore listener and no port signature changes. The query and the open state live in each ViewModel (they survive rotation, not process death or restarts). The activity-level `TopAppBar` gains a small search slot: the resumed destination registers its search (open state, query, callbacks, tags) and the bar renders either the title with a magnifier or a search field with a close action. Details in `design.md` (D1–D12).

## Affected Areas

| Area | Impact | Description |
|------|--------|-------------|
| `main/domain/model/BookSearch.kt` | New | Pure matching and search |
| `main/ui/list/{BookListUiState,BookListViewModel,BookListScreen,BookListRoute,BookListTags}.kt` | Modified | Query state, count line, no-matches message, slot registration, tags |
| `main/ui/components/{TopBarSearch,SearchTopBar,SearchIcons}.kt` | New | Top-bar slot, search bar, locally drawn magnifier and close icons |
| `main/MainActivity.kt` | Modified | Provide the slot; the bar renders the registered search |
| `main/ui/lists/{ListsUiState,ListDetailViewModel,ListDetailScreen,ListsRoute,ListsTags}.kt` | Modified | Same search on the list detail |
| `e2e/src/{pages/tags.ts,pages/tags.test.ts,pages/bookList.page.ts,data/books.ts,tests/librarySearch.e2e.ts}` | Modified/New | Tag mirror (My books and list detail search tags), page methods, second fixture, search flow |
| `README.md` | Modified | Feature bullet |

No change to `BookRepository`, `filterAndSort`, Firestore mapping, rules or rules tests.

## Risks

| Risk | Likelihood | Mitigation |
|------|------------|------------|
| Activity-level bar and destination-scoped state get out of step (stale search after navigating, or a disposed screen clearing the new screen's registration during the nav crossfade) | Med | Registration keyed by owner; unregister only if still the owner (D5); Robolectric test of register, replace and dispose order |
| Accent folding surprises: "ñ" folds to "n" ("anos" finds "años") | Low | Consistent with "sin importar tildes"; documented (D2); open question 2 |
| Count line wording becomes ambiguous with both a minimum rating and a query | Low | One explicit template with tests for each combination (D7) |
| Soft keyboard and IME make the e2e flow flaky | Med | Reuse `typeText` retries and `hideKeyboard`; ASCII-only queries in e2e; accent folding covered by JVM tests |
| Per-keystroke folding cost on large libraries | Low | O(n) over an in-memory list; no debounce needed at the expected size (D4) |

## Rollback Plan

Revert the slice PRs in reverse order. No stored data, rules or port contract change, so a revert needs no deploy or data step.

## Dependencies

None. Material3 `TopAppBar`, `IconButton`, `TextField` and `activity-compose` `BackHandler` are already on the classpath (`app/build.gradle.kts:120,129`).

## Success Criteria

- [ ] The magnifier opens a field in the top app bar on My books and on a shared list's detail; closing clears the query and restores the list.
- [ ] "garcia" finds "García Márquez"; "soledad" finds "Cien años de soledad"; "  SOLEDAD  " too; an empty or blank query shows everything.
- [ ] On My books the search ANDs with the date range and the minimum rating, keeps the sort, and the count line reads e.g. "2 of 5 books matching the search".
- [ ] With no match the screen shows "No books match your search." instead of the empty-library or minimum-rating message.
- [ ] TalkBack reads "Search books", "Search by title or author", "Close search"; tags mirrored in `e2e/src/pages/tags.ts`; the e2e search flow passes locally.
- [ ] Each slice PR stays under 800 changed lines; the manual check in dev passes.

## Open Questions

1. Count-line wording with an active query (D7): "N of M books matching the search" and "N of M books rated 5+ matching the search". Confirm or provide other text.
2. Accent folding also folds "ñ" to "n" (D2). Accept, or keep "ñ" distinct?
3. System Back while the search is open closes it (same as the close action, D6). Confirm.
4. Top-bar slot (D5) vs. moving the bar into each screen. The slot keeps every other screen unchanged; confirm.
5. E2e covers the search on My books only; the shared-list detail search is covered by Robolectric tests and its tags are mirrored, because the suite has no lists Page Object or flow yet (D11). Confirm, or ask for a lists e2e flow (more scope).
6. After opening a book from a filtered result and coming back, the search stays open with its query (state lives in the ViewModel, D8). Confirm, or ask for the search to close on navigation.
