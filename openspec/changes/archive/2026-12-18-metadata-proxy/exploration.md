# Exploration: metadata-proxy

Tracking issue: #29. Goal: keep third-party metadata API keys out of the APK by proxying lookups through a Firebase callable Cloud Function, with provider keys in Secret Manager, auth + App Check, a per-user rate limit, allowlisted provider calls and a CI check that fails if a provider key ships in the release APK.

## 1. Current metadata flow

- Port: `domain/port/BookMetadataSource.search(query): Result<List<BookMetadata>>`.
- Adapters: `OpenLibraryMetadataSource` (no key, User-Agent with a contact email, `limit=20`), `GoogleBooksMetadataSource` (key in the URL query string; a blank key returns `Result.success(emptyList())`), `ChainedMetadataSource` (primary first, fallback only on failure or empty).
- `SearchBookMetadataUseCase` trims, requires at least 2 characters and collapses any failure to an empty list, so the UI never blocks manual entry (spec "Graceful Degradation").
- Wiring: `di/AppContainer.kt:76-85` builds `HttpUrlConnectionClient` directly and passes `BuildConfig.GOOGLE_BOOKS_API_KEY`. `AppContainer` receives only `CloudServices`, which has no metadata member. `E2eApp` and the Robolectric `AppContainerTest` use in-memory `CloudServices`.
- Key origin: `app/build.gradle.kts:13-22,41` reads `local.properties` into `BuildConfig`.
- Existing tests: `GoogleBooksMetadataSourceTest`, `ChainedMetadataSourceTest`, `SearchBookMetadataUseCaseTest`, `BookEditViewModelTest` (fake source). No e2e spec touches metadata.
- The client key was never provisioned: `docs/secrets.md` says "not provisioned; superseded by `GOOGLE_BOOKS_SERVER_API_KEY` (#29)", and `scripts/check-secrets-contract.sh` plus `scripts/test-secrets-contract.sh` pin that wording. The maintainer's `local.properties` has no key either, so the Google Books fallback is effectively off in all builds and "rotate the old key" is moot. Doc edits must move together with the checker and its fixtures.

## 2. Firebase setup

- `firebase.json`: only `firestore` (rules + indexes) and the `firestore` and `auth` emulators. No `functions` block and no `functions/` directory.
- `firebase/` is a private npm package for rules tests (`firebase-tools` 15.37.0, `@firebase/rules-unit-testing` 6.0.0, `firebase` 13.4.0, `node --test`, engines node >= 24.12.0). `.nvmrc` is 24.22.3. Default deny applies to collections without rules; the Admin SDK in a function bypasses rules.
- App: `firebaseBom = 35.2.0` with auth, firestore, appcheck-playintegrity and appcheck-debug. `firebase-functions` is not a dependency yet. App Check is installed in `LibrosLeidosApp.cloudServices()` (debug provider for debug/e2e, Play Integrity for release). E2e uses `InMemoryAuthGateway`, so an e2e build has no real Firebase user (it runs offline anyway).
- The Cloud Functions Node runtime version must be confirmed at design time; it is separate from the tooling Node in `.nvmrc`.

## 3. CI

- `ci.yml` jobs: `unit-tests` (JDK 17), `secret-scan` (gitleaks pinned by sha256), `e2e-tests` (non-gating; runs the release proof scripts), `rules-tests` (gating, JDK 21, `setup-node` with `.nvmrc`, `npm ci`, `emulators:exec --only firestore`), `report`, `ci-gate` (needs unit-tests, secret-scan, rules-tests).
- A `functions-tests` job (or an extended `rules-tests`) must join `ci-gate.needs`. The APK key scan follows the pattern of `scripts/test-release-no-test-tags.sh` and `scripts/test-release-no-e2e-wiring.sh`, but it must be gating, so it needs a gating home.
- Actions in `ci.yml` are pinned by tag (`@v7`), not SHA; only `create-github-app-token` is SHA-pinned in `promote.yml`. Static workflow contracts are enforced by `scripts/test-rules-ci-config.sh`, so a new job needs a matching config test. Dependabot covers npm in `/firebase` and `/e2e`; a new directory needs its own entry.
- Function tests need no secret (fake value or stubbed provider fetch).

## 4. Open design questions

1. JS vs TypeScript: JS matches `firebase/` (no build step, smallest diff); TS adds type safety for request validation at the cost of a build step.
2. Location: `functions/` at the repo root (CLI default, simplest deploy and Dependabot entry) vs `firebase/functions/` (all Firebase tooling together, needs a `source` override and a nested package).
3. Rate-limit storage: Firestore counter doc per user in a fixed window (durable, works across instances; needs a transaction, cleanup and an explicit deny rule with a rules test) vs in-memory (per instance, bypassable) vs an extension (less control). Leaning: Firestore counter.
4. App Check: `enforceAppCheck: true` on the callable, optionally `consumeAppCheckToken` for replay protection. Debug builds need a registered debug token; the emulator does not enforce App Check, so handler tests inject `request.app` and `request.auth`.
5. Scope: Google Books only (Open Library stays direct; lowest latency and cost) vs both providers behind the function (one client adapter and one allowlist, ready for TMDB in #11; adds latency and cost to the primary path). Middle option: keep `ChainedMetadataSource` client-side and call the function per provider.
6. Caching: defer.
7. Client call: `getHttpsCallable("searchMetadata")` behind a new `CallableMetadataSource : BookMetadataSource` adapter with a small seam interface (like `ReauthRemote`) so unit tests do not need Firebase. Injection needs either a `metadata` member on `CloudServices` or a factory; this touches `E2eApp` and `AppContainerTest`.
8. Emulator testing: add the `functions` emulator to `firebase.json`; unit-test the handler with a mocked `fetch`, plus one `emulators:exec` run for the Firestore rate-limit interaction.
9. Secrets in CI: none for tests; deploy binds `defineSecret` at deploy time (human step, Blaze required).
10. Key lifecycle: create a server key restricted to the Books API, store it in Secret Manager, deploy, ship the app without key plumbing, and remove `googleBooksApiKey` from `app/build.gradle.kts` and `BuildConfig`, updating `docs/secrets.md` and the contract checker in the same PR.

## 5. Risks

- Blaze plan required for Functions and Secret Manager (pre-deploy prerequisite). Set a budget alert and `maxInstances`.
- Latency and cold starts on search; `minInstances` costs money. Proxying only Google Books removes most of this risk.
- Offline: the callable fails and the use case already degrades to an empty list.
- App Check: sideloaded or non-Play installs, or Play Integrity quota exhaustion, lose metadata. Debug builds need a registered debug token.
- Metadata search now requires a signed-in user (already behind sign-in).
- Proxy abuse: allowlist provider base URLs, build queries server-side, validate provider and query length, never log the key.
- Secrets contract pins wording: doc, checker and fixtures change in one PR or `ci-gate` fails.
- Key scan: avoid false positives, include a positive control; scanning a full release APK is expensive, scanning compiled `BuildConfig` and merged resources is cheaper.
- `AppContainerTest` and `E2eApp` change if `CloudServices` gains a metadata member.
- Do not reintroduce a server module beyond one functions package.

## 6. Rough slices (chained PRs, 800-line budget)

1. Functions scaffold and proxy core: package, `firebase.json` functions and emulator entry, input validation, allowlist, handler unit tests with mocked fetch. No deploy.
2. Security layer and CI: auth, `enforceAppCheck`, Firestore per-user rate limit with a rules deny test, `functions-tests` job in `ci-gate`, its config test, Dependabot entry.
3. Android client: `firebase-functions` dependency, `CallableMetadataSource` with seam and tests, `CloudServices`/`AppContainer`/`E2eApp`/`AppContainerTest` changes, removal of the BuildConfig key plumbing.
4. Release hardening: gating key-scan script with a positive control, `docs/secrets.md` and secrets-contract updates, deploy runbook (Blaze, `firebase functions:secrets:set`, App Check enforcement).

PR3 must not reach users before the function is deployed, or it must degrade to empty results (the current use case already does).
