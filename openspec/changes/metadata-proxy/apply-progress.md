# Apply progress: metadata-proxy

## Slice 1 (PR1): tasks 1.1.1 to 1.7.1 complete (17/17). 1.7.2 (commit) intentionally not done.

Mode: Strict TDD. Branch chore/29-metadata-proxy-functions-core. Nothing committed.

### TDD Cycle Evidence

| Task group | RED | GREEN | Triangulate / refactor |
|---|---|---|---|
| 1.1 Scaffold | n/a (structural: package.json, config.js, firebase.json, .gitignore); `npm ci --ignore-scripts` exit 0 | constants exercised by 1.2 to 1.4 tests | skipped: no logic |
| 1.2 validate | `Cannot find module '../../src/validate'` | 7/7 pass | bounds 2/200/201, tab/newline trim, non-object payloads, control chars |
| 1.3 books url and map | `Cannot find module '../../src/books'` | 17/17 total pass | hostile query set (& ? # / % unicode URL), 25 items capped, whitespace title, malformed items. Mutation check: string-concat URL builder makes the suite fail (44/45) |
| 1.4 handler | `Cannot find module '../../src/handler'` | 39/39 total pass | table-driven failures (10 cases), closed code set, key and query absent from logs |
| 1.5 options/index | `Cannot find module '../../src/options'` | 42/42 total pass (45 with url tests) | asserts `__endpoint` region, maxInstances, timeout, memory, secret |
| 1.6.1 config script | script run against real ci.yml: `FAIL: functions-tests job exists`, exit 1 | after ci.yml, lefthook, dependabot edits: exit 0 | 40+ fixtures, one violating fixture per rule |
| 1.6.4 dependabot | rules added first; failed with the entry missing | entry added, exit 0 | |

### Work Unit Evidence

| Evidence | Value |
|---|---|
| Focused test command | `cd functions && npm ci --ignore-scripts && npm test`: exit 0, 45 tests, 45 pass |
| Runtime harness | N/A: no emulator or deploy in this slice (limiter is a no-op seam, PR2) |
| Rollback boundary | remove `functions/`, `scripts/test-functions-ci-config.sh`, and the additions in ci.yml, lefthook.yml, dependabot.yml, firebase.json, .gitignore |

### Deviations
- `test` script uses the glob `node --test --test-concurrency=1 "tests/unit/*.test.js"` (as `firebase/` does) instead of the bare directory `tests/unit`, because directory arguments are not portable across Node versions.
- `createSearchHandler` takes an injectable `logger` (default firebase-functions logger) and no `now`: the handler has no time dependence (time belongs to the limiter in PR2).
- Limiter seam contract: `limiter.consume(uid) -> Promise<{ allowed: boolean }>`.
- Handler throws typed `ProxyError`; `index.js` converts to `HttpsError` with the same closed code.
- Added `src/errors.js` (closed code set, fixed messages), not listed in the task files.
- Review budget: about 958 changed lines excluding the lockfile (over 800). Suggested split per tasks.md forecast: PR1b = ci.yml + config script + lefthook + dependabot (~305 lines).

## Slice 1: merged

PR1 split into #163 (`feat(functions): …`, bec530d8) and #164 (`ci: …`, c4be9f09), both squash-merged into `dev` after #162 (plan, c8ffba95).

## Slice 2 (PR2): tasks 2.1.1 to 2.6.2 complete. 2.7.x are [USER] deploy steps, not done.

Mode: Strict TDD. Branch `feat/29-metadata-proxy-rate-limit`.

### TDD Cycle Evidence

| Task group | RED | GREEN | Triangulate / refactor |
|---|---|---|---|
| 2.1 decide | `Cannot find module '../../src/limiter'` | unit 56/56 (with 2.3) | boundary exactly at window end, clock skew inside window, malformed state as no state, injected limits |
| 2.2 limiter (emulator) | `Cannot find module '../../src/limiter'` | emulator 10/10 (with 2.3) | denied call does not write; 12 concurrent calls vs max 5 allow exactly 5; a non-transactional variant lets 12/12 through (mutation probe) |
| 2.3 deletion trigger | `Cannot find module '../../src/deletion'`; options keys assertion fails | unit + emulator green | missing record, idempotent rerun, other uid untouched; endpoint gcfv1, region europe-southwest1, `user.delete` |
| 2.4 rules | catch-all already denies the 10 deny cases; explicit-rule and relaxed-copy checks fail (meaningful RED) | new file 16/16, whole rules suite 143/143 (was 127) | weakened rule (owner allow) makes the suite fail; rule removed, extra owner get match, broad read: all fail |
| 2.5.1 TTL | n/a (config) | firebase-tools `validateSpec` ok; emulator starts with it | deploy dry-run not run (needs credentials): open question stays with [USER] 2.7.5 |
| 2.5.2 CI emulator step | config script on real ci.yml: `FAIL: functions-tests runs the emulator tests with the functions firebase-tools`, exit 1 | exit 0 | 4 fail fixtures (npx, `npm test`, other project, JDK 17) |

### Work Unit Evidence

| Evidence | Value |
|---|---|
| Focused commands | `cd functions && npm test` 56/56; `firebase emulators:exec --only firestore --project demo-libros "npm run test:emulator"` 10/10; `cd firebase && … "npm test"` 143/143; `test-functions-ci-config.sh`, `test-rules-ci-config.sh`, `test-e2e-ci-config.sh`, `actionlint`, `shellcheck scripts/*.sh`: exit 0 |
| Runtime note | firebase-tools 15.37.0 needs JDK 21; locally run with Homebrew `openjdk@21` on PATH (CI uses JDK 21) |
| Independent verify | gentle-ai-verify: S1–S6 pass, no blocking findings |
| Rollback boundary | each of the three commits reverts independently; reverting the limiter commit restores the no-op seam |

### Deviations
- `decide(state, now, limits)` returns `{ allowed, state }`; `expiresAt` is computed in ms and written as a Firestore `Timestamp` so TTL can act on it.
- Retention margin is the named constant `RATE_LIMIT_RETENTION_SECONDS = 86400` in `config.js`, read by `decide`.
- TTL override carries `indexes: []` (firebase-tools requires the key; it disables single-field indexing on `expiresAt`, as recommended for TTL fields).
- Emulator tests share `functions/tests/emulator/helpers.js`, which refuses to run without `FIRESTORE_EMULATOR_HOST`.

### Follow-ups (non-blocking, from verify)
- A burst of 40 concurrent calls for one uid on the emulator returns `ABORTED: Transaction lock timeout` for some calls (mapped to `internal`; the limit is never exceeded). 30 or fewer are fine. Production behaviour unverified.
- `decide` allows the first call when `maxCalls` is 0 (unreachable with the configured 60).
- `test-functions-ci-config.sh` matches text anywhere in the job, so a commented-out emulator line would still pass.

## Paused (2026-12-09)

Decision (user): keep Open Library as the only metadata source for now. Do not deploy the proxy; 2.7.x and Slice 3+ are on hold. The merged backend (`functions/`, rules, TTL override, CI) stays in `dev` undeployed and costs nothing.

Why: deploying Cloud Functions needs the Firebase Blaze (pay-as-you-go) plan, and the user wants a fully free setup. Free alternatives were researched (Cloudflare Workers Free proxy, Inventaire, Wikidata, Android-restricted key) and the fallback's value was measured with the app's exact Open Library request:

| Run | Open Library found | OL empty (fallback fires) | Inventaire found | Google Books (keyless) |
|---|---|---|---|---|
| 20 well-known Spanish-language titles | 18/20 (the 2 misses were the right book under its original/English title) | 0 | 19/20 | blocked (429) |
| 25 niche titles (small presses, Latin American, graphic novels, Catalan/Galician/Basque) | 21/25 strict, ~23/25 loose | 1 (Arraianos; Inventaire finds it without cover) | 17/25 | blocked (429) |

Across 45 books the fallback would add one result. Inventaire's median search latency was ~4.9 s against ~0.65 s for Open Library. Keyed Google Books quality was not measured (no key exists).

Resume when: the fallback is shown to matter on real user searches, or a $0 host is chosen (Cloudflare Workers Free was the best option found: hard caps instead of bills; `handler.js` is reusable, but token verification and the limiter would need porting). A cheaper first improvement is in the Open Library path itself: present editions whose title comes back in another language or with a " / <translation>" suffix.

### TTL override removed while paused (2026-12-10)

The TTL field override on `metadataRateLimits.expiresAt` (task 2.5.1) was removed from `firebase/firestore.indexes.json`. Creating a TTL policy needs billing, so on the Spark plan every `firebase deploy --only firestore:indexes` failed with `HTTP 403 ... billing disabled` (seen while deploying the #9 rules). **When #29 resumes on Blaze, restore the override** (`{"collectionGroup": "metadataRateLimits", "fieldPath": "expiresAt", "ttl": true, "indexes": []}`) before the first functions deploy, then re-check it in task 2.7.5.

## Resumed 2026-12-15

Decision (user, `odd/tasks/metadata-proxy-blaze.md` L3-L4): asked "quiero usar tmdb dime que opciones tenemos sin usar cloudfare" and, among four options (1 Firebase Blaze with a hard spending cap, 2 per-user token, 3 key in the APK, 4 other serverless), answered **"haz la 1"**. Earlier (L2): "se puede quedar con solo cloudfare para no tener varias plataformas?" — one platform only, so everything stays on Firebase; no Cloudflare.

What this changes (the Paused section above is kept as history; its "resume when" condition is met by the TMDB need, not by Google Books alone):
- The proxy is deployed on Blaze. A Cloud Billing budget plus a Pub/Sub-triggered function that disables billing is the hard spending cap (design D12).
- TMDB movie search is added behind the same proxy as a second callable `searchMovieMetadata` (design D13), with the TMDB read-access token in Secret Manager. This supersedes the proposal's earlier out-of-scope line about TMDB (#11 deferred AC).
- The TTL override on `metadataRateLimits.expiresAt` removed in #178 is restored (design D14; the Blaze plan makes it deployable).
- The remaining work is re-sliced (tasks.md: slices 3 to 13) and the manual steps are one ordered [USER] list (tasks.md "[USER] setup list").

State at resume: slices 1a, 1b and 2 merged in `dev` (#163, #164, and the slice 2 PR); nothing is deployed; `app/build.gradle.kts` still reads `GOOGLE_BOOKS_API_KEY` into `BuildConfig`. Movies section (#11) and statistics (#18) are merged; the movie form has no lookup (movie-entry "No Metadata Lookup").

Open items: none from the product questions (resolved 2026-12-15, see `proposal.md` "Resolved 2026-12-15").

### Plan updated 2026-12-15 with the user's answers

The user's answers changed three decisions: the poster URL is stored on the movie and shown in the list (design D16; rules slice 7 with its own PR and a [USER] rules deploy, model/data slice 8, list/form slice 9, prefill in slice 11); TMDB language is `es-ES`; no director and no credits calls (D13). Slices are now 3 to 13 (~3610 authored lines) and the [USER] list has 14 steps (new step 10: deploy the poster rules). Defaults decided: US$1, keep Google Books, 60/h shared, two callables, `europe-southwest1`.
