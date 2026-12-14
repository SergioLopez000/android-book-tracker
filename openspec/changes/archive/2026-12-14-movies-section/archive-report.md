# Archive Report: movies-section

**Archived**: 2026-12-14
**Archive path**: `openspec/changes/archive/2026-12-14-movies-section/`
**Issue**: #11 (movies section). Manual test passed, `qa:approved` set (Log L41).
**Repository state at close**: branch `docs/archive-movies-section` from `dev` (all 13 slices merged, last `deac327e`, PR #202). Delivery (commit, PR, promotion of `dev` to `main`) is owned by the orchestrator. Archive performed no GitHub operation.
**Artifact store**: openspec. Task context: `odd/tasks/movies-section.md` (S1-S8, Log L1-L41).

## Task Completion Gate

`tasks.md` at close: 57/57 tasks checked, 0 unchecked. Ticked at archive with a note from the Log: the commit tasks (commits and PRs), 2.4.1 rules deployed (L38), 13.5 manual test (L41), 13.6 (per-slice gates and CI, not re-run as one block), 13.7 (this archive); deviations in 1.4.1, 1.4.2, 2.3.2, 7.3, 9.3, 12.4, 13.2.

## Final State at Close

- **Delivery PRs**: plan #189 `b3375a59`; slices #190 `f8bc83ad`, #191 `9b1ac880`, #192 `d9c15aae`, #193 `2942e572`, #194 `ad888cac`, #195 `b4c7c8a3`, #196 `37a900f9`, #197 `16bda9d7`, #198 `689a03d4`, #199 `03322bfb`, #200 `b03cdd63`, #201 `711927a7` (with S8), #202 `deac327e`.
- **Firestore rules**: deployed by the user 2026-12-14T10:21:58Z, byte-identical to `firebase/firestore.rules` on dev (L38).
- **Verification**: `pass_with_warnings` per `verify-report.md` (37/37 delta requirements, 138/138 delta scenarios, S8 6 scenarios, 0 CRITICAL; independent verifications L11, L19, L22).
- **Promotion**: pending (`dev` to `main`, next step after this archive).

## Specs Synced

Counts are requirements / scenarios, before -> after.

| Spec | Action | Detail |
|------|--------|--------|
| `section-navigation` | Created | 5 ADDED; 0/0 -> 5/15 |
| `movie-library` | Created | 7 ADDED + S8 "Library Controls Scroll With the List"; 0/0 -> 8/26 |
| `movie-entry` | Created | 6 ADDED; 0/0 -> 6/18 |
| `shared-book-lists` | Modified | 4 ADDED (List Kind, Lists Destination Sections, Movies Are Copies, Movie List Detail), 2 MODIFIED (Create List, Delete List); 8/33 -> 12/49 |
| `firestore-security-rules` | Modified | 3 ADDED (Personal Movie Access, Movie Data Validation, List Kind Enforcement), 1 MODIFIED (List Creation Rules); 10/43 -> 13/63 |
| `cloud-book-sync` | Modified | 3 ADDED (Per-User Movie Storage, Stored Movie Fields, Existing Data Unchanged); 9/21 -> 12/31 |
| `account-deletion` | Modified | 2 MODIFIED (Data and Account Removed, Shared List Handling on Deletion); 5/12 -> 5/15 |
| `e2e-testing` | Modified | 3 MODIFIED (Test Tag Naming, Page Objects, Test-Only In-Memory Wiring), 1 ADDED (Movie Section Flow); 10/29 -> 11/34 |
| `book-library` | Modified | S8 (no delta): 1 ADDED "Library Controls Scroll With the List"; 8/34 -> 9/37 |

Merge rules applied:
- MODIFIED requirements were replaced in place and their "(Previously: ...)" notes dropped; ADDED requirements were appended before `## Out of Scope` / `## Open Questions` where present. No REMOVED requirements.
- The new capabilities got a `## Purpose` written from the delta introduction.
- S8 shipped in PR #201 without a delta (user decision L32); it was added at archive as a requirement with 3 scenarios in `book-library` and in `movie-library`.
- "(Previously: ...)" notes on requirements this change did not touch were kept.

Readback: a script proved every delta requirement block (ADDED and MODIFIED) appears in exactly one main spec, character for character after dropping "(Previously: ...)" lines, and that no `## ADDED|MODIFIED|REMOVED Requirements` or "Delta for" marker remains in the main specs.

## Open Follow-ups

- #160: `FirebaseSpikeTest` fails locally when the gitignored real `app/src/debug/google-services.json` exists. CI is unaffected.
- TMDB lookup for movies is out of scope (S3) and follows through the #29 metadata proxy; `movie-entry` "No Metadata Lookup" must be revised then.
- A1 (L19): a stored `dateWatchedEpochDay` near `Long.MAX_VALUE` throws an uncaught `DateTimeException` in `FirestoreEntryRepository.kt:45` and the list fails to load. Pre-existing for books too; only hand-edited documents.
- **metadata-proxy delta overlap**: the paused change `openspec/changes/metadata-proxy/` also modifies `account-deletion` "Data and Account Removed" (rate-limit record). That change was NOT touched. The main spec now holds this change's final text ("personal books, personal movies and user data", plus the "Movies deleted" scenario); when `metadata-proxy` resumes it MUST re-base its MODIFIED delta on that new text and keep the movie wording and scenario, not replace it with its older base.
- Optional: the `e2e-testing` "Movie Section Flow" requirement describes one test but the flow runs as five (L39).

## Source Artifacts

`exploration.md`, `proposal.md`, `specs/` (8 delta specs), `design.md`, `tasks.md`, `apply-progress.md`, `verify-report.md`, this report.
