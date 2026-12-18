# Archive Report: metadata-proxy

**Archived**: 2026-12-18
**Archive path**: `openspec/changes/archive/2026-12-18-metadata-proxy/`
**Issue**: #29 (metadata proxy for Google Books and TMDB on Firebase Blaze with a hard spending cap). Implemented, deployed and tried on a device (task Log L31, L32, L38, L44).
**Repository state at close**: branch `docs/29-archive-metadata-proxy` from `dev` `5e118bba` (PR #234, the last #29 follow-up). Delivery (commit, PR, #29 closure, promotion of `dev`) is owned by the orchestrator. Archive performed no GitHub operation.
**Artifact store**: openspec. Task context: `odd/tasks/metadata-proxy-blaze.md` (S1-S7, Log L1-L51).

## Task Completion Gate

`tasks.md` at close: 107/107 checked (2.7.5 closed at archive: TTL `ACTIVE`, L52).

Ticked at archive with evidence from the Log:
- 2.7.1-2.7.4 (superseded [USER] steps, done through the ordered [USER] list): Blaze and a US$1 budget on `billing-budget-alerts` (L7, L17-L22, L26, L40); Books API key and both secrets set, version 1 ENABLED (L26); region check: callables and kill switch in `europe-southwest1`, the 1st-gen Auth trigger moved to `europe-west1` (L28, PR #229) and the functions codebase to Node 22 (L29-L31, PR #230).
- Commit checkboxes, each squash-merged into `dev`: 3.3.4 PR #220 `4ab26c1a` (one commit instead of two work units, L10); 5.3.3 PR #225 `55402c4b`; 7.2.3 PR #221 `e4e2921e`; 8.3 PR #224 `48696a03`; 9.5 PR #227 `d0e18b06`; 10.2.3 PR #226 `a91aaa31` (one commit, L20); 11.2.5 PR #228 `5417d5ae`.

The ordered [USER] setup list (steps 1-14) is a numbered list without checkboxes. From the Log: 1-8 done (L26, L38: App Check needed the App Check API enabled, L45); 9 first deploy done (L31); 10 poster rules deployed (L32); 11 TTL active (`gcloud firestore fields ttls list`, L52); 12 dry run passed after granting `roles/run.invoker` to `billing-killswitch@` (L39-L40); 13 armed, revision `disablebillingonbudget-00004-bey` serves `KILLSWITCH_ARMED=true` (L44); 14 device test: search works on the A54 (L38), the detailed checklist was not confirmed item by item.

## Final State at Close

- **Delivery PRs**: plan #162 `c8ffba95`, pause #166 `abc7227a`, resume/amend #219 `a8cc12e1`; slices #163 `bec530d8`, #164 `c4be9f09`, #165 `177e3594`, #220 `4ab26c1a`, #221 `e4e2921e`, #222 `7d46ff73`, #223 `31392bd6`, #225 `55402c4b`, #224 `48696a03`, #227 `d0e18b06`, #226 `a91aaa31`, #228 `5417d5ae`, #231 `63b1f8c1`, #232 `a7d9fc3f`; deploy fixes #229 `9b57b5c9`, #230 `c1e1bfb7`; follow-ups #233 `6c3f59a9`, #234 `5e118bba`. (#178 `97b99e56` had dropped the TTL override while paused; #225 restored it.)
- **Deployed**: `searchBookMetadata`, `searchMovieMetadata` and `disableBillingOnBudget` (2nd gen, `europe-southwest1`) and `deleteMetadataRateLimit` (1st gen Auth `user.delete`, `europe-west1`), all on `nodejs22` (L31); Firestore rules with `posterUrl` (L32); indexes with the TTL override (L28). Kill switch armed (L44).
- **Verification**: independent verify per high-risk slice (3, 4, 6, 7, 11, 12, Node 22, follow-ups), all PASS after their blockers were fixed RED-first (L12, L14, L25, L30, L34, L46-L48). No `verify-report.md` was written for the change as a whole.
- **Promotion**: pending (`dev` to `main`, after this archive and the #29 closure).

## Specs Synced

Counts are requirements / scenarios, before -> after.

| Spec | Action | Detail |
|------|--------|--------|
| `metadata-proxy` | Created | 12 ADDED (Authenticated Callable Contract, App Check Enforcement, Per-User Rate Limit, Input Validation, Provider Allowlist, Secret Handling, Response Mapping, Controlled Error Codes, Movie Search Callable, TMDB Provider Allowlist, TMDB Response Mapping, Shared Per-User Rate Limit); 0/0 -> 12/45 |
| `spending-cap` | Created | 3 ADDED (Budget Kill Switch, Kill Switch Is Armed Explicitly, Spending Cap Runbook); 0/0 -> 3/10 |
| `account-deletion` | Modified | 1 MODIFIED (Data and Account Removed); 5/15 -> 5/18 |
| `book-metadata-lookup` | Modified | 3 MODIFIED (Search Open Library First, Fallback to Google Books, Graceful Degradation); 4/5 -> 4/12 |
| `ci-pipeline` | Modified | 3 ADDED (Functions Test Job, APK Provider Key Check Job, Gate Composition Contract Check), 4 MODIFIED (Single Required Check (ci-gate), Out of Scope Boundaries, Dependabot Configuration, Secret Inventory Document); 27/96 -> 30/121 |
| `firestore-security-rules` | Modified | 1 ADDED (Metadata Rate Limit Records Are Server-Only), 2 MODIFIED (Emulator Rules Tests, Movie Data Validation); 13/63 -> 14/74 |
| `movie-entry` | Modified | 1 REMOVED (No Metadata Lookup), 2 ADDED (Movie Metadata Lookup, Movie Poster URL), 1 MODIFIED (Movie Entry Accessibility and Tags); 6/18 -> 7/32 |
| `movie-library` | Modified | 2 MODIFIED (List Movies, Movie Library Tags); 8/26 -> 8/30 |

Merge rules applied:
- MODIFIED requirements were replaced in place; ADDED requirements were appended at the end of the requirements (before `## Open Questions` in `firestore-security-rules`); the REMOVED requirement was deleted. No RENAMED requirements. The `(Previously: ...)` notes were kept, as in the existing main specs.
- Each file keeps its own layout (blank line after the requirement heading or not, per block).
- The two new capabilities follow the newer main-spec layout (`# ... Specification`, `## Purpose`, `## Requirements`) with a Purpose written from the proposal.
- `account-deletion` "Data and Account Removed": the delta was written (#162) before movies-section (#203) added personal movies to this requirement, so the synced form keeps "personal books, personal movies and user data" and the "Movies deleted" scenario, plus the delta's rate-limit text and three scenarios.
- `movie-entry` Purpose no longer says "there is no metadata lookup yet"; it names the TMDB lookup through `searchMovieMetadata`.
- The delta specs inside this archive folder were left as written in the plan.

Readback: a script proved every delta requirement appears exactly once in the main spec of its capability (`App Check Enforcement` also exists, unrelated, in `firestore-security-rules`), identical to the delta except the heading spacing and the `account-deletion` merge above, that "No Metadata Lookup" is gone, and that no `## ADDED|MODIFIED|REMOVED Requirements` or "Delta for" marker was added to the main specs touched (`ci-pipeline` keeps its pre-existing `## ADDED Requirements` heading). No OpenSpec CLI is installed in the repository.

## Open Follow-ups

- Manual verification ([USER] 14): the device test passed in general (L38), but the checklist (books fallback, signed-out, offline, rate limit, poster remove, logs, account deletion) was not confirmed item by item.
- Promotion `dev` to `main` and closure of #29, owned by the orchestrator.

## Source Artifacts

`exploration.md`, `research.md`, `proposal.md`, `specs/` (8 delta specs), `design.md`, `tasks.md`, `apply-progress.md`, this report.
