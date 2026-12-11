# Exploration: list-search

Tracking issue: #17. Feature doc: `odd/tasks/list-search.md` (S1–S6, L1–L3). Goal: a search action (magnifier) in the top app bar of "My books" and of a shared list's detail that narrows the shown books by a substring of the title or the author, ignoring case and accents, combined with the existing filters.

Package root: `app/src/main/java/com/librosleidos/` (`main/`), tests `app/src/test/java/com/librosleidos/` (`test/`).

## 1. Top app bar (where the magnifier must go)

- `main/MainActivity.kt:64-66`: ONE `Scaffold` for the whole app with `topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) }`. It wraps `AuthGate` (signed-in and signed-out graphs), so every screen shares this bar; it has no `actions` and no `navigationIcon`.
- `main/MainActivity.kt:119-126`: the `NavController` is created inside `LibrosLeidosNavHost`, i.e. inside the `Scaffold` content, so the bar cannot see the current destination or its ViewModel today.
- `main/MainActivity.kt:127-150`: the "My books" destination is a `Column` with `SignOutRoute`, "Delete account", "Shared lists" and then `BookListRoute(... Modifier.weight(1f))`.
- `main/MainActivity.kt:185-199`: the list detail destination renders `ListDetailRoute` with the list id from the route.
- `Modifier.e2eRoot()` is applied to the `Scaffold` (`MainActivity.kt:65`; debug impl `app/src/debug/java/com/librosleidos/ui/E2eRoot.kt:14`), so tags inside the top bar are already exposed as resource ids in debug/e2e.
- No icons dependency: `main/ui/list/BookListScreen.kt:311-321` draws the check mark as a local `ImageVector` ("the app has no icons dependency"). A magnifier and a close (X) icon must be drawn the same way.
- `test/MainActivitySmokeTest.kt` boots the real activity under Robolectric; it is the existing place to check the activity-level bar.

## 2. My books: state, ViewModel, screen

- `main/ui/list/BookListUiState.kt:20-29`: `books`, `sort`, `minRating`, `totalCount` (the count line's "M", after the date range and before the minimum rating, KDoc :16-18), `dateRange`, `isLoading`, `isEmpty`, `pendingDeleteId`. No search fields.
- `main/ui/list/BookListViewModel.kt:22-26,49-55`: `ListQuery(sort, minRating, dateRange)` in a `MutableStateFlow`; `uiState` = `query.flatMapLatest(::observeList)` combined with `pendingDeleteId` (:58-65). Every query change re-subscribes the repository flow.
- `main/ui/list/BookListViewModel.kt:95-112` `observeList`: with `ALL` one `getBooks` flow and `totalCount = books.size`; with a minimum two flows (`shown` and `inRange`) combined so `totalCount` is the in-range size. `isEmpty = books.isEmpty()` (:103).
- `main/ui/list/BookListRoute.kt:19-39`: pure prop wiring of the ViewModel into `BookListScreen`.
- `main/ui/list/BookListScreen.kt:77-150`: Add button, date-range `TextButton` row (:83-103), `SortChips` (:105), `MinRatingChips` (:107), `CountLine` when not loading (:109-111), then a `when`: loading (:115-119), filter-empty "No books match this minimum rating. Choose All to see your whole library." when `isEmpty && minRating != ALL` (:121-128, tag `FILTER_EMPTY`), empty library "No books yet. Add one to get started." (:130-135, tag `EMPTY_STATE`), else the `LazyColumn` (:137-147).
- `main/ui/list/BookListScreen.kt:289-309` `CountLine`: "M books" with `ALL`, "N of M books rated 5+" otherwise (`N = books.size`, `M = totalCount`), singular "book" when the count is 1 (:290), polite live region (:306), tag `book_list_count` (:307).
- `main/ui/list/BookListTags.kt:13-36`: `ADD_BUTTON`, `LOADING`, `EMPTY_STATE`, `LIST`, `DELETE_*`, `FILTER_EMPTY`, `COUNT`, builders `filter`, `minRating`, `sort`, `item`, `removeButton`, `ratingBadge`. No search tags.
- Tests: `test/ui/list/BookListScreenTest.kt` (687 lines), `test/ui/list/BookListViewModelTest.kt` (368 lines).

## 3. Domain query pipeline (where filtering happens today)

- `main/domain/model/BookQuery.kt:14-34` `filterAndSort(books, sort, minRating: Int?, fromEpochDay: Long?)`: pure filter (minimum rating, date bound) then sort with tie-breaks title, id. No text filter.
- `main/domain/usecase/GetBooksUseCase.kt:32-44`: resolves `DateRangeFilter` to an epoch day and calls `repository.observeBooks(sort, minRating.minimum, fromEpochDay)`.
- `main/domain/port/BookRepository.kt:18-23`: `observeBooks(sort, minRating, fromEpochDay)`. Implementations forward to `filterAndSort`: `main/data/firebase/FirestoreBookRepository.kt:26-30` (one snapshot listener over the whole collection, `observeAll` :40-41), `main/data/firebase/UidScopedBookRepository.kt:25-36`, `app/src/e2e/java/com/librosleidos/e2e/InMemoryBookRepository.kt:20-25`, `test/domain/usecase/FakeBookRepository.kt`, plus an inline fake in `test/ui/lists/ListDetailViewModelTest.kt:180-190`.
- Filtering is therefore in the domain (`filterAndSort`), reached through the port; the ViewModel only picks parameters and counts.
- `main/domain/model/Book.kt:13-21`: `title: String`, `author: String` (both non-null), `review` (out of scope for search).
- The domain already uses JDK APIs (`java.time.LocalDate` in `Book.kt:3`, `java.time.Clock` in `GetBooksUseCase.kt:8`).

## 4. Shared-list detail

- `main/ui/lists/ListDetailViewModel.kt:29-56`: a hand-rolled `MutableStateFlow<ListDetailUiState>`; `init` observes `listBooks.observeBooks(DATE_FINISHED_DESC, null, null)` and stores the result in `books` (:46-48); personal books for the copy picker are observed the same way (:49-51). No `GetBooksUseCase`, no filters, no sort control, no count line.
- `main/ui/lists/ListsUiState.kt:19-28` `ListDetailUiState(name, members, books, personalBooks, showCopyPicker, selfUid, message, left)`.
- `main/ui/lists/ListDetailScreen.kt:25-108`: one `LazyColumn`: list name, optional message, "Members" with Leave/Remove, an action row (Add book, Copy from my books, Invite :70-91), then one item per book with title, author and `RatingBadge` (:92-107, tags `list_detail_book_<id>`, `list_detail_book_rating_<id>`). There is no empty-books message today.
- `main/ui/lists/ListsRoute.kt:43-65` `ListDetailRoute`: prop wiring plus `LaunchedEffect(state.left)`.
- `main/ui/lists/ListsTags.kt:21-60`: `list_detail_*` constants and builders (`book`, `bookRating`, `copyItem`, `removeMember`).
- Tests: `test/ui/lists/ListDetailViewModelTest.kt` (fakes from `FakeLists.kt`), `ListDetailScreen` is exercised in `test/ui/lists/ListsScreenTest.kt:108,137,161` and `JoinScreenTest.kt:123`.

## 5. Text normalization helpers

- None. `grep Normalizer` over `app/src/main` has no hits; the only `lowercase()` calls build tags (`BookListTags.kt:24-29`, `BookEditTags.kt:25`).
- Name clash to avoid: the edit screen already has a metadata "Search by title" field and button (`main/ui/edit/BookEditScreen.kt:40-74`, tags `book_edit_search_field`, `book_edit_search_button`, mirrored at `e2e/src/pages/tags.ts:35-36`). That is the online metadata lookup, unrelated to this change.

## 6. E2e

- `e2e/src/pages/tags.ts:19-32` `bookListTags` mirrors `BookListTags` (no search tags, and `book_list_count` / `book_list_filter_empty` are not mirrored); there is no mirror of `ListsTags` (header comment `tags.ts:1-5` names only `BookListTags.kt` and `BookEditTags.kt`).
- `e2e/src/pages/tags.test.ts`: node tests pinning each mirrored tag.
- `e2e/src/pages/bookList.page.ts:13-107`: Page Object for the list and its delete dialog (`byTag`, `itemTitle`, `assertBookShown`, `assertBookAbsent`, `assertEmptyState`). `base.page.ts` has `typeText` with retries and `hideKeyboard`.
- `e2e/src/tests/bookLifecycle.e2e.ts`: the only flow (add, edit, delete); fixtures in `e2e/src/data/books.ts` ("The Clockwork Teapot", author "A. N. Example").
- `e2e/src/structure.test.ts:17-44`: only `pages/bookList.page.ts` and `pages/bookEdit.page.ts` are required; selector markers (`UiSelector`, `resourceId(`, `book_list_`, `book_edit_`) are forbidden outside `src/pages` and `src/support`. `wdio.conf.ts:11` runs `./src/tests/**/*.e2e.ts`.
- The e2e build has an in-memory shared-list repository (`app/src/e2e/.../InMemorySharedListRepository.kt`) but no Page Object or flow for lists.

## 7. Docs

- `README.md:19` (Spanish) lists the combined date and rating filters; a search bullet belongs next to it.

## 8. Observations that shape the plan

- The magnifier must live in the single activity-level `TopAppBar`, but the search state belongs to two destination-scoped ViewModels. A small top-bar slot (screen registers its search, the activity bar renders it) is needed; see design D5.
- Adding the query to `ListQuery` would re-subscribe the Firestore listener on every keystroke (`flatMapLatest`, `BookListViewModel.kt:58-59`). Applying a pure domain search function to the already observed list avoids that and serves the list detail, which does not use `GetBooksUseCase`.
- The count line's "M" (in-range count) already exists; the search only changes "N" and the wording.
- No storage, rules or port change is needed: the risk is UI-only.
