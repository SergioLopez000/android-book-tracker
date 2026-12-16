# Delta for CI Pipeline

## ADDED Requirements

### Requirement: Functions Test Job
`ci.yml` MUST contain a job `functions-tests` with no `needs`, running on `ubuntu-24.04`, that installs the `functions/` dependencies reproducibly and runs the metadata-proxy test suite without network access to the real provider and without any provider key. It MUST run on every pull request and `dev` push with no path filters, MUST have `permissions: contents: read` only, and MUST NOT reference any `secrets.*` or production Firebase credentials. Its failure MUST fail `ci-gate`.

#### Scenario: Runs on every trigger
- GIVEN a documentation-only PR, or a `dev` push
- WHEN the pipeline starts
- THEN `functions-tests` runs

#### Scenario: Read-only and secret-free
- GIVEN the `functions-tests` job definition
- WHEN its permissions and environment are inspected
- THEN only `contents: read` is granted and no `secrets.*` reference appears

#### Scenario: Broken callable blocks the gate
- GIVEN a change that makes a metadata-proxy test fail
- WHEN the pipeline runs
- THEN `functions-tests` fails and `ci-gate` fails

### Requirement: APK Provider Key Check Job
`ci.yml` MUST contain a job `apk-key-check` with no `needs`, running on `ubuntu-24.04`, that builds the release APK and fails when the release build contains a Google API key. The check scope is: (a) the Google API key pattern (`AIza` followed by 35 key characters) anywhere in the APK contents, except the Firebase client API key (`current_key`) of the `google-services.json` the build used, which is a public client identifier by design and is protected by App Check and security rules, and (b) the absence of the Google Books key name (`GOOGLE_BOOKS_API_KEY`) and of the Google Books endpoint (`googleapis.com/books`) in the release build, and (c) the absence of TMDB credentials in the release build: the TMDB token name (`TMDB_READ_ACCESS_TOKEN`), the TMDB API host (`api.themoviedb.org`) and a JWT-shaped read-access token (`eyJ` followed by at least 20 token characters, a dot, and more token characters). The TMDB image host `image.tmdb.org` is the allowed poster host and MUST NOT be flagged. The check MUST include a positive control: it MUST demonstrate that the scan detects a known planted key marker, so that a scan that can never match does not pass. It MUST run on every pull request and `dev` push with no path filters, MUST have `permissions: contents: read` only, and MUST NOT reference any `secrets.*`. Its failure MUST fail `ci-gate`.

#### Scenario: Clean APK passes
- GIVEN a release APK with no provider key
- WHEN `apk-key-check` runs
- THEN it succeeds

#### Scenario: Key in the APK fails
- GIVEN a release APK containing a provider API key
- WHEN `apk-key-check` runs
- THEN it fails and `ci-gate` fails

#### Scenario: Firebase client key is not flagged
- GIVEN a release APK whose only `AIza` match is the `current_key` of the `google-services.json` the build used
- WHEN `apk-key-check` runs
- THEN it succeeds

#### Scenario: Key name or endpoint in the APK fails
- GIVEN a release APK containing the `GOOGLE_BOOKS_API_KEY` name or the Google Books endpoint
- WHEN `apk-key-check` runs
- THEN it fails and `ci-gate` fails

#### Scenario: TMDB credential or API host in the APK fails
- GIVEN a release APK containing `TMDB_READ_ACCESS_TOKEN`, `api.themoviedb.org` or a JWT-shaped token
- WHEN `apk-key-check` runs
- THEN it fails and `ci-gate` fails

#### Scenario: TMDB image host is not flagged
- GIVEN a release APK whose only TMDB reference is `image.tmdb.org`
- WHEN `apk-key-check` runs
- THEN it succeeds

#### Scenario: Positive control proves the scan can match
- GIVEN the scan is run against a fixture containing a known key marker
- WHEN `apk-key-check` runs its positive control
- THEN the scan reports a match, and the job fails if it does not

#### Scenario: Read-only and secret-free
- GIVEN the `apk-key-check` job definition
- WHEN its permissions and environment are inspected
- THEN only `contents: read` is granted and no `secrets.*` reference appears

### Requirement: Gate Composition Contract Check
A static check in `scripts/`, with a self-test harness covering one passing and one failing fixture per rule, MUST verify that `ci.yml` defines `functions-tests` and `apk-key-check`, that each has no `needs`, `contents: read` permissions and no `secrets.*`, and that `ci-gate` depends on exactly the gating jobs. The check MUST run through the lefthook hooks (gate composition is a local hook concern, not a CI job) and MUST NOT be added to `ci.yml` as a job or step.

#### Scenario: Compliant workflow passes
- GIVEN a `ci.yml` with both new jobs and a `ci-gate` that needs them
- WHEN the static check runs
- THEN it passes

#### Scenario: New job missing from ci-gate
- GIVEN a `ci.yml` whose `ci-gate` does not list `functions-tests` or `apk-key-check`
- WHEN the static check runs
- THEN it fails naming the missing job

#### Scenario: New job references a secret
- GIVEN a `ci.yml` where `functions-tests` or `apk-key-check` references `secrets.*`
- WHEN the static check runs
- THEN it fails naming the job

#### Scenario: Runs through lefthook
- GIVEN the lefthook configuration
- WHEN its hooks are inspected
- THEN the gate composition check is invoked by a lefthook hook AND `ci.yml` contains no step or job that runs it

#### Scenario: Self-test covers both outcomes
- GIVEN the self-test harness for the check
- WHEN it runs
- THEN it exits 0 and shows each rule failing on a violating fixture and passing on a clean one

## MODIFIED Requirements

### Requirement: Single Required Check (ci-gate)
CI MUST define a job named exactly `ci-gate` that runs with `if: always()`, depends only on `unit-tests`, `secret-scan`, `rules-tests`, `functions-tests` and `apk-key-check` (the gating jobs; `report` is not gating), and succeeds only if all five succeeded. A skipped or failed gating job MUST make `ci-gate` fail. A failure of the `report` job alone MUST NOT fail `ci-gate`. The job name MUST NOT change, as it is the sole required status check for the `dev` ruleset.
(Previously: depended only on `unit-tests`, `secret-scan` and `rules-tests`.)

#### Scenario: Everything green
- GIVEN `unit-tests`, `secret-scan`, `rules-tests`, `functions-tests` and `apk-key-check` succeeded
- WHEN `ci-gate` evaluates
- THEN it succeeds

#### Scenario: Test failure
- GIVEN `unit-tests` failed
- WHEN `ci-gate` evaluates
- THEN it fails

#### Scenario: Secret scan failure
- GIVEN `unit-tests` succeeded and `secret-scan` failed or was skipped
- WHEN `ci-gate` evaluates
- THEN it fails

#### Scenario: Rules tests failure
- GIVEN the other gating jobs succeeded and `rules-tests` failed or was skipped
- WHEN `ci-gate` evaluates
- THEN it fails

#### Scenario: Functions tests failure
- GIVEN the other gating jobs succeeded and `functions-tests` failed or was skipped
- WHEN `ci-gate` evaluates
- THEN it fails

#### Scenario: APK key check failure
- GIVEN the other gating jobs succeeded and `apk-key-check` failed or was skipped
- WHEN `ci-gate` evaluates
- THEN it fails

#### Scenario: Report outage
- GIVEN all gating jobs passed but `report` failed (e.g. Pages push error)
- WHEN `ci-gate` evaluates
- THEN it succeeds

#### Scenario: Needs are exactly the gating jobs
- GIVEN `ci.yml`
- WHEN the `needs` of `ci-gate` are read
- THEN they are exactly `unit-tests`, `secret-scan`, `rules-tests`, `functions-tests` and `apk-key-check`, and `actionlint` exits 0

### Requirement: Out of Scope Boundaries
The pipeline MUST NOT include SonarCloud or any paid tooling, quality gates (spotless, lint, detekt, commit-msg, tsc) in CI, `workflow_run` based comments for fork PRs, or a Robolectric version upgrade, and this capability MUST NOT redefine gate semantics owned by `code-quality-gates`. It MUST NOT add Trivy or gitleaks beyond the existing `secret-scan` job. Permitted jobs in `ci.yml` are `unit-tests`, `e2e-tests`, `secret-scan`, `rules-tests`, `functions-tests`, `apk-key-check`, `report` and `ci-gate`; no other jobs are. The `e2e-tests` job MUST NOT be a dependency of `ci-gate` until a later change makes it gating.
(Previously: `functions-tests` and `apk-key-check` were not permitted jobs.)

#### Scenario: Only expected jobs
- GIVEN the merged workflows
- WHEN their jobs are listed
- THEN `ci.yml` has only `unit-tests`, `e2e-tests`, `secret-scan`, `rules-tests`, `functions-tests`, `apk-key-check`, `report` and `ci-gate`, and the other workflows are only CodeQL analysis, cleanup, promote, board sync and the `PROJECT_TOKEN` expiry reminder

#### Scenario: No forbidden tooling
- GIVEN the merged workflows
- WHEN their steps are inspected
- THEN none run SonarCloud, Trivy, an additional gitleaks scan or quality static analysis; the only test suites beyond unit are the e2e suite, the rules tests and the functions tests

### Requirement: Dependabot Configuration
`.github/dependabot.yml` MUST configure version updates for the `gradle` ecosystem (root directory only), the `npm` ecosystem for `/e2e` and for `/functions`, and `github-actions`, weekly, with `target-branch: dev`, commit-message prefixes `build` (gradle, npm) and `ci` (github-actions) with `include: scope`, grouped updates, and a bounded open-PR limit. Dependabot security updates and vulnerability alerts MUST be enabled. Because security-update PRs target `main`, the README MUST document retargeting them to `dev` by hand.
(Previously: the `npm` ecosystem covered only `/e2e`.)

#### Scenario: Config valid and scoped
- GIVEN `.github/dependabot.yml`
- WHEN it is parsed
- THEN every ecosystem entry is weekly, targets `dev`, uses the stated prefixes, is grouped, and sets an open-PR limit

#### Scenario: Root Gradle covered
- GIVEN `.github/dependabot.yml`
- WHEN its `gradle` entries are read
- THEN exactly one entry exists and its directory is `/`

#### Scenario: npm e2e covered
- GIVEN `.github/dependabot.yml`
- WHEN its `npm` entry for e2e is read
- THEN it has directory `/e2e`, is weekly and targets `dev`

#### Scenario: npm functions covered
- GIVEN `.github/dependabot.yml`
- WHEN its `npm` entry for functions is read
- THEN it has directory `/functions`, is weekly, targets `dev` and uses the `build` prefix with `include: scope`

#### Scenario: Security features enabled
- GIVEN the repository settings
- WHEN they are inspected after the admin step
- THEN vulnerability alerts and Dependabot security updates are enabled

#### Scenario: Retargeting documented
- GIVEN the README
- WHEN a maintainer reads the Dependabot section
- THEN it states that security PRs target `main` and must be retargeted to `dev`

### Requirement: Secret Inventory Document
`docs/secrets.md` (in English) MUST exist and MUST list every secret and credential with its owner, scope, storage location and rotation policy. The owner of every row MUST be `SergioLopez000`. Rows for secrets that do not yet exist MUST use the repository status convention `planned: created by #N` (for example `planned: created by #26`), naming the change that creates them (`#8` or `#29` within this scope). The document MUST describe the Environments model (`dev` and `staging`, with `dev` created by #8), a rotation runbook (create the new value, set it in each environment, restart or redeploy, revoke the old value, verify), per-class rotation cadence, a runbook for the server-held Google Books key, and a runbook for the TMDB read-access token and for the spending cap (Blaze plan, budget, Pub/Sub topic, kill-switch service account, re-enabling billing). The `TMDB_READ_ACCESS_TOKEN` row MUST state that the token lives in Secret Manager, is read only by `searchMovieMetadata`, and has the status `planned: created by #29`. The `GOOGLE_BOOKS_SERVER_API_KEY` row MUST state that the key lives in Secret Manager, is read only by the metadata-proxy callable, is restricted to the Books API, and has the status `planned: created by #29`. The `GOOGLE_BOOKS_API_KEY` client row MUST state that the client key is retired and that the BuildConfig plumbing for it is removed by #29; it MUST NOT describe a client-side Google Books key as a current credential. The document MUST NOT retain the "not provisioned" or "superseded" wording. The document MUST remain host-agnostic and MUST NOT contain secret values. The contract checker and its fixtures MUST be updated in the same change so they accept this wording and reject the removed wording.
(Previously: the Google Books key row stated that no client key exists (not provisioned), that the row is superseded by `GOOGLE_BOOKS_SERVER_API_KEY` (#29), and that the runbook warns about an Android-app restriction.)

#### Scenario: Row fields complete
- GIVEN any row of the inventory
- WHEN it is read
- THEN it has owner `SergioLopez000`, scope, location and rotation policy

#### Scenario: Planned rows marked
- GIVEN a secret that does not exist yet
- WHEN its row is read
- THEN it is marked planned and names #8 or #29 as its creator

#### Scenario: Runbook and cadence present
- GIVEN `docs/secrets.md`
- WHEN its sections are listed
- THEN it has the Environments model, the rotation runbook and a rotation cadence per secret class

#### Scenario: Server key row present
- GIVEN the `GOOGLE_BOOKS_SERVER_API_KEY` row
- WHEN it is read
- THEN it names Secret Manager as the location, the metadata-proxy callable as the only consumer, the Books API restriction, and the status `planned: created by #29`

#### Scenario: TMDB token row present
- GIVEN the `TMDB_READ_ACCESS_TOKEN` row
- WHEN it is read
- THEN it names Secret Manager as the location, `searchMovieMetadata` as the only consumer, and the status `planned: created by #29`

#### Scenario: Spending cap runbook
- GIVEN the runbook entry for the spending cap
- WHEN it is read
- THEN it covers the Blaze upgrade, the budget and Pub/Sub topic, the service account permissions, what stops when billing is disabled, and how to re-enable billing

#### Scenario: Client key row states retirement
- GIVEN the `GOOGLE_BOOKS_API_KEY` row
- WHEN it is read
- THEN it states the client key is retired with the BuildConfig plumbing removed by #29, and carries no "not provisioned" or "superseded" wording

#### Scenario: Old wording removed
- GIVEN `docs/secrets.md`
- WHEN it is searched for the previous "not provisioned" client key wording and the "superseded" wording
- THEN neither appears

#### Scenario: Server key runbook
- GIVEN the runbook entry for the server key
- WHEN it is read
- THEN it covers creating the key restricted to the Books API, storing it in Secret Manager, rotating it, and disabling the old secret version

#### Scenario: Checker and fixtures stay in sync
- GIVEN the updated `docs/secrets.md`
- WHEN `scripts/check-secrets-contract.sh` and its self-test `scripts/test-secrets-contract.sh` run
- THEN both exit 0, the checker passes on the updated document, and a fixture with the removed wording, or without the server key row or the TMDB token row, fails
