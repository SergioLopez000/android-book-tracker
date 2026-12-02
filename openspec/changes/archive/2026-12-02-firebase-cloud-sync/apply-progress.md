# Apply progress: firebase-cloud-sync

## Slice B (backend deletion): B.1.1-B.3.1 complete; B.3.2 (commit/PR) left to the orchestrator
- RED: `test -e backend` succeeded; workflow grep empty; `backend/` grep listed 8 hits (README, build.gradle.kts, .gitignore, 3 scripts, kover fixture, image smoke). Secrets contract scripts green at baseline.
- GREEN: removed `backend/`, 3 backend-only scripts; edited lefthook.yml, build.gradle.kts, .gitignore, issue templates, docs/secrets.md (GOOGLE_BOOKS_API_KEY row untouched), README.md, openspec/config.yaml.
- Checks: absence checks pass; actionlint, shellcheck, secrets/e2e/kover scripts, `:app:testDebugUnitTest`, `spotlessCheck`, detekt CLI all exit 0 (no `detekt` Gradle task exists; it is the brew CLI).

## Slice 0 (build spike and STOP gate): 0.1.1-0.3.3 complete; 0.3.4 (commit/PR) left to the orchestrator
Mode: Strict TDD. Work unit: slice 0. Review size: about 212 reviewed lines (37 modified + 175 new), plus generated `firebase/package-lock.json` (8056 lines, not reviewed).

### TDD Cycle Evidence
| Task | Test file | Layer | Safety net | RED | GREEN | TRIANGULATE | REFACTOR |
|------|-----------|-------|------------|-----|-----|-------------|----------|
| 0.1.1 / 0.2.x | `app/src/test/.../data/firebase/FirebaseSpikeTest.kt` | Unit (Robolectric) | 128/128 baseline (`:app:testDebugUnitTest` exit 0) | Written; `compileDebugUnitTestKotlin` failed with `Unresolved reference 'FirebaseApp'` (no dependency) | 2/2 pass after BoM, plugin and placeholder | 2 cases (project id; key not `AIza`, package name) | None needed |
| 0.1.2 | `app/src/test/.../data/firebase/FirestoreOfflineSpikeTest.kt` | Integration (Firestore emulator, skipped without `FIRESTORE_EMULATOR_HOST`) | N/A (new) | Written; compile failure (no dependency), then two real emulator failures (`Tasks.await` on main thread; `useEmulator` after init) | 2/2 pass on the emulator | 2 cases (offline set + cache read; ack after `enableNetwork()`) | Replaced blocking await with a looper-draining await; named FirebaseApp per test |

### Work Unit Evidence
| Evidence | Value |
|---|---|
| Focused test command and result | `./gradlew :app:testDebugUnitTest --tests '*FirebaseSpikeTest'`: 2 tests, 0 failures. Full suite: 130 tests, 0 failures, 2 skipped (emulator-gated) without the emulator |
| Runtime harness | `JAVA_HOME=<jdk21> firebase/node_modules/.bin/firebase emulators:exec --only firestore --project demo-libros <scratchpad>/inner.sh` where inner.sh resets `JAVA_HOME` to JDK 17 and runs `./gradlew :app:cleanTestDebugUnitTest :app:testDebugUnitTest --tests '*FirestoreOfflineSpikeTest' --no-build-cache`: script exit 0, 2 tests, 0 failures, 0 skipped |
| Rollback boundary | Revert `gradle/libs.versions.toml`, `build.gradle.kts`, `app/build.gradle.kts`, `app/google-services.json`, `.gitignore` entries and `app/src/test/.../data/firebase/`; `firebase/` is independent |

### STOP gate (0.3.1)
- (a) PASS: `com.google.gms.google-services` 4.6.0 applies on AGP 9.5.3; `./gradlew :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest` BUILD SUCCESSFUL (`processDebugGoogleServices` and `processReleaseGoogleServices` ran).
- (b) PASS: offline `set()` returns an incomplete Task, cache read returns the value, ack arrives after `enableNetwork()`.
- (c) PASS: a dummy `app/src/debug/google-services.json` (project id `dummy-debug-override`) won for debug (`processDebugGoogleServices` values.xml), release kept `demo-libros`; after removing the dummy, debug returned to `demo-libros`. The path is gitignored.
- (d) PASS locally: `gitleaks dir app/google-services.json` and `gitleaks dir .` (v8.30.1, same as CI) report no leaks; positive control with an `AIza...` key in a scratch copy is flagged. The CI `secret-scan` run remains the final confirmation.
- 0.3.2 PASS: `list` on `invites` constrained by `listId == X` is allowed for a member under `resource.data.listId`; 6/6 cases. Command (throwaway, scratchpad `rules-spike/`, `@firebase/rules-unit-testing` installed only there): `JAVA_HOME=<jdk21> firebase/node_modules/.bin/firebase emulators:exec --only firestore --project demo-libros "node invites.test.js"`. No fallback needed; slices 3a/4a/4c unchanged.

### Decisions and notes
- Versions: Firebase BoM 35.2.0, google-services 4.6.0, androidx.credentials and credentials-play-services-auth 1.6.0, googleid 1.2.1, kotlinx-coroutines-play-services 1.11.0 (shares the coroutines version). `credentials-play-services-auth` was added beyond the task list because Credential Manager needs it on API below 34.
- `firebase-appcheck-debug` is `debugImplementation`; Play Integrity is `implementation`.
- Emulator needs JDK 21 (firebase-tools 15.x refuses older); Gradle stays on JDK 17 by resetting `JAVA_HOME` inside the `emulators:exec` script. No `firebase.json` was created (emulator defaults suffice); it stays in slice 3a.
- `firebase/package.json` (firebase-tools 15.37.0) was brought forward from slice 3a by the orchestrator; 3a adds `@firebase/rules-unit-testing`.
- Gates: `./gradlew spotlessCheck :app:lintDebug`, detekt CLI, `bash scripts/test-e2e-ci-config.sh`, `bash scripts/test-secrets-contract.sh` all exit 0.
- New untracked files from this slice: `app/google-services.json`, `app/src/test/java/com/librosleidos/data/firebase/FirebaseSpikeTest.kt`, `app/src/test/java/com/librosleidos/data/firebase/FirestoreOfflineSpikeTest.kt` (plus the orchestrator's `firebase/package.json` and `firebase/package-lock.json`).
- Deviations from design: none. Open Questions 1 and 2 resolved in design.md.

## Slice 1a (string ids in domain and data): 1a.1.1-1a.3.2 complete; 1a.3.3 (commits) left to the orchestrator
Mode: Strict TDD. Work units: (1) `refactor(domain): use string book ids and a pure filterAndSort`, (2) `refactor(data): move Room to string primary keys`. All changes are uncommitted. Review size: 513 added + 332 deleted lines across 35 tracked files (includes the generated `app/schemas/.../2.json`, 77 lines, and the deleted v1 schema); `git diff --stat` shows test files carry 329 added / 230 deleted.

### TDD Cycle Evidence
| Task | Test file | Layer | Safety net | RED | GREEN | TRIANGULATE | REFACTOR |
|------|-----------|-------|------------|-----|-------|-------------|----------|
| 1a.1.1 / 1a.2.1 | `test/domain/model/BookQueryTest.kt` | Unit (pure) | 130/130 baseline (2 emulator-gated skipped) | Written; compile failed with unresolved `filterAndSort` | 9/9 pass | 9 cases (date and rating sort, title then id ties, boundary filters, AND, identical date+title, empty and fully-filtered) | None needed |
| 1a.1.2 / 1a.2.2 | `test/domain/usecase/SaveBookUseCaseTest.kt` (+ `FakeBookRepository`) | Unit | 7/7 | Written (injected `newId`, edit keeps id, same-title two ids, default UUID); compile failed | Pass | 4 new cases + 7 existing | Fake now reuses `filterAndSort` |
| 1a.1.3 / 1a.2.2 | `GetBookByIdUseCaseTest`, `DeleteBookUseCaseTest`, `GetBooksUseCaseTest` | Unit | 2/2, 2/2, 4/4 | Updated to String ids; compile failed | Pass | unknown id returns null; new GetBooks case for the id tie-break | None needed |
| 1a.1.4 / 1a.2.3 | `test/data/local/{BookDaoTest,BookMapperTest,BookRepositoryImplTest}.kt` | Integration (Room in-memory, Robolectric) + unit | DAO 12, mapper 4, repo 6 | Written; 54 compile errors (`observeAll`, String ids) | Pass | mapper case with `-` and `_`; repo tie-break by title then id; upsert replace | DAO reduced to `observeAll`/`findById`/`upsert`/`deleteById`: sort and filter now live in `filterAndSort` |
| 1a.3.1 | `BookQueryTest` | Unit | n/a | n/a | Pass | identical date+title id tie-break and empty list (included above) | n/a |
| 1a.3.2 | n/a | Gates | n/a | n/a | n/a | n/a | spotlessApply applied once (one wrapped line); no dead Long helpers remain |

### Work Unit Evidence
| Evidence | Value |
|---|---|
| Focused test command and result | `./gradlew :app:testDebugUnitTest`: 136 tests, 0 failures, 2 skipped (emulator-gated spike), exit 0 |
| Runtime harness | N/A for a runtime boundary beyond Room under Robolectric: DAO and repository tests run a real in-memory Room v2 database |
| Gates | `./gradlew spotlessCheck` exit 0; `detekt --input <changed .kt> --config config/detekt/detekt.yml --build-upon-default-config --baseline config/detekt/baseline.xml` exit 0 |
| Rollback boundary | Domain unit: `domain/**` (Book, BookQuery, port, use cases) and domain tests. Data unit: `data/local/**`, `AppContainer` `fallbackToDestructiveMigration`, `app/schemas/`, data tests. UI compile fixes (below) revert with them |

### Decisions and deviations
- `BookRepository.save` now returns `Unit` (id is client-generated); `SaveBookOutcome.Saved(id: String)`.
- `BookRepositoryImpl` reads `BookDao.observeAll()` and applies `filterAndSort` (D3); the two sorted DAO queries were removed, so Room ordering and the Firestore adapter (3b) share one tie-break rule. `GetBooksUseCase` is unchanged: it still delegates to the repository, which applies `filterAndSort`.
- `fallbackToDestructiveMigration(dropAllTables = true)` is set in `AppContainer` where the database is built (outside the slice file list, necessary for the Room v2 requirement).
- `app/schemas/.../1.json` removed; `2.json` generated by KSP.
- Minimal compile fixes outside slice 1a's list (overlap with 1b noted): `MainActivity.kt` (nullable `StringType` arg, `NO_BOOK_ID` removed: this IS 1b.2.1), `ui/edit/{BookEditUiState,BookEditViewModel}.kt` and `di/AppContainer.kt` factory type (`Long?` to `String?`), `ui/list/{BookListViewModel,BookListUiState,BookListTags,BookListRoute,BookListScreen}.kt` (`Long` to `String`, removed null-id branches), and existing UI tests `BookEditScreenTest`, `BookEditViewModelTest`, `BookListScreenTest`, `BookListViewModelTest`, `testDebug/.../E2eRootDebugTest.kt` (literals only). 1b still owns: `NotFound` state, new tests (1b.1.x), e2e `tags.ts`.

### Slice 1a addendum: e2e tags accept string ids (1b.1.4, 1b.2.4 pulled forward)

Reason: with UUID ids, `LIST_ITEM_PATTERN` `^book_list_item_(\d+)$` no longer matched any list item, so the `e2e-tests` CI job would fail on the slice 1a PR. The user chose to pull the tag fix into slice 1a.

| Task | Test file | Layer | Safety net | RED | GREEN | TRIANGULATE | REFACTOR |
|------|-----------|-------|------------|-----|-------|-------------|----------|
| 1b.1.4 / 1b.2.4 | `e2e/src/pages/tags.test.ts` | Unit (`node --test`, Node 24.22.3) | 20/20 before edits | 2 of 20 failed: the string-id pattern and selector source cases | 20/20 after `tags.ts` (`[A-Za-z0-9_-]+`, `item`/`removeButton` take `string`) and `bookList.page.ts` (`itemIdByTitle` returns `string`) | UUID, `a_b-1` and numeric ids accepted; empty, space, dot, wrong prefix rejected; selector equals the pattern source without the capture group | None needed |

Gates: `npm run test:unit` 20/20, `npm run typecheck` exit 0, `bash scripts/test-e2e-ci-config.sh` exit 0. The Appium run itself was not executed locally; the CI `e2e-tests` job is the confirmation.

## Slice 1b (string ids in UI, navigation and e2e tags): 1b.1.1-1b.3.1 complete; 1b.3.2 (commits) left to the orchestrator
Mode: Strict TDD. All changes uncommitted. 162 added / 2 deleted lines in 8 files (4 production, 4 test), no e2e or lint-baseline changes. Suite: 144 tests, 0 failures (136 before; 8 new).

| Task | Test file | Safety net | RED | GREEN | TRIANGULATE |
|------|-----------|------------|-----|-------|-------------|
| 1b.1.1 / 1b.2.2 | `ui/edit/BookEditViewModelTest` | 136/136 | Real RED: compile failed, no `BookEditUiState.notFound` | `notFound` state set when the id is unknown; `onSaveRequested` returns early when `notFound` | unknown id, existing id (no NotFound), save on NotFound writes nothing, save keeps a UUID id |
| 1b.1.2 / 1b.2.2 | `ui/edit/BookEditScreenTest` | same | Real RED: `NOT_FOUND`, `NOT_FOUND_BACK_BUTTON` tags and `notFound` unresolved | `NotFoundContent` (message + Back) replaces the form; strings hardcoded like the rest of the screens | form and Save absent; Back invokes `onCancelRequested` |
| 1b.1.3 / 1b.2.3 | `ui/list/BookListViewModelTest`, `BookListScreenTest` | same | No RED possible: slice 1a already moved list code and tags to String; characterization tests pass against existing code | none needed | UUID and `a_b-1` ids produce item/remove tags; remove with a UUID requests delete with that id; VM delete passes the full UUID |
| 1b.2.1 | (route) | n/a | Slice 1a already implemented the nullable `StringType` edit route and deleted `NO_BOOK_ID`; no new test added (nav glue, covered by the smoke test) | done in 1a | n/a |
| 1b.3.1 | e2e `tags.test.ts` | 20/20 | n/a | n/a | UUID, hyphen and underscore ids already covered in slice 1a; no e2e files touched |

Gates: `:app:testDebugUnitTest` 144/0, `spotlessCheck`, `:app:lintDebug`, detekt CLI (changed files) all exit 0; e2e `typecheck` exit 0. Appium suite not run locally.
Design: D11 realized as `notFound: Boolean` on `BookEditUiState` (not a sealed type) to keep the existing data-class shape.

## Slice 2a (AuthGateway, auth gate, `e2e` build type): 2a.1.1-2a.3.2 complete; 2a.3.3 (commits) left to the orchestrator
Mode: Strict TDD. All changes uncommitted. Review size: 830 added + 34 deleted = 864 changed lines across 32 files (excluding openspec; no generated files), over the 800 budget; about 426 of the added lines are tests and 79 are the new proof script plus CI/script edits. Not compressed to fit (see risks). Suite: 165 tests, 0 failures, 2 skipped (emulator-gated), up from 144 (21 new).

### TDD Cycle Evidence
| Task | Test file | Layer | Safety net | RED | GREEN | TRIANGULATE | REFACTOR |
|------|-----------|-------|------------|-----|-------|-------------|----------|
| 2a.1.1 / 2a.2.1 | `test/data/firebase/FirebaseAuthGatewayTest` | Unit (fake `AuthRemote`, Turbine) | 144/144 baseline | Real RED: compile failed, unresolved `AuthState`, `AuthRemote`, `FirebaseAuthGateway` | 6/6 | SignedOut then SignedIn; replay to a new collector; sign-out; user switch; consecutive duplicates dropped (mutation check: removing `distinctUntilChanged` fails that test); listener unregistered on cancel | None needed |
| 2a.1.2 / 2a.2.4 | `test/ui/auth/AuthGateTest` (activity under `SmokeTestApp`), `AuthGateContentTest` (composable) | Robolectric | same | Real RED: unresolved `SmokeTestApp`, `AuthGate`, `SignInTags` | 3 + 5 pass | signed-in shows list not sign-in; flip to signed-out; sign in again; cold start signed-out; no emission shows neither; user switch a to b; signed-in then signed-out | None needed |
| 2a.1.3 | `test/MainActivitySmokeTest` (+ `E2eRootDebugTest` first class) | Robolectric | same | Real RED: unresolved `SmokeTestApp` | pass under `SmokeTestApp` (real Room, fake auth) | n/a | None needed |
| 2a.1.4 / 2a.2.3 | `test/e2e/InMemoryServicesTest`, `E2eAppSmokeTest` | Unit + Robolectric | same | Real RED: unresolved `InMemoryAuthGateway`, `InMemoryBookRepository` | 6 + 1 pass | default signed-in as `e2e-test-user`; sign-out then `signInAs`; starts signed out; book round trip; delete and unknown id null; save with same id replaces; real `E2eApp` shows the empty library and no sign-in | None needed |
| 2a.1.5 / 2a.2.2 / 2a.2.3 | `scripts/test-release-no-e2e-wiring.sh` | Build proof | n/a | `./gradlew :app:assembleE2e` failed (task not found) and the new script failed on the missing e2e tasks | script passes: no `E2eApp`/`InMemory*` in main, debug, release sources, classes or merged manifests; e2e manifest and classes are the positive control; release manifest declares `LibrosLeidosApp` | n/a | None |
| 2a.2.5 | `e2e/src/support/config.test.ts`, `scripts/test-e2e-ci-config.sh` | Unit + static | 20/20 e2e unit | Real RED: 1 of 20 failed (APK path), 2 ci-config checks failed (`assembleE2e`, no `assembleDebug`) | 20/20, ci-config exit 0, `actionlint` exit 0 | n/a | n/a |
| 2a.3.1 | (included above) | | | | | cold-start (no-emission) and user switch covered; the Appium happy path cannot run locally (no device), CI `e2e-tests` on `assembleE2e` is the confirmation | |
| 2a.3.2 | n/a | Gates | n/a | n/a | n/a | n/a | `spotlessApply` applied once (import order, one wrapped line) |

### Work Unit Evidence
| Evidence | Value |
|---|---|
| Focused test command and result | `./gradlew :app:testDebugUnitTest`: 165 tests, 0 failures, 2 skipped (emulator-gated spike), exit 0 |
| Runtime harness | Robolectric launches `MainActivity` under `SmokeTestApp` and the real `E2eApp`; `bash scripts/test-release-no-e2e-wiring.sh` builds release, debug and e2e and inspects classes and merged manifests. Appium suite not run locally (no device); CI `e2e-tests` is the confirmation |
| Gates | `:app:assembleE2e`, `:app:assembleRelease`, `spotlessCheck`, `:app:lintDebug` (no new issues, baseline untouched), detekt CLI on changed files, `actionlint`, `shellcheck scripts/*.sh`, `bash scripts/test-e2e-ci-config.sh`, `bash scripts/test-secrets-contract.sh`, e2e `npm run test:unit` 20/20 and `npm run typecheck` (Node 24.22.3): all exit 0 |
| Rollback boundary | Unit 1: auth domain/data/di/ui, manifest placeholder, in-memory classes and their tests. Unit 2: `e2e` build type, `E2eApp`, CI, e2e config/README, proof script |

### Decisions and deviations
- `CloudServices(auth, bookRepository: BookRepository? = null)` is what `cloudServices()` returns. `null` means the container builds the Room repository (books stay in Room until 3b/3c); the Room database is now `by lazy`, so the in-memory wiring never opens Room.
- `AuthGateway` has `authState` and `suspend signOut()` only; sign-in contracts come in 2b. `AuthRemote` exposes `addAuthStateListener(listener): AutoCloseable` and `signOut()`; `FirebaseAuthRemote` is untested SDK glue.
- Sign-in shell is `SignInScreen` with tag `sign_in_screen`; `AuthGate` shows nothing until the first auth emission and keys the signed-in content by uid.
- In-memory classes live in `app/src/e2e/java`. The `e2e` source set also compiles `src/debug/java` (real `e2eRoot`), and the unit-test source set compiles `src/e2e/java` (both via `kotlin.directories`) so `:app:testDebugUnitTest` covers the wiring; they never enter debug or release APKs (verified by the proof script).
- `processE2eGoogleServices` works with the root placeholder `app/google-services.json` unchanged (the e2e build uses the same applicationId); no variant file was needed.
- Outside the listed files: `README.md` section 5 (Spanish, e2e APK), `openspec/config.yaml` (verify rule for the new script, openspec-only), new `scripts/test-release-no-e2e-wiring.sh` wired into the `e2e-tests` job, `E2eRootDebugTest` now uses `SmokeTestApp`.
- `firebase-appcheck-debug` stays `debugImplementation`; the `e2e` variant needs its own entry when App Check wiring lands (3b).

## Slice 2b (sign-in UI and password reset): PARTIAL, first half (logic and data) done; STOPPED at the review budget
Mode: Strict TDD. All changes uncommitted. Done: 2b.1.1, 2b.1.2, 2b.1.3, 2b.2.1, 2b.2.2, 2b.2.4. NOT done: 2b.1.4 (SignInScreen test), 2b.2.3 (screens, strings, tags, gate wiring), 2b.3.1 (final gate run; the **[USER]** Firebase console step is left for the human), 2b.3.2 (commit, orchestrator). Reason: this half alone is 1011 added + 35 deleted = 1046 changed lines (620 tests), over the 800 budget before the UI half (about 400 more lines). Not compressed to fit. Suite: 204 tests, 0 failures, 2 skipped (was 165; 39 new).

### TDD Cycle Evidence
| Task | Test file | Layer | Safety net | RED | GREEN | TRIANGULATE | REFACTOR |
|------|-----------|-------|------------|-----|-------|-------------|----------|
| 2b.1.1 / 2b.2.1 | `ui/auth/SignInViewModelTest` (+ `FakeAuthGateway`) | Unit (JVM, fake gateway) | 165/165 | Real RED: compile failed (`AuthResult`, `AuthFailure`, `SignInError`, `SignInViewModel` unresolved) | 16/16 | success; wrong password and unknown email give one INVALID_CREDENTIALS; network; unknown; empty email and empty password; malformed email; edit clears error; second submit (sign-in, register, Google) ignored while loading; register success, weak password, email in use, malformed email; Google success, repeated cancel, failure | None needed |
| 2b.1.2 / 2b.2.1 | `ui/auth/PasswordResetViewModelTest` | Unit | same | Real RED (same compile failure) | 8/8 | prefill; valid sends and SENT; unknown email gives the same SENT; malformed and empty rejected without a call; network keeps screen; unknown failure; edit clears status; second request while loading ignored | None needed |
| 2b.1.3 / 2b.2.2 | `data/firebase/GoogleCredentialSourceTest` (+ `FakeGoogleProvider`, `FakeAuthRemote`) | Unit (fake credential provider) | `FirebaseAuthGatewayTest` 6/6 | Real RED (compile) | 5/5 | two tokens; Firebase failure passed through; cancel gives Cancelled and no Firebase call; repeated cancel x3; provider failure gives Failure(Unknown) | None needed |
| 2b.2.1 | `data/firebase/FirebaseAuthGatewayTest` (+2), `FirebaseAuthErrorMappingTest` (6, Robolectric: SDK exceptions call `TextUtils`) | Unit | 6/6 | Real RED (compile) | 8/8 and 6/6 | delegation of sign-in, register, reset, Google; six SDK error classes (weak password checked before invalid credentials) | None needed |
| 2b.2.4 | `e2e/InMemoryServicesTest` (+2) | Unit | 6/6 | Real RED (compile) | 8/8 | email sign-in and register derive the uid from the email; reset leaves the state; Google signs in as the test user | None needed |

### Work Unit Evidence
| Evidence | Value |
|---|---|
| Focused test command and result | `./gradlew :app:testDebugUnitTest`: 204 tests, 0 failures, 2 skipped (emulator-gated), exit 0 |
| Runtime harness | `bash scripts/test-release-no-e2e-wiring.sh` and `scripts/test-release-no-test-tags.sh` pass (release, debug, e2e builds). Real Credential Manager and Firebase Auth are untested SDK glue; they need a device and the Firebase console providers (manual, slice 5 README checklist). Appium not run locally |
| Gates | `spotlessCheck`, `:app:lintDebug` (no new issues; baseline untouched), `:app:assembleE2e`, `:app:assembleRelease`, detekt CLI on changed files, `bash scripts/test-e2e-ci-config.sh`, `gitleaks dir app/google-services.json` (no leaks): all pass. e2e/ untouched, so `npm` checks were not needed |
| Rollback boundary | `domain/model/AuthResult.kt`, `AuthGateway` additions, `data/firebase/*` auth files, `di/ActivityHolder.kt`, `LibrosLeidosApp`/`MainActivity` activity registration, `ui/auth/{SignIn,PasswordReset}ViewModel`, `SignInUiState`, `EmailFormat`, the in-memory gateway and their tests |

### Decisions and deviations
- Design choice: no use-case classes; ViewModels call `AuthGateway` directly (allowed by tasks.md). `AuthResult` = Success | Cancelled | Failure(AuthFailure); `AuthRemote` returns it (SDK errors mapped inside `FirebaseAuthRemote` by the tested `toAuthFailure`).
- Google flow: `GoogleCredentialProvider` (fun interface, Credential Manager seam) + `GoogleCredentialSource(provider, remote)` owned by `FirebaseAuthGateway`; `CredentialManagerGoogleProvider` is untested glue. It needs the foreground Activity, so `ActivityHolder` (weak ref, set in `MainActivity.onCreate`, released in `onDestroy`) lives on `LibrosLeidosApp`.
- Placeholder `app/google-services.json` gained an inert `oauth_client` of type 3 (`000000000000-placeholder.apps.googleusercontent.com`) so the plugin generates `default_web_client_id`; no secrets, gitleaks clean. The real file from the Firebase console replaces it.
- P6: unknown email on reset (`UserNotFound`) gives the same SENT confirmation as a known one; sign-in maps `UserNotFound` and `InvalidCredentials` to one message.
- Strings: the app has no `values-es` and hardcodes UI strings in screens; the UI half will follow that.
- In-memory auth still starts signed in (e2e happy path unchanged, no e2e/ or tag changes); it now also supports the sign-in flows for the UI half.
- Lint required an explicit `NoCredentialException` handler (added; no baseline change).

### Slice 2b delivery split

The slice stopped at the review budget with its logic and data half done (1046 changed lines). The maintainer split slice 2b into three PRs, each under the 800-line budget:

1. Data layer and in-memory auth (about 537 lines): `AuthResult`, the new `AuthGateway` methods, `data/firebase/*`, `CredentialManagerGoogleProvider`, `ActivityHolder`, the placeholder web OAuth client and their tests. Alone: 180 unit tests, 0 failures; `assembleE2e` and `assembleRelease` pass.
2. View models (about 509 lines): `SignInViewModel`, `PasswordResetViewModel`, `SignInUiState`, `EmailFormat` and their tests.
3. Screens and routes (about 400 lines, pending): 2b.1.4, 2b.2.3 and 2b.3.1.

Slices 2a and 2b are promoted together after the third PR, so staging never shows the sign-in shell alone.

### Slice 2b, UI half (third PR, issue #113): 2b.1.4, 2b.2.3, 2b.3.1 complete; 2b.3.2 (commit) left to the orchestrator
Mode: Strict TDD. All uncommitted. Slice 2b is now fully implemented (2b.1.1-2b.3.1). Suite: 218 tests, 0 failures, 2 skipped (emulator-gated); was 204 (+14).

| Task | Test file | Layer | Safety net | RED | GREEN | TRIANGULATE | REFACTOR |
|------|-----------|-------|------------|-----|-------|-------------|----------|
| 2b.1.4 / 2b.2.3 | `ui/auth/SignInScreenTest` | Robolectric Compose | 204/204 | Real RED: compile failed (`SignInScreen` signature, `SignInTags.*` unresolved) | 7/7 | root tag, Google button, both fields, sign-in, register, forgot link; idle has no error or loading; typing forwards email and password; four actions forward their events; error text shown; loading shows the indicator and disables Google, sign-in and register | Test-only: dropped a placeholder test, relaxed the typing assertion (stateless field also reports its own empty text on focus change) |
| 2b.1.4 / 2b.2.3 | `ui/auth/PasswordResetScreenTest` | Robolectric Compose | same | Real RED (`PasswordResetScreen`, `PasswordResetTags` unresolved) | 7/7 | root, field, send, back; events forwarded; SENT shows the neutral confirmation and no error; INVALID_EMAIL, NETWORK, FAILED each show the error and no confirmation; loading disables send | None needed |
| 2b.3.1 | existing ViewModel and source tests (unknown email, weak password, repeated Google cancel) plus the full gate run | n/a | n/a | n/a | all gates below | n/a | n/a |

Existing `AuthGateTest` and `AuthGateContentTest` stay green unchanged: the `sign_in_screen` root tag contract did not change.

### Work Unit Evidence (UI half)
| Evidence | Value |
|---|---|
| Focused test command and result | `./gradlew :app:testDebugUnitTest`: 218 tests, 0 failures, 2 skipped, exit 0 |
| Runtime harness | `AuthGateTest` runs the real `MainActivity` under `SmokeTestApp`; the signed-out `NavHost` is exercised by `flipToSignedOut_returnsToTheSignInScreen`. `scripts/test-release-no-e2e-wiring.sh`, `scripts/test-release-no-test-tags.sh`, `scripts/test-e2e-ci-config.sh` pass. Appium not run locally; e2e/ untouched so npm checks were not needed. Real Google and email sign-in need a device and the Firebase console (manual) |
| Gates | `spotlessCheck`, `:app:lintDebug` (no new issues, baseline untouched), `:app:assembleE2e`, `:app:assembleRelease`, detekt CLI on changed files (baseline untouched): all pass |
| Rollback boundary | `ui/auth/{SignInScreen,PasswordResetScreen,SignInRoute,SignInTags}.kt`, the two screen tests, `AppContainer` factory additions, `MainActivity` `SignedOutNavHost` |

### Decisions (UI half)
- Screens are stateless (`state` plus lambdas); `SignInRoute` and `PasswordResetRoute` bind the ViewModels. Routes take a `ViewModelProvider.Factory` and acquire the ViewModel in a default parameter, which satisfies the compose-lints `ComposeViewModelInjection` rule without baselining.
- Signed-out graph in `MainActivity` (`SignedOutNavHost`: sign-in and password reset) is passed as the `AuthGate` `signedOut` slot; the root tag `sign_in_screen` stays on the sign-in screen. Route names live in a private object because ktlint (screaming snake case) and detekt (top-level constant pattern) conflict on top-level `const val`.
- Strings are hardcoded English in the screens (no `values-es` exists). Invalid credentials show one message that never names the field (P6).
- **[USER]** (2b.3.1): enable the Google and Email/Password providers in the Firebase console and register the SHA-1 (README checklist at slice 5). Not attempted.

## Slice 3a (users rules and `rules-tests` job): 3a.1.1-3a.3.1 complete; 3a.3.2 (commits) left to the orchestrator
Mode: Strict TDD. All changes uncommitted. Reviewed size: 423 added + 9 deleted = 432 lines (limit 800), excluding openspec and the generated `firebase/package-lock.json` (+1306/-10 from adding `@firebase/rules-unit-testing` and `firebase`).

### TDD Cycle Evidence
| Task | Test file | Layer | Safety net | RED | GREEN | TRIANGULATE | REFACTOR |
|------|-----------|-------|------------|-----|-------|-------------|----------|
| 3a.1.1 / 3a.2.1 | `firebase/tests/users.test.js` | Integration (Firestore emulator) | N/A (new) | Written; suite ran 53 tests (both files), 0 pass, setup failed with `ENOENT firebase/firestore.rules` | 15/15 pass after the rules | unauthenticated read/write/list, unknown top-level and nested paths, owner create/read/list/update/delete, other user read/list/create/update/delete | None needed |
| 3a.1.2 / 3a.2.1 | `firebase/tests/validation.test.js` | Integration (Firestore emulator) | N/A (new) | Same RED run | 38/38 pass | 300/301 title and author, 5000/5001 review, coverUrl null/2048/2049/non-string, rating 0.5/3.5/5 accepted and 0/0.7/4.3/5.5/6/-1/"4" rejected, int vs fractional vs string epoch day, extra field, each of 7 fields missing, `updatedAt` client timestamp/string rejected | None needed |
| 3a.1.3 / 3a.2.2 | `scripts/test-rules-ci-config.sh` | Static (workflow and Dependabot text) | N/A (new) | 18 checks failed (no job, gate, Dependabot entry) | 0 failures after `ci.yml` and `dependabot.yml` edits | job shape, no needs/if, `contents: read` only, no `secrets.`, JDK 21, `.nvmrc`, `npm ci`, emulator command, gate needs, Dependabot `/firebase` fields | Moved the job after `e2e-tests` so the e2e comment does not fall inside its body |
| 3a.2.3 | `scripts/test-e2e-ci-config.sh` | Static | pass at baseline | New assertion "/e2e entry separate from /firebase" failed (1 check) once the `/firebase` entry existed | 0 failures after `update_entry` selects by ecosystem and directory | n/a | `update_entry` shared shape with the new script |
| 3a.3.1 | `firebase/tests/*.test.js` | Mutation | n/a | n/a | n/a | n/a | n/a |

### Work Unit Evidence
| Evidence | Value |
|---|---|
| Focused test command and result | `cd firebase && JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home PATH=~/.nvm/versions/node/v24.22.3/bin:$PATH node_modules/.bin/firebase emulators:exec --only firestore --project demo-libros "npm test"`: 53 tests, 53 pass, 0 fail, exit 0 |
| Runtime harness | Same command: real Firestore emulator (firebase-tools 15.37.0) with the rules loaded by `initializeTestEnvironment`; no emulator process left running |
| Rollback boundary | Revert `firebase.json`, `firebase/{firestore.rules,firestore.indexes.json,tests/**}`, the `package.json` and lockfile changes, the `rules-tests` job and `ci-gate.needs` entry in `ci.yml`, the `/firebase` Dependabot entry, `scripts/test-rules-ci-config.sh` and the `update_entry` change in `scripts/test-e2e-ci-config.sh` |

### 3a.3.1 mutation (weakened rule blocks the gate)
Changed `users/{uid}/books` rules from `isOwner(uid)` to `signedIn()` (read, delete, create, update). `npm test` under the emulator: 53 tests, 48 pass, 5 FAIL (`denies another user reading/listing/creating/updating/deleting`), exit non-zero. Reverted; re-run 53/53 pass.

### Decisions and notes
- JDK 21 used locally: `/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home` (brew `openjdk@21`); it is not registered with `java_home`. CI uses `actions/setup-java@v6` temurin 21. Gradle stays on JDK 17.
- Test runner: node's built-in `node --test --test-concurrency=1 "tests/*.test.js"` (no extra framework). `@firebase/rules-unit-testing` 6.0.0 requires `firebase` ^13 as a peer and Node >= 24.12, so `firebase` 13.4.0 is pinned and `engines.node` is `>=24.12.0` (`.nvmrc` is 24.22.3).
- `validBook()` is the field list from the design: `title, author, coverUrl|null, rating, review, dateFinishedEpochDay, updatedAt` (all required, `updatedAt == request.time`). Rating: int or float in 0.5..5 and `rating * 2 == int(rating * 2)`.
- `firebase.json` lives at the repo root (rules and indexes point into `firebase/`, UI emulator disabled); firebase-tools finds it from `firebase/` upward. `firestore.indexes.json` is empty; the `members` collection-group override is reserved for slice 4a.
- Only users rules and default deny (`/{document=**}` deny) are present; lists and invites rules are slices 4a/4c.
- `ci.yml`: `rules-tests` runs `npm ci` and the emulator command in `firebase/`, `permissions: contents: read`, no needs, no `if`, no secrets, Node from `.nvmrc` with the npm cache keyed by `firebase/package-lock.json`; `ci-gate.needs` is now `[unit-tests, secret-scan, rules-tests]`; `report` unchanged (it needs only unit and e2e results). Actions in this repo are pinned by major tag (`@v6`, `@v7`), not SHA, so the new job follows that.
- Dependabot: npm `/firebase` weekly on Monday to `dev`, prefix `build` with scope, one `firebase` group (`firebase`, `firebase-tools`, `@firebase/*`). Checks live in `scripts/test-rules-ci-config.sh`; `scripts/test-e2e-ci-config.sh` now selects its npm entry by directory.
- Gates: rules tests 53/53, `test-rules-ci-config.sh`, `test-e2e-ci-config.sh`, `actionlint`, `shellcheck scripts/*.sh`, `test-secrets-contract.sh`, `gitleaks dir .` (no leaks), `./gradlew :app:testDebugUnitTest` all exit 0.
- Planned commits: (1) `feat(rules): add Firestore users rules and the rules-tests job`: `firebase.json`, `firebase/{firestore.rules,firestore.indexes.json,package.json,package-lock.json,tests/**}`; (2) `ci: gate ci-gate on rules-tests`: `.github/workflows/ci.yml`, `.github/dependabot.yml`, `scripts/test-rules-ci-config.sh`, `scripts/test-e2e-ci-config.sh`.
- Deviations from design: none.

## Slice 3b part 1 (Firestore books, DI switch; issue #121): 3b.1.1, 3b.1.2, 3b.1.3, 3b.1.6, 3b.2.1, 3b.2.2, 3b.2.3, 3b.2.5 complete; 3b.3.1 PARTIAL
Mode: Strict TDD. All uncommitted. Part 2 (sign-out: 3b.1.4, 3b.1.5, 3b.2.4, rest of 3b.3.1, the **[USER]** check, 3b.3.2 commits) is a later run. Suite: 248 tests, 0 failures, 5 skipped (2 slice 0 spike + 3 `FirestoreEmulatorIT`, emulator-gated); was 218 (+30). **Size: 1016 added + 2 deleted = 1018 changed lines (excluding openspec), OVER the 800 budget.** The overshoot was found when counting after the integration tests were finished; nothing was compressed. Production about 280, tests about 625, scripts/config about 40, build 2. Natural split: adapter and DI-free core (mapper, DTO, `BooksRemote`, repository, uid-scoped repository and their tests, about 600) versus SDK glue and wiring (`FirestoreBooksRemote`, App Check, `LibrosLeidosApp`, `AppContainerTest`, the emulator IT, scripts, about 410).

### TDD Cycle Evidence
| Task | Test file | Layer | Safety net | RED | GREEN | TRIANGULATE | REFACTOR |
|------|-----------|-------|------------|-----|-------|-------------|----------|
| 3b.1.1 / 3b.2.1 | `data/firebase/BookMapperTest` | Unit (pure) | 218/218 baseline | Real RED: `Unresolved reference 'toDto'` | 8/8 | round trip; null cover; exact rule field set plus `updatedAt` marker; explicit null cover; unknown extra field ignored; integer rating and epoch day; missing field skipped; wrong type skipped | `toBookDto` rewritten without `!!`; field names moved into a private object (detekt `TopLevelPropertyNaming` vs ktlint) |
| 3b.1.2 / 3b.2.1 | `data/firebase/FirestoreBookRepositoryTest` (+ `FakeBooksRemote`) | Unit (fake remote, Turbine) | n/a | Real RED: `BooksRemote`, `RemoteBook` unresolved | 11/11 | filter+sort under two queries; tie-break title then id; re-emit on save and delete; other collection invisible; malformed document skipped; findById hit and miss; save and delete return with the ack pending; rejection goes to the listener and is never thrown; last write replaces; edit after delete wins | narrowed `runCatching` to `IllegalArgumentException` |
| 3b.1.3 / 3b.2.3 | `data/firebase/UidScopedRepositoryTest` | Unit | n/a | Real RED: `UidScopedBookRepository` unresolved | 6/6 | signed out empty; own books only; A to B to signed out to A re-subscribes with no leak; writes land in the current uid; delete only current user; signed out findById null and save/delete fail loudly | flatMapLatest branch uses a local |
| 3b.1.6 / 3b.2.3 | `di/AppContainerTest` (Robolectric) | Integration | n/a | Real RED: `AppContainer.bookRepository` was private | 2/2 | default services give `UidScopedBookRepository`; `E2eApp` services give `InMemoryBookRepository` | none |
| 3b.2.2 | `scripts/test-release-no-e2e-wiring.sh` | Build proof | script passed at baseline | RED: 3 new checks failed (debug and e2e lack the debug provider, release lacks Play Integrity) | passes after `src/{debug,release}/.../AppCheckProviders.kt` | release has no `DebugAppCheckProviderFactory`; debug and e2e do (positive controls); release has Play Integrity | none |
| 3b.2.5 | `data/firebase/FirestoreEmulatorIT` (Robolectric, Firestore + Auth emulators) | Integration | n/a | Real RED: first run skipped (auth emulator missing from `firebase.json`); mutation below | 3/3 on the emulators | rules accept the adapter's write and store a server `updatedAt`; user B sees none of A's books and is denied A's path; offline write visible from cache and uploaded on reconnect | none |

IT mutation check: replacing `FieldValue.serverTimestamp()` with a client `Date()` made all 3 tests fail (the rules reject the write), then reverted; 3/3 pass again.

### Work Unit Evidence
| Evidence | Value |
|---|---|
| Focused test command and result | `./gradlew :app:testDebugUnitTest`: 248 tests, 0 failures, 5 skipped, exit 0 |
| Runtime harness | `EMULATOR_JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home bash scripts/run-firestore-adapter-it.sh` (needs Node 24 on PATH for firebase-tools): `firebase emulators:exec --only firestore,auth --project demo-libros "./gradlew :app:cleanTestDebugUnitTest :app:testDebugUnitTest --tests '*FirestoreEmulatorIT' --no-build-cache"`: 3 tests, 0 failures, 0 skipped. Rules tests (`firebase/`, npm test under the emulator) exit 0; no emulator process left |
| Rollback boundary | Unit 1: `data/firebase/{BookDto,BookMapper,BooksRemote,FirestoreBookRepository,UidScopedBookRepository}.kt` and their tests. Unit 2: `FirestoreBooksRemote`, `src/{debug,release}/.../AppCheckProviders.kt`, `LibrosLeidosApp.cloudServices()`, `AppContainer.bookRepository` visibility, `e2eImplementation`, `FirestoreEmulatorIT`, `scripts/run-firestore-adapter-it.sh`, `firebase.json` auth emulator, the proof-script additions |

### Gates
`:app:testDebugUnitTest` 248/0, `:app:assembleE2e :app:assembleRelease`, `scripts/test-release-no-e2e-wiring.sh`, `scripts/test-release-no-test-tags.sh`, `spotlessCheck`, `:app:lintDebug` (no new issues, baseline untouched), detekt CLI on changed files (baseline untouched), `scripts/test-rules-ci-config.sh`, `scripts/test-e2e-ci-config.sh`, shellcheck on the two touched scripts, rules tests, `gitleaks dir .` (no leaks): all exit 0.

### Decisions and notes
- `BooksRemote` deals in `BookDto` plus ids (`observe`, `set`, `delete` with an `onFailure` callback); `BookMapper.toFields(updatedAt)` takes the marker as a parameter so it stays JVM-pure, and `FirestoreBooksRemote` supplies `FieldValue.serverTimestamp()` (rules: `updatedAt == request.time`). No `get`: `findById` reads the first emission of the collection listener.
- `UidScopedBookRepository(authState, repositoryFor)` is generic over the per-uid repository (reusable for lists in slice 4). Signed out: reads emit an empty list, `findById` is null, `save` and `delete` throw `IllegalStateException` (fail loudly; the edit screen is keyed by uid so a signed-out write cannot normally happen).
- A terminated snapshot listener (for example permission denied after sign-out) is logged and the flow completes instead of crashing the collector.
- `CloudServices.bookRepository` stays nullable and Room stays in the codebase (3c); only the real `LibrosLeidosApp.cloudServices()` now supplies the Firestore repository, so `SmokeTestApp` keeps Room. App Check is installed inside `cloudServices()` (not `onCreate`) so test applications never touch it. `appCheckProviderFactory()` is defined per variant: debug source set (also compiled by e2e) uses the debug provider, release uses Play Integrity; e2e needs `e2eImplementation(firebase-appcheck-debug)` because it compiles the debug sources, although `E2eApp` never calls it.
- 3b.2.5 gating: the IT skips unless `FIRESTORE_EMULATOR_HOST` and `FIREBASE_AUTH_EMULATOR_HOST` are set (what `emulators:exec` provides), the same equivalent of a Gradle property that the slice 0 spike uses. It signs real users up against the Auth emulator so the loaded `firebase/firestore.rules` genuinely authorize or deny; `firebase.json` gained the `auth` emulator entry (the `rules-tests` job still runs `--only firestore`).
- CI decision: no CI wiring in this unit. The ci-pipeline spec fixes the job set and `rules-tests` to the rules suite; running the adapter IT in CI needs the Android SDK plus JDK 17 for Gradle and JDK 21 for the emulator, which is a separate job and a spec change. It is the same coverage level as the slice 0 spike (local/maintainer run). Recommend a follow-up change if the maintainer wants it in CI.
- 3b.3.1 cases done: rapid sign-in as A then B (A to B in `UidScopedRepositoryTest` and the IT), user switch (no leak of A's data), offline write visible from the cache (IT). Pending with part 2: rapid sign-in/out/in, switch with unsynced writes of the previous user, sign-out while offline, the final `testDebugUnitTest spotlessCheck detekt` plus e2e-suite run, and the **[USER]** two-device check with the real `google-services.json`.
- Deviations from design: none.

### Slice 3b part 1 delivery split

Part 1 came out at 1018 changed lines, over the 800 budget. The maintainer split it into two PRs:

1. Core (642 lines): `BookDto`, `BookMapper`, `BooksRemote`, `FirestoreBookRepository`, `UidScopedBookRepository` and their tests. Alone: 243 unit tests, 0 failures; `assembleE2e` and `assembleRelease` pass. Not wired into the app.
2. Wiring (376 lines): `FirestoreBooksRemote`, the debug and release `AppCheckProviders`, `LibrosLeidosApp`, `AppContainer`, `AppContainerTest`, `FirestoreEmulatorIT`, `scripts/run-firestore-adapter-it.sh`, the App Check release checks, the `auth` emulator entry in `firebase.json` and `e2eImplementation(libs.firebase.appcheck.debug)`.

Part 2 (sign-out: 3b.1.4, 3b.1.5, 3b.2.4 and the rest of 3b.3.1) follows as a third PR. Follow-up: the adapter IT is not run in CI.

## Slice 3b part 2 (sign-out; issue #121): 3b.1.4, 3b.1.5, 3b.2.4 complete; 3b.3.1 automated cases and gates done, **[USER]** check open; 3b.3.2 (commits) left to the orchestrator
Mode: Strict TDD. All uncommitted. Suite: 268 tests, 0 failures, 6 skipped (2 slice 0 spike + 4 `FirestoreEmulatorIT`, emulator-gated); was 248 (+20 here, counting the new IT as skipped). **Size: 764 added + 31 deleted = 795 changed lines (excluding openspec), under the 800 budget.** The running count passed the 650 stop line inside the 3b.2.4 task (847 before trimming); fixed by trimming test boilerplate (VM takes a function so its test needs no auth and cache fakes), not by dropping coverage.

### TDD Cycle Evidence
| Task | Test file | Layer | Safety net | RED | GREEN | TRIANGULATE | REFACTOR |
|------|-----------|-------|------------|-----|-------|-------------|----------|
| 3b.1.4 / 3b.2.4 | `domain/usecase/SignOutUseCaseTest` | Unit (fakes, virtual time) | N/A (new) | Real RED: `LocalCache`, `SignOutUseCase`, `SignOutResult` unresolved | 6/6 | nothing pending; resolves at 2.999 s; unresolved at 3 s (no calls after the wait, clock at 3000); confirm skips the wait; clear failure after sign-out; sign-out failure leaves the cache alone | exception identity assertion replaced by message (coroutines copy exceptions); detekt `UseCheckOrError` in the fake |
| 3b.1.5 / 3b.2.4 | `ui/account/SignOutViewModelTest` | Unit | N/A (new) | Real RED: `SignOutViewModel`, `SignOutUiState` unresolved | 5/5 | synced no warning; warning then confirm; cancel; failure then retry clears it; second request ignored while running | VM takes `suspend (Boolean) -> SignOutResult` (first version took the use case and needed 3 fakes) |
| 3b.1.5 / 3b.2.4 | `ui/account/SignOutControlTest` | Robolectric Compose | N/A (new) | Real RED: `SignOutControl`, `SignOutTags` unresolved | 4/4 | action forwards, no dialog by default; warning text "unsynced changes will be lost" with confirm and cancel forwarded; failure text; working disables the action and hides the error | None needed |
| 3b.2.4 | `ui/account/SignOutFlowTest` | Robolectric (real `MainActivity`, `SmokeTestApp`) | N/A (new) | Written with the wiring | 1/1: sign-out action on the list leads to the sign-in screen | n/a | trimmed to one test |
| 3b.2.4 | `e2e/InMemoryServicesTest` (+1) | Unit | existing tests green | Real RED: `InMemoryLocalCache` unresolved | passes | books kept until `clearPersistence`, then empty | None needed |
| 3b.2.4 (SDK glue) | `data/firebase/FirestoreEmulatorIT` (+1) | Integration (emulators, persistent cache) | 3/3 | Real RED: `FirestoreLocalCache`, `PersistentFirestore` unresolved | 4/4 | after wait, terminate and clear a reopened instance has no cached book (control: it was cached before) | mutation: skipping `clearPersistence` made the new test fail (restored) |
| 3b.3.1 | `data/firebase/UidScopedRepositoryTest` (+2) | Unit | 6/6 | Characterization of existing behaviour: passed at once (no production change needed) | rapid A, out, A, B ends on B only; A's unsynced write stays in `users/a` while B sees only `users/b`, A returns to its book | sign-out while offline: use case "unresolved at 3 s" and "confirm skips the wait" | None needed |

### Work Unit Evidence
| Evidence | Value |
|---|---|
| Focused test command and result | `./gradlew :app:testDebugUnitTest`: 268 tests, 0 failures, 6 skipped, exit 0 |
| Runtime harness | `SignOutFlowTest` runs the real `MainActivity` under `SmokeTestApp`; `scripts/run-firestore-adapter-it.sh` (Node 24, JDK 21 emulators): 4 tests, 0 failures, 0 skipped, no emulator left running |
| Gates | `:app:assembleE2e :app:assembleRelease`, `scripts/test-release-no-e2e-wiring.sh`, `scripts/test-release-no-test-tags.sh`, `spotlessCheck`, `:app:lintDebug` (no new issues, baseline untouched), detekt CLI on changed files (baseline untouched): all pass. `e2e/` untouched, so npm checks not run; Appium not run locally |
| Rollback boundary | `domain/port/LocalCache`, `domain/usecase/SignOutUseCase`, `ui/account/*`, `data/firebase/FirestoreLocalCache` (with `PersistentFirestore`), `FirestoreBooksRemote` constructor, `CloudServices.localCache`, `AppContainer.signOutViewModelFactory`, `MainActivity` list composable, `LibrosLeidosApp.cloudServices()`, `e2e/InMemoryLocalCache`, `InMemoryBookRepository.clear()`, `E2eApp` |

### Decisions and notes
- Port: `LocalCache { awaitPendingWrites(), terminate(), clearPersistence() }`. `SignOutUseCase(auth, cache)` returns `Done`, `PendingWritesWouldBeLost` (3 s `withTimeoutOrNull`, no side effects) or `Failed(cause)`; `confirmed = true` skips the wait. Order after the wait: `signOut()`, `terminate()`, `clearPersistence()`.
- A terminated Firestore instance is unusable and `FirestoreBooksRemote` used to cache it in a `lazy`, which would break the next sign-in. `PersistentFirestore` now holds the instance and `FirestoreLocalCache.clearPersistence()` resets it, so the next `get()` asks the SDK for a new one. `FirestoreBooksRemote` calls `store.get()` on every use; a secondary constructor keeps the `{ db }` lambda form used by the IT.
- Real wiring: `LibrosLeidosApp.cloudServices()` shares one `PersistentFirestore` between the books remote and `FirestoreLocalCache`. `CloudServices.localCache` defaults to a private no-op for the Room-backed wiring (`SmokeTestApp`), removable with Room in 3c.
- e2e: `InMemoryLocalCache` clears the in-memory books on `clearPersistence()`; nothing is ever pending. The in-memory auth still lets the next sign-in reuse the same uid.
- UI: `SignOutRoute(factory)` (acquires the VM in a default parameter, like `SignInRoute`) renders the stateless `SignOutControl` (a "Sign out" button plus the warning dialog) above `BookListRoute` in the list destination, so the baselined `BookListRoute`/`BookListScreen` signatures are unchanged. Dialog text: "Some of your changes have not been synced yet. If you sign out now, those unsynced changes will be lost." with "Sign out anyway" and "Cancel". The IT now builds its Firestore through `openFirestore(persistent)`: memory cache for the existing tests (a persistent cache serves another user's cached docs before the rules deny the listener), persistent for the sign-out test.
- Pending **[USER]** (3b.3.1): with the real `google-services.json` in `app/src/debug/`, verify two devices see the same books, offline read and write on a device, and sign-out (warning with unsynced writes, no books of the previous user after another sign-in). Not attempted.
- Possible e2e impact: the list screen gained a "Sign out" button (tags in `SignOutTags`, not yet mirrored in `e2e/src/pages/tags.ts`); no e2e change was made.
- Deviations from design: none.
- Planned commit (second unit of 3b.3.2): `feat(auth): clear the local cache on sign-out with an unsynced-write warning`, covering everything in this part.

---

## Slice 3c: Remove Room, KSP and Room tests (tasks 3c.1.1 to 3c.3.1 done; 3c.3.2 commits pending, orchestrator)

### TDD Cycle Evidence
| Task | Test file | Layer | Safety net | RED | GREEN | TRIANGULATE | REFACTOR |
|------|-----------|-------|------------|-----|-------|-------------|----------|
| 3c.1.1 / 3c.2.3 | `scripts/test-no-room.sh` | Source guard (verify-only, not in lefthook) | N/A (new) | Real RED, exit 1, 5 failures: Room/KSP in code (AppContainer, data/local, both build files), libs.versions.toml, 2 data/local dirs, app/schemas | `no-room checks passed`, exit 0 | scans `*.kt`, `*.kts` under `app/src` and the Gradle scripts, the catalog, and the three directories; shellcheck clean | None needed |
| 3c.1.2 / 3c.2.2 | Kover report (report-only, `koverVerifyDebug` has no rule) | Coverage | line 87.4, branch 58.0 with exclusions | `*_Impl` exclusions removed first: 86.9 / 58.0, 11 `_Impl` mentions in the report (Room code counted) | after deleting Room: 87.0 / 57.8, 0 `_Impl` mentions | n/a | n/a |
| 3c.2.1 | `AppContainerTest`, `MainActivitySmokeTest` | Robolectric | 3 + 1 | Compile-level: `CloudServices` made non-null | green | e2e and default container tests unchanged in meaning | `AppContainer(context, ...)` lost its unused `context` |

### Work Unit Evidence
| Evidence | Value |
|---|---|
| Focused test command and result | `./gradlew :app:testDebugUnitTest`: 253 tests, 6 skipped, 0 failures (268 before; the BookDao, BookMapper and BookRepositoryImpl Room tests were deleted) |
| Runtime harness | `scripts/test-no-room.sh`, `test-release-no-e2e-wiring.sh`, `test-release-no-test-tags.sh`: pass. `:app:assembleDebug :app:assembleRelease :app:assembleE2e spotlessCheck :app:koverVerifyDebug :app:lintDebug`: pass. detekt CLI over `app/src` with the baseline: pass (no baseline entry referenced the removed files, baseline untouched). Appium e2e not run locally (CI) |
| Rollback boundary | unit 1: `scripts/test-no-room.sh`; unit 2: the deletions, build files, catalog, `AppContainer`, `CloudServices`, `LibrosLeidosApp`, `SmokeTestApp`, smoke/container tests, doc comments, README |

### Decisions and notes
- `CloudServices.bookRepository` and `localCache` are now required (`NoLocalCache` removed); `AppContainer(cloudServices)` dropped its unused `context`; `SmokeTestApp` uses `InMemoryBookRepository` + `InMemoryLocalCache`.
- The guard is verify-only; `.github/dependabot.yml` still has a `kotlin-ksp` group (outside the guard scope, left alone).
- Gate runs needed the real `app/src/debug/google-services.json` moved aside temporarily (`FirebaseSpikeTest` expects the placeholder); it was restored byte for byte.
- Diff: 40 insertions, 647 deletions tracked, plus the 39-line untracked guard script.

## Slice 4a-i (list, member, invite and list-book rules; issue #129): 4a.1.1-4a.1.5, 4a.3.1, rules part of 4a.4.1 done. 4a.2.*, 4a.3.2 (domain) NOT done; commits left to the orchestrator
Mode: Strict TDD. Uncommitted. Stopped at the rules unit as instructed because the domain half would exceed 800 lines (rules unit alone: 588 added + 10 deleted = 598). Proposed split: 4a-i = this unit, 4a-ii = domain (4a.2.1-4a.2.3, 4a.3.2).

| Task | Test file | RED | GREEN | TRIANGULATE |
|------|-----------|-----|-------|-------------|
| 4a.1.1 | `firebase/tests/lists.test.js` | 3 of 17 failed (allow cases) with the old rules; denies passed through default deny | pass | name 1/100/101/empty/non-string, extra and missing field, client createdAt, no member in batch, member for another uid, unauthenticated, re-create, rename validation, non-member |
| 4a.1.2 | `members.test.js` | with 4a.1.3-4a.1.5: 19 of 49 failed | pass | creator entry, displayName 0/100/101, extra/missing field, id vs uid, client joinedAt, creator with code, self-add without invite, join, wrong code, other uid, no increment, read/remove, update denied, removed member, collection-group own/unfiltered/other uid/unauthenticated |
| 4a.1.3 | `invites.test.js` | same run | pass | get, list with/without listId, create boundaries (maxUses 0/1/50/51/2.5, uses 1, expiry 7d/8d, createdBy, missing, non-member), join +1/+2/+0, expired, exhausted, other-list, replay, tamper, last-use race (sequential), delete |
| 4a.1.4 | `listBooks.test.js` | same run | pass | member CRUD, non-member, unauthenticated, review 5000/5001, title/author 301, rating 4.3/6, addedBy |
| 4a.1.5 | `cascade.test.js` | same run | pass | cascade order allowed, list delete while member, steps after own member deleted denied |

- Full suite: 115 tests, 115 pass (53 existing users/validation tests untouched and green).
- Mutations (each reverted; final rules equal the GREEN version, verified with cmp): list create `existsAfter` removed -> 1 failure (no member in batch); join `getAfter(...).uses == uses + 1` removed -> 1 failure (no increment); collection-group read `resource.data.uid == auth.uid` -> `true` -> 2 failures; member `data.uid == m` removed -> 1 failure. Weakening the invite-update `uses + 1` check alone (`>=`) survives: it is defense in depth, every batch that reaches it already passes through the member-join `getAfter` check, so it is an equivalent mutant at the batch level.
- Invite path: top-level `invites/{code}` (0.3.2 result). Member create has two branches (creator: `!exists(list) && existsAfter(list)` and null code; join: `consumesInvite`). Invite update requires `!exists(member) && existsAfter(member)`.
- `firestore.indexes.json`: collection-group override on `members.uid`. Helpers added to `helpers.js` (`validList`, `validMember`, `validInvite`, `seed`, `seedList`, `joinBatch`, `inDays`).
- Not covered here: `users/{uid}/invites/{code}` rules (D14, belongs to 4c/5.1.4).
- Gates: rules tests via `emulators:exec`; Gradle/spotless/detekt not run (no Kotlin touched).

## Slice 4a-ii (shared-list domain; issue #129): 4a.2.1-4a.2.3, 4a.3.2 and the domain part of 4a.4.1 done; 4a.4.2 (commit) left to the orchestrator
Mode: Strict TDD. Uncommitted, branch `feat/129-shared-list-domain` from dev 86582c6d (4a-i merged as PR #130).
- RED: the three new test files (`CreateListUseCaseTest`, `InviteCodeTest` in `domain/model`, `LeaveOrRemoveMemberUseCaseTest`, plus `FakeSharedListRepository`) failed to compile (`Unresolved reference 'CrockfordInviteCodeGenerator'` and the missing models, ports and use cases). GREEN: 16 new tests pass (4 + 7 + 5).
- Added: `domain/model/{SharedList,Invite}.kt` (`SharedList`, `Member`, `Invite.issue` with 7 d / 10 uses defaults and 7 d / 1..50 clamps), `domain/port/{SharedListRepository,InviteCodeGenerator}.kt` (`CrockfordInviteCodeGenerator(random = SecureRandom())`, 12 chars), `domain/usecase/{CreateListUseCase,LeaveOrRemoveMemberUseCase}.kt`. No Firebase imports.
- Mutations (each reverted): no `trim()` -> 3 failures; remaining members ignoring the uid -> 2; no clamp of `maxUses` -> 2; alphabet's last symbol unreachable -> 1.
- Decision: `SharedListRepository` has `observeLists`, `createList(list, creator)`, `members`, `removeMember`, `deleteList` (the D8 cascade). `LeaveOrRemoveMemberUseCase` runs `deleteList` when no member other than the removed uid would remain. An invite use case is slice 4c.
- Rules cleanup: removed the unused `listId` parameter of `validMember` in `firestore.rules`; rules suite 115/115 on the emulator.
- Gates: `:app:testDebugUnitTest` 269 tests, 0 failures (253 + 16); `spotlessCheck`; detekt CLI with baseline (a `ReturnCount` finding in `CreateListUseCase` was fixed with a `when`); rules tests. The real `google-services.json` was moved aside and restored byte-identical (`cmp`).

## Slice 4b-i (shared-list data adapter and cascade; issue #132): 4b.1.1-4b.1.3, 4b.2.1 done; 4b.2.2 (repository part), 4b.2.4 (written, not run) and 4b.3.1 (adapter part) partial. UI and `BookEditViewModel` are 4b-ii
Mode: Strict TDD. Uncommitted, branch `feat/132-shared-list-adapter` from dev 81051df6.

| Task | Test file | RED | GREEN | TRIANGULATE |
|------|-----------|-----|-------|-------------|
| 4b.1.1 | `FirestoreSharedListRepositoryTest` (6) | compile failure (`ListsRemote`, `FirestoreSharedListRepository` unresolved) | pass | foreign lists hidden, create needs a connection, member removal deletes one entry, sole-member leave cascades, concurrent leaves leave an accepted orphan |
| 4b.1.2 | `ListCascadeTest` (5) | same | pass | order books, invites, other members, list, own entry; empty steps skipped; 1200 books gives 500/500/200 then 1 and 1; failure on batch 2 then re-run completes; offline refuses before any delete |
| 4b.1.3 | `BookRepositoryForListTest` (3) | same | pass | path `lists/{id}/books`, `filterAndSort` applies, lists isolated |

- Added: `ListsRemote` (+ `NeedsConnectionException`), `FirestoreListsRemote` (SDK glue, server-sourced reads, `runBatch`), `ListCascade` (`MAX_BATCH = 500`), `FirestoreSharedListRepository` (`bookRepositoryFor(listId)` reuses `FirestoreBookRepository`), test `FakeListsRemote`, `FirestoreListsEmulatorIT` (2 scenarios, skipped without emulator hosts).
- Offline: `requireOnline(listId)` does a server-sourced read and maps `UNAVAILABLE` to `NeedsConnectionException`, since batches never complete offline.
- DI not wired: nothing consumes the repository until the 4b-ii screens; no `CloudServices` or e2e change.
- Gates: `:app:testDebugUnitTest` 285 tests, 0 failures; `spotlessCheck`; detekt CLI with baseline clean. `google-services.json` moved aside and restored byte-identical.
- NOT run: `FirestoreListsEmulatorIT` (no JDK 21 available for firebase-tools; the IT compiles and is skipped locally).

## Slice 4b-ii (shared-list wiring; issue #132): 4b.1.5, 4b.2.2 done
Mode: Strict TDD. Branch `feat/132-shared-lists-ui` from dev 2d8b3ebd (4b-i merged as PR #133). 4b-ii was first applied together with the lists screens (about 1350 lines, over the 800 budget, and without a recorded RED run), then split: this part holds the wiring, and the screens move to 4b-iii.
- Tests: `UidScopedSharedListRepositoryTest` (3); `AppContainerTest` +2; `InMemoryServicesTest` +1; `BookEditViewModelTest` +2 (edit and add over a list repository).
- Added: `data/firebase/UidScopedSharedListRepository.kt` (D5 scoping for lists); `e2e/InMemorySharedListRepository.kt`. `CloudServices` gains `sharedLists` and `listBooks(listId)`; `LibrosLeidosApp` builds them over `FirestoreSharedListRepository`, and `listBooks` reuses `bookRepositoryFor(listId)` inside a `UidScopedBookRepository`. `E2eApp` and `SmokeTestApp` wire the in-memory versions. `BookEditViewModel` is unchanged: `AppContainer.bookEditViewModelFactory(bookId, listId)` hands it the list's book repository.
- RED: re-run after the split by reverting the production files; the tests failed to compile (unresolved `UidScopedSharedListRepository`, `InMemorySharedListRepository`, `CloudServices.sharedLists`/`listBooks`). The two `BookEditViewModelTest` list-scope tests pin behaviour the unchanged ViewModel already has, so they had no RED of their own.
- Not run: the Appium e2e flow (no emulators); `FirestoreListsEmulatorIT`.

## Slice 4b-iii (lists overview; issue #132): 4b.1.4 and 4b.2.3 partly done
Mode: Strict TDD. Branch `feat/132-lists-overview` from dev 38cd7fd9. Ported from the backed-up (unreviewed, no RED) screens attempt; only the overview lands here. The detail (`ListDetailViewModel`, `ListDetailScreen`, `lists/{listId}`, `lists/{listId}/edit`, leave/remove member, copy a personal book) is left for 4b-iv, which also ticks 4b.1.4 and 4b.2.3.
- Tests first: `ListsViewModelTest` (7), `ListsScreenTest` (5, overview cases only), `FakeLists` (fake `SharedListRepository`, trimmed of the detail members state).
- RED: `:app:testDebugUnitTest` failed to compile (unresolved `ListsViewModel`, `ListsScreen`, `ListsUiState`, `ListsTags`, `ListsMessages`).
- GREEN: added `ListsViewModel` (create, delete with confirmation, offline via `NeedsConnectionException` mapped to `ListsMessages.NEEDS_CONNECTION`), `ListsScreen`, `ListsRoute`, `ListsUiState`, `ListsTags`; `AppContainer.listsViewModelFactory()` and `currentMember()` (short generic name from the uid); `MainActivity` gets the `lists` route and a "Shared lists" button on the book list (tag `lists_open_button`). Result: 305 unit tests, 0 failures (8 skipped, pre-existing).
- Review fixes while porting: the delete-dialog name lookup moved inside its branch; detail-only tags and state removed; `ListsRoute.onOpen` defaults to a no-op and the nav host does not wire it until 4b-iv (list items are tappable but go nowhere); route name kept in a `ListRoutes` object so the detekt baseline does not grow; the "Shared lists" button got a test tag.
- Gates: `:app:testDebugUnitTest spotlessCheck assembleE2e :app:lintDebug` green; detekt CLI with baseline clean. `google-services.json` moved aside and restored byte-identical.
- Not run: Appium e2e (no emulators). No `@Preview`s or Roborazzi (the repo has neither yet; convention gap).
- Pending (follow-up, kept out of this PR to stay in scope): `ListsViewModel` collects `observeLists()` without error handling, so a Firestore stream error propagates uncaught; a create or delete failure other than `NeedsConnectionException` propagates and crashes the app. Both behave as in the backed-up code; the spec only requires the offline message. Handle them before the lists UI ships to users.

## Slice 4b-iv (list detail; issue #132): 4b.1.4 and 4b.2.3 done
Mode: Strict TDD. Branch `feat/132-list-detail` from dev 47915f49. Ported from the backed-up attempt, with the detail parts only.
- Tests first: `ListDetailViewModelTest` (11), 2 detail cases in `ListsScreenTest`, `FakeLists` gained a members state and an injectable `failure`.
- RED: `:app:testDebugUnitTest` failed to compile (unresolved `ListDetailViewModel`, `ListDetailScreen`, `ListDetailUiState`, `ListsMessages.GENERIC_ERROR`, `ListsTags.removeMember`).
- GREEN: `ListDetailViewModel`, `ListDetailScreen`, `ListDetailRoute`, `ListDetailUiState`, detail tags; `AppContainer.listDetailViewModelFactory(listId)`; nav routes `lists/{listId}` and `lists/{listId}/edit?bookId=` (the edit route uses `bookEditViewModelFactory(bookId, listId)`); `ListsRoute.onOpen` now navigates to the detail; leaving or removing oneself pops back to the overview. 318 unit tests, 0 failures.
- Review fixes while porting: observed flows are wrapped in `catch` and every action runs in a guard that maps `NeedsConnectionException` to `NEEDS_CONNECTION` and any other failure to the new `ListsMessages.GENERIC_ERROR` (cancellation is rethrown); `left` is only set after the user's own removal, so a cold cache emitting no lists neither navigates back nor clears state; a stream error message is no longer wiped by a later members load (found by a failing test; the message is now cleared only by the next removal).
- Gates: `:app:testDebugUnitTest spotlessCheck assembleE2e :app:lintDebug` green; detekt CLI with baseline clean. `google-services.json` moved aside and restored byte-identical.
- 4b.3.1 UI part: the e2e build compiles and the unit suite is unaffected; the ticks for 4b.3.1 stay open (sole-member cascade covered at ViewModel level only; emulator IT 4b.2.4 and Appium not run).
- Pending: `ListsViewModel` error handling (tracked separately, untouched); no `@Preview`s or Roborazzi (convention gap); the member list is loaded once and refreshed only after a removal.

## Slice 4c-i (invites domain, adapter, rules; issue #138): 4c.1.1, 4c.1.2, 4c.1.3, 4c.2.1 done
Mode: Strict TDD. Branch `feat/138-invites-domain` from dev 67ba7f40. UI, strings, e2e wiring and 4c.1.4/4c.2.2/4c.2.4 are slice 4c-ii; 4c.3.1 and 4c.3.2 stay open until then (the domain and rules triangulation is already covered here).
- Rules gap found: `firestore.rules` had no match for `users/{uid}/invites/{code}`, so the D14 creator batch would be denied. Added an owner-only `create` allowing exactly `{listId}` (string); no read, update or delete (those belong to 5.1.4). New `firebase/tests/privateInvites.test.js` (5 tests, incl. the full creator batch).
- Rules RED: with the test file and unchanged rules, 120 tests, 2 failed (owner create, full creator batch). GREEN after the rule: 120/120. Local run needed JDK 21 (`/opt/homebrew/opt/openjdk@21`) and node 20 here, so the glob was expanded by the shell: `firebase emulators:exec --only firestore --project demo-libros "node --test --test-concurrency=1 tests/*.test.js"`.
- Unit RED: `CreateInviteUseCaseTest`, `JoinListUseCaseTest`, `FirestoreInvitesTest` and fakes failed to compile (unresolved `InvitesRemote`, `InviteTransaction`, `InviteRejectedException`, `InviteRepository`, ...; 56 errors).
- GREEN: domain port `InviteRepository` + `JoinResult` (Joined, AlreadyMember, MalformedCode, UnknownCode, Expired, Exhausted, NoLongerValid, NeedsConnection); `CreateInviteUseCase` (redraws a taken code, 5 attempts); `JoinListUseCase` (Crockford normalization, malformed code never reaches the server); data seam `InvitesRemote` + `InviteTransaction`; `FirestoreInvites` (join validation inside one transaction, D13); `FirestoreInvitesRemote` (SDK glue, creator batch of invite + private doc, D14); `InviteMapper`. Unit total 343 tests, 0 failures, 11 skipped (emulator ITs).
- 4c.2.3: `FirestoreInvitesEmulatorIT` (3 tests: join and replay, expired and unknown, last use) ran 3/3 against the emulators with the real rules, but was moved to its own PR to keep this one under the 800-line budget (899 with it). That PR also runs the 4b `FirestoreListsEmulatorIT`; 4c.2.3 stays open until it lands.
- Design notes: join validation lives in `FirestoreInvites` over a fake-able `InvitesRemote` (so 4c.1.1's failure cases are in `FirestoreInvitesTest`, the use case test covers normalization and result pass-through). The already-member check runs before the transaction through the `members` collection-group query, because a non-member cannot read a member document inside it (rules). A lost race surfaces as `InviteRejectedException` (ABORTED, PERMISSION_DENIED) mapped to `NoLongerValid`.
- Not done: a truly concurrent last-use race against the emulator (the IT is sequential). Known risk: `Invite.issue` uses the device clock; a device clock more than a few seconds ahead can exceed the rule's `request.time + 7 days` bound.

## Emulator ITs (issue #138): 4b.2.4 and 4c.2.3 done
Branch `test/138-emulator-its` from dev d269fdc8. A JDK 21 is available locally (`/opt/homebrew/opt/openjdk@21`), so the emulator ITs were run for the first time together.
- `scripts/run-firestore-adapter-it.sh` now runs every `*EmulatorIT` (book, shared-list and invite adapters) instead of only `FirestoreEmulatorIT`.
- Added `FirestoreInvitesEmulatorIT` (written in 4c-i and moved out of PR #139 for the line budget): join and replay, expired and unknown code, last use.
- First run: `FirestoreListsEmulatorIT` failed 1 of 2. After the cascade the test read `lists/{id}` as the former member, and the rules (rightly) denied it with PERMISSION_DENIED. A test defect, not an app defect: the post-cascade checks now read through the emulator REST API with the `owner` token, which bypasses the rules.
- Result: `EMULATOR_JAVA_HOME=/opt/homebrew/opt/openjdk@21 bash scripts/run-firestore-adapter-it.sh` passes 9/9 (FirestoreEmulatorIT 4, FirestoreInvitesEmulatorIT 3, FirestoreListsEmulatorIT 2). The ITs are still not in CI.

## Slice 4c-ii (invite and join UI; issue #138): 4c.1.4, 4c.2.2, 4c.2.4, 4c.3.1 (UI part) done
Mode: Strict TDD. Branch `feat/138-invite-join-ui` from dev 46d608d5. 4c.3.2 (commit/PR) is left to the orchestrator.
- RED: with the new tests and production code stashed, `compileDebugUnitTestKotlin` failed (unresolved `InviteViewModel`, `displayCode`, `shareText`, `JoinScreen`, `JoinUiState`, `UidScopedInviteRepository`, tags). Clock-skew RED: `InviteCodeTest` + `CreateInviteUseCaseTest` ran 12 tests, 4 failed (expected 7 days minus 1 minute).
- GREEN: `InviteViewModel` (issues the invite on entry, retry, offline/generic messages), `JoinViewModel` (uses `JoinListUseCase`; one message per `JoinResult`; `Joined` and `AlreadyMember` set `joinedListId`), `InviteScreen`/`JoinScreen` (stateless, tagged), `InviteRoute` (clipboard via `LocalClipboard`, share via `Intent.ACTION_SEND`) and `JoinRoute`; "Invite" on the detail screen, "Join a list" on the overview; nav routes `lists/{id}/invite` and `join-list` (pops itself and opens the list after joining).
- DI: `CloudServices.invites`, `UidScopedInviteRepository` (new, tested) over `FirestoreInvites`, `AppContainer.{invite,join}ViewModelFactory`; `InMemoryInviteRepository` wired in `E2eApp` and `SmokeTestApp`. No new e2e flow.
- Clock skew: `Invite.issue` caps validity at 7 days minus `CLOCK_SKEW_MARGIN` (1 minute); existing 7-day assertions updated.
- 4c.3.1 UI part: lowercase, grouped and confusable input is normalized; 11 and 13 characters (and an invalid symbol) are rejected without a server call.
- Gates: `:app:testDebugUnitTest spotlessCheck assembleE2e :app:lintDebug` green (362 tests, 0 failures, 11 skipped); detekt with baseline clean. `google-services.json` restored byte-identical.
- Over budget: about 900 changed lines (about 510 production, 390 tests).

## Slice 5-i (account deletion domain, adapter, rules; issue #142): 5.1.1, 5.1.2, 5.1.4, 5.2.1 done; 5.3.1 domain and rules part done
Mode: Strict TDD. Branch `feat/142-account-deletion-domain` from dev 0e40b6ec. 5-ii (UI, ViewModel, strings, DI, e2e in-memory: 5.1.3, 5.2.2) and 5-iii (docs and config: 5.2.3, 5.2.4) are not done.
- Rules RED: `deletion.test.js` with the old rules: 127 tests, 3 failed (owner read and delete of `users/{uid}/invites/*`, the invite plus index batch delete). GREEN after `allow read, delete: if isOwner(uid)`: 127/127. `privateInvites.test.js` no longer asserts that the owner cannot read or delete.
- Unit RED: `DeleteAccountUseCaseTest`, `FirebaseAccountDeletionTest` and fakes failed to compile (unresolved `AccountDeletion`, `AccountDeletionOfflineException`, `ListMembership`, `AccountRemote`, `FirebaseAccountDeletion`). GREEN: 21 new tests; total 383 tests, 0 failures, 11 skipped.
- Added: `domain/port/AccountDeletion.kt` (granular idempotent steps, `ListMembership`, `AccountDeletionOfflineException`), `domain/usecase/DeleteAccountUseCase.kt` (`DeleteAccountResult`: Done, ReauthenticationDeclined, ReauthenticationFailed, NeedsConnection, Failed), `data/firebase/{AccountRemote (+ Reauthenticator), FirebaseAccountDeletion, FirestoreAccountRemote}.kt`.
- Order in the use case: online check, reauth (unless `auth_time` <= 5 min), own invites, each membership (sole: `ListCascade`, else own member doc), `users/{uid}` books and invite index, `currentUser.delete()`, then terminate and clearPersistence. The cache is kept until the account is gone, so a retry works. Interrupted runs resume because every step lists what is left.
- Design notes: an invite and its `users/{uid}/invites` entry are deleted in one batch (invite first), because the invite delete needs membership and a half pair could not be finished after leaving; an index entry whose invite is already gone is deleted alone. Copies in other lists are untouched (D12 has no identifying field). No rule for the `users/{uid}` document itself: it never exists, only its subcollections do.
- Not done: `Reauthenticator` implementation (needs the password or Google flow: 5-ii), DI wiring, e2e in-memory deletion, an emulator IT for the adapter (`FirestoreAccountRemote` is untested glue, manual check at 5.3.2), `users/{uid}/**` deletion of other subcollections than `books` and `invites` (the rules deny any other path).
- Risks: `deleteUser()` can still throw a recent-login error if the reauthentication did not refresh the token; `inviteExists` true but no longer a member (removed by others) makes that batch fail on retry.
- Gates: `:app:testDebugUnitTest spotlessCheck` green (placeholder `google-services.json` swap, restored byte-identical), detekt CLI with baseline exit 0, rules suite 127/127. Changed lines: about 274 production, 423 tests, 79 rules and rules tests.

## Slice 5-ii (account deletion UI, Reauthenticator, DI, in-memory deletion; issue #142): 5.1.3, 5.2.2 done; 5.3.1 UI part done
Mode: Strict TDD. Branch `feat/142-account-deletion-ui` from dev 6eb15db7. 5-iii (docs and config: 5.2.3, 5.2.4) and the `backend/` grep of 5.3.1 are not done.
- RED: with only the tests written, `:app:compileDebugUnitTestKotlin` failed with unresolved references (`DeleteAccountViewModel`, `DeleteAccountUiState`, `DeleteAccountMessages`, `DeleteAccountTags`, `DeleteAccountScreen`, `PasswordPromptDialog`, `PasswordRequest`, `ReauthPasswordPrompt`, `ReauthMethod`, `ReauthRemote`, `ProviderReauthenticator`).
- GREEN: 27 new tests (DeleteAccountViewModelTest 11, DeleteAccountScreenTest 6, ProviderReauthenticatorTest 7, ReauthPasswordPromptTest 3) plus one new `MainActivitySmokeTest` case that drives the whole flow (entry button, type DELETE, confirm, in-memory deletion, sign-in screen shown). Total 411 tests, 0 failures, 11 skipped.
- Added: `ui/account/{DeleteAccountViewModel (+ UiState, Messages), DeleteAccountScreen (+ PasswordPromptDialog), DeleteAccountRoute, DeleteAccountTags, ReauthPasswordPrompt}`, `data/firebase/{ProviderReauthenticator (+ ReauthRemote, ReauthMethod, PasswordPrompt), FirebaseReauthRemote}`, `e2e/InMemoryAccountDeletion`. DI: `CloudServices.accountDeletion: (uid) -> AccountDeletion`, `AppContainer.deleteAccountViewModelFactory(uid)`, `LibrosLeidosApp.reauthPrompt`, `E2eApp` and `SmokeTestApp` wire the in-memory deletion. `MainActivity`: "Delete account" button next to sign-out on the list screen and a `delete-account` destination.
- Design notes: confirmation is a typed word (`DELETE`), the delete button stays disabled until it matches; each `DeleteAccountResult` has one message and keeps the confirmation, so a retry is one tap. Success needs no navigation of its own: `currentUser.delete()` flips the auth state and `AuthGate` shows sign-in. The uid reaches the factory from `AuthGate`'s signed-in lambda, so no uid-scoped wrapper was needed. Reauth is by provider: `FirebaseReauthRemote.method()` reads `providerData` (Google, or email/password), reauthenticates and then calls `getIdToken(true)` so `auth_time` is fresh before `delete()`. The email password comes from a dialog through `PasswordPrompt` (`ReauthPasswordPrompt` publishes a request, the route renders it); dismissing it is `AuthResult.Cancelled`, i.e. `ReauthenticationDeclined`. Google reuses `GoogleCredentialProvider` (account chooser). Strings follow the existing style (constants in a Messages object plus literals in the screen); no new e2e flow (no flow spec requires it).
- Suppressions: `LongParameterList` on `CloudServices` (8th service) and `TooManyFunctions` on `AppContainer` (12th function), same justification as the existing `ListsScreen` suppression: pure wiring.
- Not done: manual device check of reauth for both providers and the real `getIdToken(true)` effect (5.3.2 `[USER]`); `FirebaseReauthRemote`/`FirestoreAccountRemote` are untested SDK glue; a federated provider other than Google or password is `Unsupported` and fails with a reauth message; 5-iii docs.
- Gates: `:app:testDebugUnitTest spotlessCheck assembleE2e :app:lintDebug` green (real `app/src/debug/google-services.json` moved aside and restored byte-identical, cmp verified), detekt CLI with baseline exit 0.
- Changed lines: about 940 added and 5 removed (prod about 505, tests about 440), OVER the 800 budget. Proposed split if required: unit A = `ProviderReauthenticator.kt`, `FirebaseReauthRemote.kt`, `ProviderReauthenticatorTest.kt` (about 220 lines, self-contained); unit B = the rest (about 720 lines; it needs A for the `LibrosLeidosApp` wiring, so B goes second).

## Slice 5-iii (docs and config): 5.2.3, 5.2.4 complete; 5.3.1 grep part reported, not ticked

Mode: Strict TDD, docs equivalent (contract scripts and greps as the tests). All uncommitted. 69 added / 7 deleted lines in 3 files.

| Task | Files | Before | After |
|---|---|---|---|
| 5.2.3 | `README.md` (Spanish, +62/-2), `openspec/config.yaml` (+8/-5) | grep `backend/` (excl. `.git`, `openspec`, `node_modules`) had 1 hit; config still named Room and "single-user" | README has the Firebase section (stack, providers, SHA-1, `google-services.json` placement, App Check checklist, `rules-tests` and emulator IT commands, build types, rules deploy); config states Firebase stack, `data/{firebase,remote}`, emulator integration layer and the `rules-tests` verify rule |
| 5.2.4 | `docs/secrets.md` (+1) | `test-secrets-contract.sh` pass, `check-secrets-contract.sh` pass | same two pass after the rule "no Firebase secret in the repo; placeholder is inert; CI uses no Firebase credential" |
| 5.3.1 (grep) | none | `scripts/test-kover-summary.sh:70` only | same: a Kover XML fixture class name `com/example/backend/App`, unrelated to the removed backend; no dangling reference. Left unchanged and the box unticked pending the orchestrator's call |

Gates: `actionlint` 0, `shellcheck scripts/*.sh` 0, `test-rules-ci-config.sh` and `test-e2e-ci-config.sh` pass.
Facts: the placeholder `app/google-services.json` uses applicationId `com.sergiolopez.rincondelectura` and project `demo-libros`; Node comes from `.nvmrc` (24.22.3, `firebase/package.json` engines >=24.12), not Node 20; rules tests need JDK 21. Open: 5.3.2 final verification and its [USER] checks.
- Follow-up in 5-iii: the only `backend/` grep hit was the Kover XML fixture in `scripts/test-kover-summary.sh` (`com/example/backend`). Renamed to `com/example/app`; `bash scripts/test-kover-summary.sh` and shellcheck pass, and the grep is now empty, so 5.3.1 is ticked.
