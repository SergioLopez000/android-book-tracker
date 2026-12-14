```yaml
schema: gentle-ai.verify-result/v1
evidence_revision: dev deac327ee (all 13 slices, S8 and the e2e split merged; #202 is the last)
verdict: pass_with_warnings
blockers: 0
critical_findings: 0
requirements: 37/37 delta (+2 S8, no delta)
scenarios: 138/138 delta + 6 S8
test_command: ./gradlew :app:testDebugUnitTest; firebase rules suite; cd e2e && npm run test:unit (CI unit-tests, rules and e2e-tests on #189-#202)
test_exit_code: 0 in CI (local unit runs: only the known FirebaseSpikeTest failures, #160)
build_command: ./gradlew spotlessCheck :app:lintDebug koverHtmlReportDebug; detekt CLI with baseline
build_exit_code: 0 per slice (kover skipped in slice 1 because of the #160 failures)
```

## Verification Report

**Change**: movies-section (issue #11)
**Mode**: Strict TDD
**Evidence revision**: `dev` `deac327ee`. Slice PRs #190-#202. Evidence comes from the orchestrator ledger (`odd/tasks/movies-section.md` Log L1-L41), the slice PRs and read-only greps of `app/src/test`, `e2e/src` and `firebase/tests`. There is no `app/src/androidTest`. Gradle, rules and Appium gates were not re-run for this report.

### Completeness
| Metric | Value |
|--------|-------|
| Tasks total | 57 |
| Tasks complete | 57 |
| Tasks incomplete | 0 |

Unchecked tasks at archive were ticked with a note from the Log: the commit tasks (commits and PRs recorded), the [USER] rules deploy 2.4.1 (L38), the manual test 13.5 (L41), 13.6 (per-slice gates and green CI, not re-run as one block) and 13.7 (this archive).

Requirement and scenario counts of the delta specs: section-navigation 5/15, movie-library 7/23, movie-entry 6/18 (new); shared-book-lists 6/22 (4 added, 2 modified), firestore-security-rules 4/24 (3 added, 1 modified), cloud-book-sync 3/10 (all added), account-deletion 2/9 (both modified), e2e-testing 4/17 (3 modified incl. Test-Only In-Memory Wiring, 1 added). Total 37 requirements and 138 scenarios; S8 adds 2 requirements and 6 scenarios (no delta).

### Independent verifications recorded in the Log
| Log | Risk item | Result |
|-----|-----------|--------|
| L11 | Slice 2 security rules | S4 and S6 met, no blockers; 6 rule mutations each caught; 27 scratch probes pass. 5 suggested regression tests added (rules 224/224). |
| L19 | Slice 4 account deletion of `users/{uid}/movies` | S4 met, no blockers; deletion not vacuous (dropping movies fails 3 tests). Advisories A1, A2, A3 (below). |
| L22 | Slice 10 list cascade and account deletion | S6 met (data layer), no blockers; 5 mutations each caught; cascade order valid under the deployed rules. Advisories: explicit `kind: null` read as books (admin-only), unknown-kind list not deletable in the app (design D9), two long KDoc lines, default `moviesRemote` param. Regression tests handed to slices 11/12 and added. |

L19 advisories: **A1** `dateWatchedEpochDay = Long.MAX_VALUE` throws `DateTimeException` uncaught by `FirestoreEntryRepository.kt:45`, so the list fails to load (same for books, pre-existing; only hand-edited documents). **A2** fractional dates are truncated and year 5 is accepted on read; the rules block both on write. **A3** the fake reuses `USER_COLLECTIONS`.

### Build & Tests Execution
- Unit: 567 (slice 1) -> 590 -> 636 -> 651 -> 662 -> 713 -> 738 -> 750 -> 754 (S8). The only failures are the known `FirebaseSpikeTest` ones (#160, local real `google-services.json`); some runs passed fully (L15).
- Rules: 143 -> 224/224 on the emulator; `bash scripts/test-rules-ci-config.sh` OK (L10, L11).
- Adapter ITs on the emulator: 13/13 (slice 4), 14/14 (slice 10) (L18, L21).
- e2e unit: `cd e2e && npm run test:unit` 33/33 (L37, L39).
- CI: green on #189-#202, including the Appium `e2e-tests` job: 5 movie tests + 3 book tests on #202 (L40).
- Manual: test in dev passed (L41); rules deployed and verified identical to dev (L38); `qa:approved` set on #11.

### Spec Compliance Matrix

Paths: `test/` = `app/src/test/java/com/librosleidos/`; `rules/` = `firebase/tests/`; `e2e/` = `e2e/src/`.

| Spec | Requirement / Scenario | Test(s) | Verdict |
|------|------------------------|---------|---------|
| section-navigation | Bottom Navigation Bar: Switch to Movies, Switch to Lists, Starts on Books, No shared-lists button | `test/ui/navigation/SectionBarTest` `threeItemsInOrderWithTheirLabelsAndTags`, `tappingAnItemReportsItsSection`; `test/MainActivitySmokeTest` `sectionsShowTheirTitleAndContent_andBackReturnsToBooks` | PASS |
| section-navigation | Bottom Navigation Bar: Hidden on other screens | `MainActivitySmokeTest` `movieAddAndEdit_hideTheBar_andStayInMovies`; `test/MovieListDetailSmokeTest` `openingAMovieList_addMovieSavesIntoTheListNotThePersonalMovies` (bar hidden on the detail) | PASS |
| section-navigation | Section State Kept: Filters kept, Sections independent, Search kept | `MainActivitySmokeTest` `eachSectionKeepsItsOwnFiltersAndSearch` | PASS |
| section-navigation | Back Behavior: Back from Movies, Back from Books exits, Back closes the search first | `MainActivitySmokeTest` `sectionsShowTheirTitleAndContent_andBackReturnsToBooks`; `test/ui/movies/MovieListRouteTest` `systemBack_closesAnOpenSearch_andDoesNotLeave` | PASS (Back from Books leaves the app: system behavior, not asserted separately) |
| section-navigation | Section Titles: Titles follow the section, Other screens keep the app title | `MainActivitySmokeTest` `sectionsShowTheirTitleAndContent_andBackReturnsToBooks`, `topBar_showsTheMagnifierOnMyBooksOnly` (app title on edit screens); `MovieEditRouteTest` `addModeShowsTheAddMovieTitle`, `editModeShowsTheEditMovieTitle` | PASS |
| section-navigation | Accessibility: Items announced, Items tagged | `SectionBarTest` `onlyTheSelectedItemIsSelectedAndAllAreTabs`, `itemsShowTheirLabelHaveDecorativeIconsAndA48dpTarget`, `threeItemsInOrderWithTheirLabelsAndTags`; `e2e/pages/tags.test.ts` `the bottom bar tags mirror the Kotlin Section enum` | PASS (TalkBack checked in the manual test, L41) |
| movie-library | List Movies: Movies present, Partial secondary line, Empty movie library | `test/ui/movies/MovieListScreenTest` `row_showsTitleDirectorYearWatchedBadgeAndReview`, `partialSecondaryLines_showOnlyThePresentParts`, `unratedMovie_showsNotRated_andEmptyReviewIsOmitted`, `emptyLibrary_showsTheEmptyMessageAndTheAddAction` | PASS |
| movie-library | List Movies: Movies separate from books | `MainActivitySmokeTest` `movieAddAndEdit_hideTheBar_andStayInMovies`; `e2e/tests/movieSection.e2e.ts` `adds a movie manually and keeps books separate`; `test/e2e/InMemoryServicesTest` `inMemoryMovies_areStoredApartFromTheBooks` | PASS |
| movie-library | List Movies: Offline movie library | `test/data/firebase/FirestoreEmulatorIT` `anOfflineMovieSaveReturnsIsReadFromTheCacheAndUploadsOnReconnect` (emulator, local only; not run in CI) | PASS (local IT only) |
| movie-library | Sort Movies: Default date sort, Rating sort with unrated last, Equal ratings | `test/domain/model/MovieQueryTest` `default date sort orders movies by date watched newest first`, `rating sort puts higher ratings first and unrated movies last`, `equal ratings are ordered by date watched newest first`; `MovieListViewModelTest` `rating sort puts the highest first` | PASS |
| movie-library | Filter by Date Range: Last month, All time by default | `MovieListViewModelTest` `last month keeps the movie watched 10 days ago only`, `defaults are All Time, Date and All with every movie by date watched`; `MovieQueryTest` `date range bound reads the date watched`; `MovieListScreenTest` `dateRangeRow_isLabelledDateWatched` | PASS |
| movie-library | Filter by Minimum Rating: Count line, Singular noun, Filter yields no matches, AND with the date range | `MovieListViewModelTest` `eight plus keeps the in-range size as the total`; `MovieListScreenTest` `filterEmpty_showsTheMovieFilterMessageAndCount`, `controls_areTaggedWithTheMoviePrefix_andForwardTheirChoice`; `test/ui/library/LibraryControlsTest` (count line "6 movies", "1 movie", "2 of 6 movies rated 8+") | PASS |
| movie-library | Search Movies: Search by director, Accent-insensitive title, Year not searched, Count line while searching | `MovieQueryTest` `search matches the director case-insensitively`, `search matches the title ignoring accents and case`, `search does not read the year`; `MovieListViewModelTest` `searching villeneuve narrows by director without re-querying and close restores`, `the year is not searched`; `MovieListRouteTest` `searchingByDirector_narrowsTheList_andCountsTheMatches`; `e2e/tests/movieSection.e2e.ts` `searches movies by title or director` | PASS |
| movie-library | Search Movies: Labels announced, Book search unchanged | `MovieListRouteTest` `registersMyMoviesAndTheMovieSearchLabels`; `test/ui/components/SearchTopBarTest` (custom labels, default unchanged); `BookListSearchScreenTest`/`BookListRouteTest` unchanged | PASS |
| movie-library | Delete Movie Entry: Delete confirmed, Delete cancelled | `MovieListViewModelTest` `delete confirmed removes the movie`, `delete requested then cancelled keeps the movie`; `MovieListScreenTest` `deleteDialog_showsTheMovieTextsAndForwardsTheActions`; `e2e/tests/movieSection.e2e.ts` `deletes a movie ending on the empty state` | PASS |
| movie-library | Movie Library Tags: Movie list tagged | `MovieListScreenTest` `tagValues_matchTheMovieLibraryTagsSpec`; `e2e/pages/tags.test.ts` `the static movie list tags mirror MovieListTags.kt` | PASS |
| movie-entry | Add Movie Manually: Manual entry, Id assigned, Unrated save | `test/domain/usecase/SaveMovieUseCaseTest` `saves a valid movie with every field and returns its new id`, `saves rating boundaries 1 and 10 and a null rating as unrated`; `MovieEditViewModelTest` `valid save stores the movie and emits SaveCompleted once`; `e2e/tests/movieSection.e2e.ts` `adds a movie manually and keeps books separate` | PASS |
| movie-entry | Add Movie Manually: Offline save | `FirestoreEmulatorIT` `anOfflineMovieSaveReturnsIsReadFromTheCacheAndUploadsOnReconnect` (local IT); manual test (L41) | PASS (local IT only) |
| movie-entry | No Metadata Lookup: Form has no lookup | `test/ui/movieedit/MovieEditScreenTest` `fieldsAreLabelledAndTagged_withNoMetadataLookup` | PASS |
| movie-entry | Validate Movie Fields: Blank title, Year boundaries, Empty year and director, Future date watched, Same title twice | `SaveMovieUseCaseTest` `rejects an empty or blank title and saves nothing`, `accepts the year boundaries 1888 and the current year`, `rejects the years 1887 and next year and saves nothing`, `saves an empty year and an empty director as unset`, `rejects a date watched of tomorrow and saves nothing`, `two saves of the same title get distinct ids`; `MovieEditViewModelTest` `blank title shows the title error and saves nothing`, `year 1887 shows the year error with the current year`, `future date watched shows the date error` | PASS |
| movie-entry | Choose Date Watched: Pick a past date, Future days disabled, Dismiss keeps the date | `MovieEditScreenTest` `dateFieldShowsTheDateAndOpensThePickerOnTap`, `theChooseDateIconOpensThePicker_andConfirmingKeepsThePresetDate`, `daysAfterTodayAreNotSelectable`, `dismissingThePickerKeepsTheDate` | PASS |
| movie-entry | Edit Existing Movie: Edit rating and comment, Clear the rating, Movie deleted elsewhere | `MovieEditViewModelTest` `edit mode loads the stored movie`, `editing keeps the id and clearing the rating saves unrated`, `unknown id shows not found and save does nothing`; `MovieEditScreenTest` `notFoundShowsTheMessageAndBack`; `e2e/tests/movieSection.e2e.ts` `edits a movie`; `MainActivitySmokeTest` `movieAddAndEdit_hideTheBar_andStayInMovies` | PASS |
| movie-entry | Accessibility and Tags: Labels announced, Edit screen tagged | `MovieEditScreenTest` `fieldsAreLabelledAndTagged_withNoMetadataLookup`, `ratingSliderAnnouncesNotRated`, `saveAndCancelInvokeTheirCallbacks_andAreAtLeast48dp`; `MovieEditViewModelTest` `tags match the movie entry spec`; `e2e/pages/tags.test.ts` `the movie edit tags mirror MovieEditTags.kt` | PASS |
| shared-book-lists | List Kind: Existing list is a book list | `test/data/firebase/FirestoreSharedListRepositoryTest` `a stored list without a kind is a book list and movies is a movie list`; `test/data/firebase/ListKindFieldTest` `an absent kind is a book list and both stored kinds read back` | PASS |
| shared-book-lists | List Kind: Join a movie list, Kind cannot change | `ListKindFieldTest` (kind read from the stored list, so a joined list keeps it); `rules/listKinds.test.js` `denies changing the kind`, `still allows renaming a list of each kind`; `ListDetailDestinationTest` `aMovieListShowsTheMovieDetail`. No dedicated join-with-code test for a movie list: the join code path does not touch the kind (`Invite codes` tests unchanged and green) | PASS (join covered indirectly, see warnings) |
| shared-book-lists | Lists Destination Sections: Split by kind, One kind empty, No lists | `test/ui/lists/ListsScreenTest` `lists_areSplitIntoBookAndMovieSections`, `anEmptyKind_showsItsOwnMessageUnderItsHeader`, `onlyMovieLists_showsTheBookEmptyMessage`, `noLists_showsTheCombinedMessage` | PASS |
| shared-book-lists | Movies Are Copies: Copy a movie, Picker offers only movies, Add a movie into the list | `test/ui/lists/MovieListDetailViewModelTest` `the copy picker lists personal movies only and copying saves into the list store`; `MovieListDetailScreenTest` `copyDialogOffersPersonalMoviesOrSaysThereAreNone`, `emptyCopyDialogSaysYouHaveNoMovies`; `test/MovieListDetailSmokeTest` `openingAMovieList_addMovieSavesIntoTheListNotThePersonalMovies` | PASS |
| shared-book-lists | Movie List Detail: Only movies shown, Search the list's movies | `MovieListDetailScreenTest` `showsTheMovieRowActionsAndBadge`; `MovieListDetailViewModelTest` `shows the list movies newest watched first`, `searching song keeps only the movie by Celine Song`; `MovieListDetailScreenTest` `searchWithNoMatchesSaysSo` | PASS |
| shared-book-lists | Movie List Detail: Book list detail unchanged, Unavailable list | `MovieListDetailSmokeTest` `aBookListDetailIsUnchanged`; `test/ui/lists/ListDetailDestinationTest` `aBookListShowsTheBookDetail`, `anUnknownListIsNotAvailable`, `showsTheSpinnerUntilTheListsFlowEmits` | PASS |
| shared-book-lists | Create List: Create, Create a movie list, Default kind is Books | `test/domain/usecase/CreateListUseCaseTest` `createsTheListWithATrimmedNameAndTheCreatorAsMember`, `createsAMovieListWithTheChosenKind`, `theCallWithoutAKindCreatesABookList`; `test/ui/lists/ListsViewModelTest` `the create dialog preselects Books by default`, `requesting creation from Movies preselects Movies`, `the kind can be changed before confirming and the list is created with it`; `ListsScreenTest` `createDialog_showsTheKindRadiosWithTheSelectedOne`, `createDialog_reportsTheChosenKind`; `MainActivitySmokeTest` `createListPreselectsTheKindOfTheLastSection` | PASS |
| shared-book-lists | Create List: Blank name, Name too long | `CreateListUseCaseTest` `rejectsBlankNamesWithoutWriting`, `acceptsNamesOfExactlyTheLimitAndRejectsOneMore`; `ListsViewModelTest` `a blank name keeps the dialog open with an error` | PASS |
| shared-book-lists | Delete List: Confirmed, Cascade removes everything, Movie list cascade, Cancelled | `test/data/firebase/ListCascadeTest` `deletes books, then movies, then invites, other members, the list and the own entry`, `a movie list cascade removes its movie copies, invites and members`, `a book list cascade also removes stray movie copies`; `ListsViewModelTest` `deleting a list needs confirmation and runs the cascade`, `cancelling the confirmation deletes nothing`; `rules/cascade.test.js` `allows every step, list movies first, while the caller is still a member`; `FirestoreListsEmulatorIT` `aMovieListHoldsMovieCopiesDeniesBookCopiesAndCascadesTheMovies` (local IT) | PASS |
| firestore-security-rules | Personal Movie Access: Owner allowed, Other user denied, Unauthenticated denied | `rules/movies.test.js` (owner read/list/create/update/delete allowed; other user and unauthenticated denied; `denies a collection-group query on movies`) | PASS |
| firestore-security-rules | Movie Data Validation: all 8 scenarios (valid, optional absent, rating, year bounds, sizes, book fields, missing field, client timestamp) | `rules/movieValidation.test.js` (`accepts the valid movie`, `accepts a movie without year and without rating`, rating and year accept/reject tables, 300/301 and 5000/5001 sizes, `rejects the book field ${field}`, `rejects a movie without ${field}`, `rejects a client supplied timestamp`); L11 mutation checks | PASS |
| firestore-security-rules | List Kind Enforcement: all 6 scenarios | `rules/listKinds.test.js` `allows a member to write a valid movie to a movie list`, `denies a movie into a list without kind`, `denies a movie into a book list`, `denies a book into a movie list`, `allows a book into a list without kind (legacy) and into a book list`, `denies a non-member reading, listing, writing and deleting list movies`, `lets a member delete a movie of a movie list and a book of a book list`; non-vacuity `allows a movie into the ${id} list once the kind check is relaxed` | PASS |
| firestore-security-rules | List Creation Rules: Valid creation batch, Name too long, Missing creator member entry, Creator entry for someone else | `rules/lists.test.js` (existing creation tests, unchanged and green) | PASS (preserved) |
| firestore-security-rules | List Creation Rules: Creation with a kind, Unknown kind, Kind is immutable | `rules/lists.test.js` `allows a creation batch with kind "books" and with kind "movies"`, `denies an unknown kind, an empty kind and a numeric kind`, `denies a null kind and a kind with different case`; `rules/listKinds.test.js` `denies adding a kind to a list stored without one`, `denies changing the kind`, `denies removing the kind`, `still allows renaming a list of each kind` | PASS |
| cloud-book-sync | Per-User Movie Storage: Own movies only, Separate from books, Sign-out clears movies | `FirestoreEmulatorIT` `aSavedMovieIsAcceptedByTheRulesAndStoredApartFromTheBooks`; `rules/movies.test.js` (other user denied); `test/data/firebase/UidScopedEntryRepositoryTest` (user switch, signed out empty); `test/e2e/InMemoryServicesTest` `inMemoryCache_clearPersistenceEmptiesTheBooksAndTheMovies` | PASS |
| cloud-book-sync | Per-User Movie Storage: Offline create and read, Save propagates, Concurrent edits | `FirestoreEmulatorIT` `anOfflineMovieSaveReturnsIsReadFromTheCacheAndUploadsOnReconnect` (local IT); `test/data/firebase/FirestoreEntryRepositoryTest` (shared generic adapter, same code as books); `SaveMovieUseCaseTest` `default id generator yields a UUID string`. Multi-device propagation and last-write-wins have no movie-specific test: they come from the shared Firestore SDK and the same generic adapter as books | PASS (indirect, see warnings) |
| cloud-book-sync | Stored Movie Fields: Rated movie with a year, Unset fields omitted, Malformed document skipped | `test/data/firebase/MovieMapperTest` `fields hold exactly the rule fields and the given updatedAt marker`, `an unrated movie without a year omits both fields, never null`, `a fractional or string rating or a string year skips the document`, `malformed documents are skipped and only the valid movie is decoded`, `the repository skips extreme stored values and still emits the valid movie`; `FirestoreEmulatorIT` `clearingAMovieRatingAndYearRemovesBothFields` | PASS |
| cloud-book-sync | Existing Data Unchanged: Upgrade keeps books | `ListKindFieldTest` `an absent kind is a book list...`; `rules/listKinds.test.js` legacy list; all pre-existing book, list and rules tests unchanged (L10, L12); no migration code exists | PASS |
| account-deletion | Data and Account Removed: Full deletion, Movies deleted, Return to sign-in | `test/data/firebase/FirebaseAccountDeletionTest` `the user data enumerated for deletion is the books, the movies and the invites`, `user data deletion removes the own movies and keeps other users' ones`, `user data deletion touches only the own books, movies and invites`; `rules/deletion.test.js` `still lets the owner delete the personal movies after leaving every list` | PASS |
| account-deletion | Shared List Handling: Member of a list, Copies added by the user remain, User's invites deleted | `FirebaseAccountDeletionTest` `leaving a shared list removes only the own entry and keeps the copies`, `own invites go with their index entry in one batch, invite first` | PASS (preserved) |
| account-deletion | Shared List Handling: Sole-member list deleted, Sole-member movie list deleted, Movie list kept for others | `FirebaseAccountDeletionTest` `deleting the sole list removes it with its books, invites and member entry`, `deleting a sole movie list removes its movie copies, invites and member`, `leaving a shared movie list keeps its movie copies for the others`, `a sole list with an unknown kind is still deleted with its book and movie copies` | PASS |
| e2e-testing | Test Tag Naming (modified): List screen, Edit screen, Delete dialog, Per-item unique, String id, Search elements tagged, Search tags mirrored | `test/ui/list/BookListScreenTest`, `BookEditScreenTest`, `BookListSearchScreenTest`, `ListsScreenTest`; `e2e/pages/tags.test.ts` (existing mirror tests, unchanged and green) | PASS (preserved) |
| e2e-testing | Test Tag Naming: Movie and navigation elements tagged, Movie and navigation tags mirrored | `MovieListScreenTest` `tagValues_matchTheMovieLibraryTagsSpec`; `SectionBarTest` `threeItemsInOrderWithTheirLabelsAndTags`; `MovieEditViewModelTest` `tags match the movie entry spec`; `e2e/pages/tags.test.ts` `the bottom bar tags mirror the Kotlin Section enum`, `the static movie list tags mirror MovieListTags.kt`, `the movie list builders embed the string id, filter, rating and sort`, `the movie edit tags mirror MovieEditTags.kt`; resource-id lookup proven by `movieSection.e2e.ts` in CI | PASS |
| e2e-testing | Page Objects (modified): Selectors encapsulated, Both screens covered, Movie and navigation Page Objects exist | `e2e/structure.test.ts` `every Page Object exists`, `selector strings appear only under src/pages and src/support` (markers `movie_list_`, `movie_edit_`, `section_nav_`) | PASS |
| e2e-testing | Test-Only In-Memory Wiring (modified): Offline signed-in start, No Firebase traffic, Release and debug exclude wiring | `test/e2e/InMemoryServicesTest` `inMemoryMovies_areStoredApartFromTheBooks`, `inMemoryCache_clearPersistenceEmptiesTheBooksAndTheMovies`, `inMemorySharedLists_keepTheKindAndAMovieStoreApartFromTheBooks`; CI `scripts/test-release-no-e2e-wiring.sh` and the e2e job (offline, no network) | PASS |
| e2e-testing | Movie Section Flow: Movie flow passes, Selectors encapsulated in the flow | `e2e/tests/movieSection.e2e.ts` (5 tests; CI e2e green on #202); `e2e/structure.test.ts` `the movie section flow is one of the scanned specs` | PASS (see warning on the split) |

### S8 (no delta spec; user decision L32, PR #201)
Added to the main specs `book-library` and `movie-library` as "Library Controls Scroll With the List" (3 scenarios each).

| Spec | Scenario | Test(s) | Verdict |
|------|----------|---------|---------|
| book-library | Controls scroll away | `test/ui/library/LibraryScrollTest` `books_controlsScrollAwayWithTheList` (w320dp-h640dp) | PASS |
| movie-library | Controls scroll away | `LibraryScrollTest` `movies_controlsScrollAwayWithTheList` | PASS |
| book-library, movie-library | First row visible on a small phone | `MainActivitySmokeTest` `theFirstMovieRowIsVisibleOnASmallPhoneWithTheBottomBar`; CI e2e book flows at 320x640 (first Appium proof, L36) | PASS |
| book-library, movie-library | Empty state below the controls | `LibraryScrollTest` `emptyMessage_staysVisibleWithTheControls` | PASS |

RED for S8 (L35): `LibraryScrollTest` against e82193306 (before S8) failed 2 of 3 (the two "scroll away" tests); the third passes on both as a preservation test. The book-library "empty state" and "first row" scenarios have no book-specific unit test beyond the shared `libraryBody`; the book first-row case is covered by the CI e2e.

### Correctness
All delta requirements are implemented per `apply-progress.md`. Generic `LoggedEntry`/`EntryRepository<T>` serve books and movies; movies live at `users/{uid}/movies`; lists carry an immutable `kind` with absent meaning books; rules deployed (L38).

### Coherence (Design)
No design deviation breaks a spec; see `apply-progress.md` "Deviations from design". The e2e movie flow is five tests instead of one (L39) and the spec "Movie Section Flow" still describes one test: the assertions are all kept, only split to fit the 60 s mocha timeout. The delta text was merged as written; a follow-up spec wording tweak is optional.

### Issues Found
**CRITICAL**: None
**WARNING**:
- #160: `FirebaseSpikeTest` fails locally with the real debug `google-services.json`; CI is unaffected.
- A1 (L19): `dateWatchedEpochDay` near `Long.MAX_VALUE` throws an uncaught `DateTimeException` in `FirestoreEntryRepository.kt:45` and the list fails to load. Pre-existing for books; only hand-edited documents; rules block it on write.
- A2 (L19): fractional dates are truncated and year 5 accepted on read; rules block both on write.
- Join-by-code of a movie list, multi-device propagation and last-write-wins for movies have no movie-specific test; they rely on shared code with books (see matrix).
- Emulator ITs (`FirestoreEmulatorIT`, `FirestoreListsEmulatorIT`) run locally only, not in CI.
- Slice 12 had no genuine RED (tests written after code); a mutation check made 2 of 9 tests fail (L26).
- The e2e Movie Section Flow runs as five tests, not one (L39).
- Advisories from L22 (unknown-kind list not deletable in the app by design D9, explicit `kind: null` read as books).
- `verify` commands of task 13.6 were not re-run as one block at archive; per-slice gates and CI on #189-#202 are the evidence.
**SUGGESTION**:
- None.

### Verdict
PASS WITH WARNINGS
All 57 tasks are done, CI is green including Appium e2e on #202, the three independent verifications (L11, L19, L22) found no blockers, rules are deployed and the manual test in dev passed. The warnings are known follow-ups.
