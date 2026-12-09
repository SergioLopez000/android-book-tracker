# Tasks: metadata-proxy

> **Status (2026-12-09): paused after Slice 2.** Slices 1 and 2 are merged into `dev` but NOT deployed; 2.7.x and Slice 3+ are on hold. Reason and measurements: see "Paused" in `apply-progress.md`.

Strict TDD is active: in every behavior unit the failing test (RED) comes first, then the minimal implementation (GREEN), then triangulation and refactor. Functions tests use `node --test` with injected fakes (`fetchFn`, `getApiKey`, `limiter`, `now`, `db`); integration tests run under `firebase emulators:exec --only firestore`. Android tests are pure JVM with fakes of `MetadataCallable` and `AuthGateway` (`./gradlew :app:testDebugUnitTest`). Tasks flagged **[USER]** are manual steps (Google Cloud and Firebase console, secrets, deploy, device checks) that the apply phase does not perform. Package root: `app/src/main/java/com/librosleidos/` (main) and `app/src/test/java/com/librosleidos/` (tests), abbreviated `main/` and `test/`.

Commit rule for every unit: `lefthook` pre-commit and commit-msg hooks MUST run, `--no-verify` is forbidden, conventional commits only, no AI attribution or Co-Authored-By. Issue-first: every slice PR links issue #29. Work-unit commits: each unit below is one reviewable commit inside its slice PR, with its tests and docs in the same commit.

Spec refs (capability abbreviations): `MP` metadata-proxy, `BML` book-metadata-lookup, `CI` ci-pipeline, `FSR` firestore-security-rules, `AD` account-deletion. Design refs: `D1`..`D11` are the decisions in `design.md`. Requirements are cited by name with the scenarios they cover.

## Review Workload Forecast

| Slice (PR) | Content | Est. changed lines (excl. lockfile) |
|---|---|---|
| 1a | Functions package, pure handler, unit tests, `firebase.json`, `.gitignore` | ~665 (measured) |
| 1b | `functions-tests` job (no IT), config test, lefthook, Dependabot | ~295 (measured) |
| 2 | Limiter, deletion trigger, ITs, rules deny and test, TTL. Deployable | ~450 |
| 3 | Android adapter with signed-out guard, seam, DI, key plumbing removal | ~450 |
| 4 | `apk-key-check` job and script, secrets doc, checker and fixtures, runbook | ~450 |
| **Total** | | **~2310** |

`functions/package-lock.json` is generated and EXCLUDED from the 800-line budget (user decision, 2026-12-09). Pure deletions in PR3 (`GoogleBooksMetadataSource.kt` and its test) are small and are reported separately.

| Field | Value |
|---|---|
| Chained PRs recommended | Yes: 4 slice PRs (1 -> 2 -> 3 -> 4) |
| 400-line budget risk | High: PR1 (~600), PR2, PR3 and PR4 (~450 each) are over 400 |
| 800-line budget risk | Low-Medium: no slice is estimated over 800; PR1 (~600) is the closest. If it crosses 800 at apply, split `functions-tests` CI job plus config script plus lefthook plus Dependabot into a separate PR (1b) instead of requesting `size:exception` |
| Decision needed before apply | Yes: `chain_strategy` is NOT chosen. Proposal: Stacked PRs to `dev` (see below). The orchestrator must confirm it with the user |
| Delivery strategy | auto-chain (session value, overrides `ask-on-risk` in `openspec/config.yaml`); one PR per slice; `review_budget_lines = 800` |

### Chain strategy proposal (decision for the orchestrator)

| Option | Base of each PR | Tradeoff |
|---|---|---|
| A (proposed). Stacked, sequential to `dev` | PR1 targets `dev`. PR2..PR4 are opened against the parent branch and retargeted to `dev` after the parent squash-merges | Each slice is independently landable and green (design Migration: PR3 is safe before deploy). Needs a retarget and rebase after each squash merge |
| B. Sequential to `dev` | Every PR opens only after the previous one merged | No retargeting, always-green `dev`, but no parallel review |
| C. Feature branch chain with tracker | Draft tracker PR; PR1 targets the tracker branch, later PRs target the previous branch | Intermediate states never reach `dev`; final integration PR cannot be reviewed as a whole. Not needed: no slice leaves `dev` broken |

Recommendation: A. Do not mix strategies after the choice. Every child PR carries Chain Context with a dependency diagram marking the current PR with the pin marker.

### Slice order and dependencies

- Strict chain: 1a -> 1b -> 2 -> 3 -> 4 (slice 1 split at apply, 2026-12-09: it measured ~958 lines excluding the lockfile, over the 800 budget; maintainer approved the split and reset the attempt objective). Single writer per slice. Inside every slice: RED, GREEN, TRIANGULATE/REFACTOR, then the commit task.
- PR1 is NOT deployable (its `index.js` wires the handler with a limiter seam only; the Firestore limiter lands in PR2). Deploy only after PR2 (tasks 2.7.1 to 2.7.5).
- PR3 is safe before deploy: with no deployed callable every failure degrades to an empty list (BML Graceful Degradation).
- PR4 follows PR3 because the APK check needs the `GOOGLE_BOOKS_API_KEY` BuildConfig field gone (D8, D10).
- First deploy ([USER] 2.7.5) needs the Blaze plan, the secret and the region check (2.7.1 to 2.7.4), and gates the manual verification in dev ([USER] 3.5.x). Bottlenecks: PR1 (gates everything), [USER] 2.7.4 (region availability may force the D6 fallback).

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

### 2.7 [USER] manual steps for deploy (apply does NOT perform these; order matters)

- [ ] 2.7.1 **[USER]** Upgrade the Firebase project to the Blaze plan and create a Cloud Billing budget alert (required for Functions and Secret Manager). Record the budget amount in the PR. Spec: D5 (cost bound); runbook content in 4.x.
- [ ] 2.7.2 **[USER]** In Google Cloud console create the Books API key restricted to the "Books API" only (API restriction; no application restriction is possible for a server-held key: note any IP restriction decision). Do not paste the value anywhere. Spec: MP Secret Handling; CI Secret Inventory Document (Server key row present).
- [ ] 2.7.3 **[USER]** Run `firebase functions:secrets:set GOOGLE_BOOKS_SERVER_API_KEY` (prompted, value never on the command line) for the `dev` project. Spec: MP Secret Handling; MP Controlled Error Codes (Key missing at runtime if skipped: verify by calling before and after).
- [ ] 2.7.4 **[USER]** Confirm region availability before the first deploy: (a) 2nd gen `searchBookMetadata` in `europe-southwest1`; (b) the 1st-gen Auth `onDelete` trigger in `europe-southwest1` (design D6 unverified). If (b) is unavailable, deploy only that trigger in the nearest 1st-gen region and record the region in the PR and in the runbook; open a one-line follow-up edit to the `region(...)` of the trigger (cross-region is acceptable because it only deletes one Firestore doc). If (a) is unavailable, stop and re-plan (the spec fixes the callable region). Spec: MP Authenticated Callable Contract (Callable name and region); AD Data and Account Removed.
- [ ] 2.7.5 **[USER]** First deploy: `firebase deploy --only functions,firestore:rules,firestore:indexes --project <dev>`. Then verify the TTL policy: if `fieldOverrides` did not apply it (check the Firestore console, TTL tab, `metadataRateLimits.expiresAt`), create it by hand with `gcloud firestore fields ttls update expiresAt --collection-group=metadataRateLimits --enable-ttl`. This closes the open question in design. Spec: AD Data and Account Removed (Backstop expiry).

---

## Slice 3 (PR3): Android client (~450 reviewed lines) [depends on 2 merged; safe before deploy]

Start: `GoogleBooksMetadataSource` calls Google Books directly with a client key from `local.properties` and `BuildConfig`. End: `CallableMetadataSource` is the `ChainedMetadataSource` fallback; signed-out skips the call; the client key plumbing and `GoogleBooksMetadataSource` are gone. Files: `gradle/libs.versions.toml`, `app/build.gradle.kts`, `main/data/remote/CallableMetadataSource.kt`, `main/data/firebase/FirebaseMetadataCallable.kt`, `main/di/{CloudServices,AppContainer}.kt`, `main/LibrosLeidosApp.kt`, `E2eApp.kt`, `SmokeTestApp.kt`, `test/data/remote/CallableMetadataSourceTest.kt`, `test/di/AppContainerTest.kt` (only if its `cloudServices()` assertions change), deleted `GoogleBooksMetadataSource.kt` and its test. Locate exact paths with `codegraph_explore` at apply.

### 3.1 Seam and adapter (`test/data/remote/CallableMetadataSourceTest.kt`)

- [ ] 3.1.1 RED: tests with a fake `MetadataCallable` (`suspend fun call(query: String): Any?`) and `FakeAuthGateway`:
  - signed in, callable returns `{items: [{title, author, coverUrl}]}` -> `Result.success(listOf(BookMetadata(...)))` (BML Fallback to Google Books: Open Library empty, Google Books has match; Open Library fails, fallback used);
  - `authState` is `SignedOut` -> `Result.success(emptyList())` and the fake records ZERO calls (Signed out skips the fallback); also the Open Library path never touches the callable and works while signed out (BML Search Open Library First: Open Library works while signed out, Open Library returns matches: Google Books is not queried; asserted in the existing `ChainedMetadataSource` tests, add the signed-out case there if absent);
  - missing `author` maps to `""`, missing `coverUrl` maps to `null`, non-https `coverUrl` is dropped (client re-checks https), item without title skipped, wrong shapes (not a map, `items` not a list, items of wrong type) -> `Result.success(emptyList())` or `Result.failure` consistently;
  - the fake callable throws each controlled error (`unauthenticated`, `invalid-argument`, `resource-exhausted`, `unavailable`, `internal`), an App Check rejection (`unauthenticated`), a timeout (`TimeoutCancellationException` or the SDK deadline code) and an offline `IOException` -> each yields `Result.failure` (never an uncaught throw) and a `SearchBookMetadataUseCase` test shows the failure becomes an empty list with manual entry still usable (BML Graceful Degradation: Callable failure degrades to empty, App Check rejection degrades to empty, Offline fallback, No results from either source, Network failure during lookup);
  - `CancellationException` is rethrown, not swallowed.
- [ ] 3.1.2 GREEN: create `CallableMetadataSource(callable: MetadataCallable, auth: AuthGateway)` reading `auth.authState.first()`; define the plain `interface MetadataCallable` next to it (like `ReauthRemote`). TRIANGULATE and REFACTOR: single error-mapping function; extract the response parser to a pure internal function.
- [ ] 3.1.3 Create `FirebaseMetadataCallable` (`FirebaseFunctions.getInstance(app, "europe-southwest1")`, `getHttpsCallable("searchBookMetadata")`, `.call(mapOf("query" to query)).await().data`). Not unit tested (SDK boundary, same exemption as the other `Firebase*Remote` classes); covered by [USER] 3.5.2. Add `firebase-functions` to `gradle/libs.versions.toml` and `app/build.gradle.kts` via the existing BoM 35.2.0 (no explicit version; D7).

### 3.2 DI and entry points

- [ ] 3.2.1 RED: update `test/di/AppContainerTest.kt` only if the `cloudServices()` assertions change: add an assertion that `CloudServices.metadataFallback` is a `BookMetadataSource` and that the container's chain has Open Library as primary and the callable source as fallback. Confirm the test fails to compile or fails before 3.2.2. Spec: BML Search Open Library First; BML Fallback to Google Books.
- [ ] 3.2.2 GREEN: add required `CloudServices.metadataFallback: BookMetadataSource` built from `CloudServices.auth`; use it in `AppContainer` as the `ChainedMetadataSource` fallback; update `LibrosLeidosApp.kt`, `E2eApp.kt` and `SmokeTestApp.kt` (e2e and smoke use a fake that never reaches the network; the e2e build must keep working: `scripts/test-e2e-ci-config.sh` and `scripts/test-release-no-e2e-wiring.sh` stay green). Spec: BML Fallback to Google Books.

### 3.3 Remove the client key plumbing and the direct source

- [ ] 3.3.1 RED: before deleting, add a static assertion (kept as a JVM test or as a check in 4.x script run locally) that no source references `GOOGLE_BOOKS_API_KEY`, `BuildConfig.GOOGLE_BOOKS_API_KEY` or `googleapis.com/books`; run `grep -rEn 'GOOGLE_BOOKS_API_KEY|googleapis.com/books' app/ gradle/ build.gradle.kts` and record the baseline hits as RED evidence. Spec: BML Fallback to Google Books (No provider key in the app).
- [ ] 3.3.2 GREEN (deletion unit): delete `GoogleBooksMetadataSource.kt` and its test (report as pure deletions); remove the `local.properties` key read and the `buildConfigField` for `GOOGLE_BOOKS_API_KEY` from `app/build.gradle.kts`; remove any `local.properties` documentation reference inside `app/`. Re-run the grep from 3.3.1: no hits outside `docs/secrets.md` (handled in 4.x) and `openspec/`.
- [ ] 3.3.3 TRIANGULATE: `./gradlew :app:testDebugUnitTest`, `./gradlew spotlessCheck detekt`, `./gradlew :app:assembleRelease` compiles, `bash scripts/test-release-no-test-tags.sh`, `bash scripts/test-release-no-e2e-wiring.sh`, `bash scripts/test-e2e-ci-config.sh`. Record exact results.

### 3.4 Commit

- [ ] 3.4.1 Commit as work units: (1) `feat(search): fall back to the metadata proxy callable when signed in` (adapter, seam, Firebase callable, DI, tests), (2) `refactor(search): remove the client-side Google Books key and source` (deletion, build config). Rollback boundary: revert (2) alone restores the direct source; (1) is independent of the deployed function (failure degrades to empty).

### 3.5 [USER] manual verification in dev (after deploy 2.7.5)

- [ ] 3.5.1 **[USER]** Register the App Check debug token for the dev debug build: run the app once, copy the debug token from logcat, add it in Firebase console > App Check > Apps > Manage debug tokens. Without it the debug build is rejected with `unauthenticated` and the fallback is empty. Spec: MP App Check Enforcement.
- [ ] 3.5.2 **[USER]** In dev on a device or emulator: (a) signed in, search a title Open Library does not find: Google Books results appear (MP Signed-in user is served; BML Open Library empty, Google Books has match); (b) signed out: Open Library results are shown, no callable call in Cloud Functions logs, no error (BML Signed out skips the fallback, Open Library works while signed out); (c) airplane mode: no crash, manual entry usable (BML Offline fallback); (d) hit the limit (temporarily lower the constant or call 61 times via a script) and confirm `resource-exhausted` degrades to empty (MP Over the limit; BML Callable failure degrades to empty); (e) check Cloud Logging shows no key or URL (MP Key absent from logs); (f) delete a test account and confirm `metadataRateLimits/{uid}` disappears (AD Rate-limit record removed; if the trigger is deployed to a fallback region per 2.7.4, confirm there).

---

## Slice 4 (PR4): APK key check, secrets doc and runbook (~450 reviewed lines) [depends on 3]

Start: `docs/secrets.md` describes the client key as "not provisioned" and "superseded"; no APK key scan. End: `apk-key-check` job gates `ci-gate`; the secrets doc, checker and fixtures state the new contract. Files: `scripts/test-release-no-provider-key.sh`, `scripts/test-functions-ci-config.sh`, `.github/workflows/ci.yml`, `lefthook.yml` (only if the config script glob needs it), `docs/secrets.md`, `scripts/{check,test}-secrets-contract.sh`, `README.md` (only if the Dependabot or setup text references the client key; confirm at apply).

### 4.1 APK key scan (`scripts/test-release-no-provider-key.sh`)

- [ ] 4.1.1 RED: write the fixture-driven self-test mode of the script first (modelled on `scripts/test-release-no-test-tags.sh`): fixtures are small zip files built in a temp directory (key marker assembled at runtime so no literal `AIza...` is committed): clean zip passes; zip with a synthetic `AIza` + 35 chars key in an entry fails (Key in the APK fails); zip whose only match is the `current_key` of a given `google-services.json` passes (Firebase client key is not flagged); zip containing `GOOGLE_BOOKS_API_KEY` or `googleapis.com/books` fails (Key name or endpoint in the APK fails); positive control: the planted-key copy is flagged and the check aborts if the control is NOT flagged (Positive control proves the scan can match); non-vacuity: a zip without `classes.dex` fails. Run it and see it fail (script missing).
- [ ] 4.1.2 GREEN: implement the script: `./gradlew :app:assembleRelease`, `unzip` the APK to a temp directory, `grep -a` every entry for `AIza[0-9A-Za-z_-]{35}` excluding only the `current_key` of the `google-services.json` in use, check absence of `GOOGLE_BOOKS_API_KEY` and `googleapis.com/books`, assert `classes.dex` exists, then run the positive control on a copy with a runtime-assembled synthetic key. Fixed commands, no composed arguments (Threat Matrix N/A). TRIANGULATE: the committed placeholder `placeholder-not-a-real-api-key` is not flagged; a real local config's `current_key` is excluded; a second `AIza` key in the same APK is flagged.
- [ ] 4.1.3 RED then GREEN: extend `scripts/test-functions-ci-config.sh` rules (pass and fail fixture each): `apk-key-check` exists, has no `needs`, `permissions` is exactly `contents: read`, no `secrets.*`, runs on `ubuntu-24.04`, `ci-gate.needs` lists exactly `unit-tests`, `secret-scan`, `rules-tests`, `functions-tests` and `apk-key-check`. Then add job `apk-key-check` to `ci.yml` (ubuntu-24.04, JDK 17, `setup-gradle`, runs the script, no path filters), and add it to `ci-gate.needs` and its evaluation. Spec: CI APK Provider Key Check Job (Clean APK passes, Key in the APK fails, Firebase client key is not flagged, Key name or endpoint in the APK fails, Positive control proves the scan can match, Read-only and secret-free); CI Gate Composition Contract Check (New job missing from ci-gate, New job references a secret); CI Single Required Check (APK key check failure, Everything green, Needs are exactly the gating jobs, Report outage unchanged); CI Out of Scope Boundaries (Only expected jobs, No forbidden tooling). Run `actionlint` and the existing `bash scripts/test-rules-ci-config.sh`, `bash scripts/test-e2e-ci-config.sh` to confirm no regression.

### 4.2 Secrets document, checker and fixtures

- [ ] 4.2.1 RED: invert the checker tests first. In `scripts/test-secrets-contract.sh` (around the fixtures at 201-208): the fixture with the old "not provisioned" or "superseded" wording must now FAIL; a fixture without the `GOOGLE_BOOKS_SERVER_API_KEY` row (location `Secret Manager (defineSecret)`, consumer `searchBookMetadata`, status `planned: created by #29`) must fail; a fixture with the client row not marked `retired: client key and BuildConfig plumbing removed by #29` must fail; a fixture that retains the Android-app restriction warning instead of the server runbook checks must fail; the new compliant fixture must pass. Run it and see it fail against the current checker. Spec: CI Secret Inventory Document (Checker and fixtures stay in sync, Old wording removed, Client key row states retirement, Server key row present).
- [ ] 4.2.2 GREEN: update `scripts/check-secrets-contract.sh` (lines ~143-156): reject the old wording, require the retired status on the `GOOGLE_BOOKS_API_KEY` row and the server row status, replace the Android-app warning check with server-runbook checks (Blaze plus budget alert, Books API restriction, `functions:secrets:set`, rotation by new version then disable of the old version). Then edit `docs/secrets.md` per D10: replace the `GOOGLE_BOOKS_SERVER_API_KEY` row (line ~23) with Location `Secret Manager (defineSecret)`, Consumer `searchBookMetadata`, restricted to the Books API, status `planned: created by #29`, owner `SergioLopez000`; rewrite the whole `GOOGLE_BOOKS_API_KEY` row (line ~21) as Location `none (removed)`, Consumers `none`, Rotation `n/a`, status `retired: client key and BuildConfig plumbing removed by #29`, with no "not provisioned", "superseded" or current-credential wording; replace the client-key runbook section (lines ~74-85, names `GoogleBooksMetadataSource`) with the server-key runbook: Blaze plus budget alert; create the key restricted to the Books API; `firebase functions:secrets:set GOOGLE_BOOKS_SERVER_API_KEY` (prompted); deploy; TTL policy (and the `gcloud` command if `fieldOverrides` did not apply it); App Check debug token registration; region note (and the D6 fallback region if used); rotation = add a new secret version, redeploy, verify, then disable the old version (destroy only after verification). No secret values; host-agnostic. Spec: CI Secret Inventory Document (Row fields complete, Planned rows marked, Runbook and cadence present, Server key runbook).
- [ ] 4.2.3 TRIANGULATE: `bash scripts/test-secrets-contract.sh` and `bash scripts/check-secrets-contract.sh` both exit 0; `bash scripts/test-kover-summary.sh` unchanged; grep `docs/secrets.md` for `not provisioned`, `superseded` and `GoogleBooksMetadataSource`: no hits. Update the status wording of the server row to its post-creation value is NOT part of this change (the row stays `planned: created by #29`, per the spec).
- [ ] 4.2.4 Confirm `README.md` has no stale client-key or Dependabot text that contradicts the spec (CI Dependabot Configuration: Retargeting documented stays true; add the "/functions" Dependabot directory mention only if the README lists ecosystems). Spanish README text stays Spanish.

### 4.3 TRIANGULATE and commit

- [ ] 4.3.1 TRIANGULATE: run the APK script locally against `assembleRelease` with the committed placeholder config (expected pass plus positive control), `bash scripts/test-functions-ci-config.sh`, `bash scripts/test-secrets-contract.sh`, `bash scripts/check-secrets-contract.sh`, `actionlint`, `shellcheck scripts/*.sh`, `./gradlew :app:testDebugUnitTest spotlessCheck detekt`.
- [ ] 4.3.2 Commit as work units: (1) `ci: fail the release build when it contains a provider API key` (script, job, config rules), (2) `docs: document the server-held Google Books key and retire the client key` (secrets doc, checker, fixtures). Rollback boundary: (1) and (2) revert independently.
- [ ] 4.3.3 **[USER]** After merge, confirm `ci-gate` is still the only required status check for the `dev` ruleset (no ruleset change is needed because the job name is unchanged) and that `apk-key-check` and `functions-tests` appear green on the merge commit.

---

## Traceability: requirement and scenario to tasks

| Spec | Requirement | Scenarios | Tasks |
|---|---|---|---|
| MP | Authenticated Callable Contract | Signed-in user is served; Unauthenticated request rejected; Callable name and region | 1.4.1, 1.5.1 |
| MP | App Check Enforcement | Missing App Check token; Invalid App Check token; Enforcement not skippable | 1.5.1 (option asserted), 1.2.1 (flag rejected), 1.4.1, 3.5.1, 3.5.2 |
| MP | Per-User Rate Limit | Within the limit; Over the limit; Limits are named constants; State stored per user; Users are independent | 1.1.2, 1.4.1, 2.1.1, 2.2.1, 2.2.2 |
| MP | Input Validation | Query is trimmed; Empty or too-short query; Too-long query; Non-string query; Client-supplied URL rejected | 1.2.1, 1.2.2, 1.3.1, 1.4.1 |
| MP | Provider Allowlist | Only the Volumes endpoint is called; Special characters in the query | 1.3.1, 1.3.2 |
| MP | Secret Handling | Key absent from responses; Key absent from logs; Key missing at runtime | 1.4.1, 1.4.2, 2.7.3, 3.5.2 |
| MP | Response Mapping | Provider items mapped; Optional fields missing; Item without title omitted; Zero items | 1.3.3, 1.3.4 |
| MP | Controlled Error Codes | Provider non-success status; Provider timeout or network error; Unparseable provider payload; Unexpected failure; Closed code set | 1.4.1, 1.4.2 |
| BML | Search Open Library First | Open Library returns matches; Open Library works while signed out | 3.1.1, 3.2.1, 3.5.2 |
| BML | Fallback to Google Books | Open Library empty, Google Books has match; Open Library fails, fallback used; Signed out skips the fallback; No provider key in the app | 3.1.1, 3.2.2, 3.3.1, 3.3.2, 4.1.1, 4.1.2 |
| BML | Graceful Degradation | No results from either source; Network failure during lookup; Callable failure degrades to empty; App Check rejection degrades to empty; Offline fallback | 3.1.1, 3.5.2 |
| CI | Functions Test Job | Runs on every trigger; Read-only and secret-free; Broken callable blocks the gate | 1.6.1, 1.6.2, 2.5.2 |
| CI | APK Provider Key Check Job | Clean APK passes; Key in the APK fails; Firebase client key is not flagged; Key name or endpoint in the APK fails; Positive control proves the scan can match; Read-only and secret-free | 4.1.1, 4.1.2, 4.1.3 |
| CI | Gate Composition Contract Check | Compliant workflow passes; New job missing from ci-gate; New job references a secret; Runs through lefthook; Self-test covers both outcomes | 1.6.1, 1.6.3, 2.5.2, 4.1.3 |
| CI | Single Required Check (ci-gate) | Everything green; Test failure; Secret scan failure; Rules tests failure; Functions tests failure; APK key check failure; Report outage; Needs are exactly the gating jobs | 1.6.2, 4.1.3 (gate semantics exercised by the config script fixtures; Test failure, Secret scan failure, Rules tests failure and Report outage are unchanged existing behavior, re-checked by `bash scripts/test-rules-ci-config.sh` and `actionlint`) |
| CI | Out of Scope Boundaries | Only expected jobs; No forbidden tooling | 4.1.3 (job list rule), 1.7.1 |
| CI | Dependabot Configuration | Config valid and scoped; Root Gradle covered; npm e2e covered; npm functions covered; Security features enabled; Retargeting documented | 1.6.4, 4.2.4; Security features enabled is an existing repository setting verified by the **[USER]** in 4.3.3 |
| CI | Secret Inventory Document | Row fields complete; Planned rows marked; Runbook and cadence present; Server key row present; Client key row states retirement; Old wording removed; Server key runbook; Checker and fixtures stay in sync | 4.2.1, 4.2.2, 4.2.3 |
| FSR | Metadata Rate Limit Records Are Server-Only | Owner cannot read; Owner cannot write; Other user denied; Unauthenticated denied; Listing the collection denied | 2.4.1, 2.4.2 |
| FSR | Emulator Rules Tests | Suite passes; Weakened rule fails; Deny-only requirement covered by deny cases; Relaxed rate-limit rule fails | 2.4.1, 2.4.2 |
| AD | Data and Account Removed | Full deletion; Return to sign-in (unchanged existing behavior, not touched by this change); Rate-limit record removed; No record to remove; Backstop expiry | 2.3.1, 2.3.2, 2.5.1, 2.7.5, 3.5.2 |

## Task counts

| Slice | Tasks | Of which [USER] |
|---|---|---|
| 1 (PR1) | 18 | 0 |
| 2 (PR2) | 18 (13 apply tasks, 5 [USER]) | 5 |
| 3 (PR3) | 11 (9 apply tasks, 2 [USER]) | 2 |
| 4 (PR4) | 10 (9 apply tasks, 1 [USER]) | 1 |
| **Total** | **57** | **8** |
