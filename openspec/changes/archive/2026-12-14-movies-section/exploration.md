# Exploration: movies-section

Tracking issue: #11. Feature doc: `odd/tasks/movies-section.md` (S1–S7, L1–L5). Goal: a Movies section next to Books with the same list, filters, sort, search, rating and review, reached through a bottom navigation bar Books / Movies / Lists (`design/movies-sections/01-bottom-nav.html`, chosen, S5). Movies are entered by hand (S3), stored in a separate Firestore `movies` collection (S4), and shared through movie lists kept separate from book lists (S6).

Package root: `app/src/main/java/com/librosleidos/` (`main/`), tests `app/src/test/java/com/librosleidos/` (`test/`), e2e build type `app/src/e2e/java/com/librosleidos/` (`e2e-app/`).

## 1. Domain model (what movies must mirror)

- `main/domain/model/Book.kt:13-21`: `Book(id: String, title, author, coverUrl: String?, rating: Rating?, review, dateFinished: LocalDate)`. No interface; every query function takes `List<Book>`.
- `main/domain/model/Rating.kt:14-27`: `@JvmInline value class Rating(1..10)`. Not book-specific: reusable as is.
- `main/domain/model/MinRatingFilter.kt:9-18` (`ALL`, `FIVE_PLUS`, `EIGHT_PLUS`), `DateRangeFilter.kt:10-14` (`LAST_MONTH`, `LAST_YEAR`, `ALL_TIME`), `BookSort.kt:6-9` (`DATE_FINISHED_DESC`, `RATING_DESC`). The first two have neutral names; `BookSort` is named after books but only says "date, newest first" or "rating".
- `main/domain/model/BookQuery.kt:14-34` `filterAndSort(books, sort, minRating, fromEpochDay)`: reads only `rating`, `dateFinished`, `title` and `id` (tie-breaks :33). It would work for any entry with those four properties.
- `main/domain/model/BookSearch.kt:17-41`: `foldForSearch` (generic text), `Book.matchesSearch` (title or author, :28-31), `searchBooks` (:37-41). Only `matchesSearch` touches book fields.
- `main/domain/model/SharedList.kt:4`: `SharedList(id, name)`; no kind. `:7` `Member(uid, displayName)`.

## 2. Ports and use cases

- `main/domain/port/BookRepository.kt:18-23`: `observeBooks(sort, minRating, fromEpochDay)`, `findById`, `save`, `delete`. 31 references to `observeBooks` in 16 files (main, e2e, tests, fakes).
- `main/domain/usecase/GetBooksUseCase.kt:32-44`: resolves `DateRangeFilter` to an epoch-day bound (30/365 days, :38-42) and calls the port. Nothing book-specific but the port type.
- `main/domain/usecase/SaveBookUseCase.kt:30-54`: validation (blank title :31-33, rating range :34-38, future date :39-41), id from `newId` (:44), then `repository.save`. `SaveBookRejection` (:77-81). The movie version differs in fields (director, year) and the date's meaning.
- `DeleteBookUseCase.kt:8-10`, `GetBookByIdUseCase.kt:9-11`: one-line delegations.
- `main/domain/usecase/CreateListUseCase.kt:16-31`: trims the name (1–100) and creates `SharedList(id, name)`; no kind.
- `main/domain/usecase/DeleteAccountUseCase.kt:58-67`: own invites, memberships (cascade or leave), `deleteUserData`, account, cache. `main/domain/port/AccountDeletion.kt:16-42` defines the steps.

## 3. Firestore data layer

- `main/data/firebase/BookDto.kt:9-16` and `BookMapper.kt`: field names (:8-16), `toFields(updatedAt)` writes exactly the rule's set and omits an absent rating (:48-56), `toBookDto()` skips malformed documents (:65-77).
- `main/data/firebase/BooksRemote.kt:6,13-26`: `RemoteBook(id, dto: BookDto)` and the seam `observe(collection)`, `set(collection, id, dto, onFailure)`, `delete(collection, id, onFailure)`; typed on `BookDto` only.
- `main/data/firebase/FirestoreBooksRemote.kt:25-50`: one snapshot listener per collection path, fire-and-forget `set` with `FieldValue.serverTimestamp()` (:44), `delete`. The SDK glue is independent of books except the two mapper calls (:30, :44).
- `main/data/firebase/FirestoreBookRepository.kt:20-42`: `observeAll()` + `filterAndSort` (:30), `findById` from the first snapshot (:32), fire-and-forget writes, tampered ratings skipped (:45-49).
- `main/data/firebase/UidScopedBookRepository.kt:20-54`: re-subscribes per auth change; signed out → empty; writes fail loudly signed out.
- `main/data/firebase/FirestoreLocalCache.kt:14-55`: one `PersistentFirestore` and `FirestoreLocalCache` (terminate + clearPersistence) for the whole database, so a new collection is cached and cleared with no change.
- Lists: `ListsRemote.kt:14-36`; `FirestoreListsRemote.kt:41-49` (collection-group `members` query), `:51-61` `observeList` reads only `name`, `:63-83` `createList` writes `name` + `createdAt` and the creator entry in one batch, `:91-93` `bookIds`. `FirestoreSharedListRepository.kt:54-55` `bookRepositoryFor(listId)` = `FirestoreBookRepository(booksRemote, "lists/$listId/books")`. `ListCascade.kt:11-22`: books, invites, other members, list, own entry. `UidScopedSharedListRepository.kt:18-44`.
- Invites: `FirestoreInvitesRemote.kt:40-74` reference only `listId`; a joining user gets whatever the list is.
- Account deletion: `FirebaseAccountDeletion.kt:56-60` deletes `account.userDocumentPaths(uid)`; `FirestoreAccountRemote.kt:40-44` lists only `users/{uid}/books` and `users/{uid}/invites`. The online probe is `users/{uid}/books/probe` (:21).

## 4. Composition (DI)

- `main/di/CloudServices.kt:21-29`: `auth`, `bookRepository`, `sharedLists`, `listBooks: (listId) -> BookRepository`, `invites`, `accountDeletion`, `localCache`.
- `main/LibrosLeidosApp.kt:60-88`: one `PersistentFirestore`, `FirestoreBooksRemote`, `UidScopedBookRepository(... "users/$uid/books")` (:73-75), `listBooks` (:83-87).
- `e2e-app/E2eApp.kt:19-32`, `e2e-app/e2e/InMemoryBookRepository.kt:16-41` (reuses `filterAndSort`), `InMemorySharedListRepository.kt:43-45` (`booksOf`), `InMemoryLocalCache` clears the books, `InMemoryAccountDeletion` no-ops. `test/SmokeTestApp.kt` builds the same in-memory set for Robolectric.
- `main/di/AppContainer.kt:87-148`: use cases and ViewModel factories (`bookListViewModelFactory` :109, `bookEditViewModelFactory(bookId, listId)` :114-125, `listDetailViewModelFactory` :131-140).

## 5. UI

- `main/MainActivity.kt:62-86`: one `Scaffold` with a `topBar` (`SearchTopBar(title = app_name, spec = searchHost.current)`), no `bottomBar`. `:133-258` signed-in `NavHost` (start `ROUTE_LIST`): the My books destination is a `Column` with `SignOutRoute`, "Delete account", a "Shared lists" `TextButton` (`ListsTags.OPEN_BUTTON`, :153-158) and `BookListRoute` (:142-167); lists (:175-181), join, invite, list detail (:201-216), list edit `lists/{listId}/edit?bookId=` (:217-237), personal edit `edit?bookId=` (:238-256). Route constants :98-131.
- `main/ui/list/BookListScreen.kt:70-160`: "Add book" `Button` (:85-86, not a FAB), date-range row, `SortChips` (:267-300), `MinRatingChips` (:202-265), `CountLine` (:303-330, "book"/"books" via `booksNoun` :303), the empty-message precedence (:120-148: loading → "No books match your search." → filter-empty → "No books yet. Add one to get started." → list), `BookListItem` (:344-375: cover, title, author, badge, `${dateFinished}` without a prefix, review, Remove).
- `main/ui/list/BookListViewModel.kt:24-35,57-143`: `ListQuery`, `observeList` (shown + in-range flows for the count line), `withSearch`, delete confirmation. `BookListUiState.kt:24-37` (`books`, `totalCount`, `isSearchActive`, ...) and `SearchUiState` (:37). `BookListRoute.kt:28-66` registers the top-bar search. `BookListTags.kt:14-48` (`book_list_*`).
- `main/ui/components/SearchTopBar.kt:47,54,66`: the labels "Close search", "Search books" and "Search by title or author" are literals; `TopBarSearch.kt:15` `SearchTags(button, field, closeButton)`. `RatingSlider.kt:58` takes `RatingSliderTestTags`; `RatingBadge.kt` is generic.
- `main/ui/edit/BookEditScreen.kt:34-123`: metadata search row (:60-74), Title, Author, `RatingSlider` (:91-97), "Comment" (:99-104), Cancel/Save. There is NO date input: `dateFinished` defaults to today (`BookEditUiState.kt:23`), `onDateFinishedChanged` exists in the ViewModel (`BookEditViewModel.kt:104-106`) but no control calls it; only the error text is shown (:106-108). Messages `BookEditViewModel.kt:170-174`.
- Lists: `ListsScreen.kt:33-131` ("New list", "Join a list", empty "No lists yet. Create one to share books." :73-76, one flat `LazyColumn`), `CreateListDialog` (:133-163, name only). `ListDetailScreen.kt:30-148` ("Add book" :78-80, "Copy from my books" :84-86, rows :104-119 title/author/badge, copy dialog "Copy a book into this list" :124-146). `ListDetailViewModel.kt:37-140` takes `listBooks`/`personalBooks: BookRepository` (:40-41), observes with `DATE_FINISHED_DESC` (:71-76), copies by id (:110-113). `ListsTags.kt:23-73`, `ListsUiState.kt:22-32`.

## 6. Security rules and their tests

- `firebase/firestore.rules:17-31` `validBook()` (exact keys, sizes, optional int rating 1..10, int `dateFinishedEpochDay`, `updatedAt == request.time`); `:74-77` `users/{uid}/books/{bookId}` owner-only; `:89-100` list create with keys exactly `name`, `createdAt` (a `kind` field would be denied today) and the creator entry in the batch, update only `name`; `:111-114` `lists/{listId}/books/{bookId}` members + `validBook()`; `:118-120` own-uid members index; `:148-150` default deny (so `users/{uid}/movies` and `lists/{id}/movies` are denied today).
- `firebase/tests/`: `helpers.js` (`validBook`, `validList`, `seed`), `users.test.js` (access), `validation.test.js` (book fields), `lists.test.js` (creation, access), `listBooks.test.js`, `cascade.test.js`, `deletion.test.js`, `metadata-rate-limits.test.js` (non-vacuity against a relaxed copy). Run by `npm test` under `firebase emulators:exec` (CI job `rules-tests`).
- Rules are deployed by hand to the single project `rincon-de-lectura-b22af` (`README.md:159`), shared by every build: new rules must keep accepting what the already-installed app writes.

## 7. E2e

- `e2e/src/pages/tags.ts:19-58` mirrors `book_list_*`, the list-detail search tags and `book_edit_*`. `e2e/src/structure.test.ts:17-24`: selector markers `book_list_`, `book_edit_`, `list_detail_` forbidden outside `pages/` and `support/`; only `bookList.page.ts` and `bookEdit.page.ts` are required.
- Flows: `tests/bookLifecycle.e2e.ts`, `tests/librarySearch.e2e.ts`; fixtures `data/books.ts`. The app under test is the `e2e` build type with in-memory services.

## 8. Docs

- `README.md:16-22` (Spanish) feature bullets; the rules deploy command at `:159`.

## 9. Reuse vs duplication

| Piece | Today | Verdict |
|---|---|---|
| `Rating`, `MinRatingFilter`, `DateRangeFilter`, `BookSort` | neutral behavior | Reuse as is (no rename: `BookSort` appears in tags and e2e types) |
| `filterAndSort`, search folding | `List<Book>` | Generic over a small `LoggedEntry` interface (id, title, rating, date, search fields) |
| `BookRepository` port, Firestore seam/repository, uid scoping, in-memory store, read/delete use cases | book-typed, behavior identical for any entry | One generic implementation `<T : LoggedEntry>`; books keep their names through type aliases |
| DTO, mapper, `validBook()`, save validation | field-specific | Separate movie versions |
| Library list screen controls (date row, chips, count line, empty-message precedence) | private in `BookListScreen` | Extract parameterized composables (copy + tags); keep `BookListScreen`'s signature |
| Edit screen | book fields + metadata lookup | Separate `MovieEditScreen` (no lookup, adds director, year, date watched) reusing `RatingSlider` |
| List detail ViewModel | book-typed | Generic `<T : LoggedEntry>`; one screen with kind-specific copy and row |
| Lists, members, invites, cascade, membership index | per list | Reused: a list gets a `kind`; movie copies live in `lists/{id}/movies` |

## 10. Observations that shape the plan

- The current rules deny any `kind` field on a list and any `movies` path, so the rules slice must be merged and deployed before any app slice writes them; it must stay compatible with the installed app (lists without `kind` are book lists).
- A separate `movieLists` collection would duplicate members, invites, the invite-consumption rule, the membership index and the cascade; a `kind` on the existing list document keeps one membership model and still keeps the lists apart (S6).
- The edit screen has no date control, so "date watched" needs a new date input; books stay as they are.
- `SearchTopBar` hard-codes book labels; movies need "Search movies" and "Search by title or director".
- The account-deletion steps enumerate collections by name (`FirestoreAccountRemote.kt:41`, `ListCascade.kt:13`): both must learn `movies`, or a deleted account leaves movies behind.
- The metadata-proxy change (`openspec/changes/metadata-proxy/`, paused, #29) also modifies `account-deletion` "Data and Account Removed"; whichever archives second must merge both deltas.
