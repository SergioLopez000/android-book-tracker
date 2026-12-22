```yaml
schema: gentle-ai.verify-result/v1
evidence_revision: dev 1139b35c (slices 1a–10 merged; last slice #257)
verdict: pass_with_warnings
blockers: 0
critical_findings: 0
requirements: 35/35 added or modified (25 added, 10 modified, 0 removed)
scenarios: 163/163
test_command: ./gradlew :app:testDebugUnitTest; firebase rules suite under the emulator; scripts/run-firestore-adapter-it.sh; cd e2e && npm run test:unit (CI unit-tests, rules-tests, e2e-tests on every slice PR #239–#257)
test_exit_code: 0 in CI on every slice PR (after the fixes recorded below)
test_output_hash: not recorded
build_command: ./gradlew spotlessCheck :app:lintDebug; detekt CLI with baseline; cd e2e && npm run typecheck
build_exit_code: 0
build_output_hash: not recorded
```

## Verification Report

**Change**: want-to-read
**Version**: N/A
**Mode**: Strict TDD
**Evidence revision**: `dev` `1139b35c`. Evidence comes from the orchestrator ledger (`odd/tasks/want-to-read.md`, Tasks T1–T17 and Log L1–L26) and the slice PRs. Gradle, emulator and Appium gates were not re-run for this report. Test names were found with read-only greps of the #19 diff (`4702d0b3..1139b35c`) in `app/src/test`, `firebase/tests` and `e2e/src`.

Slices merged (PR, squash commit on `dev`, independent review):

| Slice | PR | Commit | Review |
|-------|----|--------|--------|
| plan | #238 | `4702d0b3` | review-bc4498aecb21ca51 approved (R2-001, R2-002 fixed in 1a) |
| 1a rules, status shapes | #239 | `f2c0c6b1` | gentle-ai-verify no defects; review-a5b22f717411287f approved (R3-001 covered in 1b) |
| 1b rules, `addedAt` | #240 | `9a048724` | verify no defects; review-6f277af2f72ad8c3 approved |
| 2a domain model and port | #241 | `ddfdc283` | verify no blockers; review-077d70aad342092c approved |
| 2b per-status queries | #242 | `8e75bb7a` | verify no blockers (3000-list differential); review-020a77406fa877ec approved |
| 3 save validation | #243 | `2480d266` | verify no blockers; review-37fdc3c28f3c22e0 approved |
| 4a stored books | #244 | `c8de6271` | verify no blockers; review-946f3fc2ccc9d53e approved (R3-001 decided in L13) |
| 4b stored movies | #245 | `a983c476` | verify no blockers; review-aa616d5a85fbed63 approved |
| 5 book tabs | #246 | `85a15ae6` | assess medium, review not due |
| 6 movie tabs | #251 | `6979b00f` | assess medium, review not due |
| 7a shared date field | #252 | `f0c5b178` | assess medium, review not due |
| 7b book form | #253 | `896e7198` | verify no defects; review-039af51fdb8b0112 approved (slider R3-001..R3-003 → #254) |
| slider follow-ups | #254 | `2d6514b5` | verify caught a diagonal-scroll regression, fixed in 117d36a3, re-verified; review-f8515c010df33f24 approved |
| 8 movie form | #255 | `76b3f7ec` | assess medium, review not due |
| 9 wiring | #256 | `b3ead065` | verify no defects; review-a676837ccc41e7a3 (risk, reliability) approved |
| 10 e2e and docs | #257 | `1139b35c` | assess medium, review not due |

### Completeness
| Metric | Value |
|--------|-------|
| Tasks total | 61 |
| Tasks complete | 59 |
| Tasks incomplete | 2 ([USER] U2, U3) |

U1 (rules deploy to dev before slice 9) was ticked at archive with a note: `firebase deploy --only firestore:rules --project rincon-de-lectura-b22af` from `dev` `9a048724` after #240 (T4; L24, 2026-12-21). U2 (manual exploratory test of the dev build, `qa:approved` on #19) and U3 (deploy the same rules to staging/production before promoting any build that contains slice 9) are user steps and are **not done**.

### Build & Tests Execution
**Build**: Passed. Spotless, Android Lint and detekt with the baseline were green on every app slice; the e2e typecheck was green on #256 and #257.

**Tests**: Passed.
- Unit (`./gradlew :app:testDebugUnitTest`): 1093 tests at the end of slice 9 (888 after 2a, 906 after 2b, 937 after 3, 954 after 4a, 982 after 4b, 1007 after 5, 1032 after 6, 1037 after 7a, 1059 after 7b, 1065 after #254, 1084 after 8). Slice 10 added no JVM test.
- Firestore rules (emulator, `npm test` in `firebase/`): 436/436 after 1a (RED 7/49), 478/478 after 1b (RED 12/100), 481/481 after 4a (`wishlistBookEncoding.test.js`). Non-vacuity: a relaxed 1a copy failed the 2 expected cases; relaxed 1b copies (any timestamp, optional `addedAt`) failed 6 and 3 cases. Copies not committed. CI `rules-tests` green on every later PR.
- Adapter ITs (`scripts/run-firestore-adapter-it.sh`, local only, against the deployed 1a/1b rules): 20/20 on 4b and on 5. The offline create-then-edit re-stamp is asserted (later `addedAt`) since slice 5 (L13).
- e2e unit (`cd e2e && npm run test:unit`): 48/48 on #257. `npm run typecheck` exit 0.
- CI: green on every slice PR. Three e2e failures were fixed before merge: #246 (first book row below the bottom bar on 320x640, fixed in 9a4b8916), #253 (a scroll starting on the empty `RatingSlider` rated it, fixed in 21087185 and refined in #254), #256 (`reveal()` stopped after one swipe, fixed in db1beedc), #257 (`rowTitles` strict selector, fixed before merge). CI rerun green each time, including `wantToRead.e2e.ts` on #257.
- Manual: **not done** (U2 pending).

**Coverage**: not measured in this verification.

### Spec Compliance Matrix

Paths: `test/` = `app/src/test/java/com/librosleidos/`; rules tests in `firebase/tests/`; e2e in `e2e/src/`. "PASS (preserved)" = text of an existing scenario unchanged or only scoped to the finished tab; its existing tests stayed green.

| Spec | Requirement | Scenario | Test(s) | Verdict |
|------|-------------|----------|---------|---------|
| book-entry | Add Book Manually | Manual entry, no network | Unchanged; existing tests; `BookEditViewModelTest` `by default the status is not editable and a new book is read today and saved read` | PASS (preserved) |
| book-entry | Add Book Manually | Id assigned | Unchanged; existing tests | PASS (preserved) |
| book-entry | Add Book Manually | Add from the Want to read tab | `MainActivitySmokeTest` `wantToReadAdd_queuesBooksOldestFirst_andABookMovedBackGoesLast`; `BookEditViewModelTest` `a new want-to-read book has no date and saves without date, rating, comment or date added`; `wantToRead.e2e.ts` `adds a book to Want to read and keeps it out of Read` | PASS |
| book-entry | Add Book Manually | Add from the Read tab | `BookListTabsRouteTest` `addReportsTheSelectedTab_andMarkAsReadReportsTheBook`; `AppContainerTest` `the edit factories offer the status on personal forms only, with wishlist and finish`; `BookEditScreenTest` `statusEditable_readSelected_announcesReadSelectedAndWantToReadNot` | PASS |
| book-entry | Book Status | Wishlist form hides finished fields | `BookEditScreenTest` `wantToRead_hidesDateRatingAndComment_andKeepsTitleAuthorAndLookup` | PASS |
| book-entry | Book Status | Status announced | `BookEditScreenTest` `statusEditable_readSelected_announcesReadSelectedAndWantToReadNot`, `statusEditable_wantToReadSelected_announcesTheOppositeSelection` | PASS |
| book-entry | Book Status | Wishlist request with finished fields rejected | `SaveBookUseCaseTest` `a wishlist request with a rating, a date or a comment is rejected and stores nothing`; `SaveEntryStatusRulesTest` `wishlist finished fields win over an invalid rating and a future date`; `EntryInvariantsTest` wishlist cases; `StatusPreserveTest` `a wishlist book or movie with a blank review is rejected` | PASS |
| book-entry | Book Status | Read request without a date rejected | `SaveBookUseCaseTest` `a finished request without a date is rejected and stores nothing`; `BookEditViewModelTest` `each save rejection maps to its field and message` | PASS |
| book-entry | Book Status | Wishlist book saved | `SaveBookUseCaseTest` `a wishlist book is saved without date, rating or comment and unstamped`; `BookMapperTest` `an unstamped wishlist book is written with the marker as its date added`; `wishlistBookEncoding.test.js` `an unstamped write stores addedAt equal to updatedAt` | PASS |
| book-entry | Book Status | Edit keeps the date added | `SaveBookUseCaseTest` `a wishlist edit keeps the date added of the request`; `BookEditViewModelTest` `a loaded want-to-read book opens without a date and keeps its date added when saved`; `wishlistBookEncoding.test.js` `a stamped write-back keeps the microsecond-exact value` | PASS |
| book-entry | Book Status | Marked as read loses the date added | `SaveBookUseCaseTest` `a finished request drops the date added it carries`; `EntryInvariantsTest` `a finished entry with a date added is rejected` | PASS |
| book-entry | Choose Date Finished | Pick a past date | `BookEditScreenTest` `datePicker_isTagged_presetToTheValue_andConfirmReportsIt`; `BookEditViewModelTest` `a picked date finished is saved`; `EntryDateFieldTest` | PASS |
| book-entry | Choose Date Finished | Future days disabled | `BookEditScreenTest` `datePicker_daysAfterTodayAreDisabled`; `EntryDateFieldTest` `daysAfterTodayAreNotSelectable` | PASS |
| book-entry | Choose Date Finished | Edit shows the stored date | `BookEditScreenTest` `readBook_showsDateFinishedWithItsLabelAndStoredDate` | PASS |
| book-entry | Mark a Book as Read | Mark as read with today | `BookEditViewModelTest` `mark finished on a want-to-read book prefills read, today, not rated and an empty comment`; `MainActivitySmokeTest` `markAsRead_opensTheFormAsReadWithToday_andMovesTheBookToRead` | PASS |
| book-entry | Mark a Book as Read | Change the date and rate | `MainActivitySmokeTest` `markAsRead_opensTheFormAsReadWithToday_andMovesTheBookToRead` (same id, Read tab); `BookEditViewModelTest` `a picked date finished is saved`; `wantToRead.e2e.ts` `marks a want-to-read book as read with today prefilled and a rating` | PASS |
| book-entry | Mark a Book as Read | Cancel keeps it in the wishlist | `BookEditViewModelTest` `mark finished without saving leaves the book in the wishlist`; `selecting read on a want-to-read book behaves like mark as read` | PASS |
| book-entry | Move a Book Back to Want to Read | Back to the wishlist | `BookEditViewModelTest` `want to read on a read book shows the warning and saves it without date, rating, comment or date added`; `SaveEntryStatusRulesTest` `a finished book moved back to the wishlist loses its finished fields`; `MainActivitySmokeTest` `wantToReadAdd_queuesBooksOldestFirst_andABookMovedBackGoesLast`; `wantToRead.e2e.ts` `clears the rating and the comment of a read book moved back to Want to read` | PASS |
| book-entry | Move a Book Back to Want to Read | Warning shown | `BookEditScreenTest` `readBookMovedToWantToRead_showsTheWarning` | PASS |
| book-entry | Move a Book Back to Want to Read | Toggle back before saving | `BookEditViewModelTest` `selecting read again before saving restores the date, rating and comment` | PASS |
| book-entry | Book Status Tags | Status and date tagged | `BookEditScreenTest` `datePicker_isTagged_presetToTheValue_andConfirmReportsIt`, `wantToRead_hidesDateRatingAndComment_andKeepsTitleAuthorAndLookup`, `statusRejection_isShownUnderTheStatusControl`; `e2e/src/pages/tags.test.ts` `the book status, warning and date finished tags mirror BookEditTags.kt`, `the book form error lines mirror BookEditTags.error` | PASS |
| movie-entry | Add Movie Manually | Manual entry | Unchanged; existing tests; `MovieEditViewModelTest` `by default the status is hidden and a new movie is saved watched today` | PASS (preserved) |
| movie-entry | Add Movie Manually | Offline save | Unchanged; existing tests | PASS (preserved) |
| movie-entry | Add Movie Manually | Id assigned | Unchanged; existing tests | PASS (preserved) |
| movie-entry | Add Movie Manually | Unrated save | Unchanged; existing tests | PASS (preserved) |
| movie-entry | Add Movie Manually | Add from the Want to watch tab | `MainActivitySmokeTest` `wantToWatchAdd_andMarkAsWatched_moveTheMovieToWatched`; `MovieEditViewModelTest` `a new want-to-watch movie saves without date, rating, comment or date added`; `MovieListTabsRouteTest` `addReportsTheSelectedTab_andMarkAsWatchedReportsTheMovie` | PASS |
| movie-entry | Movie Status | Wishlist form hides finished fields | `MovieEditScreenTest` `wantToWatch_hidesDateRatingAndComment_andKeepsTitleDirectorYearAndPoster`; `MovieEditScreenLookupTest` `wantToWatchAddScreenKeepsTheLookup` | PASS |
| movie-entry | Movie Status | Wishlist request with finished fields rejected | `SaveMovieUseCaseTest` `a wishlist request with a rating, a date or a comment is rejected and saves nothing` | PASS |
| movie-entry | Movie Status | Watched request without a date rejected | `SaveMovieUseCaseTest` `a watched request without a date is rejected and saves nothing`; `MovieEditViewModelTest` `each save rejection maps to its field and message` | PASS |
| movie-entry | Movie Status | Edit keeps the date added | `SaveMovieUseCaseTest` `a wishlist movie keeps its year, poster and date added`; `MovieEditViewModelTest` `a loaded want-to-watch movie has no date and keeps its date added`; `FirestoreEmulatorIT` `anEditOfAWishlistMovieKeepsItsAddedAt` | PASS |
| movie-entry | Movie Status | Year still validated on the wishlist | `SaveMovieUseCaseTest` `the year is still validated on a wishlist movie`; `MovieEditViewModelTest` `a want-to-watch year is still validated` | PASS |
| movie-entry | Mark a Movie as Watched | Mark as watched with today | `MovieEditViewModelTest` `mark finished prefills watched, today, not rated and an empty comment`, `selecting watched on a want-to-watch movie behaves like mark as watched` | PASS |
| movie-entry | Mark a Movie as Watched | Save as watched | `MainActivitySmokeTest` `wantToWatchAdd_andMarkAsWatched_moveTheMovieToWatched`; `wantToRead.e2e.ts` `adds a movie to Want to watch and marks it as watched today` | PASS |
| movie-entry | Move a Movie Back to Want to Watch | Back to the wishlist | `MovieEditViewModelTest` `want to watch on a watched movie warns and drops date, rating and comment`; `FirestoreEmulatorIT` `movingAWatchedMovieBackToTheWishlistStampsALaterAddedAt`; `LoggedEntryQueryTest` `a wishlist entry re-added later goes to the end of the queue` | PASS |
| movie-entry | Move a Movie Back to Want to Watch | Warning shown | `MovieEditScreenTest` `watchedMovieMovedToWantToWatch_showsTheWarning` | PASS |
| movie-entry | Movie Status Tags | Status tagged | `MovieEditViewModelTest` `status tags match the movie status tags spec`; `MovieEditScreenTest` `statusEditable_watchedSelected_announcesWatchedSelectedAndWantToWatchNot`; `tags.test.ts` `the movie status, warning and status error tags mirror MovieEditTags.kt` | PASS |
| book-library | List Read Books | Books present | `BookListTabsScreenTest` `readTab_keepsItsControlsBadgeAndNoMarkAsRead`; existing tests | PASS |
| book-library | List Read Books | Empty library | Unchanged; existing tests | PASS (preserved) |
| book-library | List Read Books | Missing or failed cover image | Unchanged; existing tests | PASS (preserved) |
| book-library | List Read Books | Offline library | Unchanged; existing tests | PASS (preserved) |
| book-library | List Read Books | Existing books stay read | `StatusPreserveMapperTest` `a stored book without status reads as finished without date added`; `LoggedEntryQueryTest` `the finished status is the default and drops wishlist entries` | PASS |
| book-library | List Read Books | Wishlist books not in Read | `BookListTabsViewModelTest` `starts on Read showing only read books`; `wantToRead.e2e.ts` `adds a book to Want to read and keeps it out of Read` | PASS |
| book-library | Library Tabs | Switch to Want to read | `BookListTabsScreenTest` `tabs_readThenWantToRead_withTabRoleAndReadSelectedByDefault`, `tabs_wishlistSelected_isAnnounced_andClicksReportTheStatus`; `BookListTabsRouteTest` `selectingWantToRead_showsOnlyWishlistBooks_andSurvivesARecreation` | PASS |
| book-library | Library Tabs | Starts on Read | `BookListTabsRouteTest` `openingAWishlistBook_keepsTheTab_andANewViewModelStartsOnRead`; `BookListTabsViewModelTest` `the selected tab survives a resubscription and a new ViewModel starts on Read` | PASS |
| book-library | Library Tabs | Tab kept after editing | `BookListTabsRouteTest` `openingAWishlistBook_keepsTheTab_andANewViewModelStartsOnRead` | PASS |
| book-library | Library Tabs | Small phone | `SmallScreenBookListTest` `readTab_firstBookTitleIsOnScreenWithTheTabsAndControls`; `LibraryScrollTest` `books_readTab_tabsControlsAndFirstRowVisible_andTheTabsStayWhileScrolling`, `books_wishlistTab_tabsAddCountAndFirstRowVisible` | PASS |
| book-library | Want to Read Tab | Oldest added first | `LoggedEntryQueryTest` `the wishlist keeps only wishlist entries oldest added first`; `BookListTabsViewModelTest` `selecting Want to read shows only wishlist books oldest added first, unstamped last`; `wantToRead.e2e.ts` `lists a later want-to-read book after the first one although its title sorts first` | PASS |
| book-library | Want to Read Tab | Same instant ordered by title | `LoggedEntryQueryTest` `wishlist entries added at the same instant are ordered by title ignoring case then id` | PASS |
| book-library | Want to Read Tab | Edit keeps the position | `SaveBookUseCaseTest` `a wishlist edit keeps the date added of the request`; `BookEditViewModelTest` `a loaded want-to-read book opens without a date and keeps its date added when saved`; `FilterAndSortContractTest` `wishlist queue is independent of input order, sort and filters` | PASS |
| book-library | Want to Read Tab | Back from Read goes to the end of the queue | `LoggedEntryQueryTest` `a wishlist entry re-added later goes to the end of the queue`; `MainActivitySmokeTest` `wantToReadAdd_queuesBooksOldestFirst_andABookMovedBackGoesLast` | PASS |
| book-library | Want to Read Tab | Added offline shows last | `LoggedEntryQueryTest` `wishlist entries without a date added go last by title ignoring case then id`; `FirestoreEmulatorIT` `aWishlistBookCreatedAndEditedOfflineHasBothWritesAccepted` (later server `addedAt` asserted) | PASS |
| book-library | Want to Read Tab | Unknown date added shows last | `LoggedEntryQueryTest` `wishlist entries without a date added go last by title ignoring case then id`; `BookMapperTest` `a stored wishlist book without a valid date added is kept as not yet stamped` | PASS |
| book-library | Want to Read Tab | No rating or date | `BookListTabsScreenTest` `wishlistRow_showsCoverTitleAuthorMarkAsReadAndRemove_noBadgeNoDate` | PASS |
| book-library | Want to Read Tab | Controls hidden and kept | `BookListTabsViewModelTest` `the wishlist ignores 8+ and Last Year and switching back restores them`; `BookListTabsScreenTest` `wishlist_hidesDateSortAndRatingControls_keepsAddAndTheCountLine`; `ObserveLibraryTest` `wishlist_observesOnceWithAllAndAllTime_andKeepsTheSelectionsInTheQuery` | PASS |
| book-library | Want to Read Tab | Empty wishlist | `BookListTabsScreenTest` `wishlist_empty_showsItsTextWithAdd_evenWithAMinimumKeptForRead`; `BookListTabsViewModelTest` `an empty wishlist is empty while the Read tab has books` | PASS |
| book-library | Want to Read Tab | Count line | `BookListTabsScreenTest` ("3 books"), `wishlist_countLine_singular` | PASS |
| book-library | Want to Read Tab | Remove from the wishlist | `BookListTabsScreenTest` `wishlistRow_actionsReportTheBookId`; existing delete-confirmation tests | PASS |
| book-library | Search Within the Current Tab | Read tab search ignores the wishlist | `BookListTabsViewModelTest` `the search narrows the current tab only and survives a tab switch` | PASS |
| book-library | Search Within the Current Tab | Wishlist search | `BookListTabsScreenTest` `wishlist_search_countLineReadsNOfMMatchingTheSearch`, `wishlist_searchWithoutMatches_showsTheSearchEmptyMessage`; `BookListTabsViewModelTest` `the wishlist search keeps the queue order and reports no match` | PASS |
| book-library | Search Within the Current Tab | Query kept across tabs | `BookListTabsViewModelTest` `the search narrows the current tab only and survives a tab switch` | PASS |
| book-library | Book Tab Tags | Tabs and action tagged | `BookListTabsScreenTest` `tabTags_matchTheSpec_andTheSharedLibraryTags`; `tags.test.ts` `the library tabs mirror BookListTags.tab and MovieListTags.tab`, `the Mark as read / Mark as watched actions embed the string id` | PASS |
| movie-library | List Movies | Movies present | `MovieListTabsScreenTest` `watchedTab_keepsItsControlsBadgeDateReviewAndNoMarkAsWatched`; existing tests | PASS |
| movie-library | List Movies | Poster shown in the list | Unchanged; existing tests | PASS (preserved) |
| movie-library | List Movies | Movie without poster | Unchanged; existing tests | PASS (preserved) |
| movie-library | List Movies | Poster from another host ignored | Unchanged; existing tests; `MovieListTabsScreenTest` `wishlistRow_withAnAllowedPoster_loadsIt_andIgnoresAnotherHost` | PASS (preserved) |
| movie-library | List Movies | Poster fails to load | Unchanged; existing tests | PASS (preserved) |
| movie-library | List Movies | Partial secondary line | Unchanged; existing tests | PASS (preserved) |
| movie-library | List Movies | Empty movie library | Unchanged; existing tests | PASS (preserved) |
| movie-library | List Movies | Movies separate from books | Unchanged; existing tests | PASS (preserved) |
| movie-library | List Movies | Offline movie library | Unchanged; existing tests | PASS (preserved) |
| movie-library | List Movies | Existing movies stay watched | `StatusPreserveMapperTest` `a stored movie without status reads as finished without date added`; `MovieStoredShapeRegressionTest` `a legacy finished document with a null status reads as the finished movie` | PASS |
| movie-library | List Movies | Wishlist movies not in Watched | `MovieListTabsViewModelTest` `starts on Watched showing only watched movies` | PASS |
| movie-library | Movie Library Tabs | Switch to Want to watch | `MovieListTabsScreenTest` `tabs_watchedThenWantToWatch_withTabRoleAndWatchedSelectedByDefault`, `tabs_wishlistSelected_isAnnounced_andClicksReportTheStatus`; `MovieListTabsRouteTest` `selectingWantToWatch_showsOnlyWishlistMovies_andSurvivesARecreation` | PASS |
| movie-library | Movie Library Tabs | Tab kept after switching sections | `MainActivitySmokeTest` `movieWantToWatchTab_isKeptAfterSwitchingToBooksAndBack`; `MovieListTabsRouteTest` `openingAWishlistMovie_keepsTheTab_andANewViewModelStartsOnWatched` | PASS |
| movie-library | Want to Watch Tab | Wishlist row | `MovieListTabsScreenTest` `wishlistRow_showsPosterTitleCreditMarkAsWatchedAndRemove_noBadgeNoDate`, `wishlistRow_withAnAllowedPoster_loadsIt_andIgnoresAnotherHost` | PASS |
| movie-library | Want to Watch Tab | Oldest added first | `MovieListTabsViewModelTest` `selecting Want to watch shows the queue oldest added first, unstamped last`; `InMemoryServicesTest` `inMemoryEntries_stampWishlistMoviesAndOrderTheQueueByDateAdded` | PASS |
| movie-library | Want to Watch Tab | Edit keeps the position | `FirestoreEmulatorIT` `anEditOfAWishlistMovieKeepsItsAddedAt`; `SaveMovieUseCaseTest` `a wishlist movie keeps its year, poster and date added` | PASS |
| movie-library | Want to Watch Tab | Back from Watched goes to the end of the queue | `FirestoreEmulatorIT` `movingAWatchedMovieBackToTheWishlistStampsALaterAddedAt`; `LoggedEntryQueryTest` `a wishlist entry re-added later goes to the end of the queue` | PASS |
| movie-library | Want to Watch Tab | Not yet stamped shows last | `FirestoreEmulatorIT` `aWishlistMovieCreatedAndEditedOfflineHasBothWritesAccepted`; `MovieListTabsViewModelTest` `selecting Want to watch shows the queue oldest added first, unstamped last` | PASS |
| movie-library | Want to Watch Tab | Empty wishlist | `MovieListTabsScreenTest` `wishlist_empty_showsItsTextWithAdd_evenWithAMinimumKeptForWatched`; `MovieListTabsViewModelTest` `an empty wishlist is empty while the Watched tab has movies` | PASS |
| movie-library | Search Movies Within the Current Tab | Wishlist search by director | `MovieListTabsViewModelTest` `searching wenders on Want to watch finds only the wishlist movie by Wim Wenders`; `MovieListTabsScreenTest` `wishlist_search_countLineReadsNOfMMatchingTheSearch` | PASS |
| movie-library | Movie Tab Tags | Tabs tagged | `MovieListTabsScreenTest` `tabTags_matchTheSpec_andTheSharedLibraryTags`; `tags.test.ts` (as for books) | PASS |
| cloud-book-sync | Stored Entry Status | Wishlist book written | `BookMapperTest` `an unstamped wishlist book is written with the marker as its date added`; `wishlistBookEncoding.test.js` | PASS |
| cloud-book-sync | Stored Entry Status | Wishlist movie written | `MovieMapperTest` `an unstamped wishlist movie is written with the marker as its date added`, `a wishlist movie without year or poster has neither key`; `MovieStoredShapeRegressionTest` `a wishlist movie is stored in the wishlist key order with the marker as date added` | PASS |
| cloud-book-sync | Stored Entry Status | Finished entry written as before | `BookMapperTest` `a finished book is written without status or date added`; `StatusPreserveMapperTest` `a finished book is written with exactly the pre-change fields`; `MovieStoredShapeRegressionTest` `every finished movie shape encodes to the pre-status field list in its key order` | PASS |
| cloud-book-sync | Stored Entry Status | Marked as finished | `BookMapperTest` `a finished book is written without status or date added`; `FirestoreEmulatorIT` `markingAWishlistMovieAsWatchedRemovesStatusAndAddedAt`; `wishlistAddedAt.test.js` `allows marking the book as finished (full rewrite without addedAt)` | PASS |
| cloud-book-sync | Stored Entry Status | Back to the wishlist | `SaveEntryStatusRulesTest` `a finished book moved back to the wishlist loses its finished fields`; `FirestoreEmulatorIT` `movingAWatchedMovieBackToTheWishlistStampsALaterAddedAt`; `wishlistAddedAt.test.js` `allows rewriting a finished book as wishlist with addedAt at server time` | PASS |
| cloud-book-sync | Stored Date Added | Stamped by the server | `BookMapperTest` (marker); `FirestoreEmulatorIT` `aWishlistMovieIsStoredWithAServerAddedAtAndReadBack`; `wishlistAddedAt.test.js` `denies a wishlist book with ${label}` (client time one hour ago/ahead). The device-clock case holds by construction: the app sends only the marker and the rules deny any client time | PASS |
| cloud-book-sync | Stored Date Added | Edit writes it back | `BookMapperTest` `a stamped wishlist book writes back its date added as a timestamp`, `both statuses survive the round trip, date added to the microsecond`; `wishlistBookEncoding.test.js` `a stamped write-back keeps the microsecond-exact value` | PASS |
| cloud-book-sync | Stored Date Added | Offline create then edit | `FirestoreEmulatorIT` `aWishlistMovieCreatedAndEditedOfflineHasBothWritesAccepted`, `aWishlistBookCreatedAndEditedOfflineHasBothWritesAccepted` (local, 20/20) | PASS |
| cloud-book-sync | Stored Date Added | Missing or invalid date added still shown | `BookMapperTest` `a stored wishlist book without a valid date added is kept as not yet stamped`, `a pending marker or a nanosecond timestamp as date added`; `FirestoreEntryRepositoryTest` `the movie repository splits stored documents by status and skips an unknown one` | PASS |
| cloud-book-sync | Reading the Entry Status | Missing status is finished | `EntryStatusFieldTest` `an absent, null or finished status reads as finished and wishlist as wishlist`; `StatusPreserveMapperTest` | PASS |
| cloud-book-sync | Reading the Entry Status | Unknown status skipped | `BookMapperTest` `a stored book with an unknown status is skipped`, `a status of another type or case is skipped`; `EntryStatusFieldTest` `an unknown or wrongly typed status is not a status`; `FirestoreEntryRepositoryTest` (never written) | PASS |
| cloud-book-sync | Reading the Entry Status | Malformed wishlist skipped | `BookMapperTest` `a stored wishlist book carrying a rating, a review or a date is skipped`; `MovieMapperTest` likewise | PASS |
| cloud-book-sync | No Status Migration | Upgrade keeps data | `StatusPreserveMapperTest` (4 cases); `MovieStoredShapeRegressionTest` `a legacy finished document with a null status reads as the finished movie`; no migration code in the diff | PASS |
| cloud-book-sync | No Status Migration | Legacy entry edited | `StatusPreserveMapperTest` `a finished book is written with exactly the pre-change fields`; `wishlist.test.js` `allows updating a legacy book without status` | PASS |
| cloud-book-sync | Stored Movie Fields | Rated movie with a year | Unchanged; existing `MovieMapperTest` | PASS (preserved) |
| cloud-book-sync | Stored Movie Fields | Unset fields omitted | Unchanged; existing `MovieMapperTest` | PASS (preserved) |
| cloud-book-sync | Stored Movie Fields | Malformed document skipped | Existing `MovieMapperTest`; `MovieMapperTest` `a stored wishlist movie with a wrongly typed field is skipped` | PASS |
| cloud-book-sync | Stored Movie Fields | Wishlist movie without date or review | `MovieMapperTest` `a stored wishlist timestamp reads as the instant the movie was added`; `FirestoreEntryRepositoryTest` `the movie repository splits stored documents by status and skips an unknown one` | PASS |
| cloud-book-sync | Stored Movie Fields | Wishlist movie with date added | `FirestoreEmulatorIT` `markingAWishlistMovieAsWatchedRemovesStatusAndAddedAt`; `MovieMapperTest` `a finished movie is written without status or date added` | PASS |
| firestore-security-rules | Entry Status Validation | Wishlist book allowed | `wishlist.test.js` `allows a wishlist book`; `wishlistAddedAt.test.js` `allows a wishlist book with addedAt at server time` | PASS |
| firestore-security-rules | Entry Status Validation | Wishlist movie allowed | `wishlist.test.js` `allows a wishlist movie`, `allows a wishlist movie with a year and a poster` | PASS |
| firestore-security-rules | Entry Status Validation | Wishlist with finished fields denied | `wishlist.test.js` `denies a wishlist book with a finish date / a rating / a review / an empty review`, movie equivalents | PASS |
| firestore-security-rules | Entry Status Validation | Unknown status denied | `wishlist.test.js` `denies status ${JSON.stringify(status)} on the wishlist shape`, `... on the finished shape` (books and movies) | PASS |
| firestore-security-rules | Entry Status Validation | Explicit finished allowed | `wishlist.test.js` `allows a finished book with status finished`, `allows a finished movie with status finished` | PASS |
| firestore-security-rules | Entry Status Validation | Finished without date denied | `wishlist.test.js` `denies a finished book without a date`, `denies a finished book with status finished and without a date` | PASS |
| firestore-security-rules | Entry Status Validation | Legacy document updated | `wishlist.test.js` `allows updating a legacy book without status`, `allows updating a legacy movie without status` | PASS |
| firestore-security-rules | Entry Status Validation | Date added from the client denied | `wishlistAddedAt.test.js` `denies a wishlist book with ${label}`, `denies a wishlist movie with ${label}` | PASS |
| firestore-security-rules | Entry Status Validation | Date added kept on update | `wishlistAddedAt.test.js` `allows keeping the stored addedAt`, `allows a title-only update (stored addedAt kept)` | PASS |
| firestore-security-rules | Entry Status Validation | Date added re-stamped on update | `wishlistAddedAt.test.js` `allows re-stamping addedAt with the server time`, `denies another client addedAt`, `allows re-stamping a movie with the server time` | PASS |
| firestore-security-rules | Entry Status Validation | Back to the wishlist stamps a new date | `wishlistAddedAt.test.js` `allows rewriting a finished book as wishlist with addedAt at server time`, `denies the rewrite with a client addedAt` | PASS |
| firestore-security-rules | Entry Status Validation | Finished entry with date added denied | `wishlistAddedAt.test.js` `denies a finished book carrying addedAt`, `denies a finished movie carrying addedAt`, `denies a finished book with status finished carrying addedAt` | PASS |
| firestore-security-rules | Entry Status Validation | Other user still denied | `wishlist.test.js` `denies another user writing the owner` | PASS |
| firestore-security-rules | List Copies Are Finished | Wishlist copy denied | `wishlist.test.js` `denies a wishlist book in a book list`, `denies a wishlist movie in a movie list`; `wishlistAddedAt.test.js` list copies (4 deny cases) | PASS |
| firestore-security-rules | List Copies Are Finished | Finished copy allowed | `wishlist.test.js` `allows a finished book copy without status`, `allows a finished book copy with status finished`, movie equivalents | PASS |
| firestore-security-rules | Data Validation and Size Limits | Valid book | `validation.test.js` `accepts the valid book` (unchanged) | PASS (preserved) |
| firestore-security-rules | Data Validation and Size Limits | Rating boundaries | `validation.test.js` (unchanged) | PASS (preserved) |
| firestore-security-rules | Data Validation and Size Limits | Unrated book | `validation.test.js` `accepts a book without a rating (unrated)` | PASS (preserved) |
| firestore-security-rules | Data Validation and Size Limits | Invalid rating | `validation.test.js` (unchanged) | PASS (preserved) |
| firestore-security-rules | Data Validation and Size Limits | Oversized review | `validation.test.js` (unchanged) | PASS (preserved) |
| firestore-security-rules | Data Validation and Size Limits | Review at the limit | `validation.test.js` (unchanged) | PASS (preserved) |
| firestore-security-rules | Data Validation and Size Limits | Oversized title or author | `validation.test.js` (finished); `wishlist.test.js` `denies a wishlist book with a 301-character title` | PASS |
| firestore-security-rules | Data Validation and Size Limits | Unexpected field | `validation.test.js` `rejects an extra field`; `wishlist.test.js` `denies a full finished book sent with status wishlist` | PASS |
| firestore-security-rules | Data Validation and Size Limits | Missing required field | `validation.test.js` (finished); `wishlist.test.js` `denies a finished book without a date`, `denies a wishlist book without coverUrl` | PASS |
| firestore-security-rules | Data Validation and Size Limits | List copy validated alike | `listBooks.test.js` `applies the personal book limits to list copies` (unchanged); `wishlist.test.js` finished copy cases | PASS |
| firestore-security-rules | Movie Data Validation | Valid movie | `movieValidation.test.js` `accepts the valid movie` | PASS (preserved) |
| firestore-security-rules | Movie Data Validation | Optional fields absent | `movieValidation.test.js` `accepts a movie without year and without rating` | PASS (preserved) |
| firestore-security-rules | Movie Data Validation | Invalid rating | `movieValidation.test.js` rating loop | PASS (preserved) |
| firestore-security-rules | Movie Data Validation | Year bounds | `movieValidation.test.js` year loop; `wishlist.test.js` `denies a wishlist movie with year ${JSON.stringify(year)}` | PASS |
| firestore-security-rules | Movie Data Validation | Sizes | `movieValidation.test.js` size cases; `wishlist.test.js` `denies a wishlist movie with a 301-character title` | PASS |
| firestore-security-rules | Movie Data Validation | Valid poster URL | `posterUrl.test.js` (unchanged); `wishlist.test.js` `allows a wishlist movie with a year and a poster` | PASS |
| firestore-security-rules | Movie Data Validation | Movie without poster stays valid | `posterUrl.test.js` (unchanged); `wishlist.test.js` `allows a wishlist movie` | PASS |
| firestore-security-rules | Movie Data Validation | Hostile poster URL | `posterUrl.test.js` (finished and list copy); `wishlist.test.js` `denies a wishlist movie with a hostile poster URL`, `denies a wishlist movie with posterUrl ${JSON.stringify(posterUrl)}` | PASS |
| firestore-security-rules | Movie Data Validation | Poster wrong type or too long | `posterUrl.test.js` (unchanged) | PASS (preserved) |
| firestore-security-rules | Movie Data Validation | Book fields rejected | `movieValidation.test.js` `rejects the book field ${field}` | PASS (preserved) |
| firestore-security-rules | Movie Data Validation | Missing required field | `movieValidation.test.js` `rejects a movie without ${field}`; `wishlist.test.js` `denies a finished movie without a date`, `denies a finished movie with status finished and without a date` | PASS |
| firestore-security-rules | Movie Data Validation | Client timestamp rejected | `movieValidation.test.js` `rejects a client supplied timestamp` | PASS (preserved) |
| firestore-security-rules | Emulator Rules Tests | Suite passes | 436/436 (1a), 478/478 (1b), 481/481 (4a); CI `rules-tests` green on every later PR | PASS |
| firestore-security-rules | Emulator Rules Tests | Weakened rule fails | Unchanged; existing non-vacuity evidence | PASS (preserved) |
| firestore-security-rules | Emulator Rules Tests | Deny-only requirement covered by deny cases | `metadata-rate-limits.test.js` (unchanged) | PASS (preserved) |
| firestore-security-rules | Emulator Rules Tests | Relaxed rate-limit rule fails | Unchanged; existing non-vacuity evidence | PASS (preserved) |
| firestore-security-rules | Emulator Rules Tests | Relaxed wishlist rule fails | 1a: relaxed copy (wishlist book allows `rating`; list path accepts the wishlist shape) failed the 2 expected cases (T3); 1b: relaxed copies (any timestamp, optional `addedAt`) failed 6 and 3 cases (T4). Copies not committed | PASS |
| library-statistics | Statistics Count All Entries of the Section | Filters do not apply | Unchanged; existing tests (`GetEntryStatsUseCaseTest` `requests every entry without filters`) | PASS (preserved) |
| library-statistics | Statistics Count All Entries of the Section | Search does not apply | Unchanged; existing tests | PASS (preserved) |
| library-statistics | Statistics Count All Entries of the Section | Entry added while open | `GetEntryStatsUseCaseTest` `adding an entry re-emits` (unchanged) | PASS (preserved) |
| library-statistics | Statistics Count All Entries of the Section | Wishlist not counted | `GetEntryStatsUseCaseTest` `counts finished entries only`; `EntryStatsTest` `wishlist entries are not counted`; `StatusPreserveTest` `the year count holds only finished entries` | PASS |
| library-statistics | Statistics Count All Entries of the Section | Only wishlist entries | `GetEntryStatsUseCaseTest` `only wishlist entries give no rows`; `wantToRead.e2e.ts` `does not count a want-to-read book in the Book statistics` | PASS |
| library-statistics | Statistics Count All Entries of the Section | Marking as finished counts | `MainActivitySmokeTest` `markAsRead_opensTheFormAsReadWithToday_andMovesTheBookToRead` (statistics empty before, counted after) | PASS |
| library-statistics | Statistics Count All Entries of the Section | Moving back to the wishlist uncounts | Indirect: `GetEntryStatsUseCaseTest` `counts finished entries only` and `adding an entry re-emits` (live re-emission over the finished-only query); no dedicated test | PASS (indirect) |
| shared-book-lists | Only Finished Entries in Lists | Picker hides the wishlist | `ListDetailViewModelTest` `the copy picker offers finished books and not the wishlist`; `ListDetailRouteTest` `copyPicker_offersTheReadBookAndNotTheWishlistOne`; `MovieListDetailSmokeTest` `theCopyPickerNeverListsAWantToReadBook` | PASS |
| shared-book-lists | Only Finished Entries in Lists | Only wishlist entries to copy | `ListDetailViewModelTest` `only wishlist books leave the copy picker empty`; `ListDetailRouteTest` `copyPicker_withOnlyWishlistBooks_saysThereAreNoBooksToCopy` (book variant; the picker pipeline is shared by both kinds); `ListDetailViewModelTest` `copying the id of a wishlist book copies nothing` | PASS |
| shared-book-lists | Only Finished Entries in Lists | List form without status | `MovieListDetailSmokeTest` `aBookListAddForm_hasNoStatusChoice_andSavesAReadCopy`, `aListMovieEdit_hasNoStatusChoice`; `AppContainerTest` `the edit factories offer the status on personal forms only, with wishlist and finish` | PASS |
| shared-book-lists | Only Finished Entries in Lists | Wishlist save on a list rejected | `AppContainerTest` `the list edit save use cases reject the wishlist and store nothing in the list`; `SaveBookUseCaseTest` / `SaveMovieUseCaseTest` `a list use case rejects the wishlist ...`; `SaveEntryStatusRulesTest` `on a list the wishlist is not allowed even with finished fields` | PASS |
| shared-book-lists | Only Finished Entries in Lists | Personal move leaves the copy | Indirect: copies are independent documents ("Books Are Copies", existing tests); the personal save path never writes to `lists/` | PASS (indirect) |
| e2e-testing | Want-to-Read Tags and Page Objects | Tags mirrored | `e2e/src/pages/tags.test.ts` 5 new tests (tabs, mark-finished ids, book status/warning/date, book error lines, movie status/warning/error); 48/48 | PASS |
| e2e-testing | Want-to-Read Tags and Page Objects | Selectors encapsulated | `e2e/src/structure.test.ts` `the want-to-read flow is one of the scanned specs` | PASS |
| e2e-testing | Want-to-Read Flow | Add to the wishlist | `wantToRead.e2e.ts` `adds a book to Want to read and keeps it out of Read`; CI e2e green on #257 | PASS |
| e2e-testing | Want-to-Read Flow | Oldest added first | `wantToRead.e2e.ts` `lists a later want-to-read book after the first one although its title sorts first` | PASS |
| e2e-testing | Want-to-Read Flow | Mark as read | `wantToRead.e2e.ts` `marks a want-to-read book as read with today prefilled and a rating` | PASS |
| e2e-testing | Want-to-Read Flow | Back to the wishlist clears the rating | `wantToRead.e2e.ts` `clears the rating and the comment of a read book moved back to Want to read` | PASS |
| e2e-testing | Want-to-Read Flow | Movie marked as watched | `wantToRead.e2e.ts` `adds a movie to Want to watch and marks it as watched today` | PASS |
| e2e-testing | Want-to-Read Flow | Statistics ignore the wishlist | `wantToRead.e2e.ts` `does not count a want-to-read book in the Book statistics` | PASS |

Totals: 35 requirements and 163 scenarios across 9 delta specs: book-entry 6/21, movie-entry 5/15, book-library 5/25, movie-library 5/21, cloud-book-sync 5/19, firestore-security-rules 5/42, library-statistics 1/7, shared-book-lists 1/5, e2e-testing 2/8. No requirement was removed. Two scenarios pass only indirectly (statistics "Moving back to the wishlist uncounts", shared lists "Personal move leaves the copy").

### Correctness
Every requirement is implemented per `tasks.md` (slices 1a–10). The status is a closed enum in the domain and in every save request (S2), so an undefined value cannot be built. A wishlist entry has no date, rating or review in the domain invariant, the save use case, the mapper and the rules (S4). Finished documents are written exactly as before, without `status` or `addedAt`, so no migration is needed (S11). `addedAt` is set only by the server marker; the rules accept only server time or the unchanged stored value (S15). The wishlist tab is a queue with the oldest added first and unstamped entries last (S16). The rules (1a, 1b) were deployed to `rincon-de-lectura-b22af` before slice 9 merged (U1).

### Coherence (Design)
No design deviation breaks a spec.
- D6 / review R3-001 (4a): an offline edit of a just-created wishlist item re-sends the marker, so the item is re-stamped and stays at the end of the queue. The user accepted this (L13), and `FirestoreEmulatorIT` asserts the later `addedAt`.
- Slice 5 layout change for 320x640 (9a4b8916): "Add book" moved to the count row and the cover sits beside the texts. Slice 6 applied the same layout to movies.
- The `RatingSlider` gesture guard (21087185, refined in #254: a pointer that moves vertically past the touch slop sets no rating) touches the shared `rating-scale` slider. The spec text is unchanged. A tiny horizontal drag from empty still rates (#254 R3-001).

### Issues Found
**CRITICAL**: None
**WARNING**:
- U2 (manual exploratory test of the dev build, then `qa:approved` on #19) is pending. No manual check of this change has been recorded.
- U3 is pending. Any build that contains slice 9 (#256) must not be promoted from `dev` to staging or production until the same rules are deployed to that environment's Firebase project and checked in the console. Otherwise wishlist writes are denied silently (fire-and-forget).
- The adapter emulator ITs (`FirestoreEmulatorIT`, which holds the offline create-then-edit evidence) run only locally (JDK 21), not in CI.
- Slice 9 did not re-run the rules emulator (the encoding is unchanged since 4a/4b). The probe `WishlistWireTest` was lost with its scratch directory, so the wishlist save key sets are pinned only at mapper level.
**SUGGESTION** (follow-ups):
- Deterministic clock in the mark-as-read / mark-as-watched smoke tests (`MainActivitySmokeTest` uses `LocalDate.now()` and can flake across midnight; review-a676837ccc41e7a3 R3-001).
- Wire-shape test in `di/` that pins the stored key sets of a wishlist save (book and movie) through the real container wiring.
- `RatingSlider` multi-touch test for down-pointer tracking (review-f8515c010df33f24 advisory).
- e2e root tag on the date picker dialog: `pickDate()` finds the confirm button by its "OK" text, because the dialog has no e2e root tag.
- Dedicated tests for the two indirect scenarios above.

### Verdict
PASS WITH WARNINGS
All 35 requirements and 163 scenarios have evidence. 59 of 61 tasks are done (U1 included; U2 and U3 stay open), and CI is green on every slice PR, including Appium e2e on #257. The warnings are the user steps U2 and U3 and known follow-ups outside this change.
