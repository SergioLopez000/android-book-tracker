# Secrets and credentials

Single inventory of every secret and credential of the project: who owns it, where it lives, who consumes it and when it rotates. The document is host-agnostic and never contains secret values.

## Rules

- Secret values live only in the stores named in the inventory (repository secrets, Secret Manager for the Cloud Functions, environment stores of the hosting provider). Never in the repository, a Dockerfile `ENV`/`ARG`, a workflow file or a log.
- Workflows reference only the secrets allow-listed in `scripts/check-secrets-contract.sh` (`ALLOWED_SECRETS`). Every allow-listed name must have a row in the inventory below.
- The owner of every row is `SergioLopez000`.
- Firebase holds no secret in the repository. The committed `app/google-services.json` is an inert placeholder (project `demo-libros`, zero project number, placeholder API key and OAuth client) that only lets CI compile and test without credentials. The real `google-services.json` lives in `app/src/{debug,release}/`, is git-ignored and is never committed. Firebase client configuration is not a secret by itself; access is enforced by Firestore rules and App Check. CI uses no Firebase credential: the `rules-tests` job runs only against the local emulator with the `demo-libros` project.
- `bash scripts/test-secrets-contract.sh` (local, via lefthook) fails when a `secrets.*` name used by a workflow, or an allow-list entry, is missing from this inventory, or when a required heading is removed.

## Inventory

| Secret | Class | Owner | Scope | Location | Consumers | Rotation | Status |
|---|---|---|---|---|---|---|---|
| `PROJECT_TOKEN` | Classic PAT | `SergioLopez000` | `project` | Repository secret | `board-sync.yml`, `promote.yml`, `token-expiry.yml` | At most 90 days; expiry date: 2027-02-15 (record here on every rotation) | active |
| `GATEKEEPER_APP_ID` | GitHub App ID | `SergioLopez000` | `issues:write`, `pull_requests:write`, `contents:read`, `checks:read` | Repository secret | none | Static App identifier | retired: replaced by the repository variable `GATEKEEPER_CLIENT_ID` (not a secret); delete this secret |
| `GATEKEEPER_PRIVATE_KEY` | GitHub App private key | `SergioLopez000` | GitHub App installation token minting | Repository secret | `promote.yml` | 365 days or on leak | active |
| `GITHUB_TOKEN` | Automatic token | `SergioLopez000` | Per job `permissions:` | Provided by GitHub Actions (referenced as `github.token`) | All workflows | Automatic, per run | active |
| `GOOGLE_BOOKS_API_KEY` | Provider API key | `SergioLopez000` | none | none (removed) | none | n/a | retired: client key and BuildConfig plumbing removed by #29 |
| `ANDROID_RELEASE_KEYSTORE` | Signing keystore | `SergioLopez000` | Release builds | Offline backup plus encrypted store | Release pipeline | Never rotated; compromise procedure below | planned: created by #26 |
| `GOOGLE_BOOKS_SERVER_API_KEY` | Provider API key | `SergioLopez000` | Books API only | Secret Manager (defineSecret) | `searchBookMetadata` | 365 days or on leak | active: created by #29 |
| `TMDB_READ_ACCESS_TOKEN` | Provider read access token | `SergioLopez000` | TMDB read-only API, server side | Secret Manager (defineSecret) | `searchMovieMetadata` | 365 days or on leak | active: created by #29 |

## Environments

- Repository-scoped secrets are used only for CI automation (today `PROJECT_TOKEN` and `GATEKEEPER_PRIVATE_KEY`). The GitHub App Client ID is not a secret and lives in the repository variable `GATEKEEPER_CLIENT_ID` (`vars.GATEKEEPER_CLIENT_ID`).
- Runtime secrets are scoped per environment: `dev` (created by #8) and `staging`, with required reviewers on `staging`.
- If the hosting provider changes, keep the same model: one store per environment, no shared values between `dev` and `staging`.

## Rotation cadence

| Class | Cadence |
|---|---|
| Classic PAT (`PROJECT_TOKEN`) | At most 90 days |
| GitHub App private key (`GATEKEEPER_PRIVATE_KEY`) | 365 days or on leak |
| Database passwords | 180 days or on leak |
| Provider API keys | 365 days or on leak |
| Signing secrets (JWT) | 180 days |
| Android release keystore | Never rotated; if compromised, generate a new key and publish under a new upload key per the store procedure |
| `GITHUB_TOKEN` | Automatic, per run |

### Adding a secret

1. Add its row to the Inventory (owner `SergioLopez000`, scope, location, consumers, rotation, status).
2. If workflows use it, add it to `ALLOWED_SECRETS` in `scripts/check-secrets-contract.sh` in the same change.
3. Give the consuming job the narrowest `permissions:` and keep `e2e-tests` secret-free.
4. Run `bash scripts/test-secrets-contract.sh`.

## Runbook

### On leak or scheduled rotation

1. Create the new value at the provider.
2. Set it in each environment store that holds the old one.
3. Restart or redeploy the consumers.
4. Revoke the old value.
5. Verify the consumer works (health check, workflow run).
6. Record the date in the Inventory row.

### `PROJECT_TOKEN`

1. Generate a new classic PAT with only the `project` scope and an expiry of at most 90 days.
2. Replace the repository secret `PROJECT_TOKEN` (Settings, Secrets and variables, Actions).
3. Revoke the old token.
4. Update the expiry date in the `PROJECT_TOKEN` row and close the expiry reminder issue, if one is open.

### GitHub App (`GATEKEEPER_CLIENT_ID` variable, `GATEKEEPER_PRIVATE_KEY`)

1. Create a dedicated GitHub App owned by `SergioLopez000` with repository permissions `Pull requests: Read & write`, `Issues: Read & write`, `Contents: Read-only`, and `Checks: Read-only`, and install it on `SergioLopez000/android-book-tracker`.
2. Store the App's Client ID (`Iv23…`, on the App's General settings page) in the repository variable `GATEKEEPER_CLIENT_ID` (Settings, Secrets and variables, Actions, Variables) and the generated PEM key in the repository secret `GATEKEEPER_PRIVATE_KEY`. `actions/create-github-app-token` v3 takes it as `client-id`; the numeric App ID input `app-id` is deprecated.
3. On rotation or leak, generate a new private key in the GitHub App settings, update `GATEKEEPER_PRIVATE_KEY`, revoke the old key, and record the rotation date in the Inventory row.

### Server Books key (`GOOGLE_BOOKS_SERVER_API_KEY`)

The Android app holds no provider key. The Cloud Function `searchBookMetadata` is the only consumer; the former client key (`GOOGLE_BOOKS_API_KEY`) is gone from the app and from `local.properties`.

1. Upgrade the Firebase project to Blaze and create the budget alert first (see Spending cap below).
2. Google Cloud Console, APIs & Services, Credentials: create the key in a project owned by `SergioLopez000` and restrict it to the Books API only.
3. Run `firebase functions:secrets:set GOOGLE_BOOKS_SERVER_API_KEY` and paste the value at the prompt (never as an argument).
4. Deploy the functions.
5. TTL policy: `firebase/firestore.indexes.json` declares it on `metadataRateLimits.expiresAt`. If the deploy did not apply it, run `gcloud firestore fields ttls update expiresAt --collection-group=metadataRateLimits --enable-ttl`.
6. App Check: enable the Firebase App Check API (`firebaseappcheck.googleapis.com`) in the Google Cloud project, then register the debug token of each development device in the Firebase console, otherwise debug builds are rejected. With the API disabled, the token exchange fails with 403 `Permission denied on the service` even for a registered token (seen 2026-12-17). A new install generates a new debug token: register it and delete the stale one.
7. Region: the callables and the kill switch run in `europe-southwest1` (`REGION` in `functions/src/config.js`). The 1st-gen Auth `onDelete` trigger `deleteMetadataRateLimit` cannot deploy there (403 on `locations/europe-southwest1` at the first deploy, 2026-12-16), so it runs in `europe-west1` (`AUTH_TRIGGER_REGION`); it only deletes one Firestore document.
   Runtime: 1st gen has no `nodejs24` runtime (`Runtime "nodejs24" is not supported on GCF Gen1`, 2026-12-17) and the runtime is chosen per codebase, so the whole `functions/` codebase deploys on Node 22 (`engines.node` `"22"`, local and CI pin in `functions/.nvmrc`; the repository `.nvmrc` stays on Node 24 for `e2e/` and `firebase/`). Use `nvm use` inside `functions/` before `npm ci` or a deploy. `@firebase/database` (pulled by `firebase-admin`) declares `node >=24.12.0`; npm only warns and the code loads and runs on Node 22. `functions-tests` runs on the pinned Node 22 and checks that `index.js` loads there, so a dependency bump that breaks loading or a tested path on Node 22 fails CI (the Realtime Database APIs are never called). `nodejs22` is decommissioned on 2027-10-31: move the codebase before then.
8. Rotation: add a new secret version, redeploy, verify a search works, then disable the old version. Destroy it only after verification.

### TMDB token (`TMDB_READ_ACCESS_TOKEN`)

Consumer: `searchMovieMetadata` only.

1. Create a TMDB account owned by `SergioLopez000` and request API access.
2. Copy the TMDB read access token (the long Bearer token, not the short API key).
3. Run `firebase functions:secrets:set TMDB_READ_ACCESS_TOKEN` and paste it at the prompt, then deploy.
4. Rotation: add a new secret version, redeploy, verify a movie search works, then disable the old version.
5. Attribution note: the app must show TMDB attribution where its data or posters are shown, as the TMDB terms require (the exact wording is a UI task).

### Spending cap (hard cap on Blaze)

A Cloud Billing budget notifies a Pub/Sub topic; a function then unlinks billing from the project, so the overrun is limited to what accrues before the delayed budget alert fires (see the lag caveat), after which the proxy stops.

- **Budget**: US$1 per month, filtered to the project, publishing to the topic `billing-budget-alerts`.
- **Function**: `disableBillingOnBudget` runs as the service account `billing-killswitch@<project>.iam.gserviceaccount.com`. It needs Project Billing Manager (`roles/billing.projectManager`) on the project and Billing Account Administrator (`roles/billing.admin`) on the billing account, because unlinking needs permission on the account. Only the budget service publishes to the topic.
- **What stops** when billing is disabled: Cloud Functions (every callable and the kill switch itself), Secret Manager reads, Pub/Sub and Eventarc, and Artifact Registry builds. The app falls back to Open Library and manual movie entry. Firestore, Auth and App Check keep running within the no-cost quota (confirm in dev). Google may delete resources after a grace period when billing stays disabled: treat the secrets as possibly lost.
- **Lag caveat**: budget data arrives hours late. The cap is a ceiling on damage, not an instant stop; `maxInstances`, the per-user limit and App Check reduce the risk meanwhile.
- **Re-enable**: in the Console (Billing) link the project to the billing account again, or run `gcloud billing projects link <project> --billing-account=<id>`; raise the budget or wait for the next month (the budget keeps notifying while spend is over it, so relinking with the same amount disables billing again); redeploy the functions and re-set any missing secret.
- **Arming**: the function ships unarmed. With `KILLSWITCH_ARMED` not equal to `true` (default `false`, a plain functions parameter, not a secret) it only logs its decision. Test it with a Pub/Sub message while unarmed, then set `KILLSWITCH_ARMED` to `true` and redeploy to arm it.
  The deploy reads the value from the project-specific env file in `functions/` (the one suffixed with the project id), which wins over the plain one; the example file is only a template. Confirm after the redeploy that the serving revision carries the value: `gcloud run services describe disablebillingonbudget --region europe-southwest1 --format="value(spec.template.spec.containers[0].env)"`.
- **Invoker binding**: the Eventarc push subscription authenticates as `billing-killswitch@`, and the deploy does not grant it Cloud Run Invoker on the function when it runs as a custom service account. Without it every alert is rejected with 403 before the function runs (seen 2026-12-17: 53 unacked messages, no alert ever reached it). Grant it once and check it after each redeploy: `gcloud run services add-iam-policy-binding disablebillingonbudget --region europe-southwest1 --member serviceAccount:billing-killswitch@<project>.iam.gserviceaccount.com --role roles/run.invoker`.
