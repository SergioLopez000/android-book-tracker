# Exploration: want-to-read

Tracking issue: #19. Feature doc: `odd/tasks/want-to-read.md` (S1–S16, L1–L8; S13–S16 added after the first draft, see §11; S16 orders the wishlist oldest first). Goal: books and movies get a status, "want to read / want to watch" (wishlist) or finished, shown as two tabs inside each section; wishlist items carry no date, rating or review; statistics and shared lists only see finished items; documents without a status stay finished; the Firestore rules enforce the status values and the wishlist shape.

Branch: `docs/19-want-to-read-plan` from `dev` `5414cd83`. Package root `app/src/main/java/com/librosleidos/` = `A/`; JVM tests `app/src/test/java/com/librosleidos/` = `T/`; e2e build type `app/src/e2e/java/com/librosleidos/` = `E/`. L2 (the first exploration map) is checked below; every L2 claim held, with two corrections (§9).

## 1. Domain models

- `A/domain/model/Book.kt:17-28`: `data class Book(id, title, author, coverUrl, rating: Rating?, review: String, dateFinished: LocalDate) : LoggedEntry`; `loggedOn = dateFinished` (`:26`), `searchFields = [title, author]` (`:27`). No status. `dateFinished` is non-null.
- `A/domain/model/Movie.kt:18-30`: `Movie(id, title, director, year: Int?, rating, review, dateWatched: LocalDate, posterUrl: String? = null)`; `loggedOn = dateWatched` (`:28`). `posterUrl` was added last with a default (`:26`), the pattern a new `status` parameter can follow so existing constructors keep compiling.
- `A/domain/model/LoggedEntry.kt:15-21`: `interface LoggedEntry { id; title; rating; loggedOn: LocalDate; searchFields }`. `loggedOn` is non-null and drives sort, the date-range filter and the statistics. A wishlist item has no date, so either `loggedOn` becomes nullable or wishlist items stop being `LoggedEntry`s. Every reader of `loggedOn`:
  - `A/domain/model/BookQuery.kt:25,30` (date sort and the rating-sort tie-break) and `:36` (`entry.loggedOn.toEpochDay() >= fromEpochDay`).
  - `A/domain/model/YearCount.kt:11-15` (`countByYear` groups by `loggedOn.year`).
  - No UI reads `loggedOn`: the rows read `book.dateFinished` (`A/ui/list/BookListScreen.kt:199`) and `movie.dateWatched` (`A/ui/movies/MovieListScreen.kt:166`).
- `A/domain/model/BookSort.kt:10-13`: `DATE_FINISHED_DESC`, `RATING_DESC`. Neither makes sense for undated, unrated items.
- `A/domain/model/BookSearch.kt:29-43`: `matchesSearch` / `searchEntries` read only `searchFields`, so search works the same on wishlist items.
- Precedent for a stored enum with a legacy default: `A/data/firebase/ListKindField.kt:11-24` (`kind`: absent or `"books"` → `BOOKS`, `"movies"` → `MOVIES`, anything else → `null`, so the list is not shown). The status field can follow the same shape (S11: absent = finished; unknown = hidden).

## 2. Port and use cases

- `A/domain/port/EntryRepository.kt:19-24`: `observe(sort, minRating, fromEpochDay): Flow<List<T>>`, `findById`, `save`, `delete`. `BookRepository`/`MovieRepository` are aliases (`BookRepository.kt:15`).
- Implementations and fakes of `observe` (all apply `filterAndSort`):
  - `A/data/firebase/FirestoreEntryRepository.kt:31-32` (`observeAll().map { filterAndSort(...) }`), `:34` `findById` reads the whole collection.
  - `A/data/firebase/UidScopedEntryRepository.kt:26-31` (delegates `observe(sort, minRating, fromEpochDay)`).
  - `E/e2e/InMemoryEntryRepository.kt:21-22`.
  - `T/domain/usecase/FakeBookRepository.kt:29-33`, `T/domain/usecase/FakeMovieRepository.kt:25-26`.
- Callers of `observe`:
  - `A/domain/usecase/GetEntriesUseCase.kt:27-43` (the lists; `GetBooksUseCase` is its alias, `GetBooksUseCase.kt:11`).
  - `A/domain/usecase/GetEntryStatsUseCase.kt:16-19`: `repository.observe(DATE_FINISHED_DESC, null, null).map(::countByYear)`, every entry of the section (spec `library-statistics` "Statistics Count All Entries of the Section").
  - `A/ui/lists/ListDetailViewModel.kt:72-74` (the list's own entries) and `:75-77` (the user's personal entries, the copy picker).
- `A/domain/usecase/SaveBookUseCase.kt:30-55`: rejects blank title, invalid rating (raw `Int?` turned into `Rating`, `:34-38`) and a future `dateFinished` (`:39-41`, `LocalDate.now()` without a clock). `SaveBookRequest` (`:62-70`) has `dateFinished: LocalDate` (non-null) and `review: String = ""`. Rejections `BLANK_TITLE`, `INVALID_RATING`, `FUTURE_DATE_FINISHED` (`:77-81`).
- `A/domain/usecase/SaveMovieUseCase.kt:29-58`: one `when` in the order title, year, rating, date (`:31-43`); `SaveMovieRequest` (`:70-79`) has `dateWatched: LocalDate`. Rejections `:86-91`. It takes an injected `Clock`.
- The raw-input pattern: a request field whose domain type cannot hold an invalid value (rating as `Int?` → `Rating`) is validated once in the use case. A status chosen from a closed control has no raw form, so an enum in the request makes an unknown status unrepresentable before the database (S2); the use case still owns the cross-field rules (S4: no date/rating/review on wishlist).

## 3. Mappers and codecs

- `A/data/firebase/BookDto.kt:9-16`: `BookDto(title, author, coverUrl, rating: Long?, review: String, dateFinishedEpochDay: Long)`.
- `A/data/firebase/BookMapper.kt`: field names `:8-16` (no status); `toDto` `:18-25`; `toDomain` `:27-39`; `toFields` `:48-56` writes `rating` only when rated (`:52`) and always `review` and `dateFinishedEpochDay`; `toBookDto` `:65-77` returns `null` (document skipped) when `title`, `author`, `review` or `dateFinishedEpochDay` is missing (`:66-67,75-76`); unknown fields are ignored (doc `:59-64`).
- `A/data/firebase/BookCodec.kt:7-12`: `EntryCodec` wrapper.
- `A/data/firebase/MovieDto.kt:9-17`, `A/data/firebase/MovieMapper.kt`: field names `:8-18`; `toFields` `:54-63` omits `year`, `rating`, `posterUrl` when unset; `toMovieDto` `:73-81` skips a document missing `title`, `director`, `review` or `dateWatchedEpochDay`; an invalid `posterUrl` reads as unset (`:80`); `MovieCodec` `:98-103`.
- `A/data/firebase/FirestoreEntriesRemote.kt:32`: `document.data?.let(codec::decode)?.let { RemoteEntry(...) }`: a `null` decode drops the document. `FirestoreEntryRepository.kt:45-53` also drops a document whose `toDomain` throws `IllegalArgumentException` or `DateTimeException`. A domain invariant (`require`) in `Book`/`Movie` therefore skips one bad document without breaking the listener.
- Writes are full-document `set` (`FirestoreEntryRepository.kt:36-37`, `BookMapper.kt:45-47`): omitting a key removes it, so marking a wishlist item as finished (or back) never leaves stale fields.

## 4. Firestore rules and rules tests

- `firebase/firestore.rules:17-32` `validBook()`: `hasOnly([title, author, coverUrl, rating, review, dateFinishedEpochDay, updatedAt])` and `hasAll([title, author, coverUrl, review, dateFinishedEpochDay, updatedAt])`; `dateFinishedEpochDay is int` (`:30`). A `status` key is denied today, and a document without `review` or `dateFinishedEpochDay` is denied.
- `firebase/firestore.rules:39-56` `validMovie()`: `hasOnly([..., 'posterUrl'])`, `hasAll([title, director, review, dateWatchedEpochDay, updatedAt])`.
- Use sites: personal `users/{uid}/books` `:103-106`, `users/{uid}/movies` `:108-111`; list copies `lists/{listId}/books` `:148-151` and `/movies` `:153-156`, both reusing `validBook()`/`validMovie()` plus `listKind(listId)`. The shared-copy path must stop accepting a wishlist shape while the personal path accepts it (S10, S12).
- Enum precedent in the rules: `request.resource.data.kind in ['books', 'movies']` (`:127`).
- Rules tests (`node --test`, emulator, `firebase/tests/`): `helpers.js:28-52` `validBook()` / `validMovie()` fixtures with `withOverrides` (`:19-25`, `undefined` removes a field); `validation.test.js` (books), `movieValidation.test.js`, `posterUrl.test.js` (the optional-field precedent, personal and list paths), `listBooks.test.js`, `listKinds.test.js`. A new `wishlist.test.js` fits the convention. CI job `rules-tests` gates `ci-gate` (`openspec/config.yaml` verify rules).
- Spec baselines: `openspec/specs/firestore-security-rules/spec.md` "Data Validation and Size Limits" (`:193-246`, "miss any required field other than `rating`" must change), "Movie Data Validation" (`:311-377`), "List Kind Enforcement" (`:378-411`), "Emulator Rules Tests" (`:267-290`, every requirement needs an allow and a deny case).
- Deploy precedent: metadata-proxy slice 7 / [USER] step 10 (`openspec/changes/archive/2026-12-18-metadata-proxy/tasks.md:359`): rules with a new optional field are deployed before any build that writes the field, because a write against older rules is denied as a whole.

## 5. List, filter, search and statistics

- `A/ui/library/LibraryPage.kt:11-41`: `LibraryQuery(sort, minRating, dateRange)` and `observeLibrary(query, source)`, the shared pipeline of `BookListViewModel.kt:115-116` and `MovieListViewModel.kt:107`. It has no notion of status. `BookListViewModel.kt:26-28` and `MovieListViewModel.kt:30` apply the search on the observed page, so search already applies to "what the list shows": scoping it to the current tab (S9) only needs the observed list to be the tab's.
- `A/ui/list/BookListScreen.kt:76-132`: one `LazyColumn`; the controls are its header item (`item(key = "library_header")`, `:77`), then the rows (`:124`); copy `:167-169` ("No books yet. Add one to get started.", the min-rating empty text, "No books match your search."). The row (`:176-206`) shows title, author, cover, badge, `dateFinished` (`:199`) and "Remove". `A/ui/movies/MovieListScreen.kt:121-123,166` likewise ("Watched {date}").
- `A/ui/library/LibraryControls.kt:11-12,92`: chips (`FilterChip`) for range, sort and minimum rating. No tab component exists in `ui/`; Material3 `PrimaryTabRow`/`Tab` is on the classpath (Compose BOM, Material3) with no new dependency.
- Spec "Library Controls Scroll With the List" (`book-library/spec.md:209-226`, `movie-library/spec.md:175-192`): the controls scroll with the list; at 320x640 the first row must stay visible with the controls and the bottom bar.
- Statistics: `GetEntryStatsUseCase.kt:16-19` counts every entry; `A/di/AppContainer.kt:134-141` builds it per section; `countByYear` needs a date (`YearCount.kt:12`). With wishlist items the count must exclude them (S8).
- `openspec/specs/book-search/spec.md` is scope-agnostic ("the shown books", `:5`, `:80-82`, `:123-125`): it defines matching, the top-bar field and the no-matches message. It needs no delta; the scope (the current tab, S9) is a library requirement.

## 6. Shared-list copy

- `A/ui/lists/ListDetailViewModel.kt:75-77`: the copy picker shows `personalEntries.observe(DATE_FINISHED_DESC, null, null)`, every personal entry. `:111-114` `onCopyEntry` saves `personalEntries.findById(id)` into the list as is (same id, all fields). Without a change a wishlist item would be offered and copied (and denied by the rules once they restrict list copies, a silent failure: writes are fire-and-forget, `FirestoreEntryRepository.kt:36-37`).
- `A/ui/lists/ListDetailCopy.kt:21-31` and `A/ui/lists/MovieListDetail.kt:11-20`: picker texts ("Copy a book into this list", "You have no books to copy.").
- "Add book" / "Add movie" inside a list open the same edit forms over the list's repository: `A/di/AppContainer.kt:119-131` (`bookEditViewModelFactory(bookId, listId)`: `SaveBookUseCase(listBooks(listId))`) and `:151-172` (movies); routes `A/MainActivity.kt:181-188` (`listEditRoute`, `listMovieEditRoute`). A status control on those forms would let a member create a wishlist copy, so the list forms must not offer it (S10).
- Spec baselines: `shared-book-lists/spec.md` "Books Are Copies" (`:52-79`), "Movies Are Copies" (`:259-277`).

## 7. Edit screens

- Book form: `A/ui/edit/BookEditScreen.kt:34-120`: lookup, title, author, rating slider (`:95`), review (`:102`), Cancel/Save; **no date input**: `BookEditUiState.dateFinished` defaults to `LocalDate.now()` (`BookEditUiState.kt:23`), an edit keeps the stored date (`BookEditViewModel.kt:81`), and only the date error is rendered (`BookEditScreen.kt:106-107`). `onDateFinishedChanged` exists (`BookEditViewModel.kt:104-106`) but no UI calls it. S5 ("today's date prefilled to confirm or change it") therefore needs a date-finished picker on the book form.
- Movie form: `A/ui/movieedit/MovieEditScreen.kt:58-140` with the read-only date field and picker `:187-240` (`DateWatchedField`, `notAfter(today)` `:176-178`, tags `movie_edit_date_field`, `_date_dialog`, `_date_confirm_button`). This picker is the component to extract and reuse for books.
- `A/ui/movieedit/MovieEditUiState.kt:11-28` (`dateWatched: LocalDate`), `MovieEditViewModel.kt:52` (new movie: today from the clock), `:83` (edit keeps the date), `:199-207` `toRequest()`.
- Tags: `A/ui/edit/BookEditTags.kt:8-26`, `A/ui/movieedit/MovieEditTags.kt`; `BookEditTags.error(field)` (`:25`) gives `book_edit_error_date_finished` for free.
- Routes: `A/MainActivity.kt:158-188` (`ROUTE_EDIT`, `editRoute`, `MovieRoutes.EDIT`, `movieEditRoute`), the movie edit destination `:318-334` (`isEdit = movieId != null`). A "mark as finished" entry needs one more optional argument on both edit routes.

## 8. e2e fakes and pages

- In-memory wiring: `E/e2e/InMemoryEntryRepository.kt:15-22` (`filterAndSort`), `InMemoryBookRepository.kt`, `InMemorySharedListRepository.kt`; `E/E2eApp.kt`; Robolectric `T/SmokeTestApp.kt`. They hold domain objects, so they follow the domain change with the port signature only.
- Pages: `e2e/src/pages/{base,bookList,bookEdit,movieList,movieEdit,sectionNav,stats}.page.ts`; tag mirror `e2e/src/pages/tags.ts:20-96` checked by `tags.test.ts`; `e2e/src/structure.test.ts:17-26` `SELECTOR_MARKERS` (selectors only in Page Objects). Tests `e2e/src/tests/{bookLifecycle,librarySearch,movieLookup,movieSection,readingStats}.e2e.ts`. Conventions (from reading-stats): one behavior per test under the 60 s mocha timeout, 320x640 emulator, the current date computed at run time.

## 9. Corrections and additions to L2

1. **Older app versions do not see wishlist items at all.** L2's risk was "an older app editing a wishlist item drops `status` → it reads as finished". With the wishlist shape of S4 (no `review`, no date), the installed mappers return `null` for such a document (`BookMapper.kt:75-76`, `MovieMapper.kt:78-79`), so an older app never shows, edits or copies a wishlist item; it cannot drop its status. What remains: on an older app the wishlist is invisible (and, before the rules deploy, cannot be written). Accepted under S11 (no migration); recorded as a risk.
2. **The book form has no date input** (§7). S5 for books implies adding one.
3. Older apps writing finished items keep working against the new rules as long as a finished document without `status` stays valid (S11), which the design keeps.
4. `section-navigation` is untouched: the tabs live inside the Books and Movies destinations; the bottom bar, titles and Back are unchanged.

## 10. Findings that shape the design

1. A status enum in the domain plus a nullable entry date is the smallest change that keeps one repository, one listener and one pipeline per section.
2. Giving `observe` a status parameter that defaults to finished makes every existing caller (statistics, copy picker, list contents) finished-only without touching them: S8 and S10 follow from the default and are pinned by tests.
3. Omitting `status` for finished documents keeps every finished document byte-identical to what installed versions write and read, so only wishlist writes depend on the rules deploy.
4. The rules split `validBook()`/`validMovie()` into a finished shape (today's, plus an optional `status == 'finished'`) and a wishlist shape; list copies accept only the finished shape.
5. The book form needs a date picker (shared with movies) for S5.

## 11. Date added (S15, L6)

S15 orders the wishlist by date added, which no stored field provides today (`updatedAt` is server-written on every save and never read, `BookMapper.kt:41-47,59-64`). Evidence for a new `addedAt` field:

- Server time is already the convention for every timestamp the app writes: `FirestoreEntriesRemote.kt:46` passes `FieldValue.serverTimestamp()` as the codec's `updatedAt` marker; `FirestoreListsRemote.kt:76,85` and `FirestoreInvitesRemote.kt:67` write `createdAt` / `joinedAt` the same way, and the rules pin them with `== request.time` (`firebase/firestore.rules:31,55,89,129`).
- `Timestamp` ↔ `Instant` conversion already exists in the data layer: `InviteMapper.kt:11` (encode) and `:20` (decode), so the domain can carry `java.time.Instant`.
- The listener reads `document.data` with the default server-timestamp behavior (`FirestoreEntriesRemote.kt:32`): a field written with the marker and not yet confirmed by the server reads as `null` locally. An offline-created wishlist item therefore has no `addedAt` in the app until it syncs; the design must sort and re-save such an item without writing a client-chosen time.
- Full-document writes (`FirestoreEntryRepository.kt:36-37`) mean an edit must carry the loaded `addedAt` back, and marking an item finished drops the field without extra code.
- The rules can compare with the stored value through `resource.data` (no extra `get()`), as the `lists` update rule already does with `diff(resource.data)` (`firebase/firestore.rules:133-135`).
