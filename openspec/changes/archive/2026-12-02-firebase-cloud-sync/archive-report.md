# Archive Report: firebase-cloud-sync

**Archived**: 2026-12-02
**Archive path**: `openspec/changes/archive/2026-12-02-firebase-cloud-sync/`
**Issues**: #142 (slice 5, closed with `qa:approved`); #55 (old backend-based account deletion, closed as superseded by #142). Earlier slices were tracked and closed in their own issues.
**Repository state at close**: branch `docs/142-archive-firebase-cloud-sync` from `dev` `07f3e52b`. Delivery is owned by the orchestrator. No GitHub operation was performed by archive.
**Artifact store**: hybrid (openspec primary, Engram topic `sdd/firebase-cloud-sync/archive-report`). Native status (`gentle-ai sdd-status firebase-cloud-sync`) reported `archive: ready`, `next: archive`, `tasks: 134/134 complete` before the archive ran.

## Task Completion Gate

`tasks.md` at close: 134/134 tasks checked, 0 unchecked. The last nine (B.3.2, 0.3.4, 3c.3.2, 4a.4.2, 4b.3.1, 4b.3.2, 4c.3.2, 5.3.2, 5.3.3) were ticked in PR #146 (`07f3e52b`) with a note on how each was delivered.

## Final State at Close

- **Delivery PRs**: B #103; 0 #105; 1a/1b #108 #110; 2a/2b #112 #114 #115 #116; 3a #118; 3b #122 #123 #124 #126; 3c #128; 4a #130 #131; 4b #133 #135 #136 #137; 4c #139 #140 #141; 5 #143 #144 #145; task ticks #146.
- **Promotion**: run `46899652899` succeeded ("Fast-forward main"). `main` == `dev` == `b6a02780`; the staging deployment is at `b6a02780`.
- **Firestore rules**: deployed to `rincon-de-lectura-b22af` from the merged rules.
- **Verification**: `pass_with_warnings` per `verify-report.md` (Engram #481). 78/78 requirements, 224/224 scenarios, 134/134 tasks, 0 CRITICAL. `dev` CI run `46883417383` green for `b6a02780`, including `unit-tests`, `rules-tests` and `e2e-tests`. The maintainer's manual checks passed: two-device sync, offline edit, sign-out warning, invite join across two accounts, account deletion (Google and email), App Check enforced.

## Specs Synced

| Spec | Action | Detail |
|------|--------|--------|
| `book-entry` | Modified | 3 MODIFIED; 7 -> 7 requirements |
| `book-library` | Modified | 2 MODIFIED, 1 ADDED; 6 -> 7 |
| `code-quality-gates` | Modified | 5 MODIFIED; 9 -> 9 |
| `e2e-testing` | Modified | 3 MODIFIED, 1 ADDED; 8 -> 9 |
| `ci-pipeline` | Modified | 9 MODIFIED, 3 ADDED, 1 REMOVED (Backend Frozen in CI); 25 -> 27 |
| `user-auth` | Created | Full spec from delta |
| `cloud-book-sync` | Created | Full spec from delta |
| `shared-book-lists` | Created | Full spec from delta |
| `firestore-security-rules` | Created | Full spec from delta |
| `account-deletion` | Created | Full spec from delta |
| `backend-api` | Removed | Whole capability removed; 13 REMOVED requirements, each with a reason. Pre-removal content: `07f3e52b:openspec/specs/backend-api/spec.md` |

Readback: `diff -r` of the change folder snapshot against the archive was empty; the new spec copies and the merged requirement blocks matched their deltas.

## Open Follow-ups

From `verify-report.md` (written at verification time):

- Emulator integration tests are not run in CI (they need JDK 21).
- The concurrent last-use invite race is tested sequentially only.
- `FirestoreAccountRemote` and `FirebaseReauthRemote` have no automated tests.
- `FirebaseSpikeTest` fails locally when the gitignored real `app/src/debug/google-services.json` exists; CI is unaffected.
- `ListsViewModel` error handling (stream error, non-offline create or delete failure).
- `PasswordVisualTransformation` is deprecated (`DeleteAccountScreen.kt:97`).

## Source Artifacts

Engram: explore #271, state #272, proposal #273, spec #274, design #275, tasks #276, apply-progress #277, verify-report #481, archive-report #483.
