# Exploration: reading-stats

Tracking issue: #18. Feature doc: `odd/tasks/reading-stats.md` (S1–S6, L1–L3). Goal: a Statistics screen per section (Books, Movies), opened from a top-bar icon, showing how many entries were finished (books) or watched (movies) per year, as a number and a bar, most recent year first, years without entries hidden.

Package root: `app/src/main/java/com/librosleidos/`, tests `app/src/test/java/com/librosleidos/`, e2e build type `app/src/e2e/java/com/librosleidos/`. Below, `A/` is the package root.

## 1. How Books and Movies observe entries

- `A/domain/model/LoggedEntry.kt:15-21`: `interface LoggedEntry { id; title; rating: Rating?; loggedOn: LocalDate; searchFields }`. `loggedOn` is "finished for books, watched for movies" (`:11-12`): exactly the S1/AC "year of the date finished / watched". A per-year count needs nothing else, so it can be one pure generic function over `List<LoggedEntry>`.
- `A/domain/port/EntryRepository.kt:20-23`: `observe(sort, minRating, fromEpochDay): Flow<List<T>>`, `findById`, `save`, `delete`. `BookRepository` and `MovieRepository` are aliases of `EntryRepository<Book|Movie>`. `observe(BookSort.DATE_FINISHED_DESC, null, null)` returns every entry of the section, no filter.
- `A/domain/usecase/GetEntriesUseCase.kt:27-42`: `GetEntriesUseCase<T>(repository, clock)`; `invoke(sort, minRating = ALL, range = ALL_TIME)` already defaults to "all". Built once per section in `A/di/AppContainer.kt:87` (`getMoviesUseCase`) and `:110` (`getBooksUseCase`, private); ViewModel factories at `:132` (`bookListViewModelFactory`) and `:150` (`movieListViewModelFactory`).
- `A/ui/library/LibraryPage.kt:11-30`: `LibraryQuery`, `LibraryPage<T>(items, totalCount)` and `observeLibrary(...)`, the shared pipeline of the book and movie ViewModels (`BookListViewModel.kt:116`, `MovieListViewModel.kt`). It applies the list's current date range, sort, minimum rating and search. Statistics must not reuse it (open question Q1 default: stats ignore the list's filters); a stats ViewModel reads the repository through its own use case, so a filter chip on the list never changes the chart.
- Dates: `loggedOn` is a `LocalDate`, so `loggedOn.year` involves no zone or timestamp conversion (`dateFinishedEpochDay` / `dateWatchedEpochDay` in Firestore are epoch days). Entries with dates outside `LocalDate` are already skipped at the data layer (latest commit `099e37b6`, #205).

## 2. Top bar

- `A/MainActivity.kt` owns one `TopBarSearchHost` (`:91`) and passes it to the routes; the `Scaffold` top bar is `SearchTopBar(title = host.title ?: app_name, spec = host.current)`.
- `A/ui/components/TopBarSearch.kt:15-42`: `SearchTags`, `SearchLabels`, `TopBarSearchSpec(owner, onOpen, onQueryChange, onClose, tags, isOpen, query, labels)`. `:50-74` `TopBarSearchHost` holds `current` (search) and `title`, both released only by their owner. `:83-92` `RegisterTopBarSearch` and `:100-109` `RegisterTopBarTitle` register while the back-stack entry is RESUMED and release only if they still own the slot (list-search D5), so a leaving screen never clears the next one's slot during the crossfade.
- `A/ui/components/SearchTopBar.kt:34-60`: `TopAppBar(title = ..., actions = { when { spec == null -> Unit; spec.isOpen -> Close IconButton; else -> magnifier IconButton(tag = spec.tags.button, Icon(SearchIcon, spec.labels.button)) } })`. There is exactly one action slot and it is search-only. A second action needs a new owner-checked slot beside `current` (e.g. `action`), rendered before the magnifier while the search is closed. While the search is open the field takes the title area, so the stats icon is hidden then to keep the field usable at 320 dp.
- Icons are drawn locally (no icons dependency): `A/ui/components/SearchIcons.kt:22` (`materialIcon(...)`), `A/ui/navigation/SectionIcons.kt:6`. A "bar chart" vector follows the same pattern.
- Registration sites: `BookListRoute` and `MovieListRoute` register the search (`A/ui/movies/MovieListRoute.kt`, `A/ui/list/BookListRoute.kt`) with the `searchHost` passed from `MainActivity`; `SectionTitle(searchHost, "My books")` (`MainActivity.kt:255`).

## 3. Navigation

- `A/MainActivity.kt:251-300`: `NavHost(startDestination = ROUTE_LIST)`; `composable(ROUTE_LIST)` (Books, `:252`), `composable(Section.MOVIES.route)` (`:267`), lists (`:306`), edit routes (`:293`, `:383`, `:407`, `:428`). Edit screens leave with `navController.popBackStack()` (`:293-303`).
- `A/MainActivity.kt:205-221`: `route = currentBackStackEntryAsState().value?.destination?.route`; the bottom bar is `Section.fromRoute(route)?.let { SectionBar(...) }`, so every route that is not a `Section` route has no bottom bar. A `stats/books` or `stats/movies` route is hidden from the bar for free (D4).
- `A/ui/navigation/SectionNavigation.kt:17-19`: `SectionBar` iterates `Section.entries`; `switchTo` (`MainActivity.kt:232`) saves and restores state per section. Navigating from Books to `stats/books` with a plain `navigate(route)` keeps the Books entry on the back stack, so Back returns to it with filters, sort, search and scroll intact (its ViewModel is scoped to the entry).
- Spec baselines: `openspec/specs/section-navigation/spec.md` "Bottom Navigation Bar" (bar only on three destinations), "Back Behavior", "Section Titles" ("every screen that exists before this change keeps its title" must be amended for the statistics titles).

## 4. DI

- `A/di/AppContainer.kt:72-90`: use cases and ViewModel factories per screen, via `viewModelFactory { ... }`. Stats add `GetEntryStatsUseCase(bookRepository)` / `(movieRepository)` and two factories; no new repository, no Firebase change, no rules change, no data migration (it reads what the lists already read; the offline cache serves it).
- E2E and Robolectric wiring (`app/src/e2e/java/com/librosleidos/E2eApp.kt`, `app/src/test/java/com/librosleidos/SmokeTestApp.kt`) already provide in-memory `bookRepository` and `movieRepository`; nothing to add.

## 5. e2e conventions

- Tags are mirrored in `e2e/src/pages/tags.ts` (header comment, `bookListTags` etc.); `tags.test.ts` compares with Kotlin values; `structure.test.ts` forbids selector markers outside `e2e/src/pages/*.page.ts`.
- Page objects: `bookList.page.ts`, `movieList.page.ts`, `bookEdit.page.ts`, `movieEdit.page.ts`, `sectionNav.page.ts` extend `base.page.ts`. Data fixtures: `data/books.ts`, `data/movies.ts` (synthetic: "The Paper Lantern"). Tests: `tests/{bookLifecycle,librarySearch,movieSection}.e2e.ts`.
- `e2e/wdio.conf.ts:15`: `mochaOpts: { timeout: 60_000 }`. `movieSection.e2e.ts:8-9`: "One behavior per test: each test stays under the 60 s mocha timeout and starts from the app data reset". The CI emulator is 320x640 (`librarySearch.e2e.ts:13`, `base.page.ts:38`), so the stats row must fit one line at 320 dp: year, bar and count.
- Entries created in e2e take today's date (book edit has no date input; movie edit keeps today's date watched by default), so an e2e row is always the current year: the Page Object derives the year from the test clock, not from a constant.

## 6. Charting

`app/build.gradle.kts` has no charting library (only Compose, Material3, Navigation, Firebase, Coil-class deps). A per-year bar chart is a column of rows: `Row { Text(year); Box(Modifier.fillMaxWidth(count / max)); Text(count) }`. Plain Compose is enough (no dependency, no license or size cost, full control of TalkBack semantics). Rejected: a charting library (new dependency, canvas content not accessible by default).

## 7. Findings that shape the design

1. The count is a pure function: no new port, no data change, no rules change.
2. The top bar has one search-only action slot; a second action is the only structural UI change.
3. "No bottom bar" is already the default for non-section routes.
4. Tests can be JVM/Robolectric for everything but the e2e flow; the clock-dependent year is the only subtlety.
5. The stats scope (all entries vs the list's filters) is not fixed by the issue: Q1.
