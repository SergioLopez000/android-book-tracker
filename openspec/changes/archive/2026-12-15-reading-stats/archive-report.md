# Archive Report: reading-stats

**Archived**: 2026-12-15
**Archive path**: `openspec/changes/archive/2026-12-15-reading-stats/`
**Issue**: #18 (reading statistics per year). Manual test passed, `qa:approved` set (Log L24).
**Repository state at close**: branch `docs/archive-reading-stats` from `dev` (all 6 slices merged, last `2cba20ad`, PR #217). Delivery (commit, PR, promotion of `dev`) is owned by the orchestrator. Archive performed no GitHub operation.
**Artifact store**: openspec. Task context: `odd/tasks/reading-stats.md` (S1-S6, Log L1-L24).

## Task Completion Gate

`tasks.md` at close: 21/22 checked, 1 unchecked: 7.3 (promotion dev to staging), the step that follows this archive. Ticked at archive with a note from the Log: 7.1 manual test (L24), 7.2 (this archive); deviations noted in 1.1 (`YearCount.kt`), 5.2 (search-after-Back not testable, Q7) and 6.2/6.3 (a11y fix, four e2e tests).

## Final State at Close

- **Delivery PRs**: plan #206 `d58fca94`; slices #212 `44dfa972`, #213 `830f9b15`, #214 `050e1602`, #215 `d9b669c5`, #216 `a74e5942`, #217 `2cba20ad`.
- **Firestore rules**: untouched, no deploy.
- **Verification**: `pass_with_warnings` per `verify-report.md` (14/14 delta requirements, 59/59 delta scenarios, 0 CRITICAL, 4 warnings). A real TalkBack bug (row with two accessibility nodes) was found by the e2e and fixed before release.
- **Promotion**: pending (`dev` to `main`, next step after this archive).

## Specs Synced

Counts are requirements / scenarios, before -> after.

| Spec | Action | Detail |
|------|--------|--------|
| `library-statistics` | Created | 9 ADDED (Per-Year Count, Statistics Count All Entries of the Section, Separate Book and Movie Statistics, Proportional Bars, Empty Statistics, Statistics Top-Bar Action, Statistics Navigation, Statistics Accessibility, Statistics Tags); 0/0 -> 9/32 |
| `section-navigation` | Modified | 2 MODIFIED (Bottom Navigation Bar, Section Titles; the latter gains "Statistics titles"); 5/15 -> 5/16 |
| `e2e-testing` | Modified | 2 MODIFIED (Test Tag Naming, Page Objects), 1 ADDED (Statistics Flow); 11/34 -> 12/42 |

Merge rules applied:
- MODIFIED requirements were replaced in place; ADDED requirements were appended at the end. No REMOVED requirements.
- The new capability got a `## Purpose` written from the delta introduction.
- The main specs hold the shipped final form where it differs from the delta: one accessibility node per row (`clearAndSetSemantics`) in "Statistics Accessibility" and "Statistics Tags" (only the row tag reaches the device), the "Statistics elements tagged" scenario, and "Statistics Flow" as four tests with the "Movie counted apart" scenario split in two. See `apply-progress.md`.
- The delta specs inside this archive folder were left as written in the plan.

Readback: a script proved every delta requirement appears in exactly one main spec, character for character except the listed shipped-form overrides (checked by their final phrases), and that no `## ADDED|MODIFIED|REMOVED Requirements` or "Delta for" marker remains in the three main specs touched.

## Open Follow-ups

- Promotion `dev` to `main` (task 7.3), owned by the orchestrator.
- The Back scenarios do not cover "search intact after Back" because the statistics icon is hidden while the search is open (Q7).
- Warnings W1-W3 in `verify-report.md` (no explicit negative tests for the combined total, the icon on other screens and the sort kept after Back).

## Source Artifacts

`exploration.md`, `proposal.md`, `specs/` (3 delta specs), `design.md`, `tasks.md`, `apply-progress.md`, `verify-report.md`, this report.
