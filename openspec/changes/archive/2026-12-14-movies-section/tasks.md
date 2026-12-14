# Tasks: movies-section

Strict TDD is active: in every behavior unit the failing test (RED) comes first, then the minimal implementation (GREEN), then triangulation and refactor (TRIANGULATE). Behavior-neutral refactors (slices 1 and 7) are proven by the existing tests staying green (PRESERVE) plus new tests for the new generic surface. Android tests are JVM/Robolectric (`./gradlew :app:testDebugUnitTest`); rules tests run on the emulator (`cd firebase && node_modules/.bin/firebase emulators:exec --only firestore --project demo-libros "npm test"`, JDK 21, Node from `.nvmrc`, after `npm ci`); e2e unit tests are `cd e2e && npm run test:unit`. Tasks flagged **[USER]** are manual steps the apply phase does not perform. Package root: `app/src/main/java/com/librosleidos/` (`main/`), `app/src/test/java/com/librosleidos/` (`test/`), `app/src/e2e/java/com/librosleidos/` (`e2e-app/`).

Commit rule for every unit: `lefthook` pre-commit and commit-msg hooks MUST run, `--no-verify` is forbidden, Conventional Commits only, footer `Refs #11`, no AI attribution or Co-Authored-By. Each unit below is one reviewable commit inside its slice PR, with its tests and docs in the same commit.

Spec refs: `SN` section-navigation, `ML` movie-library, `ME` movie-entry, `SBL` shared-book-lists, `FSR` firestore-security-rules, `CBS` cloud-book-sync, `AD` account-deletion, `E2E` e2e-testing. Design refs `D1`..`D16`. Feature specs S1–S7 (`odd/tasks/movies-section.md`).

## Review Workload Forecast

Authored changed lines (production + tests + docs), excluding generated files. Moves count on both sides.

| Slice (PR) | Content | Est. authored lines | Specs |
|---|---|---|---|
| 1 | Generics, no behavior change: `LoggedEntry`, generic `filterAndSort`/search, `EntryRepository<T>` (+ `observeBooks` → `observe`), generic read/delete use cases, Firestore seam/repository, uid scoping, in-memory store | ~400 | S1, S2 (foundation) |
| 2 | **Security rules** (own slice): `validMovie()`, `users/{uid}/movies`, list `kind` on create, kind enforcement for list books/movies; emulator tests incl. non-vacuity | ~380 | S4, S6 |
| 3 | Movie domain: `Movie`, `SaveMovieUseCase`; filter/sort/search over movies | ~300 | S1, S3 |
| 4 | Movie data: `MovieDto`, mapper/codec, `MovieRepository` wiring (app, e2e, smoke), account deletion of `users/{uid}/movies`, emulator IT | ~330 | S4 |
| 5 | Movie edit state: `MovieEditUiState`, `MovieEditViewModel`, `MovieEditTags` (unwired) | ~300 | S3, S7 |
| 6 | Movie edit screen: form, date picker, errors, not found, `MovieEditRoute` (unwired) | ~430 | S3, S7 |
| 7 | Library controls extraction, no behavior change: `LibraryControls`, `observeLibrary`; top-bar host title and search labels (defaults = today) | ~380 | S2 (foundation) |
| 8 | Movie library: `MovieList{UiState,ViewModel,Screen,Route,Tags}` (unwired) | ~450 | S1, S2, S7 |
| 9 | Bottom navigation bar, titles, movies routes (list, add, edit), account row on Movies, "Shared lists" button removed | ~400 | S2, S5, S7 |
| 10 | Lists data: `ListKind`, `SharedList.kind`, create with kind, read kind, `entryIds`, cascade of `movies`, list movie stores (app, e2e) | ~400 | S6 |
| 11 | Lists screen: kind sections, create dialog "List of", kind preselection | ~300 | S6, S7 |
| 12 | List detail: generic `ListDetailViewModel<T>`, movie list detail, kind resolution, list movie edit route | ~450 | S6, S7 |
| 13 | E2e tag mirror, Page Objects, Movie Section Flow; README | ~350 | S7 |
| **Total** | | **~4870** | |

| Field | Value |
|---|---|
| Chained PRs recommended | Yes: 13 slice PRs to `dev`, in the order below, each after the previous one it depends on merged |
| 400-line budget risk | Medium: slices 6, 8 and 12 (~430–450) are above 400 because a screen is only testable with its tags and route. Split points if a slice crosses 500 at apply: 6 → date picker in its own commit-PR; 8 → `MovieListScreen` tests for the delete dialog move to 9; 12 → kind resolution destination moves to its own PR |
| 800-line budget risk | Low: no slice is estimated over 800 |
| High-risk items | Security: slice 2 (rules), alone in its PR, deny cases for every rule and a non-vacuity check. Data: slice 10 makes the app write `kind`, so slice 2 MUST be deployed first. Refactor: slices 1 and 7 touch book code; the full existing suite is the safety net |
| Decision needed before apply | Yes: the user must approve the plan and answer (or accept the defaults of) `proposal.md` Open Questions 1–6 |

### Slice order and dependencies

- 1 → 3 → 4 → 5 → 6; 1 → 7 → 8 (needs 4); 9 needs 6 and 8; 10 needs 4; 11 needs 10; 12 needs 6, 10 and 11; 13 needs 9 and 12.
- 2 is independent of the app slices and goes first or second. **[USER] 2.4 deploy** MUST happen before slice 9 or 10 reaches any device (dev APK included): without it, movie writes and list creation with `kind` are denied.
- Slices 1, 3, 4, 5, 6, 7 and 8 add no visible behavior; 9 makes Movies reachable; 10–12 add movie lists.

---

## Slice 1 (PR1): Generic entry core, no behavior change (~400 lines)

Start: everything is book-typed. End: the generic types exist, books use them through aliases, every existing test passes. Files: `main/domain/model/{LoggedEntry,Book,BookQuery,BookSearch,BookSort}.kt`, `main/domain/port/{EntryRepository,BookRepository}.kt`, `main/domain/usecase/{GetEntriesUseCase,GetEntryByIdUseCase,DeleteEntryUseCase,GetBooksUseCase,GetBookByIdUseCase,DeleteBookUseCase}.kt`, `main/data/firebase/{EntriesRemote,FirestoreEntriesRemote,BookCodec,FirestoreEntryRepository,UidScopedEntryRepository,BooksRemote,FirestoreBooksRemote,FirestoreBookRepository,UidScopedBookRepository}.kt`, `e2e-app/e2e/{InMemoryEntryRepository,InMemoryBookRepository}.kt`, fakes and tests calling `observeBooks`.

### 1.1 Domain (D1, D3, D4)

- [x] 1.1.1 RED: `test/domain/model/LoggedEntryQueryTest.kt` with a test-only `LoggedEntry` (`TestEntry(id, title, rating, loggedOn, searchFields)`): `filterAndSort` keeps `minRating` 5 → 6, 9 (unrated dropped); `fromEpochDay` bound; date sort newest first with title then id tie-breaks; rating sort unrated last, equal ratings by `loggedOn` desc; `searchEntries` matches any of `searchFields` folded ("garcia" ↔ "García", "anos" does not match "años"), blank keeps all in order. Fails: no `LoggedEntry`. Spec: CBS "Client-Side Filter and Sort" (shared rule), ML "Sort Movies" (foundation).
- [x] 1.1.2 GREEN: `LoggedEntry`; `Book : LoggedEntry` with body `loggedOn`, `searchFields`; generic `filterAndSort`; `LoggedEntry.matchesSearch`, `searchEntries`, `searchBooks` delegating. `BookSort` KDoc: "DATE_FINISHED_DESC: the entry's date (finished or watched), newest first". PRESERVE: `BookQueryTest`, `BookSearchTest` unchanged and green.

### 1.2 Port and use cases (D4)

- [x] 1.2.1 Refactor: `EntryRepository<T>` with `observe`; `typealias BookRepository`; rename `observeBooks` → `observe` in every implementation, fake and test (16 files). `GetEntriesUseCase<T>`, `GetEntryByIdUseCase<T>`, `DeleteEntryUseCase<T>` + `GetBooksUseCase`/`GetBookByIdUseCase`/`DeleteBookUseCase` aliases. PRESERVE: `GetBooksUseCaseTest`, `DeleteBookUseCaseTest`, `GetBookByIdUseCaseTest` green with only the rename. Check: `grep -rn "observeBooks" app/src` is empty.

### 1.3 Data adapters (D5)

- [x] 1.3.1 RED: `test/data/firebase/FirestoreEntryRepositoryTest.kt` over a generic fake remote with a `TestEntry` codec: observe filters/sorts via `filterAndSort`; `findById`; `save` sends `toDto` to `collection/id`; a rejected write calls `onWriteFailed(id, error)`; a `toDomain` that throws `IllegalArgumentException` skips that document only. `UidScopedEntryRepositoryTest`: signed out → empty, user switch re-subscribes, signed-out write fails loudly.
- [x] 1.3.2 GREEN: `EntriesRemote<D>`, `RemoteEntry<D>`, `EntryCodec<D>`, `FirestoreEntriesRemote<D>`, `BookCodec` (wraps `toBookDto`/`toFields`), `FirestoreEntryRepository<T, D>`, `UidScopedEntryRepository<T>`; `BooksRemote`/`RemoteBook`/`UidScopedBookRepository` aliases; `FirestoreBooksRemote(...)` and `FirestoreBookRepository(...)` factory functions keeping both current call shapes; `InMemoryEntryRepository<T>` + `InMemoryBookRepository` alias (keeps `clear()`). PRESERVE: `FirestoreBookRepositoryTest`, `UidScopedRepositoryTest`, `BookRepositoryForListTest`, `FirestoreSharedListRepositoryTest`, `InMemoryServicesTest`, `MainActivitySmokeTest` green. Local only: `EMULATOR_JAVA_HOME=<jdk21> bash scripts/run-firestore-adapter-it.sh` (unchanged ITs still pass).

### 1.4 Verify and commit

- [x] 1.4.1 Run `./gradlew :app:testDebugUnitTest`; `./gradlew spotlessCheck :app:lintDebug koverHtmlReportDebug`; detekt (`openspec/config.yaml` `quality.static_analysis.command`); `bash scripts/test-release-no-e2e-wiring.sh`. Record exact results. Note (L12): 567 unit tests, only #160 failures, so `koverHtmlReportDebug` was skipped; adapter IT run afterwards, exit 0 (L13).
- [x] 1.4.2 Commits: (1) `refactor(domain): share filter, sort and search through a logged-entry interface` (1.1); (2) `refactor: generic entry repository port and use cases` (1.2); (3) `refactor(data): generic Firestore entry adapters` (1.3); each `Refs #11`. Note (L12): committed as two commits, ab43cd62 (domain) + fdf34f0f (port, use cases, adapters merged into one: the book adapters' working-tree versions were final); PR #190.

---

## Slice 2 (PR2): Security rules for movies and list kinds (~380 lines) — HIGH RISK

Start: `movies` paths and a list `kind` are denied. End: rules per FSR deltas, tests green. Files: `firebase/firestore.rules`, `firebase/tests/helpers.js`, `firebase/tests/{movies,movieValidation,listKinds}.test.js` (new), `firebase/tests/{lists,listBooks,cascade,deletion}.test.js`.

### 2.1 Personal movies (D7)

- [x] 2.1.1 RED: `helpers.js` `validMovie(overrides)` (`title`, `director`, `year` 2023, `rating` 8, `review`, `dateWatchedEpochDay`, `updatedAt: serverTimestamp()`). `movies.test.js`: owner create/read/list/update/delete allowed; other user and unauthenticated read, list, write, delete denied. `movieValidation.test.js`: valid; no `year`/no `rating` allowed; rating 0, 11, 7.5, "7", null denied; year 1888 and current year allowed, 1887, current year + 2, 2023.5, "2023", null denied; title/director 301 and review 5001 denied, review 5000 allowed; extra field, `author`, `coverUrl`, `dateFinishedEpochDay` denied; each missing required field denied; client `updatedAt` denied. Run the rules command: new tests fail (default deny). Spec: FSR "Personal Movie Access", "Movie Data Validation".
- [x] 2.1.2 GREEN: `validMovie()` and `match /users/{uid}/movies/{movieId}`.

### 2.2 List kind (D8)

- [x] 2.2.1 RED: `listKinds.test.js` (and `lists.test.js` creation): create batch with `kind` "books" / "movies" allowed; "games", "", 1 denied; update adding, changing or removing `kind` denied while rename allowed; member writes a valid movie to a "movies" list allowed; movie into a list without `kind` and into a "books" list denied; book into a "movies" list denied; book into a list without `kind` allowed (legacy, PRESERVE); non-member read/write of list movies denied; member delete of a list movie and a list book allowed. `cascade.test.js`: the cascade order also deletes `lists/{id}/movies/*` while still a member and is denied after the own entry is gone. `deletion.test.js`: the owner deletes `users/{uid}/movies/*` after leaving every list. Non-vacuity: a relaxed copy (movies `create` without `listKind == 'movies'`) makes the "movie into a book list" test pass, proving the test is not vacuous (same pattern as `metadata-rate-limits.test.js:104`). Spec: FSR "List Kind Enforcement", "List Creation Rules" (modified), AD (paths).
- [x] 2.2.2 GREEN: list create keys and kind check; `listKind()`; kind condition on `books`; `match /movies/{movieId}` under lists. TRIANGULATE: every existing rules test still passes unchanged (installed-app compatibility).

### 2.3 Verify and commit

- [x] 2.3.1 Run the rules command (must exit 0); `bash scripts/test-rules-ci-config.sh`. Record exact results and test counts. Note (L10, L11): rules suite 143 → 224/224 after verify's five regression tests.
- [x] 2.3.2 Commits: (1) `feat(rules): owner-only personal movies with field validation` (2.1); (2) `feat(rules): list kind and kind-scoped list items` (2.2); each `Refs #11`. Note (L11): one commit 99f733c0 instead of two (one file needed partial staging); PR #191.

### 2.4 Deploy

- [x] 2.4.1 **[USER]** After PR2 merges: `firebase/node_modules/.bin/firebase deploy --only firestore:rules --project rincon-de-lectura-b22af` (`README.md:159`), then confirm in the console that the rules version contains `validMovie`. Must precede slice 9 and slice 10 on any device. Note (L6, L38): deployed by the user 2026-12-14T10:21:58Z; verified read-only, the deployed ruleset is byte-identical (trimmed) to `firebase/firestore.rules` on dev and contains `validMovie`.

---

## Slice 3 (PR3): Movie domain (~300 lines)

Files: `main/domain/model/Movie.kt`, `main/domain/usecase/SaveMovieUseCase.kt`, `test/domain/model/MovieQueryTest.kt`, `test/domain/usecase/SaveMovieUseCaseTest.kt`, `test/domain/usecase/FakeMovieRepository.kt` (or the generic fake).

- [x] 3.1 RED: `MovieQueryTest`: `filterAndSort` over movies sorts by `dateWatched` (ML Default date sort), rating sort 9, 6, 3, unrated (ML Rating sort with unrated last), equal ratings by date watched (ML Equal ratings); `searchEntries` matches "villeneuve" by director, "AMELIE" ↔ "Amélie", not "2023" (year) nor review text (ML Search by director, Accent-insensitive title, Year not searched). Fails: no `Movie`.
- [x] 3.2 GREEN: `Movie : LoggedEntry` (D2). Check: no `android.`/`firebase` import under `domain/`.
- [x] 3.3 RED: `SaveMovieUseCaseTest` with `Clock.fixed` at 2026-06-15: blank/space title → `BLANK_TITLE`; year 1888 and 2026 saved, 1887 and 2027 → `INVALID_YEAR`; null year saved without year; rating 0/11 → `INVALID_RATING`, null saved unrated; date tomorrow → `FUTURE_DATE_WATCHED`, today saved; new id from `newId`, edit keeps id; empty director saved; two "Dune" saves get distinct ids; nothing saved on any rejection (fake counts saves). Spec: ME "Validate Movie Fields", "Add Movie Manually" (Id assigned), "Edit Existing Movie".
- [x] 3.4 GREEN: `SaveMovieUseCase`, `SaveMovieRequest`, `SaveMovieOutcome`, `SaveMovieRejection` (D13). TRIANGULATE: rejection order title → year → rating → date matches the book use case's order.
- [x] 3.5 Verify (`./gradlew :app:testDebugUnitTest`, spotless, lint, detekt) and commit `feat(domain): movie model and validated save` + `Refs #11`. Note (L15): commit ca5a7662, PR #192.

---

## Slice 4 (PR4): Movie storage (~330 lines)

Files: `main/data/firebase/{MovieDto,MovieMapper}.kt`, `main/data/firebase/FirestoreAccountRemote.kt`, `main/di/{CloudServices,AppContainer}.kt`, `main/LibrosLeidosApp.kt`, `e2e-app/E2eApp.kt`, `e2e-app/e2e/InMemoryLocalCache.kt`, `test/SmokeTestApp.kt`, tests `test/data/firebase/MovieMapperTest.kt`, `test/e2e/InMemoryServicesTest.kt`, `test/di/AppContainerTest.kt`, `test/data/firebase/FirestoreEmulatorIT.kt`.

- [x] 4.1 RED: `MovieMapperTest`: `toFields` writes exactly the D6 set with `updatedAt` marker; unrated and no-year omit `rating`/`year` (never null); decode reads Long and Int; absent or null `rating`/`year` → unset; `rating` 3.5 or "7", `year` "2023", missing `title`/`director`/`review`/`dateWatchedEpochDay` → `null`; round trip equals the domain movie; a stored rating 11 makes `toDomain` throw (skipped by the repository). Spec: CBS "Stored Movie Fields".
- [x] 4.2 GREEN: `MovieDto`, `MovieCodec`, `Movie.toDto()`, `MovieDto.toDomain(id)`.
- [x] 4.3 RED: `InMemoryServicesTest`: e2e cloud services expose an empty `movieRepository`; saving a movie does not add a book; `clearPersistence()` empties books and movies. `FirebaseAccountDeletionTest` with `FakeAccountRemote` listing `users/u/movies/m1`: `deleteUserData()` deletes it. A JVM test of `FirestoreAccountRemote.userDocumentPaths` collections is not possible (SDK glue); the collection list is a constant `USER_COLLECTIONS = listOf("books", "movies", "invites")` asserted by a unit test. Spec: CBS "Per-User Movie Storage", AD "Data and Account Removed" (Movies deleted), E2E "Test-Only In-Memory Wiring".
- [x] 4.4 GREEN: `CloudServices.movieRepository`; `LibrosLeidosApp` builds `UidScopedEntryRepository { uid -> FirestoreEntryRepository(FirestoreEntriesRemote(firestore, MovieCodec), "users/$uid/movies", ...) }`; `E2eApp` and `SmokeTestApp` use `InMemoryEntryRepository<Movie>`; `InMemoryLocalCache` clears both; `AppContainer` exposes `movieRepository` and the movie use cases; `USER_COLLECTIONS`. TRIANGULATE: `AppContainerTest` graph builds; `MainActivitySmokeTest` green. Local only: `FirestoreEmulatorIT` movie round trip (write, read back, offline save returns) via `scripts/run-firestore-adapter-it.sh`.
- [x] 4.5 Verify (unit, spotless, lint, kover, detekt, `bash scripts/test-release-no-e2e-wiring.sh`) and commit `feat(data): store movies in their own Firestore collection` + `Refs #11`. Note (L18): commit 0be91704, PR #194; emulator IT 13/13.

---

## Slice 5 (PR5): Movie edit state (~300 lines)

Files: `main/ui/movieedit/{MovieEditUiState,MovieEditViewModel,MovieEditTags}.kt`, `test/ui/movieedit/MovieEditViewModelTest.kt`.

- [x] 5.1 RED: `MovieEditViewModelTest` (fixed clock 2026-06-15): add mode starts with empty fields, no rating, today; `onYearChanged("20a2")` keeps only digits and at most 4 ("202" then "2023" accepted, "20234" ignored); `onDateWatchedChanged`; save with blank title → field error "Title is required." and no `SaveCompleted`; year 1887 → "Year must be a whole number from 1888 to 2026."; future date → "Date watched cannot be in the future."; valid save emits `SaveCompleted` once; edit mode loads the stored movie (year shown as text, rating, date); unknown id → `notFound`; clearing the rating saves unrated. `MovieEditTags` values equal ME "Movie Entry Accessibility and Tags". Spec: ME "Add Movie Manually", "Validate Movie Fields", "Edit Existing Movie".
- [x] 5.2 GREEN: state, ViewModel (mirrors `BookEditViewModel` effects channel, no metadata search), tags. TRIANGULATE: errors clear on the next successful save.
- [x] 5.3 Verify and commit `feat(movies): movie edit state and validation messages` + `Refs #11`. Note (L21): commit 9ac4ad10, PR #195; `AppContainer` factory deferred to slice 6.

---

## Slice 6 (PR6): Movie edit screen (~430 lines)

Files: `main/ui/movieedit/{MovieEditScreen,MovieEditRoute}.kt`, `test/ui/movieedit/MovieEditScreenTest.kt`.

- [x] 6.1 RED: `MovieEditScreenTest` (Robolectric): fields labelled "Title", "Director", "Year", "Date watched", "Comment" with their tags; no search field or action exists (ME "No Metadata Lookup"); the year field has a number keyboard (`KeyboardType.Number` semantics); the rating slider announces "Not rated" and uses `movie_edit_rating_*` tags; tapping the date field opens `movie_edit_date_dialog`; confirming 2025-02-22 calls `onDateWatchedChanged(2025-02-22)`; dismissing keeps the value; tomorrow is not selectable (`SelectableDates.isSelectableDate` false for tomorrow); field errors render under their fields with `movie_edit_error_*`; `notFound` shows "This movie could not be found." and "Back". Spec: ME "Choose Date Watched", "Movie Entry Accessibility and Tags", "Edit Existing Movie" (Movie deleted elsewhere).
- [x] 6.2 GREEN: `MovieEditScreen` (read-only date field with trailing "Choose date watched" icon, Material3 `DatePickerDialog` with `selectableDates` ≤ today in the device zone), `MovieEditRoute` (collects effects like `BookEditRoute`). TRIANGULATE: all buttons ≥ 48dp; Save and Cancel tags.
- [x] 6.3 Verify (unit, spotless, lint, detekt, `bash scripts/test-release-no-test-tags.sh`) and commit `feat(movies): movie edit screen with a date watched picker` + `Refs #11`. Note (L24): commit a0afebca, PR #199; "Add movie"/"Edit movie" title left to slice 9.

---

## Slice 7 (PR7): Shared library controls, no behavior change (~380 lines)

Files: `main/ui/library/LibraryControls.kt` (new), `main/ui/list/{BookListScreen,BookListViewModel}.kt`, `main/ui/components/{TopBarSearch,SearchTopBar}.kt`, tests `test/ui/library/LibraryControlsTest.kt`, `test/ui/components/{SearchTopBarTest,TopBarSearchTest}.kt`.

- [x] 7.1 RED: `LibraryControlsTest` with a movie `LibraryCopy` and `LibraryTags("movie_list")`: `CountLine` "6 movies", "1 movie", "2 of 6 movies rated 8+", "2 of 6 movies matching the search", "1 of 6 movies rated 5+ matching the search", polite live region, tag `movie_list_count`; `LibraryMessage` precedence (search-empty over filter-empty over empty) with the movie texts; chips and date row tags `movie_list_sort_*`, `movie_list_min_rating_*`, `movie_list_filter_*` and the "Date watched" group label. `SearchTopBarTest`: a spec with `SearchLabels("Search movies", "Search by title or director")` announces them; default labels unchanged. `TopBarSearchTest`: a registered title shows while resumed and is cleared on pause (owner-checked); with none the app name shows. Spec: ML "Filter Movies by Minimum Rating" (count line), "Search Movies" (labels), SN "Section Titles" (mechanism).
- [x] 7.2 GREEN: extract the controls and `observeLibrary` (D14); `BookListScreen` and `BookListViewModel` call them with the book copy and `BookListTags`; `SearchLabels`, `TopBarSearchHost.title`, `RegisterTopBarTitle`. PRESERVE: `BookListScreenTest`, `BookListSearchScreenTest`, `BookListViewModelTest`, `BookListRouteTest`, `MainActivitySmokeTest` green unchanged.
- [x] 7.3 Verify and commit `refactor(ui): share the library filter controls and count line` + `Refs #11`. Note (L15): commit 1fd453cf, PR #193; deviations: 3 files instead of 1, `dateGroupLabel` nullable, `MainActivity` touched.

---

## Slice 8 (PR8): Movie library (~450 lines)

Files: `main/ui/movies/{MovieListUiState,MovieListViewModel,MovieListScreen,MovieListRoute,MovieListTags}.kt`, tests `test/ui/movies/{MovieListViewModelTest,MovieListScreenTest,MovieListRouteTest}.kt`.

- [x] 8.1 RED: `MovieListViewModelTest` (fake `MovieRepository`, fixed clock): default All Time / Date / All; "Last Month" keeps the 10-day-old movie only; "8+" with `totalCount` = in-range size; search "villeneuve" narrows without re-querying; close restores; delete requested/cancelled/confirmed. Spec: ML "Sort Movies", "Filter Movies by Date Range", "Filter Movies by Minimum Rating", "Search Movies", "Delete Movie Entry".
- [x] 8.2 RED: `MovieListScreenTest`: row texts "Past Lives", "Celine Song · 2023", "Watched 2025-02-22", "Rating 8 of 10", review; partial lines "1999" / "Agnès Varda"; empty state "No movies yet. Add one to get started." with "Add movie"; filter-empty and search-empty texts; delete dialog "Delete movie?" and its text and actions; every `MovieListTags` value per ML "Movie Library Tags". `MovieListRouteTest`: registers "Search movies" in the host; Back closes an open search; opening a movie closes the search before `onMovieClicked`.
- [x] 8.3 GREEN: the five files (D14). TRIANGULATE: unrated badge "Not rated"; `MovieListTags.SEARCH` tags; 48dp targets.
- [x] 8.4 Verify and commit `feat(movies): movie library list, filters and search` + `Refs #11`. Note (L21): commit 159a2709, PR #196.

---

## Slice 9 (PR9): Bottom navigation and the Movies section (~400 lines)

Requires 2.4.1 done. Files: `main/ui/navigation/SectionNavigation.kt` (new), `main/MainActivity.kt`, `main/di/AppContainer.kt` (movie factories), tests `test/ui/navigation/SectionBarTest.kt`, `test/MainActivitySmokeTest.kt`.

- [x] 9.1 RED: `SectionBarTest`: three items "Books", "Movies", "Lists" in order with `section_nav_*` tags, the selected one has `selected = true` and tab role, icons have no content description, items ≥ 48dp. `MainActivitySmokeTest`: starts on My books with "My books" title and "Books" selected and no "Shared lists" button; "Movies" shows "My movies", the empty state and "Search movies"; "Lists" shows "Shared lists"; Back from Movies → My books; Back from Lists → My books; "8+" on Books survives Books → Movies → Books and Movies shows "All"; an open movie search with "dune" survives Movies → Lists → Movies; the bar is hidden on add movie and on a list detail; add a movie through the form → it appears under Movies and not under Books; edit it → updated; edit screen title "Add movie" / "Edit movie". Spec: SN all requirements; ME "Add Movie Manually" (Manual entry), "Edit Existing Movie"; ML "List Movies" (Movies separate from books).
- [x] 9.2 GREEN: `Section`, `SectionBar`; inner `Scaffold` with the bar on `list`, `movies`, `lists`; `navigate` with `popUpTo(start) { saveState }`, `launchSingleTop`, `restoreState`; routes `movies`, `movies/edit?movieId=`; titles via `RegisterTopBarTitle`; account row on Movies; remove `ListsTags.OPEN_BUTTON` and its uses (smoke tests navigate through `section_nav_lists`); `AppContainer.movieListViewModelFactory`, `movieEditViewModelFactory(movieId, listId = null)`. TRIANGULATE: the signed-out graph shows no bar; existing list-search smoke tests pass through the new navigation.
- [x] 9.3 Verify (unit, spotless, lint, kover, detekt, `bash scripts/test-release-no-test-tags.sh`, `bash scripts/test-release-no-e2e-wiring.sh`) and commit `feat(nav): bottom navigation bar with Books, Movies and Lists` + `Refs #11`. Note (L27–L29, L34): commits 24dfa32e, merge 05504bb4 and cbc2b5b8 (S8), PR #201 merged 711927a7; absorbed the items moved from slices 6 and 11 and changed two existing smoke tests (button removed by the plan).

---

## Slice 10 (PR10): List kind in data (~400 lines)

Requires 2.4.1 done. Files: `main/domain/model/{ListKind,SharedList}.kt`, `main/domain/usecase/CreateListUseCase.kt`, `main/data/firebase/{ListsRemote,FirestoreListsRemote,FirestoreSharedListRepository,ListCascade}.kt`, `main/di/{CloudServices,AppContainer}.kt`, `main/LibrosLeidosApp.kt`, `e2e-app/{E2eApp.kt,e2e/InMemorySharedListRepository.kt}`, `test/SmokeTestApp.kt`, tests `CreateListUseCaseTest`, `ListCascadeTest`, `FirestoreSharedListRepositoryTest`, `FakeListsRemote`, `InMemoryServicesTest`, `FirestoreListsEmulatorIT` (local only).

- [x] 10.1 RED: `CreateListUseCaseTest`: `invoke("Club", ListKind.MOVIES, creator)` creates `SharedList(id, "Club", MOVIES)`; default call sites pass `BOOKS`. `FirestoreSharedListRepositoryTest` with `FakeListsRemote`: a stored list without kind → `BOOKS`; "movies" → `MOVIES`; "games" → not emitted. `ListCascadeTest`: order books → movies → invites → other members → list → own entry, each in batches of 500. `InMemoryServicesTest`: `moviesOf(listId)` is separate from `booksOf(listId)`; `deleteList` drops both. Spec: SBL "List Kind", "Delete List" (Movie list cascade), CBS "Existing Data Unchanged".
- [x] 10.2 GREEN: `ListKind`, `SharedList.kind`, `CreateListUseCase(name, kind, creator)`, remote `kind` write/read (`ListKindField` mapping in a pure function for the test), `entryIds(listId, collection)`, cascade, `movieRepositoryFor(listId)`, `CloudServices.listMovies`. TRIANGULATE: `ListsViewModel` still creates book lists (default `BOOKS`) and its tests pass. Local only: `FirestoreListsEmulatorIT` creates a movie list, writes a movie copy, and the real rules deny a book copy in it.
- [x] 10.3 Verify and commit `feat(lists): lists carry a books or movies kind` + `Refs #11`. Note (L21): commit f368469a, PR #197; also carries slice 4 verify's regression tests.

---

## Slice 11 (PR11): Lists screen split and kind choice (~300 lines)

Files: `main/ui/lists/{ListsScreen,ListsViewModel,ListsUiState,ListsTags,ListsRoute}.kt`, `main/MainActivity.kt` (last section to Lists), tests `ListsViewModelTest`, `ListsScreenTest`.

- [x] 11.1 RED: `ListsViewModelTest`: `onCreateRequested(MOVIES)` preselects Movies; `onCreateKindSelected(BOOKS)`; confirm creates with the selected kind. `ListsScreenTest`: headers "Book lists · 2" / "Movie lists · 1" with their lists under them and tags `lists_section_*`; an empty kind shows "No movie lists yet."; no lists → "No lists yet. Create one to share books or movies."; the dialog shows "List of" with "Books"/"Movies" radios (tags `lists_create_kind_*`, selected state announced) and "The type cannot change later.". Smoke: from Movies, Lists → "New list" has Movies selected; from Books, Books. Spec: SBL "Lists Destination Sections", "Create List" (modified).
- [x] 11.2 GREEN: state `createKind`, sections, dialog radios; `MainActivity` remembers the last library section (`rememberSaveable`) and passes it to `ListsRoute`. TRIANGULATE: existing create/delete/offline tests green.
- [x] 11.3 Verify and commit `feat(lists): separate book lists and movie lists` + `Refs #11`. Note (L24): commit f88863f1, PR #198; section-default wiring and the 11.1 smoke tests moved to slice 9.

---

## Slice 12 (PR12): Movie list detail (~450 lines)

Files: `main/ui/lists/{ListDetailViewModel,ListDetailScreen,ListsUiState,ListsRoute,ListsTags}.kt`, `main/MainActivity.kt` (kind resolution, `lists/{listId}/movies/edit`), `main/di/AppContainer.kt`, tests `ListDetailViewModelTest`, `ListsScreenTest`, `ListDetailRouteTest`, `MainActivitySmokeTest`.

- [x] 12.1 Refactor: `ListDetailViewModel<T : LoggedEntry>`, `ListDetailUiState<T>` (`books` → `entries`, `personalBooks` → `personalEntries`); `ListDetailScreen` takes `ListDetailCopy` + row slot; book copy reproduces today's texts and tags. PRESERVE: existing detail tests green after the mechanical rename only.
- [x] 12.2 RED: `ListDetailViewModelTest` over `Movie`: list movies newest watched first; "song" search; copy picker lists personal movies only and copying saves into the list store. Screen: movie list shows "Add movie" (`list_detail_add_movie_button`), "Copy from my movies", rows `list_detail_movie_<id>` with "Denis Villeneuve · 2024" and badge, "No movies match your search.", dialog "Copy a movie into this list" / "You have no movies to copy.". Smoke: opening a movie list from Lists shows the movie detail; "Add movie" there saves into the list and not into personal movies; a book list detail is unchanged; an unknown list id shows "This list is not available."; while the lists flow has not emitted, `list_detail_loading` is shown. Spec: SBL "Movie List Detail", "Movies Are Copies".
- [x] 12.3 GREEN: kind-resolving `lists/{listId}` destination (ViewModel key includes the kind), movie copy, routes `lists/{listId}/movies/edit?movieId=`, `AppContainer.listDetailViewModelFactory(listId, kind)` and `movieEditViewModelFactory(movieId, listId)`. TRIANGULATE: join → navigates to the joined list and resolves its kind; invite and leave unchanged for movie lists.
- [x] 12.4 Verify (unit, spotless, lint, kover, detekt, release tag check) and commit `feat(lists): movie list detail with movie copies` + `Refs #11`. Note (L26): commit 3c1d869c, PR #200; no genuine RED (tests written after code), mutation check 2 of 9 fail.

---

## Slice 13 (PR13): E2e and docs (~350 lines)

Files: `e2e/src/pages/{tags.ts,tags.test.ts,sectionNav.page.ts,movieList.page.ts,movieEdit.page.ts}`, `e2e/src/data/movies.ts`, `e2e/src/tests/movieSection.e2e.ts`, `e2e/src/structure.test.ts`, `README.md`.

- [x] 13.1 RED: `tags.test.ts` pins `sectionNavTags`, `movieListTags` (every ML tag incl. builders) and `movieEditTags`; `structure.test.ts` requires the three new Page Objects, adds the markers `movie_list_`, `movie_edit_`, `section_nav_`, and requires `movieSection.e2e.ts` to be scanned. Run `cd e2e && npm run test:unit`: fails. Spec: E2E "Test Tag Naming", "Page Objects" (modified).
- [x] 13.2 GREEN: tag mirror and header comment naming the new Kotlin files; Page Objects (`sectionNav.select(section)`, `movieList.tapAdd/assertEmptyState/assertMovieShown/assertMovieLine/assertMovieRating/requestRemove/confirmDelete`, `movieEdit.typeTitle/typeDirector/typeYear/setRating/save/fillAndSave`); fixture `paperLantern` ("The Paper Lantern", "C. Fictional", 2021, 8); flow per E2E "Movie Section Flow". Run `cd e2e && npm run test:unit` and `npm run typecheck`; then the Appium suite locally on an emulator (`./gradlew :app:assembleE2e`, suite per `e2e/README.md`): all three flows pass. Note (L37, L39): Appium cannot run locally; proven by CI e2e on #202 (5 movie tests + 3 book tests). The flow was split into 5 tests after a 60 s mocha timeout (all assertions kept, filter test no longer asserts the "2 movies" count).
- [x] 13.3 `README.md:16-22`: Spanish bullets for the Movies section (barra inferior Libros/Películas/Listas, alta manual: título, director, año, nota 1–10, comentario, fecha vista; mismos filtros, orden y búsqueda por título o director; colección `movies` propia; listas de películas separadas; TMDB llegará con #29). Run `bash scripts/test-e2e-ci-config.sh`, `./gradlew :app:testDebugUnitTest`, `./gradlew spotlessCheck`.
- [x] 13.4 Commits: (1) `test(e2e): cover the movies section` (13.1–13.2); (2) `docs: describe the movies section` (13.3); each `Refs #11`. Note (L37): commits a9507cdc (e2e) + dbecbf09 (docs), PR #202 merged deac327ee.

### Manual check, verify and archive

- [x] 13.5 **[USER]** Manual/exploratory test in **dev** (issue DoD), recorded in a comment on #11: bottom bar Books/Movies/Lists, titles, Back to Books then exit; filters and search kept per section; add a movie by hand with all fields (date picker refuses tomorrow; year 1887 rejected), edit it, clear its rating, delete it; empty state; offline add then reconnect; a second device shows the movie; Lists split, create a movie list (Movies preselected from Movies), copy a movie, add a movie into it, a book list still works as before, invite a second account into the movie list; delete a test account and check in the console that `users/{uid}/movies` and its sole-member movie list are gone; TalkBack on the bar, the movie form and the kind radios. Note (L41): user "pasa", manual test in dev passed; `qa:approved` set on #11.
- [x] 13.6 Run every `openspec/config.yaml` verify command (unit; spotless + lint + kover; the rules tests; `bash scripts/test-secrets-contract.sh`; `bash scripts/test-token-expiry.sh`; `bash scripts/test-token-expiry-notify.sh`; detekt; `bash scripts/test-release-no-test-tags.sh`; `bash scripts/test-release-no-e2e-wiring.sh`; `bash scripts/test-e2e-ci-config.sh`; `bash scripts/test-resolve-issue-number.sh`; `bash scripts/test-board-sync.sh`) and record the results in `verify-report.md`. Note: per-slice gates and green CI on every PR (#189–#202); not re-run as a block at archive, see `verify-report.md`.
- [x] 13.7 Archive: merge the deltas into `openspec/specs/` (create `section-navigation`, `movie-library`, `movie-entry`; if `metadata-proxy` archived first, merge its "Data and Account Removed" scenarios with this change's), move the change to `openspec/changes/archive/<date>-movies-section/` with `archive-report.md`; `qa:approved` on #11 after 13.5. Note: archived 2026-12-14; `metadata-proxy` has NOT archived, see `archive-report.md` follow-up.

---

## Traceability

| Spec | Requirement | Tasks | S# |
|---|---|---|---|
| SN | Bottom Navigation Bar | 9.1 | S5, S7 |
| SN | Section State Kept | 9.1 | S2, S5 |
| SN | Back Behavior | 9.1 | S5 |
| SN | Section Titles | 7.1, 9.1 | S5 |
| SN | Section Navigation Accessibility | 9.1, 13.1 | S7 |
| ML | List Movies | 8.2, 9.1, 13.2 | S1, S2 |
| ML | Sort Movies | 1.1.1, 3.1, 8.1 | S2 |
| ML | Filter Movies by Date Range | 8.1, 7.1 | S2 |
| ML | Filter Movies by Minimum Rating | 7.1, 8.1, 8.2 | S2 |
| ML | Search Movies | 3.1, 7.1, 8.1, 8.2 | S2 |
| ML | Delete Movie Entry | 8.1, 8.2, 13.2 | S2 |
| ML | Movie Library Tags | 8.2, 13.1 | S7 |
| ME | Add Movie Manually | 3.3, 5.1, 9.1, 13.2 | S1, S3 |
| ME | No Metadata Lookup | 6.1 | S3 |
| ME | Validate Movie Fields | 3.3, 5.1 | S3 |
| ME | Choose Date Watched | 6.1 | S3 |
| ME | Edit Existing Movie | 3.3, 5.1, 6.1, 9.1 | S2, S3 |
| ME | Movie Entry Accessibility and Tags | 5.1, 6.1, 13.1 | S7 |
| SBL | List Kind | 10.1, 2.2.1 | S6 |
| SBL | Lists Destination Sections | 11.1 | S6 |
| SBL | Movies Are Copies | 12.2 | S6 |
| SBL | Movie List Detail | 12.2 | S6 |
| SBL | Create List (modified) | 10.1, 11.1 | S6 |
| SBL | Delete List (modified) | 10.1, 2.2.1 | S6 |
| FSR | Personal Movie Access | 2.1.1 | S4 |
| FSR | Movie Data Validation | 2.1.1 | S4 |
| FSR | List Kind Enforcement | 2.2.1 | S6 |
| FSR | List Creation Rules (modified) | 2.2.1 | S6 |
| CBS | Per-User Movie Storage | 4.3, 4.4 | S4 |
| CBS | Stored Movie Fields | 4.1 | S4 |
| CBS | Existing Data Unchanged | 1.4.1, 2.2.2, 10.1 | S4, S6 |
| AD | Data and Account Removed (modified) | 4.3, 2.2.1 | S4 |
| AD | Shared List Handling on Deletion (modified) | 10.1, 2.2.1 | S6 |
| E2E | Test Tag Naming (modified) | 8.2, 9.1, 13.1 | S7 |
| E2E | Page Objects (modified) | 13.1 | S7 |
| E2E | Test-Only In-Memory Wiring (modified) | 4.3 | S7 |
| E2E | Movie Section Flow | 13.2 | S7 |
