# Tasks: metadata-proxy

> **Status (2026-12-15): resumed on Firebase Blaze, scope extended.** Slices 1a, 1b and 2 are merged into `dev` and NOT deployed. Remaining work is slices 3 to 10 below, plus the ordered [USER] setup list at the end of the slices. History of the 2026-12-09 pause: see `apply-progress.md` "Paused" and "Resumed 2026-12-15". Task ids of the merged slices are unchanged; the old Slice 3 is now Slice 6 (ids 6.x), the old 4.1 is 9.1, the old 4.2 is 5.2, and the old [USER] 2.7.x and 3.5.x are superseded by the [USER] setup list.

Strict TDD is active: in every behavior unit the failing test (RED) comes first, then the minimal implementation (GREEN), then triangulation and refactor. Functions tests use `node --test` with injected fakes (`fetchFn`, `getApiKey`, `limiter`, `now`, `db`); integration tests run under `firebase emulators:exec --only firestore`. Android tests are pure JVM with fakes of `MetadataCallable` and `AuthGateway` (`./gradlew :app:testDebugUnitTest`). Tasks flagged **[USER]** are manual steps (Google Cloud and Firebase console, secrets, deploy, device checks) that the apply phase does not perform. Package root: `app/src/main/java/com/librosleidos/` (main) and `app/src/test/java/com/librosleidos/` (tests), abbreviated `main/` and `test/`.

Commit rule for every unit: `lefthook` pre-commit and commit-msg hooks MUST run, `--no-verify` is forbidden, conventional commits only, no AI attribution or Co-Authored-By. Issue-first: every slice PR links issue #29. Work-unit commits: each unit below is one reviewable commit inside its slice PR, with its tests and docs in the same commit.

Spec refs (capability abbreviations): `MP` metadata-proxy, `BML` book-metadata-lookup, `CI` ci-pipeline, `FSR` firestore-security-rules, `AD` account-deletion, `SC` spending-cap, `ME` movie-entry. Design refs: `D1`..`D11` are the decisions in `design.md`. Requirements are cited by name with the scenarios they cover.

## Review Workload Forecast

Target ~400 authored lines per slice (tests included, lockfile excluded); hard budget 800.

| Slice (PR) | Status | Content | Est. authored lines |
|---|---|---|---|
| 1a | merged (#163) | Functions package, pure handler, unit tests | ~665 (measured) |
| 1b | merged (#164) | `functions-tests` job, config test, lefthook, Dependabot | ~295 (measured) |
| 2 | merged | Limiter, deletion trigger, ITs, rules deny and test (TTL override later removed in #178) | ~450 |
| 3 | pending | TMDB callable `searchMovieMetadata`: url builder, credits fan-out, mapping, token secret, options, unit tests | ~400 |
| 4 | pending | Billing kill switch `disableBillingOnBudget`: pure decision, billing client seam, armed flag, unit tests, wiring | ~380 |
| 5 | pending | TTL override restore, secrets inventory (server rows, TMDB row, spending-cap runbook), checker and fixtures | ~380 |
| 6 | pending | Android books client: callable adapter, DI, remove key plumbing and `GoogleBooksMetadataSource` | ~430 |
| 7 | pending | Movie lookup, domain and data: `MovieMetadata`, port, callable adapter (shared callable seam), use case, DI, tests | ~330 |
| 8 | pending | Movie lookup UI: `MovieEditScreen` search, results, poster preview, view model state, tags, a11y | ~400 |
| 9 | pending | APK key check (Google, TMDB markers, positive control), CI job and config rules | ~350 |
| 10 | pending | e2e: fake lookup in `E2eApp`, tags mirror, page object and spec; final runbook touch-ups | ~250 |
| **Remaining total** | | | **~2920** |

`functions/package-lock.json` is generated and EXCLUDED from the 800-line budget (user decision, 2026-12-09). Pure deletions in slice 6 (`GoogleBooksMetadataSource.kt` and its test) are small and are reported separately.

| Field | Value |
|---|---|
| Chained PRs recommended | Yes: slice PRs 3 to 10 on top of the merged 1 and 2 |
| 400-line budget risk | Medium: slices 3 to 10 forecast 250 to 430; slice 6 (~430) is the only one over 400 |
| 800-line budget risk | Low: no remaining slice is estimated over 800. Historical note: If it crosses 800 at apply, split `functions-tests` CI job plus config script plus lefthook plus Dependabot into a separate PR (1b) instead of requesting `size:exception` |
| Decision needed before apply | Yes: `chain_strategy` is NOT chosen. Proposal: Stacked PRs to `dev` (see below). The orchestrator must confirm it with the user |
| Delivery strategy | auto-chain (session value, overrides `ask-on-risk` in `openspec/config.yaml`); one PR per slice; `review_budget_lines = 800` |

### Chain strategy proposal (decision for the orchestrator)

| Option | Base of each PR | Tradeoff |
|---|---|---|
| A (proposed). Stacked, sequential to `dev` | PR1 targets `dev`. Later slice PRs are opened against the parent branch and retargeted to `dev` after the parent squash-merges | Each slice is independently landable and green (design Migration: the Android slices are safe before deploy). Needs a retarget and rebase after each squash merge |
| B. Sequential to `dev` | Every PR opens only after the previous one merged | No retargeting, always-green `dev`, but no parallel review |
| C. Feature branch chain with tracker | Draft tracker PR; PR1 targets the tracker branch, later PRs target the previous branch | Intermediate states never reach `dev`; final integration PR cannot be reviewed as a whole. Not needed: no slice leaves `dev` broken |

Recommendation: A. Do not mix strategies after the choice. Every child PR carries Chain Context with a dependency diagram marking the current PR with the pin marker.

### Slice order and dependencies

- Merged: 1a -> 1b -> 2 (slice 1 was split at apply, 2026-12-09). Single writer per slice. Inside every slice: RED, GREEN, TRIANGULATE/REFACTOR, then the commit task.
- Chain (code): 3 (TMDB function) -> 4 (kill switch) -> 5 (TTL, secrets doc) are backend slices and gate the first deploy. 6 (books client) can start after 2 and is safe before deploy; 7 -> 8 (movie lookup) need 3 only for the contract (the adapter is tested against fakes); 9 (APK check) needs 6 and 8 (the BuildConfig key gone, the TMDB client wiring in); 10 (e2e) needs 8.
- Everything Android is safe before deploy: with no deployed callable every failure degrades to empty (BML Graceful Degradation, ME Movie Metadata Lookup).
- First deploy needs slices 3, 4 and 5 merged and [USER] steps 1 to 10 done; steps 11 to 13 follow the deploy. [USER] steps are not apply tasks: each names the slice it must precede.
- Bottlenecks: [USER] 1 (Blaze with a card) gates every cloud step; [USER] 7 (region availability may force the D6 fallback); billing roles in [USER] 3 (minimal roles unverified, D12).

---

## Slice 1 (PR1a + PR1b): Functions package, pure handler and CI job (~665 + ~295 reviewed lines)

Start: no `functions/` directory. End: `cd functions && npm test` passes; `functions-tests` runs unit tests only (no IT yet) and gates `ci-gate`; handler honours check order, validation, server-built URL, mapping and the closed error-code set. Files: `functions/{package.json,package-lock.json,index.js,src/*.js,tests/unit/*.test.js}`, `firebase.json`, `.gitignore`, `.github/workflows/ci.yml`, `.github/dependabot.yml`, `lefthook.yml`, `scripts/test-functions-ci-config.sh`.

### 1.1 Scaffold (no behavior)

- [x] 1.1.1 Create `functions/package.json` (`engines.node: "24"` only, `"type": "commonjs"` or as the repo convention, scripts `test` = `node --test tests/unit`, `test:emulator` = `node --test tests/emulator`), runtime deps `firebase-functions` and `firebase-admin`, exact devDependency `firebase-tools` at 15.37.0 (same as `firebase/`), generate `functions/package-lock.json` with `npm install --ignore-scripts` (excluded from the budget). Add `functions/node_modules/` and `functions/.secret.local` to `.gitignore`; add the `functions` block and the functions emulator entry to `firebase.json`. Spec: CI Functions Test Job (reproducible install); D1, D4. Verify `npm ci --ignore-scripts` succeeds.
- [x] 1.1.2 Create `functions/src/config.js` with named constants `REGION = "europe-southwest1"`, `RATE_LIMIT_MAX_CALLS = 60`, `RATE_LIMIT_WINDOW_SECONDS = 3600`, `QUERY_MIN_LENGTH = 2`, `QUERY_MAX_LENGTH = 200`, `MAX_RESULTS = 20`, `UPSTREAM_TIMEOUT_MS = 5000`, `MAX_INSTANCES = 2`, `TIMEOUT_SECONDS = 10`, `MEMORY = "256MiB"`. Covered by 1.2.x tests (constants are exercised, not asserted by value alone). Spec: MP Per-User Rate Limit (Limits are named constants); D3, D5.

### 1.2 Validation (`functions/src/validate.js`, test `functions/tests/unit/validate.test.js`)

- [x] 1.2.1 RED: tests for trim ("  dune  " -> "dune"), empty and whitespace-only, shorter than lower bound, longer than upper bound (201 chars), missing key, non-string (number, object, array, null), control characters rejected, unknown extra keys rejected (client-supplied `url`, `host`, `endpoint`, `params`, `skipAppCheck`). Spec: MP Input Validation (Query is trimmed, Empty or too-short query, Too-long query, Non-string query, Client-supplied URL rejected); MP App Check Enforcement (Enforcement not skippable: flag is rejected as unknown field).
- [x] 1.2.2 GREEN: implement `validateQuery(data)` returning the trimmed query or throwing a typed `invalid-argument` error. TRIANGULATE: boundary lengths 2, 200 and 201; query exactly equal after trim of tabs and newlines.

### 1.3 Provider URL and mapping (`functions/src/books.js`, tests `functions/tests/unit/books-url.test.js`, `functions/tests/unit/map.test.js`)

- [x] 1.3.1 RED: URL tests: only `https://www.googleapis.com/books/v1/volumes` is requested; parameters are exactly `q`, `maxResults`, `key` (server-built); queries with `&`, `?`, `#`, a slash, `%`, spaces and unicode are encoded as data (the parsed URL has the same host, path and parameter names as with a plain query); a client-supplied URL field never reaches the builder. Spec: MP Provider Allowlist (Only the Volumes endpoint is called, Special characters in the query); MP Input Validation (Client-supplied URL rejected).
- [x] 1.3.2 GREEN: `buildVolumesUrl(query, apiKey)` using `URL` and `URLSearchParams`. REFACTOR: keep the key out of any returned or thrown message.
- [x] 1.3.3 RED: mapping tests: items map to `{title, author?, coverUrl?}` only (no raw provider fields such as `id`, `selfLink`, `volumeInfo`); authors joined; `http://` cover rewritten to https or dropped per design (cover must be https); volume without authors and cover returns an item with those fields ABSENT (`"author" in item` is false, not null, not empty string); item without title omitted while the other is kept; titles and authors truncated to 300; zero items (missing `items` array) yields `[]`; at most 20 items. Spec: MP Response Mapping (Provider items mapped, Optional fields missing, Item without title omitted, Zero items).
- [x] 1.3.4 GREEN: `mapVolumes(payload)`. TRIANGULATE: title of only whitespace omitted; 25 provider items capped at 20; payload that is `null` or an array maps to `[]` or throws a typed unparseable error as per 1.4.

### 1.4 Handler (`functions/src/handler.js`, test `functions/tests/unit/handler.test.js`)

- [x] 1.4.1 RED: handler tests with injected fakes (`createSearchHandler({ fetchFn, getApiKey, limiter, now })`; limiter fake records calls):
  - signed-in valid request returns `{ items }` (MP Authenticated Callable Contract: Signed-in user is served);
  - request without `auth` rejects `unauthenticated`, `fetchFn` and limiter NOT called (Unauthenticated request rejected; Missing App Check token and Invalid App Check token are enforced by the platform option, see 1.5, and the handler-level proof is that no accounting runs on rejection);
  - unauthenticated AND invalid input rejects `unauthenticated` (check order: auth, validation, limiter);
  - invalid input rejects `invalid-argument` with zero limiter calls and zero `fetchFn` calls (Input Validation scenarios at handler level);
  - limiter reports over the limit: `resource-exhausted`, `fetchFn` NOT called (Per-User Rate Limit: Over the limit); within the limit is served (Within the limit); limiter is called with the caller `uid` (State stored per user at handler level; persistence itself is 2.2); user A over the limit and user B not: B is served (Users are independent);
  - provider non-2xx, `fetchFn` rejecting (network), `AbortError` or timeout, and unparseable JSON each reject `unavailable` (Controlled Error Codes: Provider non-success status, Provider timeout or network error, Unparseable provider payload);
  - `getApiKey` returning empty, undefined or throwing rejects `unavailable` with a generic message and without the reason (Secret Handling: Key missing at runtime);
  - an unexpected exception (limiter throws a non-typed error) rejects `internal` with no stack trace or internal message in the client error (Controlled Error Codes: Unexpected failure);
  - every failure path code is in the closed set of five (Closed code set: table-driven test over all fakes);
  - response and thrown error never contain the key or a URL carrying it (Secret Handling: Key absent from responses); captured `logger` output after a provider failure never contains the key value, the URL, or query string (Key absent from logs); logs carry only code and upstream status.
- [x] 1.4.2 GREEN: implement `createSearchHandler` with the order auth -> validate -> limiter -> fetch (`AbortSignal.timeout(UPSTREAM_TIMEOUT_MS)`) -> parse -> map, plus the error mapper to the closed set. TRIANGULATE: error mapper is the single exit point; REFACTOR so no handler branch logs `err.message` raw.

### 1.5 Callable wiring (`functions/index.js`, test `functions/tests/unit/options.test.js`)

- [x] 1.5.1 RED: options test: the exported callable name is `searchBookMetadata` and its options carry `region: "europe-southwest1"`, `enforceAppCheck: true`, `consumeAppCheckToken: false`, `maxInstances: 2`, `timeoutSeconds: 10`, `memory: "256MiB"` and the secret binding for `GOOGLE_BOOKS_SERVER_API_KEY`; requiring `index.js` has no side effects that need network or a secret. Spec: MP Authenticated Callable Contract (Callable name and region); MP App Check Enforcement (Missing App Check token, Invalid App Check token: enforced by the platform option asserted here); D2, D5.
- [x] 1.5.2 GREEN: `index.js` uses `onCall(options, handler)` with `defineSecret("GOOGLE_BOOKS_SERVER_API_KEY")` and wires `createSearchHandler` with a limiter that, in this slice, is a no-op seam (replaced in 2.3). Note in code comments that the slice is not deployable before PR2. Export options from `src/options.js` so the test does not need the SDK runtime.

### 1.6 CI job, config test, lefthook, Dependabot

- [x] 1.6.1 RED: `scripts/test-functions-ci-config.sh` (self-test, one pass fixture and one fail fixture per rule, modelled on `scripts/test-rules-ci-config.sh`): run it against the current `ci.yml` and see it fail because `functions-tests` does not exist. Rules: `functions-tests` exists; has no `needs`; `permissions` is exactly `contents: read`; no `secrets.*`; runs on `ubuntu-24.04`; no path filters on the workflow triggers; `ci-gate.needs` lists `functions-tests`. The `apk-key-check` rules are added in 4.x (rule table is extensible; here assert only `functions-tests`). Spec: CI Gate Composition Contract Check (Compliant workflow passes, New job missing from ci-gate, New job references a secret, Self-test covers both outcomes).
- [x] 1.6.2 GREEN: add job `functions-tests` to `.github/workflows/ci.yml` (ubuntu-24.04, `permissions: contents: read`, JDK 21, `setup-node` with `.nvmrc` and the `functions/package-lock.json` cache, `npm ci --ignore-scripts`, `npm test`; the emulator step is added in 2.7), add it to `ci-gate.needs`, and update `ci-gate`'s evaluation list for the fourth gating job. Spec: CI Functions Test Job (Runs on every trigger, Read-only and secret-free, Broken callable blocks the gate); CI Single Required Check (Functions tests failure, Needs are exactly the gating jobs; `apk-key-check` is added in 4.x so for this slice `needs` are the four jobs: confirm `actionlint` exits 0 at each slice). Pin actions exactly as the existing jobs do.
- [x] 1.6.3 GREEN: wire `scripts/test-functions-ci-config.sh` into `lefthook.yml` (glob `.github/workflows/ci.yml`, `.github/dependabot.yml`, `scripts/test-functions-ci-config.sh`); assert in the same script that no `ci.yml` step or job runs it. Spec: CI Gate Composition Contract Check (Runs through lefthook).
- [x] 1.6.4 RED then GREEN: add a Dependabot rule to the config script first (npm entry with directory "/functions" exists, weekly, `target-branch: dev`, prefix `build`, `include: scope`, grouped, bounded limit), watch it fail, then add the npm entry with directory "/functions" to `.github/dependabot.yml` copying the entry with directory "/firebase" (limit 5, Monday, group `firebase` with `firebase-functions`, `firebase-admin`, `firebase-tools`). Spec: CI Dependabot Configuration (Config valid and scoped, npm functions covered; Root Gradle covered and npm e2e covered remain true: assert no regression).

### 1.7 TRIANGULATE and commit

- [x] 1.7.1 TRIANGULATE: run `cd functions && npm ci --ignore-scripts && npm test`, `bash scripts/test-functions-ci-config.sh`, `bash scripts/test-rules-ci-config.sh`, `bash scripts/test-e2e-ci-config.sh`, `actionlint`, `shellcheck scripts/*.sh`. Record exact results.
- [x] 1.7.2 PR1a (base `dev`, branch `chore/29-metadata-proxy-functions-core`): commit `feat(functions): add searchBookMetadata handler with validation and mapping` (config, validate, books, handler, errors, options, index, package files, `firebase.json`, `.gitignore`, unit tests). Report the lefthook summary. Open the PR (issue #29). Rollback boundary: remove `functions/` and the `firebase.json` and `.gitignore` additions.
- [x] 1.7.3 PR1b (stacked on PR1a, branch `ci/29-metadata-proxy-functions-tests`): commit `ci: add functions-tests job and gate composition check` (`ci.yml`, `scripts/test-functions-ci-config.sh`, `lefthook.yml`, `.github/dependabot.yml`). Report the lefthook summary. Open the PR against the PR1a branch and retarget it to `dev` after PR1a squash-merges. Rollback boundary: remove the CI additions only.

---

## Slice 2 (PR2): Rate limiter, deletion trigger, rules deny and TTL (~450 reviewed lines) [depends on 1]

Start: handler with a no-op limiter seam. End: Firestore-backed limiter wired, 1st-gen Auth delete trigger, emulator ITs in CI, explicit rules deny with a rules test, TTL configuration. Deployable. Files: `functions/src/{limiter,deletion}.js`, `functions/index.js`, `functions/tests/unit/{decide,deletion}.test.js`, `functions/tests/emulator/{limiter,deletion}.test.js`, `.github/workflows/ci.yml`, `firebase/firestore.rules`, `firebase/firestore.indexes.json`, `firebase/tests/*`.

### 2.1 Pure decision (`functions/src/limiter.js`, test `functions/tests/unit/decide.test.js`)

- [x] 2.1.1 RED: `decide(state, now)` tests: no state -> allowed, new window `{windowStart: now, count: 1}`; within window and count below max -> allowed with count + 1; count at max -> denied, state unchanged; window elapsed (exactly at boundary and after) -> reset to count 1; `expiresAt` is `windowStart` plus the window length plus a retention margin; constants injected (a smaller max in the test changes the outcome without code change). Spec: MP Per-User Rate Limit (Within the limit, Over the limit, Limits are named constants).
- [x] 2.1.2 GREEN: pure `decide(state, now, { maxCalls, windowSeconds })`. TRIANGULATE: clock skew (`now` before `windowStart`) treated as inside the window; malformed stored state (missing fields, non-numbers) treated as no state.

### 2.2 Transactional limiter (test `functions/tests/emulator/limiter.test.js`)

- [x] 2.2.1 RED (Firestore emulator, `demo-libros`): `createLimiter({ db, now, maxCalls, windowSeconds })`: first call creates `metadataRateLimits/{uid}` with `{windowStart, count: 1, expiresAt}` (Per-User Rate Limit: State stored per user); calls up to the max are allowed and increment the counter; the call above the max is denied (Over the limit); after the window the counter resets (reset); only the caller's document changes, another uid's document is untouched (State stored per user, Users are independent); N concurrent calls for one uid against max M allow exactly M (concurrent, transaction atomicity). Spec: MP Per-User Rate Limit.
- [x] 2.2.2 GREEN: `createLimiter` using the Admin SDK `db.runTransaction` and `decide`. TRIANGULATE: expired document resets; denied call does not write.
- [x] 2.2.3 Wire the limiter into `functions/index.js` replacing the no-op seam (limiter built from `getFirestore()` and the constants in `src/config.js`). Extend `tests/unit/options.test.js` only if the wiring surface changes.

### 2.3 Deletion trigger (`functions/src/deletion.js`, tests `functions/tests/unit/deletion.test.js`, `functions/tests/emulator/deletion.test.js`)

- [x] 2.3.1 RED (unit): `createUserDeletionHandler({ db })` called with a `user` whose `uid` is `u1` issues a delete of `metadataRateLimits/u1` and no other path (Account Deletion Data and Account Removed: Rate-limit record removed). RED (emulator): an existing document is removed; a missing document completes without error (No record to remove); running the handler twice is idempotent. Spec: AD Data and Account Removed (Rate-limit record removed, No record to remove).
- [x] 2.3.2 GREEN: implement the handler. In `functions/index.js` export `exports.deleteMetadataRateLimit = require("firebase-functions/v1").region(REGION).auth.user().onDelete(createUserDeletionHandler({ db }))`. Add a unit assertion (in `options.test.js`) that the exported trigger is declared with region `europe-southwest1` and the `onDelete` provider, so region regressions are caught (D6; fallback region handled by [USER] 2.7.4).

### 2.4 Rules deny and rules test (`firebase/tests/`)

- [x] 2.4.1 RED: add a rules test (new file `firebase/tests/metadata-rate-limits.test.js`, following the existing naming and harness in `firebase/tests/`; confirm the convention at apply) with deny cases for: owner get, owner list of the collection, owner create, owner update, owner delete; other signed-in user get and write; unauthenticated get and write; the suite must also prove non-vacuity by running against a deliberately relaxed rules copy that makes the owner cases succeed (Relaxed rate-limit rule fails). No allow case is required (deny-only exemption). Spec: FSR Metadata Rate Limit Records Are Server-Only (Owner cannot read, Owner cannot write, Other user denied, Unauthenticated denied, Listing the collection denied); FSR Emulator Rules Tests (Deny-only requirement covered by deny cases, Relaxed rate-limit rule fails, Suite passes, Weakened rule fails).
- [x] 2.4.2 GREEN: add `match /metadataRateLimits/{uid} { allow read, write: if false; }` to `firebase/firestore.rules` (explicit, before the catch-all, default deny unchanged for other paths; D11). TRIANGULATE: re-run the whole existing rules suite to confirm no other path was weakened.

### 2.5 TTL and CI emulator step

- [x] 2.5.1 Add the TTL override on `expiresAt` for collection `metadataRateLimits` to `firebase/firestore.indexes.json` (`fieldOverrides` with `ttl: true`) as the backstop. Verify the file is accepted by `firebase emulators:exec --only firestore` start-up and by `firebase deploy --only firestore:indexes --dry-run` if available. Whether firebase-tools applies it for real is the open question closed in [USER] 2.7.5. Spec: AD Data and Account Removed (Backstop expiry); D3, D6.
- [x] 2.5.2 RED: add rules to `scripts/test-functions-ci-config.sh` (pass and fail fixture each) that the `functions-tests` job also runs `firebase emulators:exec --only firestore --project demo-libros "npm run test:emulator"` from `node_modules/.bin/firebase`, with JDK 21 present. GREEN: add that step to the `functions-tests` job in `ci.yml` (still no `secrets.*`, no `needs`). Spec: CI Functions Test Job (reproducible, no real provider key, no production credentials); CI Gate Composition Contract Check.

### 2.6 TRIANGULATE and commit

- [x] 2.6.1 TRIANGULATE: `cd functions && npm test && node_modules/.bin/firebase emulators:exec --only firestore --project demo-libros "npm run test:emulator"`, the rules suite in `firebase/` (`npm test` or the repo command), `bash scripts/test-functions-ci-config.sh`, `actionlint`.
- [x] 2.6.2 Commit as work units: (1) `feat(functions): rate-limit searchBookMetadata per user in Firestore` (limiter, decide, ITs, wiring, CI emulator step), (2) `feat(functions): delete rate-limit record on Auth user deletion` (deletion handler and tests), (3) `feat(rules): deny all client access to metadataRateLimits` (rules, rules test, TTL override). Rollback boundary: each commit reverts independently; the limiter commit reverts to the no-op seam.

### 2.7 [USER] manual steps for deploy (SUPERSEDED 2026-12-15 by the ordered [USER] setup list after slice 10; kept as history)

- [ ] 2.7.1 **[USER]** Upgrade the Firebase project to the Blaze plan and create a Cloud Billing budget alert (required for Functions and Secret Manager). Record the budget amount in the PR. Spec: D5 (cost bound); runbook content in 4.x.
- [ ] 2.7.2 **[USER]** In Google Cloud console create the Books API key restricted to the "Books API" only (API restriction; no application restriction is possible for a server-held key: note any IP restriction decision). Do not paste the value anywhere. Spec: MP Secret Handling; CI Secret Inventory Document (Server key row present).
- [ ] 2.7.3 **[USER]** Run `firebase functions:secrets:set GOOGLE_BOOKS_SERVER_API_KEY` (prompted, value never on the command line) for the `dev` project. Spec: MP Secret Handling; MP Controlled Error Codes (Key missing at runtime if skipped: verify by calling before and after).
- [ ] 2.7.4 **[USER]** Confirm region availability before the first deploy: (a) 2nd gen `searchBookMetadata` in `europe-southwest1`; (b) the 1st-gen Auth `onDelete` trigger in `europe-southwest1` (design D6 unverified). If (b) is unavailable, deploy only that trigger in the nearest 1st-gen region and record the region in the PR and in the runbook; open a one-line follow-up edit to the `region(...)` of the trigger (cross-region is acceptable because it only deletes one Firestore doc). If (a) is unavailable, stop and re-plan (the spec fixes the callable region). Spec: MP Authenticated Callable Contract (Callable name and region); AD Data and Account Removed.
- [ ] 2.7.5 **[USER]** First deploy: `firebase deploy --only functions,firestore:rules,firestore:indexes --project <dev>`. Then verify the TTL policy: if `fieldOverrides` did not apply it (check the Firestore console, TTL tab, `metadataRateLimits.expiresAt`), create it by hand with `gcloud firestore fields ttls update expiresAt --collection-group=metadataRateLimits --enable-ttl`. This closes the open question in design. Spec: AD Data and Account Removed (Backstop expiry).

---

## Slice 3 (PR3): TMDB callable `searchMovieMetadata` (~400 authored lines) [depends on 2; deployable with 4 and 5]

Start: only `searchBookMetadata` exists; `createSearchHandler` is built around Google Books. End: `searchMovieMetadata` exported with its own secret binding, sharing validation, the limiter and the error set. Files: `functions/src/{tmdb,handler,options,config}.js`, `functions/index.js`, `functions/tests/unit/{tmdb-url,tmdb-map,movie-handler}.test.js`, `functions/tests/unit/{handler,options}.test.js` (adjusted). Design: D13. Specs: MP Movie Search Callable, TMDB Provider Allowlist, TMDB Response Mapping, Shared Per-User Rate Limit, Secret Handling.

### 3.1 URL building and mapping (`functions/src/tmdb.js`)

- [ ] 3.1.1 RED: URL tests: search URL is exactly `https://api.themoviedb.org/3/search/movie` with `query`, `include_adult=false`, `language=en-US`, `page=1`; hostile queries (`&`, `?`, `#`, `/`, `%`, unicode, `..`) stay data (same host, path and parameter names); credits URL is `https://api.themoviedb.org/3/movie/{id}/credits` and `buildCreditsUrl` throws or returns null for non-positive-integer ids (`"1/../x"`, `-1`, `1.5`, `"7"`, `NaN`, objects); no function takes a client-supplied host or path; the token is never part of any URL. Spec: TMDB Provider Allowlist (Only the two TMDB endpoints, Special characters, Hostile id).
- [ ] 3.1.2 GREEN: `buildSearchUrl(query)`, `buildCreditsUrl(id)` with `URL` and `URLSearchParams`. Mutation probe: string concatenation makes the suite fail.
- [ ] 3.1.3 RED: mapping tests: `{title, year?, director?, posterUrl?}` only, no raw fields (`id`, `overview`, `vote_average`); title trimmed, ≤ 300, missing title omitted; `release_date` "1979-05-25" -> 1979, "" / "abcd" / "1800-01-01" / future year -> absent; `poster_path` "/abc.jpg" -> `https://image.tmdb.org/t/p/w185/abc.jpg`; `//evil.example/x.jpg`, `http://...`, `/a/../b.jpg`, `/x.jpg?y=1`, `/x.gif`, non-string -> absent; 20 results -> 5 items; zero or missing `results` -> `[]`; payload `null` or array -> `[]`; absent fields are absent, never null. Spec: TMDB Response Mapping (Results mapped, Optional fields missing, Hostile poster path, Cap and zero results).
- [ ] 3.1.4 GREEN: `mapMovies(searchPayload, directorsById)` and `pickDirector(creditsPayload)` (first crew with `job === "Director"`, name trimmed ≤ 300; malformed -> absent). TRIANGULATE: two directors -> first; crew without name -> absent.

### 3.2 Handler reuse and the movie handler

- [ ] 3.2.1 RED: `movie-handler.test.js` with injected fakes (`fetchFn`, `getToken`, `limiter`, `logger`), same table as 1.4.1 for the movie flow: unauthenticated first, invalid next (zero limiter calls), over limit -> `resource-exhausted` with `fetchFn` NOT called, token empty/undefined/throwing -> `unavailable` generic, search non-2xx / network / timeout / unparseable -> `unavailable`, unexpected -> `internal`, closed code set table, token absent from responses, errors and captured logs, token sent only in the `Authorization: Bearer` header (asserted on the fake's request), credits failure for one id -> item without director and call succeeds, credits only requested for the first 5 valid ids, all upstream calls share one `AbortSignal.timeout`. Shared allowance: the same limiter instance and uid are consumed once per call, and a rejected request consumes nothing. Spec: MP Movie Search Callable (all scenarios), Shared Per-User Rate Limit.
- [ ] 3.2.2 GREEN: extract the common steps of `handler.js` (auth, validate, limit, single exit with the error mapper and logger) into a shared factory without changing the book behavior (the existing handler tests are the PRESERVE evidence, run unchanged); add `createMovieSearchHandler({ fetchFn, getToken, limiter, logger })`. REFACTOR: the log line names the callable and logs only `code` and `upstreamStatus`.

### 3.3 Wiring, options, secret

- [ ] 3.3.1 RED: extend `options.test.js`: `searchMovieMetadata` options carry `region: "europe-southwest1"`, `enforceAppCheck: true`, `consumeAppCheckToken: false`, `maxInstances: 2`, `timeoutSeconds: 15`, `memory: "256MiB"` and ONLY the `TMDB_READ_ACCESS_TOKEN` secret; the book callable still binds only its own secret (Credentials bound per callable); requiring `index.js` needs no network or secret.
- [ ] 3.3.2 GREEN: `src/options.js` adds `tmdbToken = defineSecret("TMDB_READ_ACCESS_TOKEN")` and `movieCallableOptions`; `config.js` adds `MAX_MOVIE_RESULTS = 5` and `MOVIE_TIMEOUT_SECONDS = 15`; `index.js` exports `searchMovieMetadata` with the same HttpsError conversion and the SAME limiter instance. Note in code: the slice is not deployable before slices 4 and 5 and the [USER] steps.
- [ ] 3.3.3 TRIANGULATE: `cd functions && npm test` (record counts); `bash scripts/test-functions-ci-config.sh` and `actionlint` unchanged and green.
- [ ] 3.3.4 Commit as work units: (1) `refactor(functions): share the search handler steps between providers`, (2) `feat(functions): add searchMovieMetadata behind the TMDB read-access token`. Rollback boundary: (2) reverts alone; (1) is behavior-preserving.

## Slice 4 (PR4): Billing kill switch `disableBillingOnBudget` (~380 authored lines) [depends on 1; deployable with 3 and 5]

Start: no spending cap. End: a Pub/Sub-triggered function that, when armed, disables billing on the project when the budget message reports cost above budget; unit-tested with no network. Files: `functions/src/{killswitch,config}.js`, `functions/index.js`, `functions/package.json` (+ lockfile, excluded) for `google-auth-library` as a direct dependency, `functions/tests/unit/{killswitch,killswitch-options}.test.js`, `functions/.env.example`. Design: D12. Specs: SC Budget Kill Switch, Kill Switch Is Armed Explicitly.

### 4.1 Pure decision (`functions/src/killswitch.js`)

- [ ] 4.1.1 RED: `decideKill(message)` tests: `{costAmount: 1.2, budgetAmount: 1}` -> `kill`; 0.4 vs 1 -> `ignore`; equal -> `ignore`; message as JSON string, as parsed object and as base64 Pub/Sub payload decode the same; not JSON, missing fields, strings, `NaN`, `Infinity`, negative budget, arrays, `null` -> `ignore` with a reason; a `projectId` or `billingAccountName` inside the message is never part of the result. Spec: SC Budget Kill Switch (Budget exceeded, Under budget, Cost equal, Malformed message ignored, Project is not taken from the message).
- [ ] 4.1.2 GREEN: implement `decideKill`. TRIANGULATE: huge numbers, scientific notation strings are rejected unless numeric.

### 4.2 Billing call seam and handler

- [ ] 4.2.1 RED: `createKillSwitchHandler({ billingClient, projectId, armed, logger })` tests with a fake client: over budget and armed -> exactly one `disableBilling(projectId)` call; unarmed -> zero calls and a log "would disable billing"; under budget / malformed -> zero calls; `getBillingInfo` says `billingEnabled: false` -> zero calls, no error; the client throws -> the handler rethrows after logging only a generic message and the status (no token, no URL with credentials) so Pub/Sub retries; logs never contain the raw message body or credentials; `projectId` empty or missing -> throws (never defaults). Spec: SC (Already disabled, Billing API failure is surfaced), Armed Explicitly (Unarmed logs only, Armed acts).
- [ ] 4.2.2 GREEN: handler plus `createBillingClient({ authClient, fetchFn })` that calls only `GET https://cloudbilling.googleapis.com/v1/projects/{id}/billingInfo` and `PUT` the same URL with body `{ "billingAccountName": "" }`; the URL is built from the validated project id (`^[a-z][a-z0-9-]{4,28}[a-z0-9]$`), unit-tested with a fake `fetchFn` (host, path, method, body asserted; a hostile project id is rejected). `google-auth-library` supplies the access token via application default credentials; it is not exercised in unit tests.

### 4.3 Wiring and options

- [ ] 4.3.1 RED: `killswitch-options.test.js`: the export `disableBillingOnBudget` is an `onMessagePublished` on topic `billing-budget-alerts`, region `europe-southwest1`, `maxInstances: 1`, `retry` on, runs as service account `billing-killswitch`, binds NO secret; `KILLSWITCH_ARMED` is a string param defaulting to `"false"` (unarmed by default); requiring `index.js` has no side effect.
- [ ] 4.3.2 GREEN: wire it in `index.js` and `src/options.js` (`defineString("KILLSWITCH_ARMED", { default: "false" })`); add `functions/.env.example` documenting the param (no values to hide); never edit a real `.env`. The service account `billing-killswitch@<project>` must exist before deploy ([USER] 3).
- [ ] 4.3.3 TRIANGULATE: `cd functions && npm ci --ignore-scripts && npm test`; `bash scripts/test-functions-ci-config.sh`; confirm `npm audit signatures` or the repo's Dependabot rule is not affected by the new direct dependency.
- [ ] 4.3.4 Commit as work units: (1) `feat(functions): decide when a budget message must disable billing`, (2) `feat(functions): disable billing from the budget Pub/Sub topic when armed`. Rollback boundary: remove the export; the proxy is unaffected.

## Slice 5 (PR5): TTL restore, secrets inventory and runbook (~380 authored lines) [depends on 2, 3, 4]

Start: the TTL override was removed in #178; `docs/secrets.md` lists the Books server key only as planned and has no TMDB or spending-cap content. End: TTL restored; the inventory, runbooks, checker and fixtures state the new contract. Files: `firebase/firestore.indexes.json`, `firebase/tests/*` (only if a config test exists), the secrets document and `scripts/{check,test}-secrets-contract.sh`. Specs: AD Data and Account Removed (Backstop expiry), CI Secret Inventory Document, SC Spending Cap Runbook. Design: D14.

### 5.1 TTL restore

- [ ] 5.1.1 RED: add a check (a small node or shell test run by the existing rules or functions suite, at apply choose the cheaper) that `firebase/firestore.indexes.json` contains the `metadataRateLimits` / `expiresAt` override with `"ttl": true` and `"indexes": []`; run it and see it fail (the override is absent since #178).
- [ ] 5.1.2 GREEN: restore `{"collectionGroup": "metadataRateLimits", "fieldPath": "expiresAt", "ttl": true, "indexes": []}` in `fieldOverrides`; keep the existing `members.uid` override. Verify the file starts under `firebase emulators:exec --only firestore --project demo-libros`. Whether firebase-tools applies it for real is closed by [USER] 10. This slice must merge before the first deploy ([USER] 9).

### 5.2 Secrets document, checker and fixtures (TMDB row and spending-cap runbook added at apply)

- [ ] 5.2.1 RED: invert the checker tests first. In `scripts/test-secrets-contract.sh` (around the fixtures at 201-208): the fixture with the old "not provisioned" or "superseded" wording must now FAIL; a fixture without the `GOOGLE_BOOKS_SERVER_API_KEY` row (location `Secret Manager (defineSecret)`, consumer `searchBookMetadata`, status `planned: created by #29`) must fail; a fixture with the client row not marked `retired: client key and BuildConfig plumbing removed by #29` must fail; a fixture that retains the Android-app restriction warning instead of the server runbook checks must fail; the new compliant fixture must pass. Run it and see it fail against the current checker. Spec: CI Secret Inventory Document (Checker and fixtures stay in sync, Old wording removed, Client key row states retirement, Server key row present).
- [ ] 5.2.2 GREEN: update `scripts/check-secrets-contract.sh` (lines ~143-156): reject the old wording, require the retired status on the `GOOGLE_BOOKS_API_KEY` row and the server row status, replace the Android-app warning check with server-runbook checks (Blaze plus budget alert, Books API restriction, `functions:secrets:set`, rotation by new version then disable of the old version). Then edit `docs/secrets.md` per D10: replace the `GOOGLE_BOOKS_SERVER_API_KEY` row (line ~23) with Location `Secret Manager (defineSecret)`, Consumer `searchBookMetadata`, restricted to the Books API, status `planned: created by #29`, owner `SergioLopez000`; rewrite the whole `GOOGLE_BOOKS_API_KEY` row (line ~21) as Location `none (removed)`, Consumers `none`, Rotation `n/a`, status `retired: client key and BuildConfig plumbing removed by #29`, with no "not provisioned", "superseded" or current-credential wording; replace the client-key runbook section (lines ~74-85, names `GoogleBooksMetadataSource`) with the server-key runbook: Blaze plus budget alert; create the key restricted to the Books API; `firebase functions:secrets:set GOOGLE_BOOKS_SERVER_API_KEY` (prompted); deploy; TTL policy (and the `gcloud` command if `fieldOverrides` did not apply it); App Check debug token registration; region note (and the D6 fallback region if used); rotation = add a new secret version, redeploy, verify, then disable the old version (destroy only after verification). No secret values; host-agnostic. Spec: CI Secret Inventory Document (Row fields complete, Planned rows marked, Runbook and cadence present, Server key runbook).
- [ ] 5.2.3 TRIANGULATE: `bash scripts/test-secrets-contract.sh` and `bash scripts/check-secrets-contract.sh` both exit 0; `bash scripts/test-kover-summary.sh` unchanged; grep `docs/secrets.md` for `not provisioned`, `superseded` and `GoogleBooksMetadataSource`: no hits. Update the status wording of the server row to its post-creation value is NOT part of this change (the row stays `planned: created by #29`, per the spec).
- [ ] 5.2.4 Confirm `README.md` has no stale client-key or Dependabot text that contradicts the spec (CI Dependabot Configuration: Retargeting documented stays true; add the "/functions" Dependabot directory mention only if the README lists ecosystems). Spanish README text stays Spanish.

### 5.3 Spending-cap and TMDB content, commit

- [ ] 5.3.1 RED then GREEN (same order as 5.2.1 and 5.2.2): add the `TMDB_READ_ACCESS_TOKEN` row (Secret Manager, consumer `searchMovieMetadata`, status `planned: created by #29`, owner `SergioLopez000`), the TMDB token runbook (account, read-access token, `firebase functions:secrets:set TMDB_READ_ACCESS_TOKEN`, rotation by new version then disable the old one, attribution note) and the spending-cap runbook (budget amount and topic, service account and its two roles, what stops, lag caveat, re-enable steps, arming) to the secrets document; checker and fixtures reject a document without them. Spec: CI Secret Inventory Document (TMDB token row present, Spending cap runbook), SC Spending Cap Runbook.
- [ ] 5.3.2 TRIANGULATE: `bash scripts/test-secrets-contract.sh`, `bash scripts/check-secrets-contract.sh`, the focused TTL check, `bash scripts/test-kover-summary.sh` unchanged.
- [ ] 5.3.3 Commit as work units: (1) `feat(firestore): restore the TTL policy on metadata rate limits`, (2) `docs: document the TMDB token and the spending cap, retire the client Books key wording`. Rollback boundary: each reverts independently.

## Slice 6 (PR6): Android client for books (~430 authored lines; split 6a adapter/DI and 6b removal if it crosses 800) [depends on 2; safe before deploy]

Start: `GoogleBooksMetadataSource` calls Google Books directly with a client key from `local.properties` and `BuildConfig`. End: `CallableMetadataSource` is the `ChainedMetadataSource` fallback; signed-out skips the call; the client key plumbing and `GoogleBooksMetadataSource` are gone. Files: `gradle/libs.versions.toml`, `app/build.gradle.kts`, `main/data/remote/CallableMetadataSource.kt`, `main/data/firebase/FirebaseMetadataCallable.kt`, `main/di/{CloudServices,AppContainer}.kt`, `main/LibrosLeidosApp.kt`, `E2eApp.kt`, `SmokeTestApp.kt`, `test/data/remote/CallableMetadataSourceTest.kt`, `test/di/AppContainerTest.kt` (only if its `cloudServices()` assertions change), deleted `GoogleBooksMetadataSource.kt` and its test. Locate exact paths with `codegraph_explore` at apply.

### 6.1 Seam and adapter (`test/data/remote/CallableMetadataSourceTest.kt`)

- [ ] 6.1.1 RED: tests with a fake `MetadataCallable` (`suspend fun call(query: String): Any?`) and `FakeAuthGateway`:
  - signed in, callable returns `{items: [{title, author, coverUrl}]}` -> `Result.success(listOf(BookMetadata(...)))` (BML Fallback to Google Books: Open Library empty, Google Books has match; Open Library fails, fallback used);
  - `authState` is `SignedOut` -> `Result.success(emptyList())` and the fake records ZERO calls (Signed out skips the fallback); also the Open Library path never touches the callable and works while signed out (BML Search Open Library First: Open Library works while signed out, Open Library returns matches: Google Books is not queried; asserted in the existing `ChainedMetadataSource` tests, add the signed-out case there if absent);
  - missing `author` maps to `""`, missing `coverUrl` maps to `null`, non-https `coverUrl` is dropped (client re-checks https), item without title skipped, wrong shapes (not a map, `items` not a list, items of wrong type) -> `Result.success(emptyList())` or `Result.failure` consistently;
  - the fake callable throws each controlled error (`unauthenticated`, `invalid-argument`, `resource-exhausted`, `unavailable`, `internal`), an App Check rejection (`unauthenticated`), a timeout (`TimeoutCancellationException` or the SDK deadline code) and an offline `IOException` -> each yields `Result.failure` (never an uncaught throw) and a `SearchBookMetadataUseCase` test shows the failure becomes an empty list with manual entry still usable (BML Graceful Degradation: Callable failure degrades to empty, App Check rejection degrades to empty, Offline fallback, No results from either source, Network failure during lookup);
  - `CancellationException` is rethrown, not swallowed.
- [ ] 6.1.2 GREEN: create `CallableMetadataSource(callable: MetadataCallable, auth: AuthGateway)` reading `auth.authState.first()`; define the plain `interface MetadataCallable` next to it (like `ReauthRemote`). TRIANGULATE and REFACTOR: single error-mapping function; extract the response parser to a pure internal function.
- [ ] 6.1.3 Create `FirebaseMetadataCallable` (`FirebaseFunctions.getInstance(app, "europe-southwest1")`, `getHttpsCallable("searchBookMetadata")`, `.call(mapOf("query" to query)).await().data`). Not unit tested (SDK boundary, same exemption as the other `Firebase*Remote` classes); covered by [USER] 6.5.2. Add `firebase-functions` to `gradle/libs.versions.toml` and `app/build.gradle.kts` via the existing BoM 35.2.0 (no explicit version; D7).

### 6.2 DI and entry points

- [ ] 6.2.1 RED: update `test/di/AppContainerTest.kt` only if the `cloudServices()` assertions change: add an assertion that `CloudServices.metadataFallback` is a `BookMetadataSource` and that the container's chain has Open Library as primary and the callable source as fallback. Confirm the test fails to compile or fails before 6.2.2. Spec: BML Search Open Library First; BML Fallback to Google Books.
- [ ] 6.2.2 GREEN: add required `CloudServices.metadataFallback: BookMetadataSource` built from `CloudServices.auth`; use it in `AppContainer` as the `ChainedMetadataSource` fallback; update `LibrosLeidosApp.kt`, `E2eApp.kt` and `SmokeTestApp.kt` (e2e and smoke use a fake that never reaches the network; the e2e build must keep working: `scripts/test-e2e-ci-config.sh` and `scripts/test-release-no-e2e-wiring.sh` stay green). Spec: BML Fallback to Google Books.

### 6.3 Remove the client key plumbing and the direct source

- [ ] 6.3.1 RED: before deleting, add a static assertion (kept as a JVM test or as a check in 9.x script run locally) that no source references `GOOGLE_BOOKS_API_KEY`, `BuildConfig.GOOGLE_BOOKS_API_KEY` or `googleapis.com/books`; run `grep -rEn 'GOOGLE_BOOKS_API_KEY|googleapis.com/books' app/ gradle/ build.gradle.kts` and record the baseline hits as RED evidence. Spec: BML Fallback to Google Books (No provider key in the app).
- [ ] 6.3.2 GREEN (deletion unit): delete `GoogleBooksMetadataSource.kt` and its test (report as pure deletions); remove the `local.properties` key read and the `buildConfigField` for `GOOGLE_BOOKS_API_KEY` from `app/build.gradle.kts`; remove any `local.properties` documentation reference inside `app/`. Re-run the grep from 6.3.1: no hits outside the secrets document (handled in 5.2) and `openspec/`.
- [ ] 6.3.3 TRIANGULATE: `./gradlew :app:testDebugUnitTest`, `./gradlew spotlessCheck detekt`, `./gradlew :app:assembleRelease` compiles, `bash scripts/test-release-no-test-tags.sh`, `bash scripts/test-release-no-e2e-wiring.sh`, `bash scripts/test-e2e-ci-config.sh`. Record exact results.

### 6.4 Commit (6.5, the old manual verification, moved to the [USER] list)

- [ ] 6.4.1 Commit as work units: (1) `feat(search): fall back to the metadata proxy callable when signed in` (adapter, seam, Firebase callable, DI, tests), (2) `refactor(search): remove the client-side Google Books key and source` (deletion, build config). Rollback boundary: revert (2) alone restores the direct source; (1) is independent of the deployed function (failure degrades to empty).


## Slice 7 (PR7): Movie lookup, domain and data (~330 authored lines) [depends on 6 for the shared callable seam; safe before deploy]

Start: `Movie` is entered by hand; no movie metadata port. End: `MovieMetadata`, a `MovieMetadataSource` port, a callable adapter, a use case and DI wiring, all JVM-tested with fakes; no UI yet. Package root abbreviations as above. Files (locate exact paths with `codegraph_explore` at apply): `main/domain/model/MovieMetadata.kt`, `main/domain/repository|source/MovieMetadataSource.kt`, `main/domain/usecase/SearchMovieMetadataUseCase.kt`, `main/data/remote/CallableMovieMetadataSource.kt`, `main/data/firebase/FirebaseMetadataCallable.kt` (generalized to take the callable name), `main/di/{CloudServices,AppContainer}.kt`, `LibrosLeidosApp.kt`, `E2eApp.kt`, `SmokeTestApp.kt`, tests under `test/`. Specs: ME Movie Metadata Lookup. Design: D13.

### 7.1 Domain and adapter

- [ ] 7.1.1 RED: `CallableMovieMetadataSourceTest` with a fake `MetadataCallable` and `FakeAuthGateway`: signed in, `{items: [{title, year, director, posterUrl}]}` -> `Result.success` with `MovieMetadata(title, year: Int?, director: String, posterUrl: String?)`; signed out -> `Result.success(emptyList())` with ZERO callable calls; missing `year` -> null, missing `director` -> `""`, missing `posterUrl` -> null; `posterUrl` is dropped unless it starts with `https://image.tmdb.org/` (client re-check: `http://image.tmdb.org/x`, `https://evil.example/x`, `https://image.tmdb.org.evil.example/x`, `https://image.tmdb.org@evil.example/x` all dropped); `year` outside 1888..current year or non-integer -> null; item without title skipped; wrong shapes (not a map, `items` not a list) -> consistent empty or failure; each controlled error, App Check rejection, timeout and `IOException` -> `Result.failure`, never an uncaught throw; `CancellationException` is rethrown; the query is trimmed and a query outside 2..200 characters does not call the callable. Spec: ME Movie Metadata Lookup (Signed out, Callable failure degrades, Poster from another host ignored, Query bounds).
- [ ] 7.1.2 GREEN: create the model, the port, the adapter (pure internal parser) and `SearchMovieMetadataUseCase` (a failure becomes an empty list plus an "unavailable" flag so the UI can tell "No matches" from "Search unavailable"; mirror `SearchBookMetadataUseCase`). TRIANGULATE: one error-mapping function shared with the book adapter if it can be extracted without touching book tests; otherwise keep two small copies and note it.
- [ ] 7.1.3 Generalize `FirebaseMetadataCallable` to `FirebaseMetadataCallable(functions, name)` (`getHttpsCallable(name)`, region `europe-southwest1`); two instances: `searchBookMetadata`, `searchMovieMetadata`. SDK boundary, not unit tested (same exemption); covered by [USER] 13.

### 7.2 DI

- [ ] 7.2.1 RED: `AppContainerTest` (only if its `cloudServices()` assertions change): `CloudServices.movieMetadata` is a `MovieMetadataSource`; the container exposes the use case. GREEN: add the required `CloudServices.movieMetadata` built from `CloudServices.auth`; update `LibrosLeidosApp`, `E2eApp` and `SmokeTestApp` (e2e and smoke use fakes that never reach the network; `scripts/test-e2e-ci-config.sh` and `scripts/test-release-no-e2e-wiring.sh` stay green).
- [ ] 7.2.2 TRIANGULATE: `./gradlew :app:testDebugUnitTest`, `./gradlew spotlessCheck detekt`; record exact results.
- [ ] 7.2.3 Commit as work units: (1) `feat(movies): add the movie metadata port and callable adapter`, (2) `feat(movies): wire movie metadata search into the container`. Rollback boundary: reverts independently; nothing user-visible changes.

## Slice 8 (PR8): Movie lookup UI in `MovieEditScreen` (~400 authored lines) [depends on 7; safe before deploy]

Start: the add movie screen has no search. End: it mirrors the book lookup UX (`BookEditScreen`: "Search by title" field, "Search" button, status and result list), with a transient poster preview. Files: `main/ui/movieedit/{MovieEditScreen,MovieEditViewModel,MovieEditUiState,MovieEditTags}.kt` (confirm names at apply), an image loading approach decided at apply (see 8.2.1), tests under `test/ui/movieedit/`. Specs: ME Movie Metadata Lookup, Movie Entry Accessibility and Tags. S6: English copy, TalkBack labels, stable tags.

### 8.1 View model

- [ ] 8.1.1 RED: view model tests (fake use case): initial state Idle; `onSearchQueryChanged` / `onSearchRequested` -> Loading then Results or Unavailable; empty results -> Results(empty); signed-out or failure -> Unavailable and the manual fields are untouched; a query shorter than 2 or longer than 200 after trim does not call the use case; choosing a result prefills only the fields the result has (title, year as text, director) and keeps the other fields; the user can then edit any field and save a valid movie (the existing validation still applies: "Title is required.", year bounds); the poster URL is held only in UI state, never written to the saved movie; the lookup state is absent on the edit (not add) screen; a stale response of an older query does not overwrite a newer one. Spec: ME Movie Metadata Lookup (Search prefills, Partial result, No matches, Query bounds).
- [ ] 8.1.2 GREEN: implement the state and handlers by mirroring `BookEditViewModel`'s search. PRESERVE: the existing movie edit tests pass unchanged (add, edit, validation, date, rating).

### 8.2 Screen

- [ ] 8.2.1 Decide and record at apply how the poster is shown without a new dependency where possible: preferred is a small `AsyncImage`-style composable that already exists for book covers in `BookEditScreen` (it shows `"${state.title} cover"`); reuse it for the poster (`"<title> poster"`) and enforce the `https://image.tmdb.org/` prefix before loading. A new image library is NOT added without asking the parent.
- [ ] 8.2.2 RED: Compose/robolectric or JVM tests as the repo does for `BookEditScreen`: add screen shows `movie_edit_search_field`, `movie_edit_search_button`; Loading shows "Searching…"; unavailable shows "Search unavailable. You can still enter the details manually."; empty shows "No matches. You can still enter the details manually."; two results expose `movie_edit_search_result_0` and `_1` with title and year; the selected poster exposes `movie_edit_poster` with content description "<title> poster"; a non-allowlisted poster URL shows no image; the edit screen shows none of the lookup controls.
- [ ] 8.2.3 GREEN: implement the UI (copy exactly as in the spec) and add the five tags to `MovieEditTags` (`movie_edit_search_field`, `movie_edit_search_button`, `movie_edit_search_status`, `movie_edit_search_result_<index>`, `movie_edit_poster`). TRIANGULATE: field and button have accessible names "Search by title" and "Search"; results announce title and year.
- [ ] 8.2.4 `./gradlew :app:testDebugUnitTest spotlessCheck detekt`; `bash scripts/test-release-no-test-tags.sh` (new tags exist only outside release as before). Record results.
- [ ] 8.2.5 Commit as work units: (1) `feat(movies): search state and prefill in the movie edit view model`, (2) `feat(movies): add title lookup to the add movie screen`. Rollback boundary: (2) reverts alone to the manual form.

## Slice 9 (PR9): APK key check (~350 authored lines) [depends on 6, 8]

### 9.1 APK key scan (`scripts/test-release-no-provider-key.sh`)

- [ ] 9.1.1 RED: write the fixture-driven self-test mode of the script first (modelled on `scripts/test-release-no-test-tags.sh`): fixtures are small zip files built in a temp directory (key marker assembled at runtime so no literal `AIza...` is committed): clean zip passes; zip with a synthetic `AIza` + 35 chars key in an entry fails (Key in the APK fails); zip whose only match is the `current_key` of a given `google-services.json` passes (Firebase client key is not flagged); zip containing `GOOGLE_BOOKS_API_KEY` or `googleapis.com/books` fails (Key name or endpoint in the APK fails); positive control: the planted-key copy is flagged and the check aborts if the control is NOT flagged (Positive control proves the scan can match); non-vacuity: a zip without `classes.dex` fails. Run it and see it fail (script missing).
- [ ] 9.1.2 GREEN: implement the script: `./gradlew :app:assembleRelease`, `unzip` the APK to a temp directory, `grep -a` every entry for `AIza[0-9A-Za-z_-]{35}` excluding only the `current_key` of the `google-services.json` in use, check absence of `GOOGLE_BOOKS_API_KEY` and `googleapis.com/books`, assert `classes.dex` exists, then run the positive control on a copy with a runtime-assembled synthetic key. Fixed commands, no composed arguments (Threat Matrix N/A). TRIANGULATE: the committed placeholder `placeholder-not-a-real-api-key` is not flagged; a real local config's `current_key` is excluded; a second `AIza` key in the same APK is flagged.
- [ ] 9.1.3 RED then GREEN: extend `scripts/test-functions-ci-config.sh` rules (pass and fail fixture each): `apk-key-check` exists, has no `needs`, `permissions` is exactly `contents: read`, no `secrets.*`, runs on `ubuntu-24.04`, `ci-gate.needs` lists exactly `unit-tests`, `secret-scan`, `rules-tests`, `functions-tests` and `apk-key-check`. Then add job `apk-key-check` to `ci.yml` (ubuntu-24.04, JDK 17, `setup-gradle`, runs the script, no path filters), and add it to `ci-gate.needs` and its evaluation. Spec: CI APK Provider Key Check Job (Clean APK passes, Key in the APK fails, Firebase client key is not flagged, Key name or endpoint in the APK fails, Positive control proves the scan can match, Read-only and secret-free); CI Gate Composition Contract Check (New job missing from ci-gate, New job references a secret); CI Single Required Check (APK key check failure, Everything green, Needs are exactly the gating jobs, Report outage unchanged); CI Out of Scope Boundaries (Only expected jobs, No forbidden tooling). Run `actionlint` and the existing `bash scripts/test-rules-ci-config.sh`, `bash scripts/test-e2e-ci-config.sh` to confirm no regression.

- [ ] 9.1.4 Extend 9.1.1 and 9.1.2 for TMDB (RED first, same fixtures style): a zip containing `TMDB_READ_ACCESS_TOKEN`, `api.themoviedb.org`, or a runtime-assembled JWT-shaped token (`eyJ` + 20 token characters + `.` + 20 characters) fails; a zip whose only TMDB reference is `image.tmdb.org` passes; the positive control also plants a TMDB marker and the check aborts if it is not flagged. Run the script on the real release build after slice 8: expected pass (the app only knows the callable name `searchMovieMetadata`). Spec: CI APK Provider Key Check Job (TMDB credential or API host in the APK fails, TMDB image host is not flagged).
- [ ] 9.1.5 Commit as work units: (1) `ci: fail the release build when it contains a provider API key or TMDB credential` (script, job, config rules). Rollback boundary: reverts alone. After merge, **[USER]** confirms `ci-gate` is still the only required check for `dev` and that `apk-key-check` and `functions-tests` are green on the merge commit (no ruleset change; the job name is unchanged).

## Slice 10 (PR10): e2e for the movie lookup, final touches (~250 authored lines) [depends on 8]

Start: e2e has no movie lookup coverage. End: the e2e build uses a fake lookup source, the tags are mirrored, and a spec proves prefill, unavailable and manual entry. Files: `E2eApp.kt` (fake `MovieMetadataSource`), `e2e/src/pages/tags.ts`, the movie edit page object and a spec under `e2e/` (confirm paths at apply). Specs: ME Movie Entry Accessibility and Tags (Tags mirrored in e2e, Result and status tagged), e2e-testing tag mirroring convention. This slice does not make `e2e-tests` gating.

- [ ] 10.1 RED: add the e2e spec against the page object: on the add movie screen type "alien", tap search, `movie_edit_search_result_0` appears, choose it, title/year/director are prefilled and still editable, save and the movie appears in the list; a second spec forces the fake to fail and expects `movie_edit_search_status` to read "Search unavailable. You can still enter the details manually." and manual save to work. Run `bash scripts/test-e2e-ci-config.sh` first to check the mirrored tags check (it should fail if `tags.ts` lacks the new tags).
- [ ] 10.2 GREEN: add the tags to `e2e/src/pages/tags.ts` (same values as `MovieEditTags`), the fake in `E2eApp` (deterministic results, never the network) and the page-object methods. `e2e-tests` runs on a device or emulator: if it cannot run locally, state the exact command not run and why (do not claim it passed).
- [ ] 10.3 TRIANGULATE: `bash scripts/test-e2e-ci-config.sh`, `bash scripts/test-release-no-e2e-wiring.sh`, `./gradlew :app:testDebugUnitTest`. Commit: `test(e2e): cover the movie title lookup`. Rollback boundary: reverts alone.

## [USER] setup list (ordered; the apply phase does NOT do these; each step names the slice it must precede)

Do them in this order. "Before" means the step must be done before that slice can be deployed or manually verified; code slices can merge earlier. Never paste a secret value into chat, issues or the repo.

1. **Upgrade the Firebase project to Blaze with a card** (Firebase console > Usage and billing). Must precede steps 2 to 12 and the first deploy (slices 3, 4, 5 deployed). Answer open question 1 first if you want a different budget.
2. **Create the Cloud Billing budget** (Google Cloud console > Billing > Budgets and alerts): amount per the answer to open question 1 (default US$1 per month), scope: this project only, notifications: connect to a new Pub/Sub topic named `billing-budget-alerts` (or approve a `gcloud billing budgets create` and `gcloud pubsub topics create` script the parent proposes, which you run yourself). Before slice 4 is deployed (step 9). Record the amount in the PR.
3. **Create the kill-switch service account and grant billing permissions**: service account `billing-killswitch@<project>`; roles: Project Billing Manager on the project and Billing Account Administrator on the billing account (Billing > Account management > add principal). Needs a user who administers the billing account. These roles let the function unlink the project; they are powerful, which is why the function is unarmed by default (steps 11 and 12). Before slice 4 is deployed (step 9). Whether narrower roles work is unverified (design D12); keep the documented ones if in doubt.
4. **Create the TMDB account and get the API read-access token** (themoviedb.org > Settings > API; the "API Read Access Token", not the v3 key). Read the terms and attribution rules. Before step 6.
5. **Create the Google Books API key restricted to the Books API** (only if open question 2 keeps Google Books; Google Cloud console > APIs and services > Credentials; API restriction only, note any IP decision). Before step 6.
6. **Set the secrets**: `firebase functions:secrets:set TMDB_READ_ACCESS_TOKEN` and `firebase functions:secrets:set GOOGLE_BOOKS_SERVER_API_KEY` (prompted, value never on the command line), for the `dev` project. Before the first deploy (step 9).
7. **Confirm region availability**: 2nd gen callables and the kill switch in `europe-southwest1`; the 1st-gen Auth `onDelete` trigger in `europe-southwest1` (design D6). If the trigger is unavailable, deploy it in the nearest 1st-gen region; if the 2nd-gen region is unavailable, stop and re-plan with the parent (answer to open question 6). Before step 9.
8. **Register App Check**: Firebase console > App Check > register the Android app with the Play Integrity provider (release) and add the debug provider token for debug builds (run the debug app once, copy the token from logcat, add it under Manage debug tokens). The callables already enforce App Check in code (D15). Before the manual verification (step 13) and before slice 6 and 8 are tested on a device.
9. **First deploy**: `firebase deploy --only functions,firestore:rules,firestore:indexes --project <dev>` after slices 3, 4 and 5 are merged (the kill switch deploys unarmed). Before steps 10 to 13.
10. **Verify the TTL policy** (Firestore console > TTL: `metadataRateLimits.expiresAt`); if `fieldOverrides` did not apply it, run `gcloud firestore fields ttls update expiresAt --collection-group=metadataRateLimits --enable-ttl`. Closes the design open question. Before step 13.
11. **Dry-run the kill switch**: publish a test message to `billing-budget-alerts` (an under-budget one, then an over-budget one) and read the function logs: expect "ignore" and then "would disable billing"; no billing change. Before step 12.
12. **Arm the kill switch**: set `KILLSWITCH_ARMED=true` for the function's params (`.env.<project>` as the repo runbook says) and redeploy only that function (`firebase deploy --only functions:disableBillingOnBudget`). From here, going over the budget really disables billing; recovery is in the runbook (re-link billing, raise the budget or wait for the next month, redeploy, re-set secrets).
13. **Manual verification in dev** (devices/emulator): (a) book search signed in finds a title Open Library does not (slice 6); (b) signed out: Open Library only, no callable call in the Functions logs; (c) airplane mode: no crash, manual entry works; (d) exceed the limit (lower the constant temporarily or call 61 times) and confirm `resource-exhausted` degrades to empty for books and movies; (e) add movie: search a title, results show posters from `image.tmdb.org`, choosing one prefills title, year and director; (f) Cloud Logging shows no key, token or URL with credentials; (g) delete a test account and confirm `metadataRateLimits/{uid}` disappears. After slices 6 to 8 and steps 8 to 10.

After step 13 passes, record it in a comment on #29; archive and promotion follow the flow in `odd/tasks/metadata-proxy-blaze.md`. The Google Books key of earlier APKs: none was ever provisioned (apply-progress "Paused"), so there is nothing to rotate; revisit only if that changes.


## Traceability: requirement and scenario to tasks

| Spec | Requirement | Scenarios | Tasks |
|---|---|---|---|
| MP | Authenticated Callable Contract | Signed-in user is served; Unauthenticated request rejected; Callable name and region | 1.4.1, 1.5.1 |
| MP | App Check Enforcement | Missing App Check token; Invalid App Check token; Enforcement not skippable | 1.5.1 (option asserted), 1.2.1 (flag rejected), 1.4.1, [USER] 13 |
| MP | Per-User Rate Limit | Within the limit; Over the limit; Limits are named constants; State stored per user; Users are independent | 1.1.2, 1.4.1, 2.1.1, 2.2.1, 2.2.2 |
| MP | Input Validation | Query is trimmed; Empty or too-short query; Too-long query; Non-string query; Client-supplied URL rejected | 1.2.1, 1.2.2, 1.3.1, 1.4.1 |
| MP | Provider Allowlist | Only the Volumes endpoint is called; Special characters in the query | 1.3.1, 1.3.2 (book); TMDB allowlist is its own row below |
| MP | Secret Handling | Key absent from responses; Key absent from logs; Key missing at runtime; Credentials bound per callable | 1.4.1, 1.4.2, 3.2.1, 3.3.1, [USER] 6, [USER] 13 |
| MP | Response Mapping | Provider items mapped; Optional fields missing; Item without title omitted; Zero items | 1.3.3, 1.3.4 |
| MP | Controlled Error Codes | Provider non-success status; Provider timeout or network error; Unparseable provider payload; Unexpected failure; Closed code set | 1.4.1, 1.4.2 |
| BML | Search Open Library First | Open Library returns matches; Open Library works while signed out | 6.1.1, 6.2.1, [USER] 13 |
| BML | Fallback to Google Books | Open Library empty, Google Books has match; Open Library fails, fallback used; Signed out skips the fallback; No provider key in the app | 6.1.1, 6.2.2, 6.3.1, 6.3.2, 9.1.1, 9.1.2 |
| BML | Graceful Degradation | No results from either source; Network failure during lookup; Callable failure degrades to empty; App Check rejection degrades to empty; Offline fallback | 6.1.1, [USER] 13 |
| CI | Functions Test Job | Runs on every trigger; Read-only and secret-free; Broken callable blocks the gate | 1.6.1, 1.6.2, 2.5.2 |
| CI | APK Provider Key Check Job | Clean APK passes; Key in the APK fails; Firebase client key is not flagged; Key name or endpoint in the APK fails; TMDB credential or API host in the APK fails; TMDB image host is not flagged; Positive control proves the scan can match; Read-only and secret-free | 9.1.1, 9.1.2, 9.1.3 |
| CI | Gate Composition Contract Check | Compliant workflow passes; New job missing from ci-gate; New job references a secret; Runs through lefthook; Self-test covers both outcomes | 1.6.1, 1.6.3, 2.5.2, 9.1.3 |
| CI | Single Required Check (ci-gate) | Everything green; Test failure; Secret scan failure; Rules tests failure; Functions tests failure; APK key check failure; Report outage; Needs are exactly the gating jobs | 1.6.2, 9.1.3 (gate semantics exercised by the config script fixtures; Test failure, Secret scan failure, Rules tests failure and Report outage are unchanged existing behavior, re-checked by `bash scripts/test-rules-ci-config.sh` and `actionlint`) |
| CI | Out of Scope Boundaries | Only expected jobs; No forbidden tooling | 9.1.3 (job list rule), 1.7.1 |
| CI | Dependabot Configuration | Config valid and scoped; Root Gradle covered; npm e2e covered; npm functions covered; Security features enabled; Retargeting documented | 1.6.4, 5.2.4; Security features enabled is an existing repository setting verified by the **[USER]** in 9.1.5 |
| CI | Secret Inventory Document | Row fields complete; Planned rows marked; Runbook and cadence present; Server key row present; Client key row states retirement; Old wording removed; Server key runbook; TMDB token row present; Spending cap runbook; Checker and fixtures stay in sync | 5.2.1, 5.2.2, 5.2.3, 5.3.1 (TMDB token row present, Spending cap runbook) |
| MP | Movie Search Callable | Signed-in user is served; Unauthenticated request rejected; Missing App Check token; Token missing at runtime; Token never in a URL | 3.2.1, 3.2.2, 3.3.1, 3.3.2, [USER] 8, 13 |
| MP | TMDB Provider Allowlist | Only the two TMDB endpoints are called; Special characters in the query; Hostile id from the provider | 3.1.1, 3.1.2 |
| MP | TMDB Response Mapping | Results mapped; Optional fields missing; Credits failure tolerated; Hostile poster path; Cap and zero results; Provider failure | 3.1.3, 3.1.4, 3.2.1 |
| MP | Shared Per-User Rate Limit | Allowance is shared; Rejected requests cost nothing | 3.2.1, 3.3.2, [USER] 13 |
| SC | Budget Kill Switch | Budget exceeded disables billing; Under budget does nothing; Cost equal to budget does nothing; Malformed message ignored; Project is not taken from the message; Already disabled; Billing API failure is surfaced | 4.1.1, 4.1.2, 4.2.1, 4.2.2, [USER] 2, 3, 11 |
| SC | Kill Switch Is Armed Explicitly | Unarmed logs only; Armed acts | 4.2.1, 4.3.1, 4.3.2, [USER] 11, 12 |
| SC | Spending Cap Runbook | Runbook covers the cap | 5.3.1 |
| ME | Movie Metadata Lookup | Search prefills the form; Partial result prefills only what exists; Signed out; Callable failure degrades; No matches; Poster from another host ignored; Query bounds; No key in the app | 7.1.1, 7.1.2, 8.1.1, 8.2.2, 8.2.3, 9.1.4, [USER] 13 |
| ME | (REMOVED) No Metadata Lookup | n/a: replaced by Movie Metadata Lookup | 8.2.3 |
| ME | Movie Entry Accessibility and Tags | Labels announced; Edit screen tagged; Result and status tagged; Tags mirrored in e2e | 8.2.2, 8.2.3, 10.1, 10.2 |
| FSR | Metadata Rate Limit Records Are Server-Only | Owner cannot read; Owner cannot write; Other user denied; Unauthenticated denied; Listing the collection denied | 2.4.1, 2.4.2 |
| FSR | Emulator Rules Tests | Suite passes; Weakened rule fails; Deny-only requirement covered by deny cases; Relaxed rate-limit rule fails | 2.4.1, 2.4.2 |
| AD | Data and Account Removed | Full deletion; Return to sign-in (unchanged existing behavior, not touched by this change); Rate-limit record removed; No record to remove; Backstop expiry | 2.3.1, 2.3.2, 2.5.1, [USER] 6-10, [USER] 13 |

## Task counts

| Slice | Tasks | Of which [USER] |
|---|---|---|
| 1 (PR1a, 1b) merged | 17 | 0 |
| 2 (PR2) merged | 13 apply tasks (+ 5 superseded [USER] 2.7.x) | superseded |
| 3 | 11 | 0 |
| 4 | 10 | 0 |
| 5 | 9 | 0 |
| 6 | 9 (old 3.x; 3.5 moved) | 0 |
| 7 | 7 | 0 |
| 8 | 7 | 0 |
| 9 | 8 (incl. the post-merge confirmation) | 1 (in 9.1.5) |
| 10 | 3 | 0 |
| [USER] setup list | 13 ordered steps | 13 |
