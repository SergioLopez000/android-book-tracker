# Proposal: Google Books Metadata Proxy

Issue: #29. Inputs: `exploration.md`, `research.md` (rev 2).

## Intent

Google Books needs an identifier, and a key in the APK can be extracted. The client key was never provisioned, so the fallback is off in every build. A server-held key behind an authenticated callable turns the fallback back on and ships no provider key in the app.

## Scope

### In Scope
- `functions/` (JavaScript, 2nd-gen `onCall`). The key is held in Secret Manager via `defineSecret`.
- The callable requires a signed-in user and App Check, applies a per-user rate limit, and calls only the Volumes endpoint with validated, server-built parameters. The key is never logged.
- Android: a callable adapter behind `BookMetadataSource`. Open Library stays direct and primary. Failures degrade to empty results. The `GOOGLE_BOOKS_API_KEY` local.properties/BuildConfig plumbing is removed.
- CI: a gating functions test job, a gating check that no provider key ships in the release APK, and a Dependabot entry for `functions/`.
- `docs/secrets.md` and its contract checker/fixtures are updated together. A runbook covers the server key restricted to the Books API.

### Out of Scope
- Proxying Open Library (its 3 req/s limit would become global from shared egress).
- TMDB (#11), caching (unless needed), the removed backend.

## Capabilities

### New Capabilities
- `metadata-proxy`: the callable's contract (auth, App Check, rate limit, allowlist, input validation, secret handling, error mapping).

### Modified Capabilities
- `book-metadata-lookup`: Google Books fallback goes through the callable, needs a signed-in user, and still degrades gracefully.
- `ci-pipeline`: `ci-gate` needs the functions job and the APK key check. Updates the Secret Inventory Document (server key row and runbook), Dependabot Configuration and the contract checks.
- `firestore-security-rules`: only if design keeps rate-limit state in Firestore (explicit deny plus a rules test).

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

## Risks

| Risk | Likelihood | Mitigation |
|------|------------|------------|
| Blaze plan not enabled at deploy | Med | Prerequisite and runbook. The app degrades to empty results meanwhile |
| App Check rejects debug/sideloaded builds | Med | Register a debug token. Fallback only |
| Proxy abuse or cost | Low | Auth, App Check, rate limit, `maxInstances`, budget alert |
| Secrets contract drift fails `ci-gate` | Med | Doc, checker and fixtures change in one PR |
| Key scan false positives | Low | Positive control |

## Rollback Plan

Revert the chained PRs in reverse order. If the function is deployed, run `firebase functions:delete` on it and disable the secret version. The app keeps working with Open Library only.

## Dependencies

- Firebase Blaze plan (the user confirms before deploy). A Books API key restricted to the Books API.

## Success Criteria

- [ ] The release APK carries no provider key (gating check, with a positive control).
- [ ] Calls with no auth, no App Check, or over the rate limit are rejected by the callable (tested).
- [ ] Google Books results appear when Open Library is empty. Callable failures yield empty results.
- [ ] `ci-gate` requires the functions tests and the key check. Each chained PR stays under 800 lines.
