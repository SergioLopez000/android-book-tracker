# Tasks: want-to-read

Strict TDD is active: in every behavior unit the failing test (RED) comes first, then the minimal implementation (GREEN), then triangulation and refactor (TRIANGULATE). Android tests are JVM/Robolectric (`./gradlew :app:testDebugUnitTest`); rules tests run from `firebase/` with JDK 21 and the Node of `.nvmrc`: `node_modules/.bin/firebase emulators:exec --only firestore --project demo-libros "npm test"`; e2e unit tests are `cd e2e && npm run test:unit`; the e2e flows run on the e2e build type (CI, 320x640 emulator, 60 s mocha timeout). Tasks flagged **[USER]** are manual steps the apply phase does not perform. Package root `A/` = `app/src/main/java/com/librosleidos/`; tests `T/` = `app/src/test/java/com/librosleidos/`; e2e build type `E/` = `app/src/e2e/java/com/librosleidos/`.

Commit rule for every unit: `lefthook` pre-commit and commit-msg hooks MUST run, `--no-verify` is forbidden, Conventional Commits only, footer `Refs #19`, no AI attribution or Co-Authored-By. Each slice is one PR to `dev`; each unit below is one reviewable commit inside its slice PR, with its tests and docs in the same commit.

Spec refs: `BE` book-entry, `ME` movie-entry, `BL` book-library, `ML` movie-library, `LS` library-statistics, `SBL` shared-book-lists, `CBS` cloud-book-sync, `FSR` firestore-security-rules, `E2E` e2e-testing. Design refs `D1`..`D16`. Feature specs S1–S16 (`odd/tasks/want-to-read.md`; S13–S16 from L5–L8).

Task Size high-risk items used in the `Risk:` lines: 1 data/format, 2 security/rules, 3 contracts, 5 delivery/deploy.

## Review Workload Forecast

Authored changed lines (production + tests + docs), excluding generated files. S15 (`addedAt`) split slices 1, 2 and 4 into a/b to keep each PR at or under ~400 lines. Slice 7 is split for size alone: the book form together with the date field would be ~480 lines, so the behavior-preserving extraction of the date field (7a, ~150, no S15) goes first and the book form (7b, ~330) stays under ~400. Slice 8 (~340) fits as one PR.

| Slice (PR) | Content | Est. authored lines | Specs | Risk |
|---|---|---|---|---|
| 1a | **Firestore rules**: finished and wishlist shapes (status enum), list copies finished only, rules tests | ~300 | S4, S10, S11, S12 | 2, 1 |
| 1b | **Firestore rules**: `addedAt` required on the wishlist shape (server time or unchanged), denied on finished entries and list copies, rules tests and non-vacuity | ~220 | S12, S15 | 2, 1, 5 |
| 2a | Domain: `EntryStatus`, `addedAt`, entry model and invariants, port `status` parameter and every forwarder | ~300 | S1, S3, S4, S11, S15 | 3, 1 |
| 2b | Domain: per-status `filterAndSort` (wishlist oldest added first, a queue), `countByYear`, `GetEntriesUseCase`, statistics and copy picker finished-only | ~220 | S8, S10, S15, S16 | 3 |
| 3 | Save validation (status, wishlist fields, missing date, `allowWishlist`, `addedAt` normalization), copy guard | ~350 | S2, S4, S6, S10, S15 | 3, 2 |
| 4a | Data: `EntryStatusField`; book DTO/mapper: status and `addedAt` encode/decode | ~300 | S2, S4, S11, S15 | 1 |
| 4b | Data: movie DTO/mapper; repository triangulation; local adapter IT incl. offline create-then-edit | ~280 | S2, S4, S11, S15 | 1 |
| 5 | Book library tabs and Want to read tab, search per tab (unwired actions) | ~400 | S7, S9, S14, S15 | none |
| 6 | Movie library tabs and Want to watch tab, search per tab | ~300 | S7, S9, S14, S15 | none |
| 7a | Shared `EntryDateField` extracted from the movie form | ~150 | S5, S13 | none |
| 7b | Book form: status control (hidden by default), date finished picker, back to wishlist, mark-as-read prefill, `addedAt` carried | ~330 | S4, S5, S6, S13, S14, S15 | none |
| 8 | Movie form: status control (hidden by default), back to wishlist, mark-as-watched prefill, `addedAt` carried | ~340 | S4, S5, S6, S14, S15 | none |
| 9 | Wiring: routes (`wishlist`, `finish`), row actions, personal forms with status, list forms without; first build that writes `status` and `addedAt` | ~350 | S5, S7, S10 | 5 |
| 10 | E2e: tag mirror, Page Objects, `wantToRead.e2e.ts`; README | ~400 | S5–S8, S13, S15 | none |
| **Total** | | **~4240** | | |

| Field | Value |
|---|---|
| Chained PRs recommended | Yes: 14 slice PRs to `dev`, each after the slices it depends on merged |
| 400-line budget risk | Low–Medium: slices 5 and 10 forecast ~400. Split points if one crosses 450 at apply: 5 → the wishlist row and empty text to a 5b PR; 10 → movie flow and README to a 10b PR |
| 800-line budget risk | Low |
| High-risk items | Slices 1a and 1b (rules: security and data validation; deploy) need independent review and their own PRs; 2a/2b (port and model contract); 3 (contract, app-side S2 validation); 4a/4b (stored format); 9 (delivery: first writer of `status` and `addedAt`, gated by the rules deploy) |
| Decision needed before apply | The user approves the revised plan (T2). Every plan question is closed (S13–S16) |

### Slice order and dependencies

- 1a → 1b (both rules; independent of the app slices; first so the deploy can happen early).
- 2a → 2b → 3 → 4a → 4b. 5 and 6 need 2b. 7a is independent. 7b needs 3 and 7a; 8 needs 3 and 7a. 9 needs 4b, 5, 6, 7b, 8 **and [USER] U1**. 10 needs 9.
- Slices 2a–8 add no way to create a wishlist item: the status control is hidden until slice 9 wires it. Slices 5 and 6 show the tabs (the wishlist tabs stay empty); slices 7a/7b make the book date-finished picker visible (S13).

### Deploy ordering (rules before app)

1. Slices 1a and 1b merge to `dev` (1b completes the wishlist shape; deploying 1a alone is harmless but not enough for slice 9).
2. **[USER] U1** deploys the rules to the dev Firebase project.
3. Only then slice 9 merges (the first build that writes `status: "wishlist"` and `addedAt`). Against older rules such a write is denied as a whole and, writes being fire-and-forget, the item would silently never reach the server.
4. Before any build containing slice 9 is promoted to staging or production, **[USER] U3** deploys the same rules to that environment's Firebase project first.
5. Finished entries need no ordering: they are written without `status` and `addedAt`, valid under old and new rules (D7, D16).
6. Rollback in reverse: app slices first, then the rules (see Slice 1a/1b rollback).

---

## Slice 1a (PR1a): Rules, status shapes (~300 lines) — HIGH RISK, own PR

Files: `firebase/firestore.rules`, `firebase/tests/helpers.js`, `firebase/tests/wishlist.test.js`.

Risk: 2 (security rules and data validation on every entry path), 1 (stored shape of wishlist documents). Independent review required.

- [x] 1a.1 RED: in `helpers.js` add `validWishlistBook(overrides)` (`title`, `author`, `coverUrl: null`, `status: "wishlist"`, `updatedAt`) and `validWishlistMovie(overrides)` (`title`, `director`, `status: "wishlist"`, `updatedAt`); 1b adds `addedAt` to both. In `wishlist.test.js` the personal cases: wishlist book and movie allowed (movie also with `year` and a valid `posterUrl`); wishlist with `dateFinishedEpochDay` / `dateWatchedEpochDay`, `rating` 7, `review` "Great", `review` "" denied; `status` "reading", "WISHLIST", "", null, 1 denied (on both shapes); finished with `status: "finished"` allowed; finished without date (with and without `status`) denied; legacy document (created without `status` through `withSecurityRulesDisabled`) updated without `status` allowed; wishlist `title` of 301 characters and a hostile `posterUrl` denied; user B writing A's wishlist book denied. Fails: `status` not in `hasOnly`. Spec: FSR "Entry Status Validation", "Data Validation and Size Limits", "Movie Data Validation".
- [x] 1a.2 RED: list cases: member writes a wishlist book to a book list and a wishlist movie to a movie list → denied; finished copy without `status` and with `status: "finished"` → allowed (book and movie). Spec: FSR "List Copies Are Finished"; SBL "Only Finished Entries in Lists".
- [x] 1a.3 GREEN: split `validBook()` into `validFinishedBook()` and `validWishlistBook()`, `validMovie()` into `validFinishedMovie()` and `validWishlistMovie()`, with shared helpers taking `data` (D9); personal paths accept either shape, list paths only the finished shape. Comments explain the legacy rule (no `status` = finished).
- [x] 1a.4 TRIANGULATE: whole rules suite green (no existing case changes); non-vacuity against a temporary relaxed copy (wishlist book shape allowing `rating`; list book path accepting the wishlist shape) recorded as failing, the copy not committed. Spec: FSR "Emulator Rules Tests".
- [x] 1a.5 Commit `feat(rules): accept the wishlist status on personal entries only`. Rollback boundary: revert this PR (together with 1b) and redeploy the previous rules **only after** every app build containing slice 9 is reverted in that Firebase project; finished documents are valid under both versions.

## Slice 1b (PR1b): Rules, date added (~220 lines) — HIGH RISK, own PR

Files: `firebase/firestore.rules` (`validAddedAt`, wishlist `hasOnly`/`hasAll`), `firebase/tests/helpers.js` (`addedAt: serverTimestamp()` in the wishlist fixtures), `firebase/tests/wishlistAddedAt.test.js`.

Risk: 2 (a loose check would let a client forge or backdate the order; a strict one would deny offline edits), 1 (required field of the wishlist shape), 5 (with 1a, must be deployed by [USER] U1 before slice 9 merges).

- [x] 1b.1 RED: create with `addedAt` = server time allowed (book and movie); create with a client `Timestamp` one hour ago and one hour ahead, the string "2026-03-01", 1, null, or without `addedAt` denied; update of a stored wishlist document sending the stored `addedAt` allowed; update re-stamped with `serverTimestamp()` allowed; update with another client timestamp denied; a stored finished document rewritten as wishlist with server time allowed and with a client time denied; a finished personal entry, a finished list copy and a wishlist list copy carrying `addedAt` denied. Fails: `addedAt` not in the shape. Spec: FSR "Entry Status Validation" (date-added scenarios), "List Copies Are Finished"; CBS "Stored Date Added"; D6, D9.
- [x] 1b.2 GREEN: `validAddedAt(data)` = `data.addedAt is timestamp && (data.addedAt == request.time || (resource != null && resource.data.get('addedAt', null) == data.addedAt))`; `addedAt` added to both wishlist `hasOnly` and `hasAll`; finished shapes unchanged (so `addedAt` stays denied there). Comment the offline re-stamp reason.
- [x] 1b.3 TRIANGULATE: whole suite green; non-vacuity: a relaxed copy where `validAddedAt` accepts any timestamp, and one where it is optional, both make the suite fail (recorded, not committed). Spec: FSR "Emulator Rules Tests" ("Relaxed wishlist rule fails").
- [x] 1b.4 Commit `feat(rules): require a server-set addedAt on wishlist entries`. Rollback boundary: as 1a (revert 1b alone only while no build containing slice 9 is in use; after that, revert the app first).

## Slice 2a (PR2a): Domain model and port (~300 lines)

Files: `A/domain/model/{EntryStatus.kt,LoggedEntry.kt,Book.kt,Movie.kt}`, `A/domain/port/EntryRepository.kt`, `A/data/firebase/{FirestoreEntryRepository,UidScopedEntryRepository}.kt`, `E/e2e/InMemoryEntryRepository.kt`, `T/domain/usecase/{FakeBookRepository,FakeMovieRepository}.kt`, `T/domain/model/TestEntry.kt`; null-date call sites (`A/ui/list/BookListScreen.kt:199`, `A/ui/movies/MovieListScreen.kt:166`, `A/ui/edit/BookEditViewModel.kt:81`, `A/ui/movieedit/MovieEditViewModel.kt:83`, `A/data/firebase/{BookMapper,MovieMapper}.kt` `toDto`: adjusted only to compile, finished entries encoded as today; wishlist encoding arrives in 4a/4b). Tests `T/domain/model/{EntryStatusTest,EntryInvariantsTest}.kt`.

Risk: 3 (port `observe` signature, `LoggedEntry` and entry constructors are shared contracts), 1 (domain shape the stored format maps to).

- [x] 2a.1 RED: `Book`/`Movie` invariants: FINISHED without a date throws; FINISHED with `addedAt` throws; WISHLIST with a date, a rating or a non-empty review throws; WISHLIST with title only, with or without `addedAt`, is valid; defaults are FINISHED and `addedAt = null`; existing constructors compile unchanged. Spec: BE "Book Status", ME "Movie Status"; D1, D2.
- [x] 2a.2 GREEN: `EntryStatus`, `LoggedEntry.status` and `addedAt: Instant?`, nullable `loggedOn`, `Book.dateFinished: LocalDate?`, `Movie.dateWatched: LocalDate?`, `status` and `addedAt` last with defaults, `init` invariants.
- [x] 2a.3 RED/GREEN: `EntryRepository.observe(..., status = FINISHED)` with every implementation and fake forwarding it (a fake records the received status). PRESERVE: the full JVM suite stays green with the defaults.
- [x] 2a.4 Commit `feat(domain): add the entry status and date added to the entry model`. Rollback boundary: revert this PR (no stored data changes; nothing can create a wishlist entry yet).

## Slice 2b (PR2b): Per-status queries (~220 lines)

Files: `A/domain/model/{BookQuery,YearCount}.kt`, `A/domain/usecase/{GetEntriesUseCase,GetEntryStatsUseCase}.kt`, `E/e2e/InMemoryEntryRepository.kt`. Tests `T/domain/model/{LoggedEntryQueryTest,EntryStatsTest}.kt`, `T/domain/usecase/{GetBooksUseCaseTest,GetEntryStatsUseCaseTest}.kt`, `T/ui/lists/ListDetailViewModelTest.kt`.

Risk: 3 (shared ordering contract used by Firestore, the e2e fake and the test fakes).

- [x] 2b.1 RED: `filterAndSort(..., status)`: FINISHED keeps today's results for every existing case (PRESERVE: `LoggedEntryQueryTest`, `BookQueryTest`, `MovieQueryTest` unchanged) and drops wishlist entries; WISHLIST returns only wishlist entries as a queue: `addedAt` ascending (Monday, Tuesday, Wednesday), equal `addedAt` by title ignoring case ("Annihilation" before "beloved"), then id; entries with `addedAt == null` after every stamped entry, ordered among themselves by title ignoring case, then id ("Beloved" Monday, then "Anansi" null, "Zami" null); a later re-added entry (new, later `addedAt`) goes last; `minRating`, `fromEpochDay` and `sort` ignored. `countByYear` with wishlist entries counts only finished ones. Spec: BL "Want to Read Tab", ML "Want to Watch Tab", LS "Statistics Count All Entries of the Section"; D4, D6.
- [x] 2b.2 GREEN: `filterAndSort`, `countByYear`, `GetEntriesUseCase(..., status = FINISHED)`.
- [x] 2b.3 RED/GREEN: with a fake holding finished and wishlist entries: `GetEntryStatsUseCase` counts finished only (S8); `ListDetailViewModel.personalEntries` (copy picker) holds finished only and "You have no books to copy." applies when only wishlist entries exist (S10); `GetEntriesUseCase(status = WISHLIST)` returns the wishlist in D6 order (oldest first, null last). Update the stats use case doc comment (D14). Spec: LS; SBL "Only Finished Entries in Lists".
- [x] 2b.4 RED/GREEN: `E/e2e/InMemoryEntryRepository` (and `E2eAppSmokeTest`/`InMemoryServicesTest`) stamps a WISHLIST entry saved with `addedAt == null` with the current instant, standing in for the server marker, and keeps a given `addedAt`; it clears nothing else. This gives the e2e build a real date-added order.
- [x] 2b.5 Commit `feat(domain): filter entries by status and order the wishlist by date added`. Rollback boundary: revert this PR.

## Slice 3 (PR3): Save validation and copy guard (~350 lines)

Files: `A/domain/usecase/{SaveBookUseCase,SaveMovieUseCase}.kt`, `A/ui/lists/ListDetailViewModel.kt`, `A/di/AppContainer.kt` (list save use cases with `allowWishlist = false`), `A/ui/edit/BookEditViewModel.kt` and `A/ui/movieedit/MovieEditViewModel.kt` (map the new rejections; `when` exhaustiveness). Tests `T/domain/usecase/{SaveBookUseCaseTest,SaveMovieUseCaseTest}.kt`, `T/ui/lists/ListDetailViewModelTest.kt`, `T/di/AppContainerTest.kt`.

Risk: 3 (save request and rejection contract), 2 (app-side enforcement of the S2/S4 security criterion before the database).

- [x] 3.1 RED: `SaveBookUseCase` with a fixed clock: WISHLIST with rating 7 / a date / review "Great" → `WISHLIST_HAS_FINISHED_FIELDS`, nothing persisted (fake repository unchanged); WISHLIST with title only → saved with status WISHLIST, no date, no rating, review "" and the request's `addedAt` (null stays null; a given `Instant` is kept); FINISHED with an `addedAt` in the request → saved with `addedAt` null; FINISHED without date → `MISSING_DATE_FINISHED`; order: blank title first, then status rules, then rating, then date; `allowWishlist = false` + WISHLIST → `WISHLIST_NOT_ALLOWED`; PRESERVE: every existing case passes with the defaults. Spec: BE "Book Status", SBL "Only Finished Entries in Lists"; D5.
- [x] 3.2 GREEN: `SaveBookRequest.status` and `addedAt`, nullable `dateFinished`, rejections, `addedAt` normalization, optional `clock`.
- [x] 3.3 RED/GREEN: the same for `SaveMovieUseCase` (`MISSING_DATE_WATCHED`; year still validated on a wishlist movie; poster and `addedAt` kept on the wishlist). Spec: ME "Movie Status".
- [x] 3.4 RED/GREEN: `onCopyEntry` with the id of a wishlist entry copies nothing; the list book/movie edit factories build use cases that reject WISHLIST (`AppContainerTest`). The ViewModels map the new rejections to the D13 messages under `*_edit_error_status` / the date field. Spec: SBL "Only Finished Entries in Lists"; D15.
- [x] 3.5 Commit `feat(domain): validate the entry status on save`. Rollback boundary: revert this PR (pure logic; no stored data change).

## Slice 4a (PR4a): Stored status and date added, books (~300 lines)

Files: `A/data/firebase/{EntryStatusField.kt,BookDto.kt,BookMapper.kt}`. Tests `T/data/firebase/{EntryStatusFieldTest,BookMapperTest}.kt`.

Risk: 1 (stored document format; legacy reading; no migration).

- [x] 4a.1 RED: `EntryStatusField`: encode FINISHED → `null` (no key), WISHLIST → "wishlist"; decode absent/null/"finished" → FINISHED, "wishlist" → WISHLIST, "reading", "WISHLIST", "", 1 → `null`. Spec: CBS "Stored Entry Status", "Reading the Entry Status"; D7, D8.
- [x] 4a.2 RED: book encode with a marker object: a wishlist book with `addedAt == null` → fields exactly `title`, `author`, `coverUrl`, `status`, `addedAt` (= the marker), `updatedAt` (= the marker); with `addedAt` 2026-03-01T10:00:00.123456Z → `addedAt` is a `Timestamp` of exactly that instant; a finished book's fields are exactly today's (no `status`, no `addedAt`; PRESERVE: existing `BookMapperTest` field-set assertions unchanged). Decode: a document without `status` reads as today; "wishlist" with a `Timestamp` `addedAt` → wishlist book with that `Instant`; "wishlist" with `addedAt` missing, null, a string or a number → wishlist book with `addedAt == null` (kept, not skipped); `addedAt` on a finished document ignored; unknown status, a wishlist document with `rating`/`review`/date, and a finished document without date → skipped. Round trip both statuses (microsecond-exact `addedAt`). Spec: CBS "Stored Entry Status", "Stored Date Added", "Reading the Entry Status", "No Status Migration".
- [x] 4a.3 GREEN: `BookDto(status, addedAt: Instant?, review: String?, dateFinishedEpochDay: Long?)`, mapper encode/decode with `EntryStatusField` and the `Timestamp` ↔ `Instant` conversion of `InviteMapper` (D6, D7); `EntryCodec.encode(dto, updatedAt)` signature unchanged, the same marker used for a null `addedAt`.
- [x] 4a.4 Commit `feat(data): store the book status and date added`. Rollback boundary: revert this PR; no document was written with `status` yet (no UI creates wishlist entries before slice 9).

## Slice 4b (PR4b): Stored status and date added, movies (~280 lines)

Files: `A/data/firebase/{MovieDto.kt,MovieMapper.kt}`. Tests `T/data/firebase/{MovieMapperTest,FirestoreEntryRepositoryTest}.kt`, local `T/data/firebase/FirestoreEmulatorIT.kt`.

Risk: 1 (stored document format).

- [x] 4b.1 RED/GREEN: as 4a.2/4a.3 for movies (wishlist keeps `year` and `posterUrl`; an invalid poster still reads as unset; `addedAt` rules identical). Spec: CBS "Stored Movie Fields", "Stored Date Added".
- [x] 4b.2 TRIANGULATE: `FirestoreEntryRepositoryTest` with a fake remote holding a legacy, a wishlist, a wishlist without `addedAt`, an unknown-status and a valid finished document: the finished observe shows the legacy and finished ones; the wishlist observe shows the wishlist ones with the unstamped one last; the unknown one never appears and is never written.
- [x] 4b.3 Local adapter IT (`EMULATOR_JAVA_HOME=<jdk21> bash scripts/run-firestore-adapter-it.sh`, never in CI) against the rules of 1a/1b: a wishlist round trip stores a server `addedAt`; an edit keeps it; mark-as-finished removes `status` and `addedAt`; back to the wishlist stamps a later `addedAt`; offline create then edit (network disabled, both writes queued, network enabled) ends with both writes accepted. Record the result in the PR.
- [x] 4b.4 Commit `feat(data): store the movie status and date added`. Rollback boundary: revert this PR.

## Slice 5 (PR5): Book library tabs (~400 lines)

Files: `A/ui/library/{LibraryPage.kt,LibraryTabs.kt}`, `A/ui/list/{BookListViewModel,BookListScreen,BookListUiState,BookListTags}.kt`. Tests `T/ui/library/{ObserveLibraryTest,LibraryScrollTest}.kt`, `T/ui/list/{BookListViewModelTest,BookListScreenTest,BookListSearchScreenTest}.kt`.

Risk: none (UI over the slice-2b query; no data or contract change).

- [x] 5.1 RED: `observeLibrary` with `LibraryQuery(status = WISHLIST)` asks the source once with `(sort, ALL, ALL_TIME, WISHLIST)` and keeps the date-range and rating selections in the query; FINISHED unchanged (PRESERVE). `BookListViewModel.onTabSelected(WISHLIST)` shows only wishlist books in the D6 order (oldest added first, unstamped last); switching back restores "8+" and "Last Year"; the search query narrows the current tab only, keeps the order and survives a tab switch. Spec: BL "Library Tabs", "Want to Read Tab", "Search Within the Current Tab"; D10.
- [x] 5.2 GREEN: `LibraryQuery.status`, `observeLibrary`, ViewModel tab state.
- [x] 5.3 RED: screen: tabs "Read" / "Want to read" (S14) with tags `book_list_tab_finished` / `book_list_tab_wishlist`, tab role and selected state announced; the wishlist tab shows rows with cover, title, author, "Mark as read" (`book_list_mark_finished_button_<id>`, callback `onMarkFinished(id)`, not yet wired) and "Remove", no badge, no date and no date added, no date-range/sort/min-rating controls, the count line "3 books" / "1 of 2 books matching the search", the empty text "Nothing in Want to read yet. Add a book you plan to read."; Read tab unchanged (PRESERVE: existing screen tests). 320x640: tabs, controls and the first row visible (`LibraryScrollTest`). Spec: BL "Library Tabs", "Want to Read Tab", "Book Tab Tags", "List Read Books".
- [x] 5.4 GREEN: `LibraryTabs` composable (fixed above the list), wishlist row, copy. TRIANGULATE: the tab survives a configuration change (ViewModel) and starts on Read in a new ViewModel.
- [x] 5.5 Commit `feat(books): add Read and Want to read tabs`. Rollback boundary: revert this PR (the tabs disappear; no data touched).

## Slice 6 (PR6): Movie library tabs (~300 lines)

Files: `A/ui/movies/{MovieListViewModel,MovieListScreen,MovieListUiState,MovieListTags,MovieListRoute}.kt`. Tests `T/ui/movies/{MovieListTabsViewModelTest,MovieListTabsScreenTest,MovieListTabsRouteTest}.kt`, `T/ui/library/LibraryScrollTest.kt`, `T/{SmallScreenMovieListTest,MainActivitySmokeTest}.kt`.

Risk: none.

- [x] 6.1 RED: as 5.1/5.3 for movies: tabs "Watched" / "Want to watch" (`movie_list_tab_*`), wishlist row with poster or placeholder (poster rules unchanged), title, "director · year", "Mark as watched" (`movie_list_mark_finished_button_<id>`), "Remove", no badge/date/review; order oldest added first ("Tár", "aftersun", "Monster" when added in that order); count line and search per tab ("1 of 2 movies matching the search"); empty text "Nothing in Want to watch yet. Add a movie you plan to watch."; Watched tab unchanged (PRESERVE). Spec: ML "Movie Library Tabs", "Want to Watch Tab", "Search Movies Within the Current Tab", "Movie Tab Tags", "List Movies".
- [x] 6.2 GREEN: reuse `LibraryTabs` and the slice-5 pipeline. TRIANGULATE: tab kept after switching to Books and back (ViewModel scoped to the section entry). Also the PR #246 small-screen layout: "Add movie" on the count line's row; 320x640 app test `SmallScreenMovieListTest`.
- [x] 6.3 Commit `feat(movies): add Watched and Want to watch tabs`. Rollback boundary: revert this PR.

## Slice 7a (PR7a): Shared date field (~150 lines)

Files: `A/ui/components/{EntryDateField,EntryDateFieldTags}.kt` (moved from `MovieEditScreen.kt:176-240`), `A/ui/movieedit/MovieEditScreen.kt` (use it). Tests `T/ui/components/EntryDateFieldTest.kt`, `T/ui/movieedit/MovieEditScreenTest.kt` (PRESERVE).

Risk: none (behavior-preserving extraction).

- [x] 7a.1 RED/GREEN: `EntryDateField(date, today, label, actionLabel, tags, onDateChanged)`: shows `yyyy-MM-dd`, opens the picker preset to the value, future days not selectable, dismiss keeps the date; the movie form uses it with its current labels and tags and every existing movie date test passes unchanged (PRESERVE: ME "Choose Date Watched").
- [x] 7a.2 Commit `refactor(ui): extract the entry date field from the movie form`. Rollback boundary: revert this PR.

## Slice 7b (PR7b): Book form (~330 lines)

Files: `A/ui/edit/{BookEditScreen,BookEditViewModel,BookEditUiState,BookEditTags}.kt`. Tests `T/ui/edit/{BookEditViewModelTest,BookEditScreenTest}.kt`.

Risk: none (UI; the status control stays hidden until slice 9; the date picker reuses 7a).

- [x] 7b.1 RED: book form, finished (S13: every finished book form): "Date finished" field shows today for a new book and the stored date on edit; picker preset, future days disabled, dismiss keeps the date; tags `book_edit_date_field`, `_date_dialog`, `_date_confirm_button`. Spec: BE "Choose Date Finished", "Book Status Tags"; D11.
- [x] 7b.2 RED: `BookEditViewModel(statusEditable, initialStatus, markFinished, clock)`: with `statusEditable = false` (default) no status control is rendered and saves are FINISHED (PRESERVE); with `initialStatus = WISHLIST` the form hides date, rating and comment and saves with `addedAt` null; editing a loaded wishlist book and saving it as wishlist sends its loaded `addedAt`; selecting "Want to read" on a finished book shows the warning (`book_edit_status_warning`) and Save sends no date, no rating, empty review, `addedAt` null; selecting "Read" again before saving restores date, rating and comment; `markFinished = true` on a wishlist book sets "Read", today from the clock, "Not rated", empty comment and saves without `addedAt`; Cancel emits no save. Spec: BE "Book Status", "Mark a Book as Read", "Move a Book Back to Want to Read"; D12.
- [x] 7b.3 GREEN: state (`status`, `addedAt` as loaded, draft values kept), segmented status control (`book_edit_status_*`, S14 labels), field visibility, request mapping. TRIANGULATE: TalkBack announces "Read" selected / "Want to read" not selected.
- [x] 7b.4 Commit `feat(books): add the status choice and the date finished picker to the book form`. Rollback boundary: revert this PR (the picker leaves; the hidden status control was never reachable).

## Slice 8 (PR8): Movie form (~340 lines)

Files: `A/ui/movieedit/{MovieEditScreen,MovieEditViewModel,MovieEditUiState,MovieEditTags}.kt`. Tests `T/ui/movieedit/{MovieEditViewModelTest,MovieEditScreenTest,MovieEditScreenLookupTest}.kt`.

Risk: none (status control hidden until slice 9).

- [x] 8.1 RED: as 7b.2 for movies: wishlist hides date watched, rating and comment and keeps title, director, year, poster and the lookup (add screen); warning "Saving as want to watch removes the date watched, the rating and the comment."; back-to-wishlist save keeps year and poster and sends `addedAt` null; a wishlist edit sends its loaded `addedAt`; `markFinished` prefill (today from the clock, year kept, `addedAt` dropped); `statusEditable = false` renders as today (PRESERVE: lookup tests unchanged). Spec: ME "Movie Status", "Mark a Movie as Watched", "Move a Movie Back to Want to Watch", "Movie Status Tags".
- [x] 8.2 GREEN: state, control (`movie_edit_status_*`), request mapping, error mapping.
- [x] 8.3 Commit `feat(movies): add the status choice to the movie form`. Rollback boundary: revert this PR.

## Slice 9 (PR9): Wiring (~350 lines) — merge only after [USER] U1

Files: `A/MainActivity.kt` (edit routes gain `wishlist` and `finish` boolean arguments), `A/di/AppContainer.kt` (factories pass `statusEditable = listId == null`, `initialStatus`, `markFinished`), `A/ui/list/BookListRoute.kt`, `A/ui/movies/MovieListRoute.kt`, `A/ui/edit/BookEditRoute.kt`, `A/ui/movieedit/MovieEditRoute.kt`. Tests `T/MainActivitySmokeTest.kt`, `T/ui/list/BookListRouteTest.kt`, `T/ui/movies/MovieListRouteTest.kt`, `T/ui/movieedit/MovieEditRouteTest.kt`, `T/StatsWiringSmokeTest.kt`, `T/MovieListDetailSmokeTest.kt`.

Risk: 5 (first build that writes `status: "wishlist"` and `addedAt`; denied by older rules, so it must not merge before 1a and 1b are deployed to dev, and must not be promoted before the rules reach that environment).

- [x] 9.1 RED: smoke: on the Want to read tab "Add book" opens the form with "Want to read" selected; saving shows the book on that tab only; a second added book shows below it (end of the queue); a read book moved back shows last; "Mark as read" opens the form with "Read" and today; saving moves it to the Read tab with the same id; the Book statistics count it only after that; same flow for movies. Fails: routes and actions not wired. Spec: BE "Add Book Manually", "Mark a Book as Read"; ME "Add Movie Manually", "Mark a Movie as Watched"; BL/ML wishlist order; LS.
- [x] 9.2 RED: list forms ("Add book" in a book list, a list movie edit) show no status control and save finished copies; the copy picker never lists a wishlist book. Spec: SBL "Only Finished Entries in Lists".
- [x] 9.3 GREEN: routes, factories, route callbacks. PRESERVE: existing navigation, edit, list-detail and statistics smoke tests green; the edit title is "Edit movie" for mark-as-watched.
- [x] 9.4 Commit `feat(app): wire want to read and mark as finished`. Rollback boundary: revert this PR first in any rollback; wishlist documents already stored stay in Firestore, invisible to builds without the feature and harmless.

## Slice 10 (PR10): E2e and docs (~400 lines)

Files: `e2e/src/pages/{tags.ts,tags.test.ts,bookList.page.ts,bookEdit.page.ts,movieList.page.ts,movieEdit.page.ts}`, `e2e/src/tests/wantToRead.e2e.ts`, `README.md`.

Risk: none.

- [x] 10.1 RED: `tags.test.ts` pins `book_list_tab_*`, `movie_list_tab_*`, `*_mark_finished_button_<id>`, `*_edit_status_*`, `*_edit_status_warning`, `*_edit_error_status`, `book_edit_date_*` against the Kotlin values. GREEN: mirror in `tags.ts`. Spec: E2E "Want-to-Read Tags and Page Objects".
- [x] 10.2 Page Objects: `selectTab(status)`, `rowTitles()`, `markFinished(title)` in the list pages; `selectStatus(status)`, `readDate()`, `pickDate()` (books) in the edit pages; today computed at run time.
- [x] 10.3 `wantToRead.e2e.ts`, one behavior per test, each under 60 s: (a) add to Want to read, not in Read; (b) a second added book is listed after the first one, although its title sorts first (oldest added first); (c) mark as read: today prefilled, rate 8, shown in Read with "Rating 8 of 10"; (d) back to Want to read clears the rating ("Not rated" on marking again); (e) movie added to Want to watch and marked as watched ("Watched <today>"); (f) Book statistics empty with only a want-to-read book. The in-memory wiring has no server; its repository stamps `addedAt` on save (2b.4), and the order against the real server is covered by the 4b adapter IT. Spec: E2E "Want-to-Read Flow".
- [x] 10.4 README: feature bullet (Spanish text stays Spanish) and the note that older app versions do not show wishlist items.
- [x] 10.5 Commit `test(e2e): cover want to read and mark as finished`. Rollback boundary: revert this PR.

## [USER] steps and closing

- [x] U1 **[USER]** After slices 1a and 1b merge and **before slice 9 merges**: deploy the rules to the dev Firebase project, `firebase deploy --only firestore:rules --project <dev>` (JDK 21, from the repo root), and confirm in the Firebase console > Firestore > Rules that the published rules contain `validWishlistBook`, `validWishlistMovie` and `validAddedAt`. Record the deploy in the issue #19 log. Done (ticked at archive): after #240 merged, `firebase deploy --only firestore:rules --project rincon-de-lectura-b22af` from `dev` `9a048724`, compiled and released (ledger T4; L24: deployed 2026-12-21, before slice 9 merged).
- [ ] U2 **[USER]** After slice 10 merges: manual exploratory test of the dev build on a device (both sections: add to the wishlist from each tab and check oldest first (each new item at the end), an edit keeps the position, add offline then reconnect (item stays last), mark as read/watched with today and with a changed date, back to the wishlist with the warning (item goes to the end of the queue), search on each tab, statistics before and after marking, copy picker on a book list and a movie list showing only finished items, an existing pre-change entry still read/watched and editable, TalkBack on tabs and the status control, 320 dp width). Record it in a comment on #19 and add the `qa:approved` label.
- [ ] U3 **[USER]** Before promoting any build containing slice 9 from dev to staging or production: deploy the same rules to that environment's Firebase project first (`firebase deploy --only firestore:rules --project <env>`) and confirm them in the console; then promote.
- [x] 11.1 Verify report (`verify-report.md`), then archive: sync the delta specs into `openspec/specs/` and move the change to `openspec/changes/archive/YYYY-MM-DD-want-to-read/` with an archive report. Done: `verify-report.md` and `archive-report.md` in `openspec/changes/archive/2026-12-22-want-to-read/`; U2 and U3 stay open for the user.
