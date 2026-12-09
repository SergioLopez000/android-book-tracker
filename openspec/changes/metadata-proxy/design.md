# Design: Google Books Metadata Proxy

## Technical Approach

A 2nd-gen JS callable `searchBookMetadata` in `functions/` holds the Books key (`defineSecret`). It validates `query`, applies a Firestore per-user fixed-window limit, calls only the Volumes endpoint with server-built parameters and returns mapped items. A 1st-gen Auth delete trigger removes the user's limiter doc. Android adds `CallableMetadataSource` behind the `BookMetadataSource` port as the `ChainedMetadataSource` fallback (Open Library stays primary and direct). Signed out, it returns `Result.success(emptyList())` without invoking the callable; every callable failure becomes `Result.failure`, which `SearchBookMetadataUseCase` turns into an empty list. The client key plumbing and `GoogleBooksMetadataSource` are deleted.

## Architecture Decisions

| # | Topic | Choice | Rejected | Rationale |
|---|---|---|---|---|
| D1 | Runtime | `engines.node: "24"` in `functions/package.json` only | Node 22 | Supported to 2028-10-31 (C1); same major as `.nvmrc`; one source of truth (C2) |
| D2 | Replay | `enforceAppCheck: true`, `consumeAppCheckToken: false` | Consume on | Beta, extra round trip, limited-use tokens (C7). Auth plus limit bound replay cost |
| D3 | Rate limit | `metadataRateLimits/{uid}` `{windowStart, count, expiresAt}` via Admin SDK `runTransaction`, fixed window, pure `decide(state, now)`. Named constants `RATE_LIMIT_MAX_CALLS = 60`, `RATE_LIMIT_WINDOW_SECONDS = 3600` in `src/config.js`, injected into the limiter; these satisfy the spec's "configurable limits". TTL on `expiresAt` is a backstop (C17) | In-memory, RTDB, extension | Durable, atomic, one writer per uid |
| D4 | Test seam | `node --test`. Factories with injected dependencies: `createSearchHandler({ fetchFn, getApiKey, limiter, now })`, `createUserDeletionHandler({ db })`. `index.js` only wires. Limiter and deletion ITs run under `emulators:exec --only firestore` | `firebase-functions-test` | Peer `firebase-admin` ≤ ^13, needs jest (C12) |
| D5 | Function shape | `REGION = "europe-southwest1"` (Firestore `locationId`), `maxInstances: 2`, `timeoutSeconds: 10`, `memory: "256MiB"`, upstream `AbortSignal.timeout(5000)` | Implicit region | Co-located with Firestore; bounds cost |
| D6 | Account deletion | `firebase-functions/v1` `region(REGION).auth.user().onDelete(createUserDeletionHandler({ db }))` deletes `metadataRateLimits/{uid}` (idempotent). 2nd gen has no Auth delete trigger. Verified locally (2026-12-09, `npm pack firebase-functions@7.4.0`): `lib/v1/providers/auth.d.ts` declares `onDelete`, exported as `firebase-functions/v1`. **Unverified**: 1st-gen availability in `europe-southwest1`. Fallback if unavailable: deploy only this trigger in the nearest 1st-gen region (it only deletes one Firestore doc, so cross-region is acceptable). TTL stays a backstop only; TTL-only retention was rejected by the user | Client-side delete (rules deny it), blocking functions (no delete event) | Server-side, no client authority |
| D7 | Android | `CallableMetadataSource(callable: MetadataCallable, auth: AuthGateway)` reads `auth.authState.first()`; `SignedOut` → `Result.success(emptyList())` with zero calls. Seam: plain `interface MetadataCallable { suspend fun call(query: String): Any? }` (plain interface, like `ReauthRemote`, ProviderReauthenticator.kt:18). `FirebaseMetadataCallable` uses `FirebaseFunctions.getInstance(app, REGION)`. New required `CloudServices.metadataFallback: BookMetadataSource`, built with `CloudServices.auth` | Factory on `AppContainer` | `CloudServices` is the override point; BoM 35.2.0 supplies `firebase-functions` (C13) |
| D8 | APK key check | `scripts/test-release-no-provider-key.sh`: `assembleRelease`, unzip, `grep -a` every entry for `AIza[0-9A-Za-z_-]{35}`, excluding only the `current_key` of the `google-services.json` in use (the Firebase client key, a public identifier; exemption stated in the ci-pipeline delta), plus absence of `GOOGLE_BOOKS_API_KEY` and `googleapis.com/books`. The committed placeholder key is `placeholder-not-a-real-api-key` (no `AIza`), so the exclusion matters only for local real configs. Non-vacuity: `classes.dex` exists. Positive control: a runtime-assembled synthetic key planted in a copy must be flagged | Intermediates-only scan | Scans what ships |
| D9 | CI | Jobs `functions-tests` and `apk-key-check`, both: ubuntu-24.04, `permissions: contents: read`, no `needs`, no `secrets.*`, run on every PR and `dev` push, no path filters. `functions-tests`: JDK 21, `setup-node` (`.nvmrc`, lockfile cache), `npm ci --ignore-scripts`, `npm test`, then `node_modules/.bin/firebase emulators:exec --only firestore --project demo-libros "npm run test:emulator"`. `functions/` pins `firebase-tools` as an exact devDependency at the same version as `firebase/` (15.37.0), so the job does not depend on the `firebase/` package. `apk-key-check`: JDK 17, setup-gradle, the script. `ci-gate.needs` adds both. `scripts/test-functions-ci-config.sh` asserts each shape rule with a pass and a fail fixture per rule, wired into `lefthook.yml` (glob: `ci.yml`, `dependabot.yml`, the script). Note: `test-rules-ci-config.sh` is not in lefthook today; out of scope. Dependabot npm `/functions` copies the `/firebase` entry (dependabot.yml:53-62): `target-branch: dev`, weekly on Monday, `open-pull-requests-limit: 5`, prefix `build` with `include: scope`, group `firebase` (`firebase-functions`, `firebase-admin`, `firebase-tools`) | Fold into `unit-tests` | That command is fixed |
| D10 | Secrets doc | `GOOGLE_BOOKS_SERVER_API_KEY` row replaces `Environment store of the host` / `Backend` / `retired; the backend was removed` (docs/secrets.md:23) with Location `Secret Manager (defineSecret)`, Consumer `searchBookMetadata`, status `planned: created by #29`. The whole `GOOGLE_BOOKS_API_KEY` row (docs/secrets.md:21) is rewritten: Location `none (removed)`, Consumers `none`, Rotation `n/a`, status `retired: client key and BuildConfig plumbing removed by #29`; no cell keeps "not provisioned", "superseded" or a current-credential description. The client-key runbook section (docs/secrets.md:74-85, which names `GoogleBooksMetadataSource` and the Android-app restriction warning) is replaced by the server-key section. Same PR inverts the checker (check-secrets-contract.sh:143-156: reject the old wording, require the retired status and the server row status, replace the Android-app warning check with server-runbook checks) and its fixtures (test-secrets-contract.sh:201-208). Runbook: Blaze plus budget alert; key restricted to the Books API; `functions:secrets:set` (prompted); deploy; TTL; App Check debug token; rotation = add a new secret version, redeploy, verify, then disable the old version (destroy it only after verification) | Separate doc PR | `ci-gate` drift |
| D11 | Rules | Explicit `match /metadataRateLimits/{uid} { allow read, write: if false; }`; spec adds a deny-only firestore-security-rules delta (exempt from allow+deny-per-requirement); rules test denies the owner | Catch-all only | A future broad match cannot open it |

## Data Flow

    ChainedMetadataSource
      primary:  OpenLibraryMetadataSource --HTTP--> openlibrary.org
      fallback: CallableMetadataSource --(signed out? -> empty)--> FirebaseMetadataCallable --(ID + App Check)-->
                searchBookMetadata: auth (App Check already enforced by the platform) -> validate -> limiter tx -> Books volumes (server-built URL, key) -> map
    Auth user deleted --> onDelete --> delete metadataRateLimits/{uid}

## Interfaces / Contracts

- Check order: auth first, then input validation, then the limiter. A request that is both unauthenticated and invalid gets `unauthenticated`. Auth or validation failures do no limiter accounting and no provider call.
- Request `{ query }`: trimmed, 2-200 chars, no control chars, no other keys.
- Response `{ items }`: at most 20. Items without a title are omitted. `title` ≤ 300 chars; optional `author` (≤ 300) and `coverUrl` (https) are absent when missing, never null. The client re-checks https. No identifier field is needed: the domain model is `BookMetadata(title, author, coverUrl?)` (domain/model/BookMetadata.kt:8), and the client maps an absent `author` to `""`, as the existing adapters do (OpenLibraryMetadataSource.kt:45).

| Condition | Code |
|---|---|
| No auth, or App Check rejected (`enforceAppCheck` rejects before the handler) | `unauthenticated` |
| Bad input | `invalid-argument` |
| Over the limit | `resource-exhausted` |
| Provider failure/timeout, or secret missing/empty at runtime | `unavailable` |
| Unexpected | `internal` |

Logs carry only code and upstream status, never URL or key.

## File Changes

| File | Action |
|---|---|
| `functions/{package.json,package-lock.json,index.js,src/*.js,tests/{unit,emulator}/*.test.js}` | Create |
| `firebase.json` (`functions` block and emulator), `.gitignore` (`functions/.secret.local`, `functions/node_modules/`) | Modify |
| `firebase/firestore.rules`, `firebase/firestore.indexes.json` (TTL), `firebase/tests/*` | Modify |
| `gradle/libs.versions.toml`, `app/build.gradle.kts` | Add `firebase-functions`; drop `local.properties` key and `buildConfigField` |
| `data/remote/CallableMetadataSource.kt`, `data/firebase/FirebaseMetadataCallable.kt` | Create |
| `data/remote/GoogleBooksMetadataSource.kt` and test | Delete |
| `di/{CloudServices,AppContainer}.kt`, `LibrosLeidosApp.kt`, `E2eApp.kt`, `SmokeTestApp.kt` | Modify; `AppContainerTest` only if its `cloudServices()` assertions change |
| `.github/workflows/ci.yml`, `.github/dependabot.yml`, `lefthook.yml`, `scripts/test-functions-ci-config.sh`, `scripts/test-release-no-provider-key.sh` | Modify/Create |
| `docs/secrets.md`, `scripts/{check,test}-secrets-contract.sh` | Modify |

## Testing Strategy

| Layer | What | Approach |
|---|---|---|
| Unit (node) | Check order (auth before validation, no accounting on rejection), input bounds, server-built URL, mapping (title omission, optional fields absent, https), error codes incl. missing secret, key absent from logs, `decide` edges, deletion handler deletes the uid doc, exported options carry `enforceAppCheck: true` and `consumeAppCheckToken: false` | Injected fakes |
| Integration | Transaction: first, increment, limit, reset, concurrent; deletion idempotent | Firestore emulator |
| Rules | `metadataRateLimits/{uid}`: get, list, create, update and delete denied for the owner, another user and an unauthenticated client | `rules-tests` |
| Unit (JVM) | Signed out → no call and empty; parsing; failure mapping | Fake `MetadataCallable`, `FakeAuthGateway` |
| Static | Job shapes, Dependabot | Config script with fixtures |
| Release | Key check with positive control | `apk-key-check` |

## Threat Matrix

N/A for all rows (doc-path classification, repo selection, commit, push, PR commands): scripts run fixed commands with no composed arguments and no VCS automation.

## Migration / Rollout

| PR | Content | Lines |
|---|---|---|
| 1 | Functions package, pure handler, unit tests, `firebase.json`, `functions-tests` (no IT), config test, lefthook, Dependabot | ~600 |
| 2 | Limiter, deletion trigger, ITs, rules deny and test, TTL. Deployable | ~450 |
| 3 | Android adapter with signed-out guard, seam, DI, key plumbing removal | ~450 |
| 4 | `apk-key-check` job and script, secrets doc, checker and fixtures, runbook | ~450 |

The generated `functions/package-lock.json` is excluded from the 800-line review budget (confirmed by the user on 2026-12-09); every estimate above is under 800 without it. PR3 is safe before deploy (failure degrades to empty). PR4 follows PR3 because the check needs the `BuildConfig` field gone.

## Assumptions / Research Gaps

- 2nd-gen Functions availability in `europe-southwest1`: confirm at first deploy.
- `HttpsOptions` details (`maxInstances`, `timeoutSeconds`, `memory`, `region`) were not fetched from docs.
- Firestore transaction semantics and per-doc write limits seen only in snippets.
- 60/hour has no Books quota evidence; it is a cost guess.
- D6 1st-gen availability in `europe-southwest1` is unverified (fallback: nearest 1st-gen region for the trigger only).

## Open Questions

- [ ] Does firebase-tools apply `"ttl": true` in `fieldOverrides`? If not, create the TTL policy via the runbook.
- [x] User confirmation of the lockfile budget exclusion (confirmed 2026-12-09).

Revision note (2026-12-09): after the second validator pass, the orchestrator applied its findings with user approval (APK key exemption aligned with the spec, full secrets-row and runbook rewrite, rules deny cases, check order, App Check option test, `firebase-tools` source, Dependabot shape, secret disable wording, author mapping).
