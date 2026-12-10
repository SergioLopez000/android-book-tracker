# Archive Report: rating-scale-1-10

**Archived**: 2026-12-10
**Archive path**: `openspec/changes/archive/2026-12-10-rating-scale-1-10/`
**Issue**: #9 (1–10 rating with band badges). The manual test passed and #9 has `qa:approved` (Log L18).
**Repository state at close**: branch `docs/9-archive-rating-scale` from `dev` `97b99e56`. Delivery (commit, PR, promotion of `dev` to `main`) is owned by the orchestrator. Archive performed no GitHub operation.
**Artifact store**: openspec. Task context: `odd/tasks/rating-scale.md` (S1–S9, Log L1–L18).

## Task Completion Gate

`tasks.md` at close: 36/36 tasks checked, 0 unchecked. The three [USER] tasks were ticked at archive, each with a note of how it was done:
- 2.9.1: rules deployed (L15). Indexes deployed after #178 (L17).
- 2.9.2 and 3.4.2: manual test in dev, "todo correcto" (L18).

## Final State at Close

- **Delivery PRs**:
  - plan: #173 `e6dcb8b9`
  - slice 1a: #174 `2abaf60e`
  - slice 1b: #175 `cb6881db`
  - slice 2: #176 `ad42eb62` (one PR with 6 commits)
  - slice 3: #177 `cb1e6a5b`
  - related: #178 `97b99e56` removed the #29 TTL override so the index deploy works on Spark
- **Firestore rules**: deployed to `rincon-de-lectura-b22af` from the merged rules (`--only firestore:rules`). `firestore:indexes` deploys on Spark since #178.
- **Verification**: `pass_with_warnings` per `verify-report.md`.
  - Coverage: 18/18 added or modified requirements, 70/70 scenarios, 4 removed requirements confirmed gone, 36/36 tasks, 0 CRITICAL.
  - Unit: 471 tests, only the 2 known `FirebaseSpikeTest` failures (#160).
  - Rules: 143/143, plus the independent verifier's 44-case probe.
  - Adapter ITs: 10/10.
  - e2e unit: 23/23.
  - CI: green, including Appium e2e on #176 and #177.
  - Manual: test in dev passed.
- **Promotion**: pending (`dev` to `main`, next step after this archive).

## Specs Synced

Counts are requirements / scenarios, before -> after.

| Spec | Action | Detail |
|------|--------|--------|
| `rating-scale` | Created | Full spec from delta: 5 ADDED; 0/0 -> 5/16 |
| `book-entry` | Modified | 2 ADDED (Validate 1–10 Rating, Optional Rating), 2 REMOVED (Validate Half-Star Rating, Require Rating on Save); 7/12 -> 7/13 |
| `book-library` | Modified | 4 MODIFIED (List Read Books, Sort Book List, Filter by Minimum Rating, Combine Date-Range and Minimum-Rating Filters); 7/18 -> 7/24 |
| `cloud-book-sync` | Modified | 1 ADDED (Stored Rating Field), 1 MODIFIED (Client-Side Filter and Sort); 8/15 -> 9/21 |
| `firestore-security-rules` | Modified | 1 MODIFIED (Data Validation and Size Limits); 10/40 -> 10/43 |
| `shared-book-lists` | Modified | 1 MODIFIED (Books Are Copies); 7/26 -> 7/27 |
| `app-theme` | Modified | 1 ADDED (Rating Band Colors); 1/2 -> 2/4 |
| `e2e-testing` | Modified | 2 MODIFIED (Test Tag Naming, Happy-Path Flow); 9/25 -> 9/25 |
| `star-rating` | Removed | 2 REMOVED (Render Graphical Star Rating, Set Rating via Graphical Star Input); 2/4 -> 0/0. The capability is replaced by `rating-scale`, so `openspec/specs/star-rating/` was deleted (as firebase-cloud-sync did with `backend-api`); its last content is at `97b99e56:openspec/specs/star-rating/spec.md`. |

Merge rules applied:
- MODIFIED requirements were replaced in place, and their "(Previously: ...)" notes were dropped.
- ADDED requirements were appended. In `cloud-book-sync` the new requirement goes before `## Open Questions`.
- REMOVED requirements were deleted.
- "(Previously: ...)" notes on requirements that this change did not touch were kept.

Readback: every ADDED or MODIFIED delta requirement block matches exactly one main spec after normalizing blank lines, and no REMOVED requirement name remains in `openspec/specs`. `grep -rn "half-star\|0.5" openspec/specs` has 2 intentional hits:
- `cloud-book-sync` Stored Rating Field: "MUST NOT migrate previously stored half-star ratings" (S9).
- `e2e-testing` Edit screen tagged: "no half-star target tag exists".

`cloud-book-sync` "Invalid stored rating skipped" also names 3.5 as an invalid stored value on purpose.

## Open Follow-ups

- #155: Kotlin/CodeQL follow-up, unrelated to this change.
- #160: `FirebaseSpikeTest` fails locally when the gitignored real `app/src/debug/google-services.json` exists. CI is unaffected.
- #16: ascending sort. No sort control is rendered on the list screen, so the rating sort is reachable only through the ViewModel. Out of scope for this change (proposal Open Questions 3 and 4).
- #29: restore the `metadataRateLimits.expiresAt` TTL override that #178 removed, when #29 resumes on Blaze.
- The adapter emulator ITs run only locally (JDK 21), not in CI.

## Source Artifacts

`exploration.md`, `proposal.md`, `specs/` (9 delta specs), `design.md`, `tasks.md`, `apply-progress.md`, `verify-report.md`, this report. Design artboards: `design/rating-scale/` (02 chosen).
