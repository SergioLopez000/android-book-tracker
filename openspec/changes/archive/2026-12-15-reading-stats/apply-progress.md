# Apply progress: reading-stats

Issue #18. Mode: Strict TDD. Sources: `odd/tasks/reading-stats.md` (Log L1-L24), the slice PRs and `tasks.md` (21/22 ticked at close; 7.3 is the promotion). Each slice PR was squash-merged into `dev`. Plan: PR #206, merged `d58fca94`. Slices ran out of numeric order: 1 and 4 in parallel, then 2, 3, 5, 6 (tasks.md "Slice order and dependencies").

| Slice | Content | PR | Merge commit |
|---|---|---|---|
| 1 | Domain: `YearCount`, `countByYear`, `GetEntryStatsUseCase` | #212 | `44dfa972` |
| 4 | Second top-bar action slot (`TopBarAction`, `RegisterTopBarAction`, `StatsIcon`) | #213 | `830f9b15` |
| 2 | `StatsUiState`, `StatsViewModel`, `StatsCopy`, `StatsTags`, `statsLabel` | #214 | `050e1602` |
| 3 | `StatsScreen`, `StatsRoute` | #215 | `d9b669c5` |
| 5 | Wiring: routes, titles, factories, icon on both libraries | #216 | `a74e5942` |
| 6 | E2e (tags, page objects, `readingStats.e2e.ts`) + README | #217 | `2cba20ad` |

## Deviations recorded in the Log

- **Slice 1 (L8)**: the file is `YearCount.kt`, not `EntryStats.kt` (named after the class for detekt/ktlint); `countByYear` lives inside it. The use case observes `DATE_FINISHED_DESC, null, null`. Tests: `EntryStatsTest` 5, `GetEntryStatsUseCaseTest` 4; RED was a compile failure; 764 unit, 0 failures.
- **Slice 4 (L9)**: `SearchTopBar(title, spec, modifier, action)`: icon before the magnifier and hidden while the search is open. `TopBarActionTest` 10, existing search tests unchanged; 765 unit.
- **Slice 2 (L12)**: `StatsRow` became a data class, so the composable could not use that name; `MIN_BAR_FRACTION` in a companion for detekt; one wrong expectation in the worker's own test fixed; 779 unit.
- **Slice 3 (L14)**: composable is the private `StatsRowItem`; row has a merged `statsLabel`, the bar uses `clearAndSetSemantics`; 56 dp text columns for 320 dp. `StatsScreenTest` 7 + `StatsRouteTest` 1; 798 unit; about 313 lines, no split.
- **Slice 5 (L16)**: `StatsRoutes` in `MainActivity`; the `action = searchHost.action` pass-through to `SearchTopBar` was missing since slice 4 and was added here. Only existing-test change: `SmokeTestApp.books` made public. **Scenario "search intact after Back" dropped** (task 5.2): impossible by Q7, the icon is hidden while the search is open. `StatsWiringSmokeTest` 5 (RED compile, then 5/5 failing).
- **Slice 6 (L18-L23)**: Appium could not run locally; four short e2e tests. CI e2e on #217 failed twice (L19, L20): the row found by `resourceId + description` did not match. Root cause (L22), a real TalkBack bug (S6): the row had two accessibility nodes (a tagged empty wrapper and an untagged "2026: 1 book"), also with the tag inside the merging block. Fix: one node with `clearAndSetSemantics { testTag = tags.row(year); contentDescription = label }` in `StatsRowItem`; the bar and count tags are then only in the Compose tree. A first a11y worker failed with a provider 429 before any change (L21) and was relaunched once. Verified on the Phone_Speckit emulator with `uiautomator dump`, local stats e2e 4/4. CI #217 green (L23).

## Deltas not shipped literally (main specs are in the shipped final form)

- `library-statistics` "Statistics Accessibility": added that the row is exposed as **one accessibility node carrying both the row tag and the description** (`clearAndSetSemantics`).
- `library-statistics` "Statistics Tags": only the row tag (with its description) is exposed to the device as a resource id; the `book_stats_bar_<year>` and `book_stats_count_<year>` tags exist in the Compose tree (JVM tests), and the "Rows tagged" scenario says so.
- `e2e-testing` "Test Tag Naming" scenario "Statistics elements tagged": lists `book_stats`, the row (with description) and Back, not bar/count.
- `e2e-testing` "Statistics Flow": four tests, and the delta scenario "Movie counted apart" is split into "Movie counted" and "Movie not counted as a book" (flow scenarios 4 -> 5).
- Not a spec change: `YearCount.kt` instead of `EntryStats.kt`; the "search intact after Back" part of the Back scenarios is not tested (Q7).

### Work Unit Evidence
| Evidence | Value |
|---|---|
| Unit tests | 764 (slice 1) -> 798 (slice 3), slices 5/6 on top; 0 failures at each recorded run |
| e2e unit | 36/36 (slice 6) |
| CI Appium | 4 stats tests green on the 320x640 emulator (#217, L23) |
| Independent verifies | none recorded (no data, rules or deploy risk) |
| Manual test in dev | passed (L24, `2cba20ad`, Galaxy A54 SM-A546B, incl. TalkBack); `qa:approved` on #18 |

## Manual check ([USER] 7.1)

The user installed the debug build of dev `2cba20ad` and confirmed: "La prueba manual está OK: archivo y promuevo" (L24).
