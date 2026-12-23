# Proposal: Metadata Proxy (Google Books and TMDB) on Firebase Blaze

Issue: #29. Inputs: `exploration.md`, `research.md` (rev 2), `odd/tasks/metadata-proxy-blaze.md` (S1 to S6).

> Amended 2026-12-15: the change was paused on 2026-12-09 (Spark plan) and resumes on Blaze with a hard spending cap and a TMDB movie lookup. See `apply-progress.md` "Resumed 2026-12-15". Everything stays on Firebase (no Cloudflare, no other platform).
## Intent

Google Books needs an identifier, and a key in the APK can be extracted. The client key was never provisioned, so the fallback is off in every build. A server-held key behind an authenticated callable turns the fallback back on and ships no provider key in the app.

The movies section (#11) deferred its TMDB lookup to this proxy. The user chose Firebase Blaze with a hard spending cap ("haz la 1"): the same callable platform serves TMDB, the TMDB token lives in Secret Manager, and a budget kill switch guarantees the worst case is a stopped proxy, never a bill.

## Scope

### In Scope
- `functions/` (JavaScript, 2nd-gen `onCall`). The key is held in Secret Manager via `defineSecret`.
- The callable requires a signed-in user and App Check, applies a per-user rate limit, and calls only the Volumes endpoint with validated, server-built parameters. The key is never logged.
- Android: a callable adapter behind `BookMetadataSource`. Open Library stays direct and primary. Failures degrade to empty results. The `GOOGLE_BOOKS_API_KEY` local.properties/BuildConfig plumbing is removed.
- CI: a gating functions test job, a gating check that no provider key ships in the release APK, and a Dependabot entry for `functions/`.
- `docs/secrets.md` and its contract checker/fixtures are updated together. A runbook covers the server key restricted to the Books API and the TMDB token.
- **Hard spending cap** (design D12): a Cloud Billing budget (proposed US$1) publishes to a Pub/Sub topic; a small function (`disableBillingOnBudget`) disables billing on the project when the cost exceeds the budget (Google's documented pattern). Documented permissions, what stops, how to re-enable.
- **TMDB movie search** (design D13): a second callable `searchMovieMetadata` with the same checks (signed-in user, App Check, shared per-user rate limit, validation, controlled errors). HTTPS only to `api.themoviedb.org`; posters only from `image.tmdb.org`; one TMDB request per search (no credits calls), `language=es-ES`, result mapped to title, year and poster URL (no director); the read-access token held in Secret Manager.
- **TTL restore** (design D14): the `metadataRateLimits.expiresAt` TTL override removed in #178 comes back in `firestore.indexes.json`.
- Android: the movie form (`MovieEditScreen`) gets a title lookup that mirrors the book one (replaces movie-entry "No Metadata Lookup"); the APK check also fails on TMDB markers.
- **Stored poster** (design D16, decided Q3): optional `posterUrl` on the movie (model, DTO, mapper, codec), Firestore rules `validMovie` (HTTPS, host `image.tmdb.org`, length limit, personal and list copies) with rules tests as a high-risk slice of its own that the user deploys before the app writes the field; movie edit (prefilled from the lookup, clearable); poster in the movie list rows through the existing Coil image loading restricted to the allowlisted host, with a placeholder and TalkBack handling; e2e tags.

### Out of Scope
- Proxying Open Library (its 3 req/s limit would become global from shared egress).
- Caching (unless needed), the removed backend, any non-Firebase platform.
- Director lookup (decided Q8: dropped; director stays manual), credits calls to TMDB, migration of existing movies (they stay valid without `posterUrl`), caching or downloading poster files.
- Per-user TMDB tokens (BYOK) and a TMDB key in the APK (options 2 and 3 of L3, rejected by the user).

## Capabilities

### New Capabilities
- `metadata-proxy`: the callable's contract (auth, App Check, rate limit, allowlist, input validation, secret handling, error mapping).

- `spending-cap`: the budget kill switch contract (trigger, safety, recovery). Delta added in this amendment.

### Modified Capabilities
- `metadata-proxy`: the delta now covers two callables (`searchBookMetadata`, `searchMovieMetadata`) and the TMDB contract.
- `movie-entry`: "No Metadata Lookup" is replaced by a lookup requirement mirroring the book one (title, year and poster prefill); new "Movie Poster URL" requirement (stored, editable, clearable).
- `movie-library`: "List Movies" and "Movie Library Tags" show the stored poster in each row.
- `book-metadata-lookup`: Google Books fallback goes through the callable, needs a signed-in user, and still degrades gracefully.
- `ci-pipeline`: `ci-gate` needs the functions job and the APK key check. Updates the Secret Inventory Document (server key row and runbook), Dependabot Configuration and the contract checks.
- `firestore-security-rules`: explicit deny for rate-limit state (merged) and "Movie Data Validation" accepts the optional `posterUrl` (HTTPS, `image.tmdb.org`, length limit).

## Approach

Ports and adapters stay as they are: a new data adapter implements the existing domain port, and the domain gets no Firebase dependency. `ChainedMetadataSource` keeps the order: Open Library first, then the callable. The function is a thin, allowlisted pass-through.

Left for sdd-design: Node 24 vs 22 (research favors 24), `consumeAppCheckToken`, the rate window/limit and its storage, the test seam (`node --test` with an injected request vs `firebase-functions-test` with `firebase-admin` 13), how the adapter is injected (`CloudServices` member vs factory), and the APK scan approach.

## Affected Areas

| Area | Impact | Description |
|------|--------|-------------|
| `functions/` | New | Callable, tests, package |
| `firebase.json` | Modified | Functions + emulator |
| `app/build.gradle.kts`, `gradle/libs.versions.toml` | Modified | Drop key plumbing; add `firebase-functions` |
| `app/src/main/.../data/remote/`, `di/AppContainer.kt` | Modified | Callable adapter and wiring |
| `E2eApp`, `AppContainerTest` | Modified | If `CloudServices` changes |
| `.github/workflows/ci.yml`, `.github/dependabot.yml`, `scripts/` | Modified/New | Jobs, key scan, config tests |
| `docs/secrets.md`, `scripts/check-secrets-contract.sh`, `scripts/test-secrets-contract.sh` | Modified | Server key inventory |
| `firebase/firestore.rules`, `firebase/tests/*` | Modified | `posterUrl` validation (high risk, own slice, user deploys) |
| Movie model, DTO, mapper, codec, list row, `MovieEditScreen` | Modified | Optional `posterUrl` end to end |

## Risks

| Risk | Likelihood | Mitigation |
|------|------------|------------|
| Blaze plan not enabled at deploy | Med | Ordered [USER] list in `tasks.md`; the app degrades to empty results meanwhile |
| Budget alerts lag (cost data can arrive hours late), so spend can overshoot the cap before billing is disabled | Med | Low `maxInstances`, per-user limit, App Check; the budget is a ceiling on damage, not an instant stop (D12) |
| Kill switch disables billing and stops Functions; secrets may be removed after a grace period | Low | Recovery runbook (re-link billing, redeploy, re-set secrets); the app degrades to Open Library and manual entry |
| Kill switch misfires or its service account is over-privileged | Low | Dedicated service account, acts only on the expected budget message, unit-tested (D12) |
| TMDB token leak or attribution rules | Low | Secret Manager only; APK scan; TMDB attribution text in the runbook if required by their terms |
| App Check rejects debug/sideloaded builds | Med | Register a debug token. Fallback only |
| App writes `posterUrl` before the rules are deployed: Firestore denies the whole movie write and sync fails | Med | The rules slice merges and the user deploys the rules ([USER] 10) before the slice that first sets a poster ships; rules slice is high risk with its own PR |
| Stored poster URL is untrusted (tampered doc, list copy from another member) | Low | Rules restrict scheme, host and length; the client re-checks the host before loading; placeholder otherwise |
| Proxy abuse or cost | Low | Auth, App Check, rate limit, `maxInstances`, budget alert |
| Secrets contract drift fails `ci-gate` | Med | Doc, checker and fixtures change in one PR |
| Key scan false positives | Low | Positive control |

## Rollback Plan

Revert the chained PRs in reverse order. If the function is deployed, run `firebase functions:delete` on it and disable the secret version. The app keeps working with Open Library only.

## Dependencies

- Firebase Blaze plan with a card (the user does it; ordered list in `tasks.md`). A Books API key restricted to the Books API. A TMDB account and API read-access token. Deploy of the poster rules by the user. A Cloud Billing budget, its Pub/Sub topic and the billing permissions for the kill-switch service account.

## Success Criteria

- [ ] The release APK carries no provider key (gating check, with a positive control).
- [ ] Calls with no auth, no App Check, or over the rate limit are rejected by the callable (tested).
- [ ] Google Books results appear when Open Library is empty. Callable failures yield empty results.
- [ ] `ci-gate` requires the functions tests and the key check. Each chained PR stays under 800 lines (target ~400 authored).
- [ ] A movie title search on the add movie screen prefills title, year and poster (no director) and stores the poster URL, which the movie list shows (host `image.tmdb.org` only); no TMDB key or token is in the APK (check with positive control).
- [ ] When the budget is exceeded, a function disables billing on the project (unit-tested; end-to-end proved by the user with a test budget message or a temporary tiny budget).
- [ ] Firestore rules accept `posterUrl` only as an HTTPS `image.tmdb.org` string within the length limit, on personal and list copies, and movies without it stay valid (rules tests; the user deploys the rules before the app writes the field).
- [ ] The TTL override on `metadataRateLimits.expiresAt` is deployed and visible in the console.

## Resolved 2026-12-15

The user answered the eight open questions (`odd/tasks/metadata-proxy-blaze.md` S7). Decided as recommended: Q1, Q2, Q4, Q5, Q6. Changed from the recommendation: Q3, Q7, Q8.

1. **Budget amount: US$1** per month on the billing account, filtered to this project. Decided (default).
2. **Google Books fallback: kept**, with the key on the server (`searchBookMetadata`). Decided (default).
3. **Posters: CHANGED.** "Guardar la URL del póster y mostrarlo en la lista": the movie gains an optional `posterUrl`, prefilled from the lookup, editable/clearable, stored in Firestore and shown in the movie list. Planned end to end in design D16 and slices 7 to 9 and 11. Movies already stored without `posterUrl` stay valid (no migration).
4. **Rate limit: 60 requests per hour per user, shared** by both callables (one `metadataRateLimits/{uid}` record). Decided (default).
5. **Two callables** (`searchBookMetadata`, `searchMovieMetadata`). Decided (default).
6. **Region: `europe-southwest1`** for both callables and the kill switch (fallback in D6 for the 1st-gen trigger). Decided (default).
7. **TMDB language: CHANGED to `es-ES`** (Spanish titles). The copy of the app stays English.
8. **Director lookup: CHANGED to none.** "No traer director (menos llamadas a TMDB)": the credits calls are dropped; one TMDB request per search; the lookup prefills title, year and poster only; the director stays manual.
