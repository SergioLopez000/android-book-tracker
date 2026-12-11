# Proposal: Movies Section

Issue: #11. Inputs: `exploration.md`, `odd/tasks/movies-section.md` (S1–S7, L3–L5 user answers), the issue's acceptance criteria (rewritten 2026-12-11), the chosen design `design/movies-sections/01-bottom-nav.html`.

## Intent

"As a user, I want a movies section with the same features as books so that I can log both in one app." (S1)

User decisions (verbatim):
1. TMDB metadata: "Esperar al proxy de #29" and "haz solo manual de momento" (S3): manual entry only; no TMDB key or user token in the app; lookup follows #29.
2. Storage: "Colección movies aparte" (S4): a separate Firestore `movies` collection with its own security rules.
3. Section switch: "dame tres diseños distintos para decidir" → "diseño 1" (S5): a bottom navigation bar Books / Movies / Lists.
4. Shared lists: "distintas listas, separadas" (S6): movie lists are separate from book lists.

Repo convention (S7): English copy, TalkBack labels, stable test tags mirrored in `e2e/src/pages/tags.ts`.

## Scope

### In Scope
- Navigation (S5): an M3 bottom navigation bar with Books, Movies and Lists on the three top-level destinations; Lists stops being a button on My books and becomes the third destination. Each section keeps its own filters, sort, search and scroll while switching.
- Movies section (S1, S2): the same list as books (rows with title, "director · year", "Watched" date, rating badge, review, Remove with confirmation), date-range filter on date watched, "Sort by" (Date, Rating), "Minimum rating" (All, 5+, 8+), count line, top-bar search by title or director, and an empty state that invites the user to add a movie.
- Manual movie entry (S3): add and edit with title, director, year, rating 1–10 (the existing slider), review ("Comment") and date watched (a date picker; no future dates). No metadata lookup.
- Storage (S4): personal movies in `users/{uid}/movies/{movieId}` with offline persistence, client UUID ids, last-write-wins and owner-only rules with emulator tests, as for books.
- Separate lists (S6): a list is a book list or a movie list, chosen at creation and never changed; the Lists destination shows "Book lists" and "Movie lists" apart; a movie list holds only movies (`lists/{listId}/movies/{movieId}`), offers "Add movie" and "Copy from my movies", and its books path is denied by the rules (and the reverse).
- Account deletion and list cascade also delete movies and movie copies.
- Accessibility and tags (S7): bottom bar items, movie list, movie edit, list kind choice; e2e mirror and one e2e movie flow.
- README feature bullet (Spanish text stays Spanish).

### Out of Scope
- TMDB lookup, posters, title/year prefill (issue "Out of scope"; follows #29 through its proxy).
- Migrating or reshaping existing books or book lists (AC: "they keep working unchanged (no data migration)").
- Converting a list between kinds, or mixed lists.
- Restoring the last section after an app restart (proposal Q4, default no).
- Member/item counts on the list rows ("4 members · 12 books" in the mock): they need extra reads per list.
- Changes to the book screens beyond the shared navigation (see Q1–Q3).

## Capabilities

### New Capabilities
- `section-navigation`: the bottom navigation bar, which destinations show it, per-section state, Back behavior, titles, labels and tags.
- `movie-library`: list, sort, filters, count line, search and delete of the user's movies (the `book-library` + `book-search` behavior for movies).
- `movie-entry`: manual add and edit of a movie, its fields and validation, no lookup.

### Modified Capabilities
- `shared-book-lists`: lists get a kind (books or movies); the Lists destination is split; movie lists hold movie copies; cascades include movie copies.
- `firestore-security-rules`: personal movie access and validation; list kind on creation; each kind's items only in its own subcollection.
- `cloud-book-sync`: movies are stored per user in their own collection with the same sync guarantees; existing data is unchanged.
- `account-deletion`: personal movies and movie lists are deleted like books and book lists.
- `e2e-testing`: tags of the new elements, Page Objects for the section bar and movies, in-memory movie wiring, a movie section flow.

## Approach

Hexagonal layering is unchanged. A small domain interface `LoggedEntry` (id, title, rating, logged date, searchable fields) lets the existing pure `filterAndSort` and search work for `Book` and the new `Movie` without copies. The port becomes a generic `EntryRepository<T : LoggedEntry>` with `BookRepository` and `MovieRepository` as type aliases, so the Firestore adapter, the uid scoping, the in-memory store and the read and delete use cases exist once. Field-specific pieces are separate: `MovieDto`/`MovieMapper`, `validMovie()` in the rules, `SaveMovieUseCase`, `MovieEditScreen`. The library screen's filter row, chips, count line and empty-message precedence are extracted into parameterized composables shared by `BookListScreen` (signature and tags unchanged) and the new `MovieListScreen`. Lists gain a `kind` field (absent means books, so existing lists need no migration); movie copies live in `lists/{listId}/movies`. Details in `design.md` (D1–D16).

## Affected Areas

| Area | Impact | Description |
|------|--------|-------------|
| `main/domain/model/{LoggedEntry,Movie,ListKind}.kt`, `BookQuery.kt`, `BookSearch.kt`, `Book.kt`, `SharedList.kt` | New/Modified | Generic entry, movie model, list kind |
| `main/domain/port/EntryRepository.kt`, `BookRepository.kt` | New/Modified | Generic port, aliases |
| `main/domain/usecase/{GetEntriesUseCase,SaveMovieUseCase,...}.kt`, `CreateListUseCase.kt` | New/Modified | Generic reads, movie save, list kind |
| `main/data/firebase/{EntriesRemote,FirestoreEntriesRemote,FirestoreEntryRepository,UidScopedEntryRepository,MovieDto,MovieMapper}.kt`, lists remote/cascade, account remote | New/Modified | Generic adapters, movie mapping, kind, cascade, deletion |
| `main/di/*`, `LibrosLeidosApp.kt`, `e2e-app/*`, `test/SmokeTestApp.kt` | Modified | Movie stores and list movie stores |
| `main/MainActivity.kt`, `main/ui/navigation/SectionNavigation.kt` | Modified/New | Bottom bar, routes, titles |
| `main/ui/library/*`, `main/ui/list/*`, `main/ui/movies/*`, `main/ui/movieedit/*`, `main/ui/components/{SearchTopBar,TopBarSearch}.kt` | New/Modified | Shared controls, movie list and edit, search labels |
| `main/ui/lists/*` | Modified | Kind choice, split sections, generic detail |
| `firebase/firestore.rules`, `firebase/tests/*` | Modified/New | Movie rules and tests |
| `e2e/src/**`, `README.md` | Modified/New | Tags, Page Objects, flow, docs |

## Risks

| Risk | Likelihood | Mitigation |
|------|------------|------------|
| Rules too open for `movies` or for list kinds (security) | Med | Own slice (PR2), exact key sets, allow and deny tests for every rule, a non-vacuity test against a relaxed copy, merged and deployed before any app slice writes movies or `kind` |
| New rules break the installed app (one shared Firebase project) | Med | Backward compatible: `kind` optional on create, absent means books; existing book paths unchanged for book lists; the regression suite stays green |
| Refactor to generics changes book behavior | Med | PR1 is behavior-neutral: every existing book test stays green unchanged except mechanical renames (`observeBooks` → `observe`) |
| Deleted account leaves movies behind | Low | `userDocumentPaths` and `ListCascade` enumerate `movies`; JVM tests with fakes and rules tests for the order |
| List detail opened before its kind is known (join, deep link) | Low | The detail waits for the list's kind and shows a spinner; unknown kinds are not shown (D11) |
| Bottom bar and the activity-level top-bar search get out of step | Low | Search slot already owner-checked (list-search D5); smoke tests switch sections with a search open |
| Slices over budget | Med | 13 slices forecast at ~300–450 lines in `tasks.md`; PR6, PR8 and PR12 have named split points |

## Rollback Plan

Revert the slice PRs in reverse order. Movie documents and lists with `kind` written in between stay in Firestore and are ignored by the reverted app, except that the old rules deny writing a list with `kind`: roll the rules back only after the app revert is live. No book data is touched.

## Dependencies

- Material3 `NavigationBar`, `DatePicker`/`DatePickerDialog`: already on the classpath (`app/build.gradle.kts:129`, Compose BOM 2026.08.00). Navigation Compose 2.10.2 (`saveState`/`restoreState`).
- [USER] deploy of `firebase/firestore.rules` to `rincon-de-lectura-b22af` after PR2 merges and before PR9 or PR10 reaches a device (`README.md:159`).

## Success Criteria

- [ ] The bottom bar switches between Books, Movies and Lists; each section keeps its filters, sort and search; Back from Movies or Lists goes to Books.
- [ ] Movies has the same list, filters, sort, search, rating badge and review as books, and an empty state "No movies yet. Add one to get started.".
- [ ] A movie can be added and edited by hand with title, director, year, rating 1–10, review and date watched; there is no lookup.
- [ ] Movies are stored in `users/{uid}/movies`, work offline, and the rules tests prove owner-only access and field validation.
- [ ] Lists shows book lists and movie lists apart; a movie list accepts and shows only movies, a book list only books (also enforced by the rules).
- [ ] Existing books and book lists work unchanged with no migration.
- [ ] Deleting the account removes movies and sole-member movie lists.
- [ ] English copy, TalkBack labels and tags mirrored in e2e; the movie e2e flow passes locally; each slice PR stays under 800 changed lines; manual check in dev passes.

## Open Questions

Resolved 2026-12-11: the user accepted the default of every question below (1–6). The defaults are the decisions.

1. **Top bar titles.** The chosen design titles the destinations "My books", "My movies" and "Shared lists" (today every screen shows "Rincón de Lectura"). Default: adopt them on the three destinations only; other screens keep the app name. Alternative: keep the app name everywhere.
2. **Add action.** The design shows an extended FAB ("Add book" / "Add movie"). Default: keep today's "Add book" button and add the same "Add movie" button, no FAB, so the book screen does not move (`book_list_add_button` stays). Alternative: FAB on both sections (moves the book button; more lines in PR9).
3. **Date prefix on rows.** Movie rows show "Watched 2025-03-08" as in the design. Default: book rows stay as today (date without "Finished"). Alternative: add "Finished" to book rows too.
4. **Last section on relaunch.** The design notes say "The last section is restored on relaunch". Default: no, the app always opens on Books (restoring needs a persisted preference, which the app has none of). Alternative: persist the last section.
5. **Movie fields required.** Default: title required; director optional (may be empty, like author); year optional, a whole number from 1888 to the current year; date watched required (today by default, not in the future); rating optional. Alternative: director and/or year required.
6. **Movie list sections when empty.** Default: Lists always shows both headers with their count ("Book lists · 0") and "No book lists yet." / "No movie lists yet." under an empty one; with no lists at all, the existing "No lists yet. Create one to share books." becomes "No lists yet. Create one to share books or movies.". Alternative: hide an empty section.
