# Archive Report: list-search

**Archived**: 2026-12-11
**Archive path**: `openspec/changes/archive/2026-12-11-list-search/`
**Issue**: #17 (search my books by title or author). The manual test passed and #17 has `qa:approved` (Log L12).
**Repository state at close**: branch `docs/archive-list-search` from `dev` `3090c5cf`. Delivery (commit, PR, promotion of `dev` to `main`) is owned by the orchestrator. Archive performed no GitHub operation.
**Artifact store**: openspec. Task context: `odd/tasks/list-search.md` (S1–S6, Log L1–L12).

## Task Completion Gate

`tasks.md` at close: 26/26 tasks checked, 0 unchecked. Ticked at archive with a note:
- 4.3.2 [USER]: manual test in dev, "La prueba manual está OK" (L12).
- 4.4.1: per-slice gates and green CI on #187 (L5–L11); the rules suite is unaffected.

## Final State at Close

- **Delivery PRs**:
  - plan: #183 `bd1b1a6d`
  - slice 1: #184 `cffa5415`
  - slice 2: #185 `f1d44e1a` (one PR with 2 commits)
  - slice 3: #186 `f9320c1e`
  - slice 4: #187 `3090c5cf` (includes the e2e fix `962d251c`)
- **Firestore rules**: no change, nothing to deploy.
- **Verification**: `pass_with_warnings` per `verify-report.md`.
  - Coverage: 9/9 added or modified requirements, 54/54 scenarios, 26/26 tasks, 0 CRITICAL.
  - Unit: 549 tests, only the 2 known `FirebaseSpikeTest` failures (#160).
  - e2e unit: 27/27.
  - CI: green, including Appium e2e on #187.
  - Manual: test in dev passed.
- **Promotion**: pending (`dev` to `main`, next step after this archive; it also carries #181).

## Specs Synced

Counts are requirements / scenarios, before -> after.

| Spec | Action | Detail |
|------|--------|--------|
| `book-search` | Created | Full spec from delta: 4 ADDED (Match by Title or Author, Top-Bar Search Field, No-Matches Message, Search Accessibility); 0/0 -> 4/24 |
| `book-library` | Modified | 1 ADDED (Search the Library), 1 MODIFIED (Filter by Minimum Rating); 7/25 -> 8/34 |
| `shared-book-lists` | Modified | 1 ADDED (Search a List's Books); 7/27 -> 8/33 |
| `e2e-testing` | Modified | 1 MODIFIED (Test Tag Naming, +2 scenarios), 1 ADDED (Library Search Flow); 9/25 -> 10/29 |

Merge rules applied:
- MODIFIED requirements were replaced in place, and their "(Previously: ...)" notes were dropped.
- ADDED requirements were appended. In `shared-book-lists` the new requirement goes before `## Out of Scope`.
- No REMOVED requirements.
- "(Previously: ...)" notes on requirements that this change did not touch were kept (`book-library` Delete Book Entry, `e2e-testing` Isolation and Offline Execution).
- `book-search` got a `## Purpose` written from the delta's introduction.

Readback: every ADDED or MODIFIED delta requirement block matches exactly one main spec, character for character after dropping "(Previously: ...)" lines; no delta markers (`## ADDED|MODIFIED|REMOVED Requirements`) remain in the four main specs.

## Open Follow-ups

- #160: `FirebaseSpikeTest` fails locally when the gitignored real `app/src/debug/google-services.json` exists. CI is unaffected.

## Source Artifacts

`exploration.md`, `proposal.md`, `specs/` (4 delta specs), `design.md`, `tasks.md`, `apply-progress.md`, `verify-report.md`, this report.
