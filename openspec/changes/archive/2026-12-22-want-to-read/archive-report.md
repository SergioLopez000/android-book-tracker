# Archive Report: want-to-read

**Archived**: 2026-12-22
**Archive path**: `openspec/changes/archive/2026-12-22-want-to-read/`
**Issue**: #19 (want to read / want to watch status). The manual test (U2) is **pending**, and #19 does not have `qa:approved` yet.
**Repository state at close**: branch `docs/19-archive-want-to-read` from `dev` `1139b35c` (all slices 1a–10 merged). The orchestrator owns delivery (commit, PR, promotion of `dev` to `main`). The archive step did no GitHub operation.
**Artifact store**: openspec. Task context: `odd/tasks/want-to-read.md` (S1–S16, Tasks T1–T18, Log L1–L26).

## Task Completion Gate

`tasks.md` at close: 59/61 tasks checked, 2 unchecked.
- U1 ([USER] rules deploy to dev before slice 9) was ticked at archive with a note: done after #240 from `dev` `9a048724` (T4; L24, 2026-12-21).
- 11.1 (this verify report and archive) is checked.
- **U2** ([USER] manual exploratory test of the dev build, `qa:approved` on #19) stays **unchecked**. It has not been done.
- **U3** ([USER] deploy the same rules to staging/production before promoting any build that contains slice 9) stays **unchecked**. It has not been done.

The archive goes ahead with U2 and U3 open on purpose. Both are user steps after the code is merged, and neither changes the specs. They gate the promotion of `dev`, not this archive.

## Final State at Close

- **Delivery PRs**:
  - plan: #238 `4702d0b3`
  - slice 1a: #239 `f2c0c6b1`
  - slice 1b: #240 `9a048724`
  - slice 2a: #241 `ddfdc283`
  - slice 2b: #242 `8e75bb7a`
  - slice 3: #243 `2480d266`
  - slice 4a: #244 `c8de6271`
  - slice 4b: #245 `a983c476`
  - slice 5: #246 `85a15ae6`
  - slice 6: #251 `6979b00f`
  - slice 7a: #252 `f0c5b178`
  - slice 7b: #253 `896e7198`
  - related: #254 `2d6514b5` (`RatingSlider` gesture follow-ups from the 7b review, a separate PR at the user's request, L21)
  - slice 8: #255 `76b3f7ec`
  - slice 9: #256 `b3ead065`
  - slice 10: #257 `1139b35c`
- **Firestore rules**: 1a and 1b deployed to `rincon-de-lectura-b22af` (dev) with `--only firestore:rules` from `dev` `9a048724`, before slice 9 merged. Staging and production are **not** deployed (U3).
- **Verification**: `pass_with_warnings` per `verify-report.md`.
  - Coverage: 35/35 added or modified requirements, 163/163 scenarios (2 indirect), 0 removed, 59/61 tasks, 0 CRITICAL.
  - Unit: 1093 tests at the end of slice 9. Slice 10 added no JVM test.
  - Rules: 481/481 (after 4a), plus non-vacuity runs on 1a and 1b.
  - Adapter ITs: 20/20 (local only).
  - e2e unit: 48/48.
  - CI: green on every slice PR, including Appium e2e with `wantToRead.e2e.ts` on #257.
  - Manual: pending (U2).
- **Promotion**: blocked until U3 (rules to staging/production first), then U2 and `qa:approved`.

## Specs Synced

Counts are requirements / scenarios, before -> after.

| Spec | Action | Detail |
|------|--------|--------|
| `book-entry` | Modified | 1 MODIFIED (Add Book Manually), 5 ADDED (Book Status, Choose Date Finished, Mark a Book as Read, Move a Book Back to Want to Read, Book Status Tags); 7/13 -> 12/32 |
| `movie-entry` | Modified | 1 MODIFIED (Add Movie Manually), 4 ADDED (Movie Status, Mark a Movie as Watched, Move a Movie Back to Want to Watch, Movie Status Tags); 7/32 -> 11/43 |
| `book-library` | Modified | 1 MODIFIED (List Read Books), 4 ADDED (Library Tabs, Want to Read Tab, Search Within the Current Tab, Book Tab Tags); 9/37 -> 13/58 |
| `movie-library` | Modified | 1 MODIFIED (List Movies), 4 ADDED (Movie Library Tabs, Want to Watch Tab, Search Movies Within the Current Tab, Movie Tab Tags); 8/30 -> 12/42 |
| `cloud-book-sync` | Modified | 4 ADDED (Stored Entry Status, Stored Date Added, Reading the Entry Status, No Status Migration), 1 MODIFIED (Stored Movie Fields); 12/31 -> 16/47 |
| `firestore-security-rules` | Modified | 2 ADDED (Entry Status Validation, List Copies Are Finished), 3 MODIFIED (Data Validation and Size Limits, Movie Data Validation, Emulator Rules Tests); 14/74 -> 16/90 |
| `library-statistics` | Modified | 1 MODIFIED (Statistics Count All Entries of the Section); 9/32 -> 9/36 |
| `shared-book-lists` | Modified | 1 ADDED (Only Finished Entries in Lists); 12/49 -> 13/54 |
| `e2e-testing` | Modified | 2 ADDED (Want-to-Read Tags and Page Objects, Want-to-Read Flow); 12/42 -> 14/50 |

Totals: 25 ADDED, 10 MODIFIED, 0 REMOVED. No spec was created or deleted.

Merge rules applied:
- MODIFIED requirements were replaced in place, and their "(Previously: ...)" notes were dropped. This includes the older notes inside the replaced blocks: `book-entry` Add Book Manually, `movie-library` List Movies, `firestore-security-rules` Movie Data Validation and Emulator Rules Tests.
- ADDED requirements were appended after the last requirement, in delta order. In `cloud-book-sync` and `firestore-security-rules` they go before `## Open Questions`, and in `shared-book-lists` before `## Out of Scope`.
- "(Previously: ...)" notes on requirements that this change did not touch were kept.

Readback:
- Before the merge, every MODIFIED delta block was diffed against its main block. The only differences were the intended changes from this change, so no other change had edited them since the plan.
- After the merge, every ADDED or MODIFIED delta block (without its "(Previously: ...)" line) matches exactly one main spec block after normalizing blank lines.
- `git diff --check openspec/specs` is clean.

## Open Follow-ups

- **U2** [USER]: manual exploratory test of the dev build (`tasks.md` U2 checklist), a comment on #19 and the `qa:approved` label.
- **U3** [USER]: before promoting any build that contains slice 9 (#256), deploy the same rules to the staging/production Firebase project and check them in the console.
- Deterministic clock in the mark-as-read / mark-as-watched smoke tests (`MainActivitySmokeTest` uses `LocalDate.now()`; review-a676837ccc41e7a3 R3-001).
- Wire-shape test in `di/` for the stored key sets of a wishlist save (book and movie). The slice 9 probe `WishlistWireTest` was not kept.
- `RatingSlider` multi-touch test for down-pointer tracking (review-f8515c010df33f24 advisory).
- e2e root tag on the date picker dialog. `pickDate()` finds the confirm button by its "OK" text.
- The adapter emulator ITs run only locally (JDK 21), not in CI.

## Source Artifacts

`exploration.md`, `proposal.md`, `specs/` (9 delta specs), `design.md` (D1–D16), `tasks.md`, `verify-report.md`, this report. No `apply-progress.md`: progress was tracked in the orchestrator ledger `odd/tasks/want-to-read.md`.
