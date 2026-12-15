```yaml
schema: gentle-ai.verify-result/v1
evidence_revision: dev 2cba20ad9 (all 6 slices merged, #217 last)
verdict: pass_with_warnings
blockers: 0
critical_findings: 0
requirements: 14/14 delta (9 new, 2 + 2 modified, 1 added)
scenarios: 59/59 delta mapped (4 specified differently in the shipped form, see Deviations)
test_command: ./gradlew :app:testDebugUnitTest; cd e2e && npm run test:unit (CI unit-tests and e2e-tests on #212-#217)
test_exit_code: 0 in CI
build_command: ./gradlew spotlessCheck :app:lintDebug; detekt (CI per slice)
build_exit_code: 0 per slice
```

## Verification Report

**Change**: reading-stats (issue #18)
**Mode**: Strict TDD
**Evidence revision**: `dev` `2cba20ad9`. Slice PRs #212-#217. Evidence comes from `odd/tasks/reading-stats.md` (Log L1-L24), the slice PRs and read-only greps of `app/src/test` and `e2e/src`. Gradle and Appium gates were not re-run for this report.

### Completeness
| Metric | Value |
|--------|-------|
| Tasks total | 22 |
| Tasks complete | 21 |
| Tasks incomplete | 1 (7.3 promotion dev to staging, next step after this archive) |

Requirement and scenario counts of the delta specs: library-statistics 9/32 (new), section-navigation 2/8 (both modified), e2e-testing 3/19 (2 modified, 1 added). Total 14 requirements and 59 scenarios.

### Real bug found by the e2e (evidence)
CI e2e on #217 (L19, L20) failed 2 of 4 statistics tests: the row found by tag had content-desc "" and text "". The Android accessibility tree had **two nodes** for a row (an empty tagged wrapper and an untagged "2026: 1 book"), so the merged label did not reach the node with the resource id. This was a real TalkBack risk for S6, not only a test problem. Fix (L22, d63e88c7 and the a11y commit): `StatsRowItem` uses `clearAndSetSemantics { testTag = tags.row(year); contentDescription = label }`, giving one node (resource-id `book_stats_row_2026`, content-desc "2026: 1 book"). Verified by `uiautomator dump` on the Phone_Speckit emulator (two nodes before, one after), local stats e2e 4/4, JVM tests green; CI #217 green with the 4 stats tests (L23). The user then checked TalkBack by hand on a Galaxy A54 (L24).

### Build & Tests Execution
- Unit: 764 (slice 1) -> 765 -> 779 -> 798 (slice 3) -> slices 5 and 6 on top, 0 failures at each recorded run.
- e2e unit: `cd e2e && npm run test:unit` 36/36 (L18).
- CI: green on #212-#217, including the Appium `e2e-tests` job: 4 statistics tests on the 320x640 emulator (L23).
- Manual: test in dev passed (L24); `qa:approved` set on #18.

### Spec Compliance Matrix

Paths: `test/` = `app/src/test/java/com/librosleidos/`; `e2e/` = `e2e/src/`. `Smoke` = `test/StatsWiringSmokeTest`.

| Spec | Requirement / Scenario | Test(s) | Verdict |
|------|------------------------|---------|---------|
| library-statistics | Per-Year Count: Counts per year, Most recent year first, Year boundary, Years without entries hidden | `test/domain/model/EntryStatsTest` `counts per year most recent first whatever the input order`, `years without entries are not filled in`, `the year boundary splits entries`, `one entry gives one row`; `StatsScreenTest` `rows keep the given order` | PASS |
| library-statistics | Count All Entries: Filters do not apply | `Smoke` `statisticsIgnoreTheFilter_andBackKeepsIt`; `GetEntryStatsUseCaseTest` `requests every entry without filters` | PASS |
| library-statistics | Count All Entries: Search does not apply | `GetEntryStatsUseCaseTest` `requests every entry without filters` (no search input exists in the use case); `Smoke` `theIconIsHiddenWhileTheSearchIsOpen` | PASS (by construction) |
| library-statistics | Count All Entries: Entry added while open | `GetEntryStatsUseCaseTest` `adding an entry re-emits`; `test/ui/stats/StatsViewModelTest` `adding an entry updates the rows` | PASS |
| library-statistics | Separate Book and Movie Statistics: Movie not in book statistics | `GetEntryStatsUseCaseTest` `books and movies are counted separately through the same use case`; `StatsViewModelTest` `works for movies`; `Smoke` `moviesIcon_opensMovieStatisticsApartFromBooks_andBackButtonReturns`; `e2e/tests/readingStats.e2e.ts` `does not count a movie in the Book statistics` | PASS |
| library-statistics | Separate: No combined total | No screen has a combined element (`StatsScreen` renders rows only); asserted indirectly by the movie/book isolation tests above | PASS (by construction, warning W1) |
| library-statistics | Proportional Bars: Bar proportions, Single year, Smallest year visible | `StatsViewModelTest` `fractions are relative to the busiest year`, `a single year fills the track`, `smallest year keeps the minimum fraction`; `StatsScreenTest` `bar of the busiest year fills its track and a half count is half as wide` | PASS |
| library-statistics | Empty Statistics: No books, No movies, Loading | `StatsScreenTest` `empty state shows the message and no rows`, `loading shows only the indicator`; `StatsLabelTest` `section copy`; `StatsViewModelTest` `no entries is empty and not loading`, `initial state is loading and not empty`; `Smoke` `anEmptySectionStillShowsTheIconAndTheEmptyMessage`; `e2e/tests/readingStats.e2e.ts` `shows the empty message and goes back to the book library` | PASS |
| library-statistics | Top-Bar Action: Icon in the book library, Icon with an empty section, Open book statistics, Open movie statistics | `Smoke` `booksIcon_opensBookStatistics_andSystemBackReturnsToBooks`, `moviesIcon_opensMovieStatisticsApartFromBooks_andBackButtonReturns`, `anEmptySectionStillShowsTheIconAndTheEmptyMessage`; `test/ui/components/TopBarActionTest` `closedSearch_showsTheActionBeforeTheMagnifier` | PASS |
| library-statistics | Top-Bar Action: Icon hidden while searching | `TopBarActionTest` `openSearch_hidesTheAction_andShowsOnlyClose`; `Smoke` `theIconIsHiddenWhileTheSearchIsOpen` | PASS |
| library-statistics | Top-Bar Action: Icon not on other screens | Only `BookListRoute` and `MovieListRoute` register the action; `TopBarActionTest` `aLateDisposeOfTheLeavingScreen_keepsTheNextScreensAction`, `withoutAnAction_theBarIsAsBefore`; existing smoke tests unchanged | PASS (warning W2) |
| library-statistics | Statistics Navigation: No bottom bar, Back keeps the library state, Back button, Sort kept | `Smoke` `booksIcon_...` (no `Section.BOOKS` tag on stats, selected after Back), `moviesIcon_...andBackButtonReturns`, `statisticsIgnoreTheFilter_andBackKeepsIt` (8+ still selected); `e2e/tests/readingStats.e2e.ts` `counts a book finished today and goes back to the list` | PASS (sort kept shares the same back stack mechanism as the filter, warning W3) |
| library-statistics | Accessibility: Plural, Singular, Movies | `StatsLabelTest` `plural books`, `singular book`, `plural movies`, `singular movie`; `StatsScreenTest` `rows show year and count with the merged TalkBack label`; `e2e/tests/readingStats.e2e.ts` (`counts a book finished today...`, `counts a movie watched today...`) with content-desc via the row node | PASS |
| library-statistics | Accessibility: One announcement per row | `StatsScreenTest` `the bar has no semantics of its own`, `rows show year and count with the merged TalkBack label`; Appium `uiautomator dump` (L22) one node per row; manual TalkBack (L24) | PASS |
| library-statistics | Accessibility: 320 dp width | `StatsScreenTest` `forty years scroll and keep the count unclipped at 320dp`; CI e2e 320x640 | PASS |
| library-statistics | Statistics Tags: Rows tagged, Empty and entry tags | `StatsTagsTest` `book tags`, `movie tags`; `StatsScreenTest` (tags on rows, empty state, loading); e2e flow reads `book_stats_row_<year>` / `*_stats_empty_state` as resource ids | PASS (shipped form: only the row tag reaches the device) |
| library-statistics | Statistics Tags: Tags mirrored | `e2e/pages/tags.test.ts` `the statistics tags mirror StatsTags.kt` and the `*_list_stats_button` assertions | PASS |
| section-navigation | Bottom Navigation Bar: Hidden on other screens (Movie statistics) | `Smoke` `moviesIcon_...andBackButtonReturns` (no `Section.MOVIES` tag on the stats screen); existing `SectionBarTest` and `MainActivitySmokeTest` unchanged | PASS |
| section-navigation | Bottom Navigation Bar: Switch to Movies, Switch to Lists, Starts on Books, No shared-lists button | Unchanged behavior; `test/ui/navigation/SectionBarTest`, `test/MainActivitySmokeTest` green (preserved) | PASS |
| section-navigation | Section Titles: Statistics titles | `StatsLabelTest` `section copy` ("Book statistics", "Movie statistics"); `Smoke` (`onNodeWithText("Book statistics")`, "My books" after Back) | PASS |
| section-navigation | Section Titles: Titles follow the section, Other screens keep the app title | `MainActivitySmokeTest` (unchanged) | PASS |
| e2e-testing | Test Tag Naming: Statistics elements tagged, Statistics tags mirrored | `e2e/pages/tags.test.ts`; the e2e flow reaches `book_list_stats_button`, row and Back by resource id | PASS |
| e2e-testing | Test Tag Naming: the pre-existing scenarios | `e2e/pages/tags.test.ts`, `e2e/structure.test.ts` unchanged and green | PASS |
| e2e-testing | Page Objects: Selectors encapsulated, Statistics Page Object exists | `e2e/structure.test.ts` (markers `book_stats`, `movie_stats`, `stats` page object list) | PASS |
| e2e-testing | Statistics Flow: Empty statistics, Book counted, Movie counted, Movie not counted as a book | `e2e/tests/readingStats.e2e.ts` four tests (`shows the empty message...`, `counts a book finished today...`, `counts a movie watched today...`, `does not count a movie in the Book statistics`); CI Appium green | PASS (4 tests, delta had 3) |
| e2e-testing | Statistics Flow: Selectors encapsulated in the flow | `e2e/structure.test.ts` | PASS |

### Deviations from the delta (final form in the main specs)
Accessibility, Statistics Tags, Test Tag Naming (statistics scenario) and Statistics Flow were written in the shipped form; see `apply-progress.md`.

### Warnings
- **W1** No test asserts the absence of a combined total; the screen has no such element.
- **W2** "Icon not on other screens" is covered by construction (only the two library routes register the action) and by the unchanged tests, with no explicit negative test per screen.
- **W3** The back-stack tests assert the minimum-rating filter; the sort scenario is not asserted separately. The scenario variants about the search state after Back were dropped by Q7 (icon hidden while searching).
- **W4** No independent verifier ran (no data, rules or deploy risk).
