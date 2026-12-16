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
| D12 | Hard spending cap (amendment 2026-12-15) | Cloud Billing budget (default US$1/month, filtered to the project) with a Pub/Sub notification topic `billing-budget-alerts`. Function `disableBillingOnBudget` (2nd gen `onMessagePublished` from `firebase-functions/v2/pubsub`, region `europe-southwest1`, `maxInstances: 1`) parses the message; when numeric `costAmount` > `budgetAmount` it calls Cloud Billing `PUT /v1/projects/{id}/billingInfo` with an empty `billingAccountName` (via `google-auth-library` and `fetch`, fixed URL; project id from `GCLOUD_PROJECT`, never from the message). Under-budget, malformed or non-numeric messages are acked and ignored. Already-unbilled projects (`billingEnabled` false) are a no-op. The function is **unarmed by default**: with `KILLSWITCH_ARMED` not `"true"` (a plain `.env` param) it only logs the decision, so the user can test it with a Pub/Sub message before arming it ([USER] steps 12 and 13). Pure `decide`-style function plus injected `billingClient`, so tests need no network. **Permissions**: dedicated service account `billing-killswitch@<project>` runs the function; it needs `roles/billing.projectManager` on the project (Project Billing Manager) AND Billing Account Administrator (`roles/billing.admin`) on the billing account, because unlinking requires `billing.resourceAssociations.delete` on the account (Google's documented pattern grants the admin role; the narrower combination is to be verified by [USER] steps 3 and 12). Only the budget service publishes to the topic (topic IAM unchanged). **What stops when billing is disabled**: Cloud Functions (all callables and the kill switch itself), Secret Manager reads and Pub/Sub/Eventarc, Artifact Registry builds; the app degrades to Open Library and manual movie entry. Firestore, Auth and App Check continue within the no-cost quota of a project without billing (to be confirmed by the user in dev; if Firestore is limited, sync stops). Google warns resources can be deleted after a grace period when billing stays disabled: treat secrets as possibly lost. **Re-enable**: Console > Billing > link the project to the billing account (or `gcloud billing projects link <project> --billing-account=<id>`), raise the budget or wait for the next month (the budget keeps notifying while spend is over it, so re-linking in the same month with the same amount disables billing again), redeploy functions, re-set secrets if missing. **Limits**: budget data lags by hours, so this is a ceiling on damage, not an instant stop; reduces risk with `maxInstances`, per-user limit and App Check | Budget email alert only (does not stop spend); Cloudflare; quota-only caps (Functions have no hard spend cap) | The user asked for a hard cap with one platform (S1, S3); this is Google's documented way |
| D13 | TMDB callable (amendment 2026-12-15) | **Second callable** `searchMovieMetadata` in the same package and region, built from the same pieces (`validateQuery`, shared limiter, `ProxyError`, single-exit handler). Request `{ query }` (same validation). Server flow: one `GET https://api.themoviedb.org/3/search/movie?query=<q>&include_adult=false&language=es-ES&page=1` with header `Authorization: Bearer <read-access token>` (the token never appears in a URL, log or error). **No credits calls** (decided Q8: "No traer director (menos llamadas a TMDB)"): one upstream request per search, so no fan-out and no director. Hosts and paths are constants. The shared `unavailable` error text becomes provider-neutral ("The metadata search is temporarily unavailable.") because both callables use it; no client reads that text and the books callable was never deployed with the old one. Mapping to `{ title, year?, posterUrl? }`: `title` (trimmed, ≤ 300, omitted when absent), `year` = first four digits of `release_date` as an integer 1888..current year, else absent; `posterUrl` = `https://image.tmdb.org/t/p/w185` + `poster_path` only when the path matches `^/[A-Za-z0-9_-]{1,100}\.(jpg|png)$` (bounded, verify B1), else absent (the stored URL has at most 300 characters, well inside the rules limit of D16); at most 5 items, never null placeholders; no raw TMDB field is forwarded. The client re-checks `https` and host `image.tmdb.org`. Token: `defineSecret("TMDB_READ_ACCESS_TOKEN")`, bound only to this callable. Options as the book callable (`enforceAppCheck: true`, `consumeAppCheckToken: false`, `maxInstances: 2`, `memory: "256MiB"`) with the default `timeoutSeconds: 10` (a single 5 s upstream call; the 15 s of the earlier fan-out design is dropped). **Language**: `es-ES` (decided Q7), a constant in `config.js`; app copy stays English. **Why a second callable, not a `kind` parameter**: (1) each secret is bound to one function (least privilege); (2) the book callable keeps the closed request shape `{ query }`, so no new client-chosen field exists to validate or abuse; (3) different response shapes and caps; (4) the Android seams stay one per port. **Rate limit**: one shared `metadataRateLimits/{uid}` record and the same constants (60 per hour, decided Q4), so a user cannot double the allowance by using both callables | `kind` parameter on one callable; v3 `api_key` query parameter (key lands in URLs/logs); credits or `append_to_response` calls for the director (rejected by the user: more TMDB calls) | S1, S4, S5, S7 |
| D14 | TTL restore (amendment 2026-12-15) | Re-add `{"collectionGroup": "metadataRateLimits", "fieldPath": "expiresAt", "ttl": true, "indexes": []}` to `fieldOverrides` in `firebase/firestore.indexes.json`, before the first functions deploy (the Spark-plan `HTTP 403 billing disabled` that forced its removal in #178 does not apply on Blaze). Re-check in the console after deploy; fallback `gcloud firestore fields ttls update expiresAt --collection-group=metadataRateLimits --enable-ttl` | Leave it off (records of deleted users would rely only on the trigger) | Account Deletion "Backstop expiry" requires it |
| D15 | App Check | Unchanged from D2 and applied to both callables (`enforceAppCheck: true`). The Play Integrity provider for release and the debug provider for debug builds are registered by the user (tasks [USER] list); enforcement is switched on in the console only after the provider works in dev | Enforce before the app registers a provider (locks everybody out) | Spec "App Check Enforcement" |
| D16 | Stored poster URL (amendment 2026-12-15, decided Q3: "Guardar la URL del póster y mostrarlo en la lista") | `Movie` gains `posterUrl: String?` (null = none). Data: `MovieDto`, `MovieMapper` and the Firestore codec write the field only when non-null (absent, never null, like `year` and `rating`) and read a missing field as null, so movies stored before this change stay valid and need no migration. **Rules** (`validMovie()` in `firebase/firestore.rules`, shared by `users/{uid}/movies/{movieId}` and `lists/{listId}/movies/{movieId}`, so list copies get the same check): the allowed key set gains optional `posterUrl`; when present it MUST be a string, size ≤ 300, matching the regex `^https://image\\.tmdb\\.org/t/p/[A-Za-z0-9/_.-]+$` (scheme and host fixed, no `?`, `#`, `@`, `\\`, spaces or userinfo, so `http://`, other hosts, `image.tmdb.org.evil.example` and `image.tmdb.org@evil.example` are rejected), never null. Rules tests: allow valid personal and list-copy posters and movies without it (preserved), deny each hostile case, wrong type, null, 301 chars. High-risk data/security slice with its own PR (slice 7). **Deploy order**: an app that writes `posterUrl` against rules that do not know the field gets the whole movie write denied (sync failure), so the user deploys the rules ([USER] 10) before the first slice that sets a poster (slice 11); slices 8 and 9 never write a non-null poster. **UI**: movie edit shows the poster preview when the field is set and offers a clear action; the lookup choice prefills it (slice 11); list rows show it with the existing Coil image loading (`AsyncImage`, as `BookCoverImage` does for book covers) behind a shared check that the URL is `https` and the host is exactly `image.tmdb.org`, falling back to a placeholder (no network request for any other URL); decorative image (`contentDescription = null`, the row text already announces the movie) in the list, labelled "<title> poster" in the edit form; fixed small size, no layout shift. Tags `movie_list_poster_<id>`, `movie_edit_poster`, `movie_edit_poster_clear_button`, mirrored in e2e | Not storing it (rejected by the user); downloading poster files (offline cache is Coil's job); a new image library (Coil exists) | S5, S6, S7 |

## Data Flow

    ChainedMetadataSource
      primary:  OpenLibraryMetadataSource --HTTP--> openlibrary.org
      fallback: CallableMetadataSource --(signed out? -> empty)--> FirebaseMetadataCallable --(ID + App Check)-->
                searchBookMetadata: auth (App Check already enforced by the platform) -> validate -> limiter tx -> Books volumes (server-built URL, key) -> map
    MovieEditScreen --> MovieMetadataSource (callable adapter) --(ID + App Check)-->
                searchMovieMetadata: auth -> validate -> shared limiter tx -> TMDB search (Bearer token, es-ES) -> map (title, year, posterUrl)
    Auth user deleted --> onDelete --> delete metadataRateLimits/{uid}
    Cloud Billing budget --> Pub/Sub billing-budget-alerts --> disableBillingOnBudget --> Cloud Billing API (unlink project)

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
| `firebase/firestore.rules` (`validMovie` + `posterUrl`), `firebase/tests/*` (poster cases) | Modify (slice 7) |
| `domain/model/Movie.kt`, `data/firebase/{MovieDto,MovieMapper,FirestoreMovieRepository}.kt` and the movie codec | Modify (`posterUrl`, slice 8) |
| movie list row, movie edit screen and view model, a shared poster image composable next to `BookCoverImage` | Modify/Create (slices 9, 11) |

## Testing Strategy

| Layer | What | Approach |
|---|---|---|
| Unit (node) | Check order (auth before validation, no accounting on rejection), input bounds, server-built URL, mapping (title omission, optional fields absent, https), error codes incl. missing secret, key absent from logs, `decide` edges, deletion handler deletes the uid doc, exported options carry `enforceAppCheck: true` and `consumeAppCheckToken: false` | Injected fakes |
| Integration | Transaction: first, increment, limit, reset, concurrent; deletion idempotent | Firestore emulator |
| Rules | `metadataRateLimits/{uid}`: get, list, create, update and delete denied for the owner, another user and an unauthenticated client | `rules-tests` |
| Unit (JVM) | Signed out → no call and empty; parsing; failure mapping | Fake `MetadataCallable`, `FakeAuthGateway` |
| Static | Job shapes, Dependabot | Config script with fixtures |
| Release | Key check with positive control | `apk-key-check` |
| Rules (poster) | `posterUrl` allow (personal and list copy, absent), deny (http, other host, lookalike hosts, query, null, number, 301 chars), relaxed-rule non-vacuity | `rules-tests` |
| Unit (JVM) poster | mapper/DTO round trip with and without `posterUrl`, absent-not-null on write, allowlist check, list row and edit form | Fakes, existing UI test approach |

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

### Amendment 2026-12-15: slices

Slices 1a, 1b and 2 above are merged. The remaining work is re-sliced in `tasks.md` (slices 3 to 13, ~400 authored lines each, forecasts there, ~3610 total). Order: TMDB function (3), kill switch (4), TTL plus secrets doc/runbook (5), Android books client (6), **poster rules (7, high risk, own PR)**, poster field in the movie model/data (8), poster in the list and edit form (9), movie lookup domain/data (10), movie lookup UI with poster prefill (11), APK key check (12), e2e (13). Slice 7 merges before any slice that sets a poster (11) ships, and the user deploys the rules ([USER] 10) first. All Android slices are safe before deploy (failures degrade to empty). The first deploy needs slices 3 to 5 merged and the [USER] steps 1 to 9; steps 12 and 13 (dry run, arming) follow.

## Assumptions / Research Gaps

- Amendment 2026-12-15 (unverified, closed at implementation or by the user): TMDB response fields (`release_date`, `poster_path`) and the read-access Bearer scheme per TMDB docs; the minimal billing roles for unlinking a project (D12); what remains available on a project whose billing is disabled; Pub/Sub budget message fields `costAmount` and `budgetAmount`; TMDB attribution requirements.

- 2nd-gen Functions availability in `europe-southwest1`: confirm at first deploy.
- `HttpsOptions` details (`maxInstances`, `timeoutSeconds`, `memory`, `region`) were not fetched from docs.
- Firestore transaction semantics and per-doc write limits seen only in snippets.
- 60/hour has no Books quota evidence; it is a cost guess.
- D6 1st-gen availability in `europe-southwest1` is unverified (fallback: nearest 1st-gen region for the trigger only).

## Open Questions

- [ ] Does firebase-tools apply `"ttl": true` in `fieldOverrides`? If not, create the TTL policy via the runbook. (Still open; the override is restored by slice 5, checked at first deploy.)
- [x] Product questions (resolved 2026-12-15, see `proposal.md` "Resolved 2026-12-15"): US$1, keep Google Books, poster URL stored and shown in the list (D16), 60/h shared, two callables, `europe-southwest1`, `es-ES`, no director.
- [x] User confirmation of the lockfile budget exclusion (confirmed 2026-12-09).

Revision note (2026-12-09): after the second validator pass, the orchestrator applied its findings with user approval (APK key exemption aligned with the spec, full secrets-row and runbook rewrite, rules deny cases, check order, App Check option test, `firebase-tools` source, Dependabot shape, secret disable wording, author mapping).
