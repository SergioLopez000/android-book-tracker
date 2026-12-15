# Design: Reading Statistics

## Technical Approach

A pure function counts entries per year; a use case feeds it with all of a section's entries; one generic ViewModel and one screen, parameterized by copy and tags, serve Books and Movies. The bars are plain Compose. The entry point is a second top-bar action registered through the same owner-checked mechanism as the search and the title. The statistics routes are not `Section` routes, so no bottom bar shows. No port, data, rules or dependency changes. Package root `app/src/main/java/com/librosleidos/` (`A/`).

## Architecture Decisions

| # | Topic | Choice | Rejected | Rationale |
|---|---|---|---|---|
| D1 | Domain count | `A/domain/model/EntryStats.kt`: `data class YearCount(val year: Int, val count: Int)`; `fun <T : LoggedEntry> countByYear(entries: List<T>): List<YearCount>` = group by `loggedOn.year`, count, sorted by year descending; only years with at least one entry exist in the result (nothing is filled in between). `GetEntryStatsUseCase<T : LoggedEntry>(repository: EntryRepository<T>)`: `operator fun invoke(): Flow<List<YearCount>> = repository.observe(BookSort.DATE_FINISHED_DESC, null, null).map(::countByYear)`. `GetBookStatsUseCase`/movie versions are not needed: `GetEntryStatsUseCase(bookRepository)` / `(movieRepository)` | A repository method `countByYear`; per-section functions | `LoggedEntry.loggedOn` already means "finished / watched" (`LoggedEntry.kt:11`), so one pure function serves both and is testable with plain `LocalDate`s. The port stays as is, the Firestore adapter and offline cache are reused |
| D2 | Scope of the count | All the section's entries, never the list's date range, minimum rating or search (proposal Q1). The stats ViewModel does not touch `LibraryQuery` or `observeLibrary` | Reuse `observeLibrary` with the list's current filters | Independent of list state, so the screen is deterministic and needs no state sharing between ViewModels |
| D3 | Bar drawing | No dependency. `StatsRow(year, count, fraction)`: `Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true){ contentDescription = ... })` with `Text(year)` (fixed width), a bar `Box(Modifier.weight(1f))` containing `Box(Modifier.fillMaxWidth(fraction).height(16.dp).background(primary))`, and `Text(count)` (fixed width). `fraction = count / maxCount` coerced to at least `MIN_BAR_FRACTION = 0.02f`; `maxCount` is the busiest year of the section (proposal Q3). The bar is `clearAndSetSemantics {}`: decorative. Rows in a `LazyColumn` | A charting library; a `Canvas` | Rows are accessible by construction and fit 320 dp (year ~48 dp + count ~40 dp leave ≥200 dp for the bar). A library adds dependency, size and license for six lines of layout |
| D4 | TalkBack | Row `contentDescription` = `"{year}: {count} {noun}"` with noun "book"/"books", "movie"/"movies" by `count == 1` (`statsLabel(copy, year, count)` pure, unit-tested): "2024: 12 books", "2023: 1 book", "2024: 3 movies". The visible year and count texts are merged into that description (no double reading). The screen heading uses the top-bar title (D5) | Reading the year, bar and count separately | The AC says the chart must be readable without seeing it; one announcement per year is the shortest faithful reading |
| D5 | Top-bar action | `TopBarAction(owner: Any, onClick: () -> Unit, tag: String, label: String)` in `TopBarSearch.kt`; `TopBarSearchHost.action: TopBarAction?` (state) with the owner-checked `RegisterTopBarAction(host, action)` built on the existing `RegisterWhileResumed` (same RESUMED / release-if-owner rules as `RegisterTopBarSearch`, `:83-92`). `SearchTopBar(title, spec, action)` renders, when the search is closed, `IconButton(tag) { Icon(StatsIcon, contentDescription = label) }` BEFORE the magnifier (so the order is chart, magnifier); while the search is open it renders only "Close search" (proposal Q7). `StatsIcon`: local bar-chart `ImageVector` (`ui/components/StatsIcons.kt`, like `SearchIcons.kt:22`) | Add `action` to `TopBarSearchSpec`; show a menu | The search spec is owned by the same two routes but conceptually separate; a separate slot keeps `TopBarSearchSpec` and every existing search test untouched. Two icons fit the bar; no overflow menu is needed |
| D6 | Registration | `BookListRoute` and `MovieListRoute` gain `onStatsRequested: () -> Unit` and register `TopBarAction(tag = "book_list_stats_button" / "movie_list_stats_button", label = "Show book statistics" / "Show movie statistics")`, the icon's `contentDescription`. Always registered (proposal Q5) | Hide when the section is empty | The empty message of the AC must be reachable |
| D7 | Routes and navigation | `StatsRoutes.BOOKS = "stats/books"`, `StatsRoutes.MOVIES = "stats/movies"` in `MainActivity.kt` beside the other route objects. `composable(StatsRoutes.BOOKS)` creates `StatsViewModel` from `AppContainer.bookStatsViewModelFactory()` (movies: `movieStatsViewModelFactory()`), calls `SectionTitle(searchHost, "Book statistics")` ("Movie statistics") and shows `StatsScreen`. The library routes call `navController.navigate(StatsRoutes.BOOKS)` (plain navigate: the library entry stays on the stack, so its ViewModel, filters, search and scroll survive). The bottom bar condition `Section.fromRoute(route)` is `null` for these routes (`MainActivity.kt:214`), so no bottom bar shows. Back (system or the "Back" button) = `navController.popBackStack()` | A `Section`; a dialog; `launchSingleTop` stacking logic | The edit screens already are non-section routes leaving through `popBackStack` (`MainActivity.kt:293-303`) |
| D8 | State and ViewModel | `StatsUiState(isLoading: Boolean = true, rows: List<StatsRow> = emptyList())` with `StatsRow(year: Int, count: Int, fraction: Float)`; empty = `!isLoading && rows.isEmpty()`. `StatsViewModel<T>(getStats: GetEntryStatsUseCase<T>)` maps the flow to the state once per subscription (`stateIn(WhileSubscribed)`), computing `fraction` from the max. Copy and tags come from `StatsCopy(noun singular/plural, emptyMessage, title)` and `StatsTags(prefix)`: `book_stats` (list), `book_stats_loading`, `book_stats_empty_state`, `book_stats_row_<year>`, `book_stats_bar_<year>`, `book_stats_count_<year>`, `book_stats_back_button`; the same with `movie_stats`. `<year>` is the four-digit year | A tag per row index | Year is the stable identity of a row (the `_<id>` rule: only repeated elements carry a suffix) |
| D9 | Copy | Titles "Book statistics" / "Movie statistics"; empty: "No books to count yet. Add one to see your statistics." / "No movies to count yet. Add one to see your statistics."; button "Back"; row labels per D4; icon labels per D6; loading shows a progress indicator (`*_stats_loading`) | Spanish | S6: English UI copy |

## Data Flow

    EntryRepository<Book|Movie>.observe(DATE_FINISHED_DESC, null, null)   (all entries, no filter)
        --> GetEntryStatsUseCase<T> --> countByYear (group by loggedOn.year, desc)
        --> StatsViewModel<T> (fraction = count / max) --> StatsScreen rows (merged semantics label)

    BookListRoute / MovieListRoute --RegisterTopBarAction--> TopBarSearchHost.action
        --> SearchTopBar: [chart][magnifier]  --click--> navigate("stats/books"|"stats/movies")
        --> SectionTitle("Book statistics") ; bottom bar hidden (route is not a Section)

## File Changes

| File | Action | Slice |
|---|---|---|
| `A/domain/model/EntryStats.kt`, `A/domain/usecase/GetEntryStatsUseCase.kt` | Create | PR1 |
| `A/ui/stats/{StatsUiState,StatsViewModel,StatsCopy,StatsTags}.kt` | Create | PR2 |
| `A/ui/stats/{StatsScreen,StatsRoute}.kt` | Create | PR3 |
| `A/ui/components/{TopBarSearch,SearchTopBar,StatsIcons}.kt` | Modify / Create | PR4 |
| `A/MainActivity.kt`, `A/di/AppContainer.kt`, `A/ui/list/BookListRoute.kt`, `A/ui/movies/MovieListRoute.kt` | Modify | PR5 |
| `e2e/src/pages/{tags.ts,tags.test.ts,bookList.page.ts,movieList.page.ts,stats.page.ts}`, `e2e/src/tests/readingStats.e2e.ts`, `e2e/src/structure.test.ts`, `README.md` | Modify / Create | PR6 |

Tests live beside each unit under `app/src/test/java/com/librosleidos/` (JVM/Robolectric); the e2e flow runs on the debug e2e build.

## Testing Strategy

| Layer | What | How |
|---|---|---|
| Unit | `countByYear`: groups, sorts descending, omits empty years, empty input, unsorted input, one year; `statsLabel` singular/plural; `fraction` for max, half, minimum | JVM, fixed dates |
| Unit | `GetEntryStatsUseCase` ignores filters (repository fake observed with `null` bounds), re-emits on change | JVM, `FakeEntryRepository` |
| ViewModel | loading → rows; empty; state updates when an entry is added | JVM, same style as `MovieListViewModelTest` |
| UI | row description, bar fraction (bounds), empty message, `Back`, tags; top-bar action order, owner-check, hidden while searching; routes: icon → screen → Back keeps filters, no bottom bar | Robolectric Compose |
| e2e | stats from Books and Movies, empty message, Back (one behavior per test) | Appium/WDIO on 320x640 |

## Migration / Rollout

None: no data, rules or API change. Ships behind nothing; each slice merges independently, and the icon only appears in PR5.

## Open Questions

See `proposal.md` Q1–Q7 (defaults assumed above).
