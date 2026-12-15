# Proposal: Reading Statistics

Issue: #18. Inputs: `exploration.md`, `odd/tasks/reading-stats.md` (S1–S6, L2 user answers), the issue's acceptance criteria (rewritten, authoritative).

## Intent

"As a user, I want to see how many books and movies I finished per year so that I track my habits." (S1)

User decisions (verbatim):
1. Scope: "ambos por separado" (S2): books and movies are counted separately; no combined total.
2. Placement: "Ícono en la barra superior" (S3): a chart icon in the top bar of Books and of Movies opens the Statistics screen of that section.
3. Content: "Cantidad + barras" (S4): per year, the number finished and a bar.
4. Empty years: "Ocultarlos" (S5): only years with at least one entry are shown.

Repo convention (S6): English copy, TalkBack labels, stable test tags mirrored in `e2e/src/pages/tags.ts`.

## Scope

### In Scope
- Domain (S1, S2): a pure generic per-year count over `LoggedEntry` (year of `loggedOn`: date finished for books, date watched for movies), years with at least one entry only, most recent first; a use case per section that counts over ALL the section's entries.
- Statistics screen (S2, S4, S5): one screen per section, titled "Book statistics" / "Movie statistics", one row per year with the year, a bar proportional to the section's busiest year and the count; an empty message when there is nothing to count.
- Entry point (S3): a chart icon next to the search magnifier in the top bar of the book and movie libraries; no bottom bar on the statistics route; system Back and an in-screen "Back" button return to the section with its filters, sort, search and scroll intact.
- Accessibility and tags (S6): each row announced as one item ("2024: 12 books", "2023: 1 book", "2024: 3 movies"), the bars decorative, stable tags (`book_stats_*`, `movie_stats_*`, `book_list_stats_button`, `movie_list_stats_button`) mirrored in e2e; Page Objects and e2e flows; README feature bullet.

### Out of Scope
- Combined books + movies totals or charts (S2).
- Months, rating averages, genres, goals, streaks, sharing or exporting statistics (not in the issue).
- Statistics inside shared lists (they are collections, not the user's reading log).
- Any new dependency: no charting library (bars are plain Compose).
- Any Firestore, rules, port or data change: the count reads what the lists already read.

## Capabilities

### New Capabilities
- `library-statistics`: the per-year count, the Statistics screens, the top-bar entry point, accessibility and tags.

### Modified Capabilities
- `section-navigation`: the bottom bar is also absent on the statistics screens; "Section Titles" gains the two statistics titles (the existing text says every pre-existing screen keeps the app name).
- `e2e-testing`: "Test Tag Naming" and "Page Objects" cover the statistics elements; a new "Statistics Flow" requirement.

## Approach

Hexagonal layering is unchanged. `countByYear(entries: List<T : LoggedEntry>): List<YearCount>` is a pure function; `GetEntryStatsUseCase<T>(repository)` observes `repository.observe(DATE_FINISHED_DESC, null, null)` (all entries) and maps it, so books and movies share it exactly as they share `GetEntriesUseCase`. A `StatsViewModel<T>` exposes loading / empty / rows; `StatsScreen` draws rows with `Row { year, Box(fillMaxWidth(count / max)), count }`. The top bar gets a second owner-checked slot (`TopBarAction`) registered like the search and the title, rendered before the magnifier while the search is closed. The screens are routes `stats/books` and `stats/movies`, outside `Section`, so the bottom bar is hidden by the existing rule. Details in `design.md` (D1–D9).

## Affected Areas

| Area | Impact | Description |
|------|--------|-------------|
| `domain/model/EntryStats.kt`, `domain/usecase/GetEntryStatsUseCase.kt` | New | `YearCount`, `countByYear`, use case |
| `ui/stats/*` | New | state, ViewModel, screen, route, tags, copy |
| `ui/components/{TopBarSearch,SearchTopBar,StatsIcon}.kt` | Modified/New | action slot, rendering, bar-chart icon |
| `ui/list/BookListRoute.kt`, `ui/movies/MovieListRoute.kt` | Modified | register the stats action |
| `MainActivity.kt`, `di/AppContainer.kt` | Modified | routes, titles, factories |
| `e2e/src/{pages,data,tests}/*`, `structure.test.ts`, `README.md` | Modified/New | tags, Page Objects, flows, docs |

## Risks

| Risk | Likelihood | Mitigation |
|------|------------|------------|
| Second top-bar action breaks the search (width at 320 dp, slot stealing between screens) | Med | Own slice with owner-check tests; icon hidden while the search is open; existing search tests unchanged (PRESERVE) |
| Bars unreadable or inaccessible | Low | Rows merged into one semantic item with the text label, bars cleared from semantics; Robolectric checks the description and the bar fraction |
| Clock-dependent year makes tests flaky | Med | The use case and screen take the year from entries only; JVM tests use fixed dates; the e2e Page Object computes the current year at run time |
| A long history (many years) overflows the screen | Low | Rows in a scrolling list |
| Slices over budget | Low | 6 slices forecast at ~200–380 authored lines |

## Rollback Plan

Revert the slice PRs in reverse order. No data, rules or port changed, so nothing outlives the revert.

## Dependencies

- Compose, Material3 (`TopAppBar` actions) and Navigation Compose: already on the classpath. No new dependency.
- None on Firebase: no `firestore.rules` deploy.

## Success Criteria

- [ ] An icon next to the search magnifier on Books and on Movies opens that section's Statistics screen; Back returns with the section's state kept.
- [ ] The screen shows, per year with at least one entry, the count and a bar proportional to the busiest year, most recent year first; years without entries are not shown; no combined total.
- [ ] With no entries an empty message explains there is nothing to count yet.
- [ ] A year comes from the date finished (books) or watched (movies).
- [ ] English copy; each row is announced as "2024: 12 books" (singular "1 book"); tags mirrored in e2e; e2e flow passes locally; each slice PR stays under 400 authored lines; manual check in dev passes.

## Open Questions

Resolved 2026-12-14: the user accepted the default of every question below (1–7). The defaults are the decisions.

1. **Scope of the count.** Do the statistics follow the list's current date range, minimum rating and search? Default: no, they count ALL entries of the section (a yearly summary that changes with a chip is confusing). Alternative: follow the list's filters.
2. **Current year.** Default: the current year is shown like any other year even though it is partial (no "so far" marker), because every year with an entry is shown. Alternative: mark it "(so far)".
3. **Bar scale.** Default: 100% = the busiest year of the section, so the longest bar fills the row; every bar has a visible minimum width. Alternative: scale to a fixed maximum or to a rounded-up axis value.
4. **Screen title.** Default: "Book statistics" / "Movie statistics" in the top bar. Alternative: "Statistics" for both (the section is then only clear from the count labels).
5. **Icon when the section is empty.** Default: always shown, so the user finds the screen and its empty message. Alternative: hide it until the section has an entry (the AC's empty message would then be unreachable from the UI).
6. **Back control.** Default: system Back plus a visible "Back" button at the bottom of the screen (parity with the edit screens' Cancel, and easy for TalkBack and e2e). Alternative: system Back only, or an up arrow in the top bar (a new top-bar slot).
7. **Icon hidden while searching.** Default: the stats icon is hidden while the search field is open (the field needs the width at 320 dp). Alternative: keep it visible and shrink the field.
