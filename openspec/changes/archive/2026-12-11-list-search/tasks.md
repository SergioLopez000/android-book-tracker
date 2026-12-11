# Tasks: list-search

Strict TDD is active: in every behavior unit the failing test (RED) comes first, then the minimal implementation (GREEN), then triangulation and refactor (TRIANGULATE). Android tests are JVM/Robolectric (`./gradlew :app:testDebugUnitTest`); e2e unit tests are `node --test` (`cd e2e && npm run test:unit`). Tasks flagged **[USER]** are manual steps the apply phase does not perform. Package root: `app/src/main/java/com/librosleidos/` (`main/`) and `app/src/test/java/com/librosleidos/` (`test/`).

Commit rule for every unit: `lefthook` pre-commit and commit-msg hooks MUST run, `--no-verify` is forbidden, Conventional Commits only, footer `Refs #17`, no AI attribution or Co-Authored-By. Each unit below is one reviewable commit inside its slice PR, with its tests and docs in the same commit.

Spec refs: `BS` book-search, `BL` book-library, `SBL` shared-book-lists, `E2E` e2e-testing. Design refs `D1`..`D12`. Feature specs S1–S6 (`odd/tasks/list-search.md`).

## Review Workload Forecast

Authored changed lines (production + tests + docs), excluding generated files. No pure deletions.

| Slice (PR) | Content | Est. authored lines | Specs |
|---|---|---|---|
| 1 | `BookSearch` domain function ("ñ" kept distinct); `SearchTopBar` + local icons (unwired) + tests | ~410 | S1, S3, S2/S6 (component) |
| 2 | Top-bar slot, `MainActivity` wiring, My books: ViewModel search state, count line, no-matches message, Back, close on opening a book, tags + tests | ~500 | S2, S4, S5, S6 |
| 3 | Shared-list detail search: ViewModel, screen message, route registration, close on opening a book, tags + tests | ~250 | S4, S6 |
| 4 | E2e tag mirror, page methods, fixture, Library Search Flow; README | ~220 | S6 |
| **Total** | | **~1380** | |

| Field | Value |
|---|---|
| Chained PRs recommended | Yes: 4 slice PRs (1 -> 2 -> 3 -> 4), each to `dev` after the previous merged |
| 400-line budget risk | Medium: PR1 (~410) is at the limit because of the "ñ" tests. PR2 (~500) is over 400 because the slot can only be tested end to end together with its first user (My books). If PR2 crosses 600 at apply, move `MainActivitySmokeTest` and the tag constants into PR3 |
| 800-line budget risk | Low: no slice is estimated over 800 |
| High-risk items | None in data or security (no rules, storage or port change). UI risk: activity-level bar vs. destination state (D5), covered by `TopBarSearchTest` |
| Decision needed before apply | No: `proposal.md` Open Questions 1–6 are resolved (user: 1, 2, 6; parent: 3, 4, 5) and the user approved the plan ("Sí: mergeo #183 y arranco el slice 1"). The parent still has to confirm `design.md` Open Question 7 (other navigation keeps the search) |

### Slice order and dependencies

- 1 -> 2 -> 3 -> 4. PR1 is inert. PR2 needs PR1's function and bar. PR3 needs PR2's slot. PR4 needs the tags from PR2 and PR3.
- PR4 merge gates the manual check in dev ([USER] 4.3.2).

---

## Slice 1 (PR1): Matching function and search bar component (~410 lines)

Start: no search code. End: `searchBooks` and `SearchTopBar` exist and are tested; nothing uses them. Files: `main/domain/model/BookSearch.kt` (new), `main/ui/components/{SearchTopBar,SearchIcons}.kt` (new), `main/ui/components/TopBarSearch.kt` (new, only `SearchTags` and `TopBarSearchSpec` data types here), `test/domain/model/BookSearchTest.kt` (new), `test/ui/components/SearchTopBarTest.kt` (new).

### 1.1 Matching (D1, D2)

- [x] 1.1.1 RED: `BookSearchTest`: author "Gabriel García Márquez" matches "garcia"; title "Cien años de soledad" matches "soledad", "SOLEDAD" and "  soledad  "; author "Jose Saramago" matches "José"; "cien años" keeps "Cien años de soledad" and drops "Soledad y cien"; "" and "   " return all three books in the same order; a book with "dragon" only in `review` does not match "dragon"; A, B, C with A and C matching → [A, C]; "anos" does not match "Cien años de soledad"; "nunez" matches "Ana Nunez" only and "nuñez" matches "Ana Nuñez" only; "años" and "AÑOS" both match "Años de luz" and "AÑOS DE LUZ"; "ano de garcia" does not match "El año de García" but "año de garcia" does. Spec: BS Match by Title or Author (all scenarios, including Ñ is not an accented n, N does not match Ñ, Ñ is case-insensitive, Ñ and other accents together). S3.
- [x] 1.1.2 GREEN: `foldForSearch`, `Book.matchesSearch`, `searchBooks` per D1/D2 (JDK `java.text.Normalizer`, `Locale.ROOT`). TRIANGULATE: `foldForSearch("ÁÉÍÓÚÜÑ") == "aeiouuñ"`; decomposed input `"An\u0303os"` folds to precomposed `"años"` (one char `ñ`), so "an" does not match it; `"ã"` folds to `"a"` (a tilde not on n is dropped); title-only and author-only matches each kept; no `android.*` import in `domain/` (`grep -rn "import android" app/src/main/java/com/librosleidos/domain` empty).

### 1.2 `SearchTopBar` (D7, D12)

- [x] 1.2.1 RED: `SearchTopBarTest` (Robolectric, stateful host): with `spec = null` only the title is shown and no magnifier exists (BS Other screens unchanged); closed spec shows the title and a button with content description "Search books" tagged `spec.tags.button`, click calls `onOpen`; open spec hides the title, shows the field tagged `spec.tags.field` with placeholder "Search by title or author" and content description "Search by title or author", the field is focused, typing "ray" calls `onQueryChange("ray")`; the IME search action (`performImeAction`) does not call `onClose` or change the query; the close button "Close search" tagged `spec.tags.closeButton` calls `onClose`. Spec: BS Top-Bar Search Field (Open the search, Keyboard search action), BS Search Accessibility (Labels announced). S2, S6.
- [x] 1.2.2 GREEN: `SearchTopBar`, `SearchIcon`/`CloseIcon` local `ImageVector`s, `SearchTags`/`TopBarSearchSpec`. TRIANGULATE: buttons are at least 48dp (`assertTouchHeightIsEqualTo`/`assertHeightIsAtLeast(48.dp)`); reopening with `query = ""` shows the empty field (BS Reopen starts empty).

### 1.3 Verify and commit

- [x] 1.3.1 Run `./gradlew :app:testDebugUnitTest`, then `./gradlew spotlessCheck :app:lintDebug koverHtmlReportDebug`, then `detekt --input app/src --config config/detekt/detekt.yml --build-upon-default-config --baseline config/detekt/baseline.xml`. Record exact results.
- [x] 1.3.2 Commits: (1) `feat(domain): match books by title or author ignoring case and accents` + `Refs #17`; (2) `feat(ui): add the top app bar search field component` + `Refs #17`.

---

## Slice 2 (PR2): Search on My books (~500 lines)

Start: the bar shows only the title. End: My books has the magnifier, the field, AND with filters, sort kept, the search count line, the no-matches message, Back closes. Files: `main/ui/components/TopBarSearch.kt`, `main/MainActivity.kt`, `main/ui/list/{BookListUiState,BookListViewModel,BookListScreen,BookListRoute,BookListTags}.kt`, `test/ui/components/TopBarSearchTest.kt` (new), `test/ui/list/{BookListViewModelTest,BookListScreenTest}.kt`, `test/MainActivitySmokeTest.kt`.

### 2.1 Top-bar slot (D5)

- [x] 2.1.1 RED: `TopBarSearchTest` (Robolectric, a test `LifecycleOwner` backed by `LifecycleRegistry`): a registering composable sets `host.current` only once its lifecycle is RESUMED; on `ON_PAUSE` it clears it; when B resumes before A disposes, A's dispose leaves B's registration (owner check); without a provided host registration is a no-op; a `Scaffold` whose `topBar` renders `SearchTopBar(host.current)` shows the magnifier only while a screen is registered. Spec: BS Top-Bar Search Field (Open the search), BS Other screens unchanged.
- [x] 2.1.2 GREEN: `TopBarSearchHost`, `LocalTopBarSearchHost`, `RegisterTopBarSearch`; `MainActivity` remembers the host, provides it and renders `SearchTopBar(stringResource(R.string.app_name), host.current)`. TRIANGULATE: `MainActivitySmokeTest` still sees the app title; on the signed-in start the magnifier "Search books" is shown.

### 2.2 ViewModel search state (D3, D8)

- [x] 2.2.1 RED: `BookListViewModelTest`: initial `searchState` is closed with `""`; `onSearchOpened()` opens; `onSearchQueryChanged("garcia")` keeps only the García Márquez book (BL Search narrows the library); with `LAST_MONTH` and `EIGHT_PLUS`, "soledad" over the four books of BL "AND with the date range and minimum rating" keeps only "Cien años de soledad"; with `RATING_DESC` matches rated 4, 9 and unrated come 9, 4, unrated (BL Sort kept); `totalCount` is unchanged by the query (5 in range, 2 matching → `books.size == 2`, `totalCount == 5`); `isSearchActive` false for "   "; `onSearchClosed()` clears the query, closes and restores all books with `LAST_MONTH` still selected (BL Filters still apply after closing, BS Close clears and restores); typing does not call the repository again (fake counts `observeBooks` calls). S5.
- [x] 2.2.2 GREEN: `SearchUiState`, `searchState`, the three events, `combine(search)` + `withSearch`, `BookListUiState.isSearchActive`. TRIANGULATE: `onMinRatingSelected` / `onDateRangeSelected` while a query is active keep the query applied; delete flow unchanged (existing tests green).

### 2.3 Screen: count line, message, Back, registration (D6, D9, D11, D12)

- [x] 2.3.1 RED: `BookListScreenTest`: with `isSearchActive`, `minRating = ALL`, 5 in range and 2 shown, the count line `book_list_count` reads "2 of 5 books matching the search" and is a polite live region (BL Count line with All); with `FIVE_PLUS` and 1 shown, "1 of 5 books rated 5+ matching the search" (BL Count line with a minimum rating); 1 of 1 → "1 of 1 book matching the search"; not searching → "5 books" / "3 of 5 books rated 5+" (BL Count line restored on close, BL Filter by Minimum Rating Count line, PRESERVE); `isSearchActive` + empty + `EIGHT_PLUS` shows "No books match your search." tagged `book_list_search_empty` and neither the filter-empty nor the empty-library text (BL No matches with a minimum rating, BS Nothing matches); blank query + empty + `EIGHT_PLUS` still shows the filter-empty message (BL Filter yields no matches, PRESERVE); `BookListTags.SEARCH_*` values equal the D11 strings. A route-level test (`BookListRoute` inside the host, fake ViewModel deps) checks that Back with the search open calls close and does not leave (BS System Back closes the search), and that clicking a book row while searching "soledad" with `EIGHT_PLUS` closes the search (query `""`, closed) before the `onBookClicked(id)` spy fires, so the state after return shows the 8+ books and "2 of 5 books rated 8+" (BS Opening a book closes the search, BL Opening a book keeps the filters and drops the search). S2, S5, S6.
- [x] 2.3.2 GREEN: `CountLine` template, `when` precedence, `BookListTags` constants, `BookListRoute` registers the spec (tags `book_list_search_*`), adds `BackHandler(enabled = isOpen)` and wraps `onBookClicked` with `viewModel.onSearchClosed()` (D8). TRIANGULATE: "Sort by" and "Minimum rating" chips still announce their state with a query active.

### 2.4 Verify and commit

- [x] 2.4.1 Run `./gradlew :app:testDebugUnitTest`; `./gradlew spotlessCheck :app:lintDebug koverHtmlReportDebug`; detekt command from `openspec/config.yaml`; `bash scripts/test-release-no-test-tags.sh`; `bash scripts/test-release-no-e2e-wiring.sh`. Record exact results.
- [x] 2.4.2 Commits: (1) `feat(ui): let the visible screen place a search in the top app bar` (2.1) + `Refs #17`; (2) `feat(library): search my books by title or author` (2.2–2.3) + `Refs #17`.

---

## Slice 3 (PR3): Search on a shared list's detail (~250 lines)

Start: the list detail has no search. End: the same magnifier, rules and no-matches message on the list detail. Files: `main/ui/lists/{ListsUiState,ListDetailViewModel,ListDetailScreen,ListsRoute,ListsTags}.kt`, `test/ui/lists/{ListDetailViewModelTest,ListsScreenTest}.kt`.

### 3.1 ViewModel (D10)

- [x] 3.1.1 RED: `ListDetailViewModelTest`: `onSearchQueryChanged("garcia")` keeps only "Cien años de soledad" (SBL Search narrows the list's books); "CORTAZAR" keeps only "Rayuela" (SBL Accent- and case-insensitive on the list); three matching books stay newest first (SBL Order kept on the list); a later list emission is searched too; `personalBooks` is never filtered; `onSearchClosed()` restores all books (SBL Close restores the list's books). S4.
- [x] 3.1.2 GREEN: private all-books flow + `SearchUiState` flow combined into `_uiState`; `ListDetailUiState.isSearchActive`. TRIANGULATE: members, message and `left` updates still flow (existing tests green).

### 3.2 Screen, route and tags (D6, D10, D11)

- [x] 3.2.1 RED: list detail screen test (in `ListsScreenTest`): with `isSearchActive` and no books, "No books match your search." tagged `list_detail_search_empty` is shown, the members and the Add book / Copy from my books / Invite buttons are still shown (SBL No matches on the list); with a blank query and no books no message is shown (PRESERVE); `ListsTags.SEARCH_*` equal the D11 strings; route-level: inside the host the bar shows the magnifier tagged `list_detail_search_button`, Back closes the search, and clicking a list book while searching "cortazar" closes the search before the `onBookClicked(id)` spy fires (SBL Opening a list book closes the search). S4, S6.
- [x] 3.2.2 GREEN: message item, `ListsTags` constants, `ListDetailRoute` registration + `BackHandler` + `onBookClicked` wrapped with `viewModel.onSearchClosed()` (D10). TRIANGULATE: copy dialog still lists every personal book with a query active.

### 3.3 Verify and commit

- [x] 3.3.1 Run `./gradlew :app:testDebugUnitTest`; `./gradlew spotlessCheck :app:lintDebug koverHtmlReportDebug`; detekt; `bash scripts/test-release-no-test-tags.sh`. Record exact results.
- [x] 3.3.2 Commit: `feat(lists): search a shared list's books by title or author` + `Refs #17`.

---

## Slice 4 (PR4): E2e and docs (~220 lines)

Start: no search tags in the e2e mirror. End: tags mirrored, the Library Search Flow passes locally, README mentions the search. Files: `e2e/src/pages/{tags.ts,tags.test.ts,bookList.page.ts}`, `e2e/src/data/books.ts`, `e2e/src/tests/librarySearch.e2e.ts` (new), `README.md`.

### 4.1 Tag mirror (D11)

- [x] 4.1.1 RED: `tags.test.ts`: `bookListTags.searchButton === "book_list_search_button"`, `searchField`, `searchCloseButton`, `searchEmpty`, `count === "book_list_count"`; `listDetailTags.searchButton === "list_detail_search_button"`, `searchField`, `searchCloseButton`, `searchEmpty`. Run `cd e2e && npm run test:unit` and see it fail. Spec: E2E Test Tag Naming (Search tags mirrored).
- [x] 4.1.2 GREEN: `tags.ts` additions and header comment. Run `cd e2e && npm run test:unit` and `cd e2e && npm run typecheck`.

### 4.2 Flow (D11)

- [x] 4.2.1 RED/GREEN: `bookList.page.ts` `openSearch()`, `search(text)`, `closeSearch()`, `assertNoMatches()`, `assertCountLine(text)`; `books.ts` `velvetLighthouse`; `tests/librarySearch.e2e.ts`: add both books, search "LIGHTHOUSE" → only "The Velvet Lighthouse" and "1 of 2 books matching the search", search "zzz" → no-matches, close → both shown. `cd e2e && npm run test:unit` (structure test: no selector marker in the flow) and `npm run typecheck`; then the Appium suite locally on an emulator (`./gradlew :app:assembleE2e`, then the suite per `e2e/README.md`). Spec: E2E Library Search Flow (Search flow passes, Selectors encapsulated in the flow), E2E Test Tag Naming (Search elements tagged).

### 4.3 Docs, verify, commit and manual check

- [x] 4.3.1 `README.md:19`: add a Spanish bullet for the search (lupa en la barra superior, título o autor, sin mayúsculas ni tildes, se suma a los filtros; también en el detalle de listas compartidas). Run `bash scripts/test-e2e-ci-config.sh`, `./gradlew :app:testDebugUnitTest`, `./gradlew spotlessCheck`. Commits: (1) `test(e2e): cover searching the library by title` (4.1–4.2) + `Refs #17`; (2) `docs: describe the library search` + `Refs #17`.
- [x] 4.3.2 **[USER]** Manual/exploratory test in **dev** (issue DoD), recorded in a comment on #17: on My books tap the magnifier → field focused with keyboard; "garcia" finds a "García Márquez" book, "soledad" finds "Cien años de soledad", "  SOLEDAD  " too; "anos" does NOT find "años" while "años" does; open a found book and come back → search closed, chip filters kept; combine with "Last Month" and "8+" and "Sort by: Rating" → results narrowed, order kept, count line "N of M books … matching the search"; "zzz" → "No books match your search."; close (X) and system Back both clear and restore; open a shared list → same search, members and actions stay; TalkBack reads "Search books", "Search by title or author", "Close search" and announces the count line; other screens show only the title.
  Done (archive note): the user's manual test in dev passed, "La prueba manual está OK" (Log L12); #17 has `qa:approved` with a comment.

### 4.4 Verify (full, before archive)

- [x] 4.4.1 Run every `openspec/config.yaml` verify command: `./gradlew :app:testDebugUnitTest`; `./gradlew spotlessCheck :app:lintDebug koverHtmlReportDebug`; the rules tests (`cd firebase && node_modules/.bin/firebase emulators:exec --only firestore --project demo-libros "npm test"`, JDK 21, Node from `.nvmrc`, after `npm ci`; unaffected, run as regression); `bash scripts/test-secrets-contract.sh`; `bash scripts/test-token-expiry.sh`; `bash scripts/test-token-expiry-notify.sh`; detekt; `bash scripts/test-release-no-test-tags.sh`; `bash scripts/test-release-no-e2e-wiring.sh`; `bash scripts/test-e2e-ci-config.sh`; `bash scripts/test-resolve-issue-number.sh`; `bash scripts/test-board-sync.sh`. Record exact results.
  Done (archive note): per-slice gates recorded in `apply-progress.md` (unit 549 with only the 2 known `FirebaseSpikeTest` failures, #160; lint and detekt clean; e2e unit 27/27) and CI green on #187 including the Appium `e2e-tests` job (Log L11). The rules suite is unaffected by this change (no rules, storage or port change).

---

## Traceability

| Spec | Requirement | Tasks | S# |
|---|---|---|---|
| BS | Match by Title or Author | 1.1.1, 2.2.1, 3.1.1 | S1, S3 |
| BS | Top-Bar Search Field (incl. close on opening a book) | 1.2.1, 2.1.1, 2.3.1, 3.2.1, 4.3.2 | S2 |
| BS | No-Matches Message | 2.3.1, 3.2.1, 4.2.1 | S5 |
| BS | Search Accessibility | 1.2.1, 4.3.2 | S6 |
| BL | Search the Library | 2.2.1, 2.3.1, 4.2.1 | S4, S5 |
| BL | Filter by Minimum Rating (modified) | 2.3.1 | S5 |
| SBL | Search a List's Books | 3.1.1, 3.2.1 | S4 |
| E2E | Test Tag Naming (modified) | 2.3.1, 3.2.1, 4.1.1, 4.2.1 | S6 |
| E2E | Library Search Flow | 4.2.1 | S6 |
