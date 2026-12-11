# Apply progress: list-search

Issue #17. Mode: Strict TDD. Sources: `odd/tasks/list-search.md` (Log L5–L12), the slice PR descriptions and `tasks.md` (26/26 ticked at close). Each slice PR was squash-merged into `dev`. Plan: PR #183, merged `bd1b1a6d`.

## Slice 1 (`BookSearch` and `SearchTopBar`, unwired): tasks 1.1–1.3, PR #184, merged `cffa5415`

Deviations:
- `TopBarSearchSpec` constructor order differs from `design.md`: parameters were reordered to satisfy detekt `LongParameterList` without a suppression.
- `SearchTopBar` takes a `modifier` parameter (Compose lint convention), not in the design signature.
- Size: ~530 authored lines against the ~410 forecast, mostly the "ñ" tests.

### TDD Cycle Evidence
| Task | Test file | Layer | RED | GREEN | TRIANGULATE / REFACTOR |
|------|-----------|-------|-----|-------|------------------------|
| 1.1.1 / 1.1.2 | `test/domain/model/BookSearchTest.kt` | Unit | All "Match by Title or Author" scenarios (accents, case, trim, inner spaces, blank, review not searched, order, the four "ñ" cases) written before `BookSearch.kt` existed | `foldForSearch`, `Book.matchesSearch`, `searchBooks` (JDK `Normalizer`, `Locale.ROOT`) | `folds case and accents but keeps ñ`, `decomposed text folds like precomposed text`, `title-only and author-only matches are each kept` |
| 1.2.1 / 1.2.2 | `test/ui/components/SearchTopBarTest.kt` | Unit (Robolectric Compose, stateful host) | No spec shows only the title; magnifier "Search books" opens; focused labelled field reports the query; IME search keeps the query; "Close search" closes | `SearchTopBar`, `SearchIcon`/`CloseIcon`, `SearchTags`, `TopBarSearchSpec` | `reopen_startsWithAnEmptyField`, `actionButtons_haveA48dpTouchTarget` |

### Work Unit Evidence
| Evidence | Value |
|---|---|
| Tests added | `BookSearchTest` 16, `SearchTopBarTest` 7 |
| Full suite | `./gradlew :app:testDebugUnitTest`: 503 tests, only the 2 known `FirebaseSpikeTest` failures (#160, local real `google-services.json`) |
| Gates | spotless, lint and detekt clean |
| Commits | `feat(domain): match books by title or author ignoring case and accents`, `feat(ui): add the top app bar search field component`, both `Refs #17` |

## Slice 2 (search on My books): tasks 2.1–2.4, PR #185, merged `f1d44e1a`

Deviation from D5: the visible screen registers its search through an explicit `TopBarSearchHost` parameter instead of a `CompositionLocal` (`LocalTopBarSearchHost`), because Compose lint `ComposeCompositionLocalUsage` flags new CompositionLocals. Accepted by the parent (L6). The user chose "Un PR con 2 commits" (~1,035 authored lines, over the ~500 forecast).

### TDD Cycle Evidence
| Task | Test file | Layer | RED | GREEN | TRIANGULATE / REFACTOR |
|------|-----------|-------|-----|-------|------------------------|
| 2.1.1 / 2.1.2 | `test/ui/components/TopBarSearchTest.kt`, `test/MainActivitySmokeTest.kt` | Unit (Robolectric, `LifecycleRegistry`) | Registers only once RESUMED, clears on pause, late dispose keeps the next screen, no host is a no-op, Scaffold bar shows the magnifier only while registered | `TopBarSearchHost`, `RegisterTopBarSearch`, `MainActivity` renders `SearchTopBar(app_name, host.current)` | `topBar_showsTheMagnifierOnMyBooksOnly`, `myBooks_magnifierOpensTheField_andBackClosesItWithoutLeaving` |
| 2.2.1 / 2.2.2 | `test/ui/list/BookListViewModelTest.kt` | Unit | Starts closed, narrows live, AND with last month and 8+, rating sort kept, total count unchanged, blank is not a search, close restores with filters, no extra repository query | `SearchUiState`, search events, `combine` + `withSearch`, `BookListUiState.isSearchActive` | `changing a filter while searching keeps the query applied` |
| 2.3.1 / 2.3.2 | `test/ui/list/BookListSearchScreenTest.kt`, `test/ui/list/BookListRouteTest.kt` | Unit (Robolectric Compose) | Search count lines (All, 5+, 8+, singular), no-matches message over the filter-empty and empty-library messages, tags; route: Back closes without leaving, opening a book closes the search first and keeps the filters | `CountLine` template, empty-state precedence, `BookListTags.SEARCH_*`, `BookListRoute` registration, `BackHandler`, `onBookClicked` wrapped with `onSearchClosed()` | `searching_chipsStillAnnounceTheirSelectedState`; PRESERVE `notSearching_noMatchesMessageIsAbsent_andTheOtherEmptyStatesStay` and the existing `BookListScreenTest` count-line and filter-empty tests |

### Work Unit Evidence
| Evidence | Value |
|---|---|
| Tests added | 29 |
| Full suite | 532 tests, only the 2 known `FirebaseSpikeTest` failures (#160) |
| Gates | spotless, lint and detekt clean |
| Commits | `feat(ui): let the visible screen place a search in the top app bar`, `feat(library): search my books by title or author`, both `Refs #17` |

## Slice 3 (search on a shared list's detail): tasks 3.1–3.3, PR #186, merged `f9320c1e`

Deviation: the screen's `showMessage` helper was inlined to stay under detekt `TooManyFunctions` (L7). No behavior change.

### TDD Cycle Evidence
| Task | Test file | Layer | RED | GREEN | TRIANGULATE / REFACTOR |
|------|-----------|-------|-----|-------|------------------------|
| 3.1.1 / 3.1.2 | `test/ui/lists/ListDetailViewModelTest.kt` | Unit | Narrows only the list's books, upper-case unaccented query, newest first kept, blank is not a search, close restores | All-books flow combined with `SearchUiState`, `ListDetailUiState.isSearchActive` | `a later list emission is searched too`, `the copy picker is never searched` |
| 3.2.1 / 3.2.2 | `test/ui/lists/ListsScreenTest.kt`, `test/ui/lists/ListDetailRouteTest.kt`, `MainActivitySmokeTest` | Unit (Robolectric Compose) | No-matches message keeps members and actions; tags; route: magnifier, Back closes, opening a list book closes the search first | Message item, `ListsTags.SEARCH_*`, `ListDetailRoute` registration, `BackHandler`, wrapped `onBookClicked` | PRESERVE `detail_noBooksWithoutASearch_showsNoMessage`; `topBar_showsTheListSearchOnTheListDetailOnly` |

### Work Unit Evidence
| Evidence | Value |
|---|---|
| Tests added | 16 |
| Full suite | 549 tests, only the 2 known `FirebaseSpikeTest` failures (#160) |
| Gates | spotless, lint and detekt clean |
| Commit | `feat(lists): search a shared list's books by title or author`, `Refs #17` |

## Slice 4 (e2e and docs): tasks 4.1–4.3.1, PR #187, merged `3090c5cf`

Deviation (L10): the first CI run of `librarySearch.e2e.ts` failed before searching. On the 320x640 CI emulator the second row is below the fold under the filter rows (both books share today's date and the tie-break puts "The Velvet Lighthouse" second). Fixed in `962d251c`: the test asserts the count line ("2 books") instead of the off-screen second row before searching and after closing. The spec's checks (only "The Velvet Lighthouse" with "1 of 2 books matching the search", then the no-matches message, then the restored list) are kept.

### TDD Cycle Evidence
| Task | Test file | Layer | RED | GREEN | TRIANGULATE / REFACTOR |
|------|-----------|-------|-----|-------|------------------------|
| 4.1.1 / 4.1.2 | `e2e/src/pages/tags.test.ts` | Unit (`node --test`) | Search tags of both screens and `book_list_count` missing from `tags.ts` | `bookListTags`/`listDetailTags` additions | `npm run typecheck` |
| 4.2.1 | `e2e/src/tests/librarySearch.e2e.ts`, `e2e/src/structure.test.ts` | Appium + unit | First Appium run red (row below the fold, L10) | Page methods `openSearch`, `search`, `closeSearch`, `assertNoMatches`, `assertCountLine`; fixture `velvetLighthouse`; count-line fix `962d251c` | `the library search flow is one of the scanned specs`; no selector marker in the flow |
| 4.3.1 | `README.md` | Docs | n/a (passive docs) | Spanish bullet for the search | n/a |

### Work Unit Evidence
| Evidence | Value |
|---|---|
| e2e unit | `cd e2e && npm run test:unit`: 27/27 |
| CI | All green on #187, including the Appium `e2e-tests` job (first Appium proof of the flow, L11) |

## Manual check ([USER] 4.3.2)

The user tested the search in dev: "La prueba manual está OK" (L12). `qa:approved` is set on #17 with a comment.

## Deviations from design

- `TopBarSearchSpec` constructor order (detekt `LongParameterList`).
- `SearchTopBar` has a `modifier` parameter.
- Explicit `TopBarSearchHost` parameter instead of a `CompositionLocal` (D5; lint `ComposeCompositionLocalUsage`).
- `showMessage` helper inlined on the list detail (detekt `TooManyFunctions`).
- The e2e flow asserts the count line instead of the below-the-fold second row.

None changes a spec.
