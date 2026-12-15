# Tasks: reading-stats

Strict TDD is active: in every behavior unit the failing test (RED) comes first, then the minimal implementation (GREEN), then triangulation and refactor (TRIANGULATE). Android tests are JVM/Robolectric (`./gradlew :app:testDebugUnitTest`); e2e unit tests are `cd e2e && npm run test:unit`; the e2e flow runs on the e2e build type (CI, 320x640 emulator, 60 s mocha timeout). Tasks flagged **[USER]** are manual steps the apply phase does not perform. Package root `A/` = `app/src/main/java/com/librosleidos/`; tests `app/src/test/java/com/librosleidos/`.

Commit rule for every unit: `lefthook` pre-commit and commit-msg hooks MUST run, `--no-verify` is forbidden, Conventional Commits only, footer `Refs #18`, no AI attribution or Co-Authored-By. Each unit below is one reviewable commit inside its slice PR, with its tests and docs in the same commit.

Spec refs: `LS` library-statistics, `SN` section-navigation, `E2E` e2e-testing. Design refs `D1`..`D9`. Feature specs S1–S6 (`odd/tasks/reading-stats.md`).

## Review Workload Forecast

Authored changed lines (production + tests + docs), excluding generated files.

| Slice (PR) | Content | Est. authored lines | Specs |
|---|---|---|---|
| 1 | Domain: `YearCount`, `countByYear`, `GetEntryStatsUseCase` + tests | ~220 | S1, S2, S5 |
| 2 | `StatsUiState`, `StatsViewModel`, `StatsCopy`, `StatsTags`, `statsLabel` + tests (unwired) | ~300 | S2, S4, S6 |
| 3 | `StatsScreen` (rows, bars, empty, loading, Back), `StatsRoute` + Robolectric tests (unwired) | ~380 | S4, S5, S6 |
| 4 | Top-bar action slot: `TopBarAction`, host, `RegisterTopBarAction`, `SearchTopBar` rendering, `StatsIcons`; defaults = today + tests | ~300 | S3, S6 |
| 5 | Wiring: routes, titles, `AppContainer` factories, stats action on Books and Movies, Back, no bottom bar + smoke tests | ~380 | S2, S3, S6 |
| 6 | E2e: tag mirror, Page Objects, `readingStats.e2e.ts`, structure markers; README | ~330 | S6 |
| **Total** | | **~1910** | |

| Field | Value |
|---|---|
| Chained PRs recommended | Yes: 6 slice PRs to `dev`, in order, each after the previous one it depends on merged |
| 400-line budget risk | Low: the largest slices (3, 5) are ~380. Split points if one crosses 450 at apply: 3 → `StatsRoute` and Back button tests move to 5; 5 → movie wiring in its own PR |
| 800-line budget risk | Low |
| High-risk items | Top bar (slice 4): the search shares the bar and the owner-checked slot rules; existing search tests are the safety net. No data, rules or deploy risk |
| Decision needed before apply | Yes: the user must approve the plan and answer (or accept the defaults of) `proposal.md` Open Questions 1–7 |

### Slice order and dependencies

- 1 → 2 → 3; 4 is independent of 1–3; 5 needs 3 and 4; 6 needs 5.
- Slices 1–4 add no visible behavior; 5 makes the statistics reachable.

---

## Slice 1 (PR1): Domain count (~220 lines)

Files: `A/domain/model/YearCount.kt` (named after the class for detekt/ktlint; the plan said `EntryStats.kt`, L8), `A/domain/usecase/GetEntryStatsUseCase.kt`; tests `domain/model/EntryStatsTest.kt`, `domain/usecase/GetEntryStatsUseCaseTest.kt`.

### 1.1 `countByYear` (D1)

- [x] 1.1.1 RED: with a test-only `LoggedEntry`: dates 2024-01-05, 2024-12-31, 2023-06-01 → `[YearCount(2024, 2), YearCount(2023, 1)]` (most recent first, input order irrelevant); entries in 2024 and 2020 → no 2021–2023 rows; empty list → empty; one entry → one row; a book dated 2024-12-31 and one 2025-01-01 land in different years. Fails: no `countByYear`. Spec: LS "Per-Year Count".
- [x] 1.1.2 GREEN: `YearCount`, `countByYear` (group by `loggedOn.year`, sort descending).

### 1.2 Use case (D1, D2)

- [x] 1.2.1 RED: with a fake `EntryRepository` holding 3 entries, `GetEntryStatsUseCase(repo)()` emits the counts; adding an entry re-emits; the fake records `observe(sort, minRating = null, fromEpochDay = null)` (no filter applied); a `Book` and a `Movie` repository work through the same use case. Fails: no use case. Spec: LS "Statistics Count All Entries of the Section".
- [x] 1.2.2 GREEN: `GetEntryStatsUseCase`. TRIANGULATE: two sections stay independent (different repositories).

## Slice 2 (PR2): State and ViewModel (~300 lines)

Files: `A/ui/stats/{StatsUiState,StatsViewModel,StatsCopy,StatsTags}.kt`; tests `ui/stats/{StatsViewModelTest,StatsLabelTest}.kt`.

- [x] 2.1 RED: `statsLabel` → "2024: 12 books", "2023: 1 book", "2024: 3 movies", "2020: 1 movie". GREEN: `StatsCopy`, `statsLabel` (D4). Spec: LS "Statistics Accessibility".
- [x] 2.2 RED: `StatsViewModel` starts loading, then rows with `fraction` = count / max (12 of 12 → 1.0, 6 of 12 → 0.5, 1 of 12 → at least `MIN_BAR_FRACTION`); no entries → `isLoading = false`, empty rows; adding an entry updates rows. GREEN: `StatsUiState`, `StatsViewModel` (D8). Spec: LS "Proportional Bars", "Empty Statistics".
- [x] 2.3 RED/GREEN: `StatsTags("book_stats")` yields `book_stats`, `book_stats_loading`, `book_stats_empty_state`, `book_stats_row_2024`, `book_stats_bar_2024`, `book_stats_count_2024`, `book_stats_back_button`; the movie prefix likewise. Spec: LS "Statistics Tags".

## Slice 3 (PR3): Screen (~380 lines)

Files: `A/ui/stats/{StatsScreen,StatsRoute}.kt`; tests `ui/stats/StatsScreenTest.kt` (Robolectric Compose).

- [x] 3.1 RED: rows show year and count; the row's content description is "2024: 12 books"; the bar of the busiest year fills its track and a half-count bar is half as wide (bounds); the bar has no semantics of its own; rows are in the given order (most recent first). GREEN: `StatsScreen` rows with `LazyColumn` (D3, D4). Spec: LS "Per-Year Count", "Proportional Bars", "Statistics Accessibility".
- [x] 3.2 RED: empty state shows "No books to count yet. Add one to see your statistics." (movies copy likewise) and no rows; loading shows only the indicator; "Back" calls `onBack`. GREEN: empty/loading/Back (D8, D9). Spec: LS "Empty Statistics".
- [x] 3.3 RED/GREEN: `StatsRoute` wires ViewModel state to the screen and registers nothing in the top bar. TRIANGULATE: a 40-year history scrolls (last row reachable) at the 320 dp width without clipping the count.

## Slice 4 (PR4): Top-bar action slot (~300 lines)

Files: `A/ui/components/{TopBarSearch,SearchTopBar,StatsIcons}.kt`; tests `ui/components/{TopBarActionTest,SearchTopBarTest}.kt` (extend).

- [x] 4.1 RED: `SearchTopBar(title, spec, action)` with an action and a closed search shows the action icon (description = label, tag) before the magnifier; with the search open only "Close search" shows (no action); without an action the bar is identical to today. PRESERVE: all existing search tests unchanged. Spec: LS "Statistics Top-Bar Action".
- [x] 4.2 RED: `RegisterTopBarAction` places the action while RESUMED, releases only if it still owns the slot (a leaving screen never clears the next one's action), no-op without a host. GREEN: `TopBarAction`, `TopBarSearchHost.action`, `RegisterTopBarAction`, `StatsIcon` (D5). TRIANGULATE: two owners alternate.

## Slice 5 (PR5): Wiring (~380 lines)

Files: `A/MainActivity.kt`, `A/di/AppContainer.kt`, `A/ui/list/BookListRoute.kt`, `A/ui/movies/MovieListRoute.kt`; tests `SmokeTest`-style navigation tests.

- [x] 5.1 RED: Books shows `book_list_stats_button` with description "Show book statistics"; tapping it shows the Book statistics screen titled "Book statistics" with the book counts; movies likewise ("Show movie statistics", "Movie statistics", `movie_stats_*`). Fails: no route. Spec: LS "Statistics Top-Bar Action", "Separate Book and Movie Statistics".
- [x] 5.2 RED: no bottom bar on either statistics route; Back (system and the "Back" button) returns to the section with its minimum-rating chip and sort unchanged; with the Books search open and a query, the search field and query are intact after Back (deviation, L16: not testable by design, the icon is hidden while the search is open, Q7). Spec: SN "Bottom Navigation Bar", LS "Statistics Navigation".
- [x] 5.3 RED: statistics ignore the list's filters (select "8+" on Books; the stats still count every book); the icon is shown with an empty section. GREEN: `StatsRoutes`, `composable` entries with `SectionTitle`, factories `bookStatsViewModelFactory()`/`movieStatsViewModelFactory()`, `onStatsRequested` in the library routes (D6, D7). PRESERVE: existing navigation, search and bottom bar tests green. Spec: LS "Statistics Count All Entries of the Section", SN "Section Titles".

## Slice 6 (PR6): E2e and docs (~330 lines)

Files: `e2e/src/pages/{tags.ts,tags.test.ts,bookList.page.ts,movieList.page.ts,stats.page.ts}`, `e2e/src/tests/readingStats.e2e.ts`, `e2e/src/structure.test.ts`, `README.md`.

- [x] 6.1 RED: `tags.test.ts` pins every `*_stats_*` tag and `*_list_stats_button` against the Kotlin values; `structure.test.ts` adds the markers `book_stats` and `movie_stats` and requires `stats.page.ts`. GREEN: mirror in `tags.ts`. Spec: E2E "Test Tag Naming", "Page Objects".
- [x] 6.2 Page Objects: `statsButton` tap in the list pages; `stats.page.ts` (`assertRow(section, year, count)` checking the resource id and the row description (L19-L22: a first version matched a combined selector and an intermediate one read the row by tag; both failed because the row had two accessibility nodes; fixed with `clearAndSetSemantics { testTag; contentDescription }` in `StatsRowItem`, back to resourceId + description) "{year}: {count} {noun}", `assertEmpty`, `back`). The year is the current year at run time. Spec: E2E "Page Objects".
- [x] 6.3 `readingStats.e2e.ts`, one behavior per test, each under 60 s: (a) Books empty → statistics icon → empty message → Back; (b) add a book → statistics → "{current year}: 1 book" → Back to the list; (c) Movies: add a movie → statistics → "{current year}: 1 movie"; (d) books and movies are counted apart (a movie does not appear in Book statistics). Shipped as 4 short tests (L18). Spec: E2E "Statistics Flow".
- [x] 6.4 README: feature bullet (Spanish text stays Spanish) and the tag list if the README lists tags.

## After the slices

- [x] 7.1 **[USER]** (passed, L24: debug build of dev `2cba20ad` on a Galaxy A54 (SM-A546B); `qa:approved` set and comment on #18) Manual exploratory test in **dev** (both sections: empty, several years, many years, TalkBack on a row, 320 dp width, search open then statistics, Back keeps filters); record it in a comment on #18; add the `qa:approved` label.
- [x] 7.2 (done in `docs/archive-reading-stats`, archived as `2026-12-15-reading-stats`) Verify report (`verify-report.md`), then archive: sync the delta specs into `openspec/specs/` and move the change to `openspec/changes/archive/YYYY-MM-DD-reading-stats/` with an archive report.
- [ ] 7.3 **[USER]** Promotion dev → staging (no rules deploy needed).
  - Left open at archive: the promotion is the next step after the archive PR (L24); it has not happened yet.
