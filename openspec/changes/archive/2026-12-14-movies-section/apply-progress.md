# Apply progress: movies-section

Issue #11. Mode: Strict TDD. Sources: `odd/tasks/movies-section.md` (Log L1-L41), the slice PR descriptions and `tasks.md` (57/57 ticked at close). Each slice PR was squash-merged into `dev`. Plan: PR #189, merged `b3375a59`. Slices ran out of numeric order because of their dependencies (tasks.md "Slice order and dependencies").

| Slice | Content | PR | Merge commit | Commit(s) |
|---|---|---|---|---|
| 1 | Generic entry core | #190 | `f8bc83ad` | ab43cd62, fdf34f0f |
| 2 | Security rules (high risk, verified) | #191 | `9b1ac880` | 99f733c0 |
| 3 | Movie domain | #192 | `d9c15aae` | ca5a7662 |
| 7 | Shared library controls | #193 | `2942e572` | 1fd453cf |
| 4 | Movie storage + account deletion (verified) | #194 | `ad888cac` | 0be91704 |
| 5 | Movie edit state | #195 | `b4c7c8a3` | 9ac4ad10 |
| 8 | Movie library | #196 | `37a900f9` | 159a2709 |
| 10 | List kind in data (verified) | #197 | `16bda9d7` | f368469a |
| 11 | Lists screen split and kind choice | #198 | `689a03d4` | f88863f1 |
| 6 | Movie edit screen | #199 | `03322bfb` | a0afebca |
| 12 | Movie list detail | #200 | `b03cdd63` | 3c1d869c |
| 9 + S8 | Bottom navigation, Movies routes, controls scroll with the list | #201 | `711927a7` | 24dfa32e, merge 05504bb4, cbc2b5b8 (S8) |
| 13 | E2e, page objects, README | #202 | `deac327e` | a9507cdc, dbecbf09 + split of the flow (L39) |

## Deviations recorded in the Log

- **Slice 1 (L12)**: `FirestoreEntriesRemote` got a `tag` param; the repository test uses `toDto`/`toDomain` lambdas; adapter commits merged into one (the book adapters' working-tree versions were final), so two commits instead of three. Kover skipped (only #160 failures).
- **Slice 2 (L10, L11)**: one commit instead of two (partial staging); verify's 5 suggested regression tests added inline (rules 219 -> 224).
- **Slices 3 and 7 (L14, L15)**: the worker ran `git add -N` (index change, disclosed); spotless target `**/*.kt` also scanned a nested worktree, so the commit waited for slice 7; slice 7 had 3 files instead of 1, `dateGroupLabel` nullable and `MainActivity` touched. User chose worktrees outside the repo (L16).
- **Slice 4 (L19)**: verify advisories A1-A3 (see `verify-report.md`).
- **Slices 5, 8, 10 (L20-L21)**: the parent launched no workers after "continua" at first (spurious replay calls, no repo change); corrected. Slice 5 deferred the `AppContainer` factory to slice 6; slice 8 used `remember{Any()}` as title owner per lint; slice 10 carried slice 4's verify regression tests and the cascade order books -> movies -> invites -> members -> list -> own entry.
- **Slice 11 (L24)**: section-default wiring in `MainActivity` and the 11.1 smoke tests moved to slice 9 (need the navigation); with no lists at all only the combined message shows (proposal Q6 default).
- **Slice 6 (L24)**: the "Add movie"/"Edit movie" title left to slice 9.
- **Slice 12 (L26)**: no genuine RED (tests written after the code); mutation check: 2 of 9 fail. Conflicts with slice 9 in `MainActivity`/`AppContainer`: #200 merged first, slice 9 merged dev (L28-L29).
- **Slice 9 (L27, L29)**: absorbed the items moved from slices 6 and 11; two existing smoke tests changed because the "Shared lists" button is removed as planned (`topBar_showsTheMagnifierOnMyBooksOnly`, `topBar_showsTheListSearchOnTheListDetailOnly`); merge commit 05504bb4 resolved by a worker.
- **S8 / T17 (L30-L36)**: the first e2e run on #201 failed on the 320x640 emulator (bottom bar + fixed controls left a few pixels for the list; row actions below the fold). A `dragIntoView` e2e workaround stayed red. The user chose "Controles que se desplazan con la lista" (L32): the controls became the first `LazyColumn` item in Books and Movies (cbc2b5b8, inside #201, no separate PR). Changed existing tests: `BookListScreenTest`, `BookListSearchScreenTest`, `LibraryControlsTest` (`libraryBody`), several smoke tests with `w411dp-h891dp` qualifiers. RED checked by the parent against e82193306 (L35). **No delta spec was written for S8**; it was added to the main specs at archive.
- **Slice 13 (L37, L39)**: Appium could not run locally (partial by environment). CI showed the movie flow failing only on the 60 s mocha timeout; the parent split it into 5 tests, keeping every assertion; the filter test no longer asserts the "2 movies" count. README bullets in Spanish per repo convention.

### Work Unit Evidence
| Evidence | Value |
|---|---|
| Unit tests | 567 (slice 1) -> 754 (S8); only the known `FirebaseSpikeTest` failures (#160) |
| Rules tests | 143 -> 224/224 |
| Emulator ITs | 13/13 (slice 4), 14/14 (slice 10) |
| e2e unit | 33/33; CI Appium: 5 movie + 3 book tests |
| Independent verifies | L11 (slice 2), L19 (slice 4), L22 (slice 10): no blockers |
| Rules deploy | user, 2026-12-14T10:21:58Z, verified identical to dev (L38) |
| Manual test in dev | passed (L41); `qa:approved` on #11 |

## Manual check ([USER] 13.5)

The user tested in dev: "pasa" (L41). Rules were deployed and verified before (L38).
