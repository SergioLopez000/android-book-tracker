```yaml
schema: gentle-ai.verify-result/v1
evidence_revision: dev 97b99e56 (code of #9 complete at cb1e6a5b; 97b99e56 adds only the #178 index change)
verdict: pass_with_warnings
blockers: 0
critical_findings: 0
requirements: 18/18 added or modified (+4 removed)
scenarios: 70/70
test_command: ./gradlew :app:testDebugUnitTest; firebase rules suite under the emulator; scripts/run-firestore-adapter-it.sh; cd e2e && npm run test:unit (CI unit-tests, rules-tests, e2e-tests on #176 and #177)
test_exit_code: 0 in CI (local unit run: 2 known FirebaseSpikeTest failures, #160)
test_output_hash: not recorded
build_command: ./gradlew spotlessCheck :app:lintDebug koverHtmlReportDebug; detekt CLI with baseline
build_exit_code: 0
build_output_hash: not recorded
```

## Verification Report

**Change**: rating-scale-1-10
**Version**: N/A
**Mode**: Strict TDD
**Evidence revision**: `dev` `97b99e56`. Slices merged: #174 `2abaf60e`, #175 `cb6881db`, #176 `ad42eb62`, #177 `cb1e6a5b`. Evidence comes from the orchestrator ledger (`odd/tasks/rating-scale.md` Log L12–L18) and the slice PRs. Gradle and emulator gates were not re-run for this report. Test names were found with read-only greps of `app/src/test`, `firebase/tests` and `e2e/src`.

### Completeness
| Metric | Value |
|--------|-------|
| Tasks total | 36 |
| Tasks complete | 36 |
| Tasks incomplete | 0 |

The three [USER] tasks (2.9.1 deploy, 2.9.2 and 3.4.2 manual checks) were ticked at archive with a note from Log L15, L17 and L18.

### Build & Tests Execution
**Build**: Passed. Spotless, lint, kover and detekt with the baseline ran per slice. detekt baseline: 2 signatures updated (`Float` to `Int?`) and 5 stale `StarRating` entries removed in slice 2.

**Tests**: Passed.
- Unit (`./gradlew :app:testDebugUnitTest`): 471 tests at the end of slice 3 (452 after slice 2). The only failures are the 2 known `FirebaseSpikeTest` placeholder assertions (#160), which come from the gitignored real debug `google-services.json` and do not reproduce in CI.
- Firestore rules (emulator, `npm test` in `firebase/`): 143/143. The slice 2 independent verifier also ran a 44-case rules probe and caught every mutation, including bound 11 being accepted when the bound was widened.
- Adapter ITs (`scripts/run-firestore-adapter-it.sh`, local only): 10/10.
- e2e unit (`cd e2e && npm run test:unit`): 23/23. `npm run typecheck` exit 0.
- CI: green on #176 and #177, including the Appium `e2e-tests` job.
- Manual: the user's test on the dev APK at `97b99e56` passed, "todo correcto" (L18), and #9 has `qa:approved`.

**Coverage**: not measured in this verification.

### Spec Compliance Matrix

Paths: `test/` = `app/src/test/java/com/librosleidos/`.

| Spec | Requirement | Scenario | Test(s) | Verdict |
|------|-------------|----------|---------|---------|
| rating-scale | Rating Band Badge | Low band | `test/ui/components/RatingBadgeTest` `lowBand_rating3_redOutlineWithNoFill` | PASS |
| rating-scale | Rating Band Badge | Mid band | `RatingBadgeTest` `midBand_rating6_blueFilledRoundedSquare` | PASS |
| rating-scale | Rating Band Badge | High band | `RatingBadgeTest` `highBand_rating10_greenSolidPill` | PASS |
| rating-scale | Rating Band Badge | Band boundaries | `RatingBadgeTest` `bandBoundaries_eachRatingUsesItsBand`; `RatingBandTest` `boundaries_mapToTheirBands`, `everyValueOneToTen_hasExactlyTheExpectedBand` | PASS |
| rating-scale | Rating Band Badge | Same badge in a shared list | `test/ui/lists/ListsScreenTest` `detail_rowsShowTheSameRatingBadgeAsTheBookList` | PASS |
| rating-scale | Unrated Display | Unrated row | `RatingBadgeTest` `unrated_neutralDashedDashWithoutBandColor`; `BookListScreenTest` `rows_showATaggedRatingBadge_ratedAndUnrated`; `ListsScreenTest` `detail_rowsShowTheSameRatingBadgeAsTheBookList` | PASS |
| rating-scale | Rating Accessibility Text | Rated announcement | `RatingBadgeTest` band cases (single announcement "Rating N of 10"), `noBandNameInTextOrDescription` | PASS |
| rating-scale | Rating Accessibility Text | Unrated announcement | `RatingBadgeTest` `unrated_neutralDashedDashWithoutBandColor`, `largeSize_unratedShowsDashAndSuffix` | PASS |
| rating-scale | Stepped Slider Input | Set a value | `RatingSliderTest` `setProgress7_emits7AndUpdatesReadoutAndState`, `rangeLabels_shownUnderTheTrackAndDecorative` | PASS |
| rating-scale | Stepped Slider Input | Bounds | `RatingSliderTest` `bounds_valuesBeyondTheEndsStayWithinOneToTen`, `fractionalProgress_emitsAnInteger`, `drag_emitsEachIntegerStopOnceUpToTheEnd` | PASS |
| rating-scale | Stepped Slider Input | Readout follows the band | `RatingSliderTest` `readoutFollowsTheBand_from4To8` | PASS |
| rating-scale | Empty Rating and Clear | New book starts empty | `RatingSliderTest` `newRating_startsEmpty`; `BookEditScreenTest` `newBook_ratingSliderStartsEmpty_withTagsAndNoHalfStarTargets` | PASS |
| rating-scale | Empty Rating and Clear | First tap from empty | `RatingSliderTest` `firstTapFromEmpty_atStopThree_sets3`, `_atFirstStop_sets1`, `_atLastStop_sets10` | PASS |
| rating-scale | Empty Rating and Clear | Clear empties the rating | `RatingSliderTest` `clear_emptiesTheRatingAndFocusesTheSlider`; `BookEditScreenTest` `ratedBook_clearButtonIsTagged_andEmptiesTheRating` | PASS |
| rating-scale | Empty Rating and Clear | Save without a rating | `BookEditViewModelTest` `saving without a rating stores the book unrated and shows no error` | PASS |
| rating-scale | Empty Rating and Clear | Unrated book opens empty | `BookEditViewModelTest` `a stored unrated book opens with an empty rating` | PASS |
| book-entry | Validate 1–10 Rating | Valid value | `SaveBookUseCaseTest` `saves rating 7 as Rating 7`; `BookEditViewModelTest` `a stored book rated 7 opens with rating 7` | PASS |
| book-entry | Validate 1–10 Rating | Boundary values accepted | `SaveBookUseCaseTest` `accepts the boundary ratings 1 and 10`; `RatingTest` `accepts the boundaries and a value inside the range` | PASS |
| book-entry | Validate 1–10 Rating | Out-of-range value rejected | `SaveBookUseCaseTest` `rejects rating 0 and 11 and persists nothing`; `RatingTest` `rejects zero`, `rejects eleven`, `rejects a negative value`; `BookEditViewModelTest` `an out-of-range rating blocks save with the whole-number message` | PASS |
| book-entry | Optional Rating | Save unrated new book | `SaveBookUseCaseTest` `saves a new book without a rating as unrated`; `BookEditViewModelTest` `saving without a rating ...` | PASS |
| book-entry | Optional Rating | Clear on edit | `SaveBookUseCaseTest` `clearing the rating of a rated book on edit stores it unrated`; `BookEditViewModelTest` `clearing the rating of a rated book and saving stores it unrated` | PASS |
| book-library | List Read Books | Books present | `BookListScreenTest` `booksPresent_areRendered`, `rows_showATaggedRatingBadge_ratedAndUnrated` | PASS |
| book-library | List Read Books | Empty library | `BookListScreenTest` `emptyLibrary_showsEmptyStateMessage`, `emptyLibraryWithAll_keepsTheEmptyLibraryMessage` | PASS |
| book-library | List Read Books | Missing or failed cover image | Unchanged by this change; existing cover tests (firebase-cloud-sync) | PASS (preserved) |
| book-library | List Read Books | Offline library | Unchanged by this change; manual and earlier evidence | PASS (preserved) |
| book-library | Sort Book List | Sort by date finished | `BookQueryTest` `sorts by date finished descending` | PASS |
| book-library | Sort Book List | Sort by rating | `BookQueryTest` `sorts by rating highest first` | PASS |
| book-library | Sort Book List | Unrated last | `BookQueryTest` `unrated books come after every rated book under the rating sort` | PASS |
| book-library | Sort Book List | Equal ratings by date finished | `BookQueryTest` `equal ratings are ordered by date finished most recent first` | PASS |
| book-library | Filter by Minimum Rating | Default is All | `BookListScreenTest` `minRatingChips_areLabelledTaggedAndAllIsSelectedByDefault`; `GetBooksUseCaseTest` `the minimum rating defaults to ALL and keeps unrated books`; `BookListViewModelTest` `the minimum rating starts at ALL, ...` | PASS |
| book-library | Filter by Minimum Rating | Filter narrows results | `BookQueryTest` `five plus keeps books rated five or more and hides unrated books`; `GetBooksUseCaseTest` `FIVE_PLUS keeps books rated 5 or more and hides unrated ones`; `BookListScreenTest` `clickingFivePlus_callsBackWithFivePlus` | PASS |
| book-library | Filter by Minimum Rating | Eight plus | `BookQueryTest` `eight plus keeps books rated eight or more and the boundary`; `GetBooksUseCaseTest` `EIGHT_PLUS keeps books rated 8 or more and hides unrated ones` | PASS |
| book-library | Filter by Minimum Rating | Back to All | `BookListViewModelTest` `the minimum rating starts at ALL, EIGHT_PLUS re-queries and ALL shows unrated again` | PASS |
| book-library | Filter by Minimum Rating | Filter yields no matches | `BookListScreenTest` `filterYieldsNoMatches_showsFilterEmptyMessageNotTheEmptyLibrary`; `BookListViewModelTest` `EIGHT_PLUS with no match yields an empty list keeping the total count` | PASS |
| book-library | Filter by Minimum Rating | Count line | `BookListScreenTest` `countLine_withFivePlus_readsNOfMRatedFivePlusAsAPoliteLiveRegion`, `countLine_withEightPlus_readsNOfMRatedEightPlus`, `countLine_withAll_readsMBooksAsAPoliteLiveRegion`, `countLine_withOneBook_usesTheSingular`, `countLine_withOneBookInRangeAndFivePlus_usesTheSingular`; `BookListViewModelTest` `the total count is the books in the date range while FIVE_PLUS shows fewer` | PASS |
| book-library | Combine Date-Range and Minimum-Rating Filters | Both filters narrow results together | `GetBooksUseCaseTest` `EIGHT_PLUS and LAST_MONTH narrow the results together`; `BookQueryTest` `date range and minimum rating combine with AND`; `BookListViewModelTest` `minimum rating 5 and last month combine with AND and hide unrated books` | PASS |
| book-library | Combine Date-Range and Minimum-Rating Filters | Combination yields zero results | `BookQueryTest` `an empty list stays empty and a filter that excludes everything returns empty`; `BookListScreenTest` `filterYieldsNoMatches_...` | PASS |
| cloud-book-sync | Stored Rating Field | Rated book written as an integer | `BookMapperTest` `a rated book writes its rating as the integer value`; `FirestoreEmulatorIT` `aRatedBookIsStoredAsAnIntegerAndClearingItRemovesTheField` | PASS |
| cloud-book-sync | Stored Rating Field | Unrated book written without the field | `BookMapperTest` `an unrated book is written without the rating field` | PASS |
| cloud-book-sync | Stored Rating Field | Clearing removes the field | `FirestoreBookRepositoryTest` `saving a rated book again without a rating removes the stored field`; `FirestoreEmulatorIT` (as above) | PASS |
| cloud-book-sync | Stored Rating Field | Absent or null read as unrated | `BookMapperTest` `an absent or null stored rating reads as unrated` | PASS |
| cloud-book-sync | Stored Rating Field | Invalid stored rating skipped | `BookMapperTest` `a fractional or string stored rating skips the document`, `a stored rating beyond the Int range is rejected instead of truncated`; `FirestoreBookRepositoryTest` `books with a stored rating of 0 or 11 are skipped and a valid one is shown` | PASS |
| cloud-book-sync | Client-Side Filter and Sort | Filter and sort combined | `BookQueryTest` `minimum rating and date sort combine, unrated excluded` | PASS |
| cloud-book-sync | Client-Side Filter and Sort | Tie-break by title then id | `BookQueryTest` `date ties are broken by title ascending then id ascending`; `FirestoreBookRepositoryTest` `observe breaks ties by title then id` | PASS |
| cloud-book-sync | Client-Side Filter and Sort | Tie-break under rating sort | `BookQueryTest` `equal ratings are ordered by date finished most recent first`, `equal rating and date are ordered by title then id` | PASS |
| cloud-book-sync | Client-Side Filter and Sort | Unrated last under rating sort | `BookQueryTest` `unrated books come after every rated book under the rating sort`, `two unrated books are ordered by date finished most recent first` | PASS |
| firestore-security-rules | Data Validation and Size Limits | Valid book | `firebase/tests/validation.test.js` `accepts the valid book` (`helpers.js` `validBook()` rating 7), `accepts 7` | PASS |
| firestore-security-rules | Data Validation and Size Limits | Rating boundaries | `validation.test.js` `accepts 1`, `accepts 10` | PASS |
| firestore-security-rules | Data Validation and Size Limits | Unrated book | `validation.test.js` `accepts a book without a rating (unrated)` | PASS |
| firestore-security-rules | Data Validation and Size Limits | Invalid rating | `validation.test.js` `rejects 0`, `rejects 11`, `rejects -1`, `rejects 7.5`, `rejects a string rating`, `rejects a null rating` | PASS |
| firestore-security-rules | Data Validation and Size Limits | Oversized review | `validation.test.js` `rejects a 5001 character review` | PASS |
| firestore-security-rules | Data Validation and Size Limits | Review at the limit | `validation.test.js` `accepts a 5000 character review` | PASS |
| firestore-security-rules | Data Validation and Size Limits | Oversized title or author | `validation.test.js` `rejects a 301 character title/author` | PASS |
| firestore-security-rules | Data Validation and Size Limits | Unexpected field | `validation.test.js` `rejects an extra field` | PASS |
| firestore-security-rules | Data Validation and Size Limits | Missing required field | `validation.test.js` `rejects a book without <field>` loop (title, author, coverUrl, review, dateFinishedEpochDay, updatedAt; `rating` no longer listed) | PASS |
| firestore-security-rules | Data Validation and Size Limits | List copy validated alike | `firebase/tests/listBooks.test.js` `applies the personal book limits to list copies` (review, title, author, 7.5, 11, 0, "7", null), `accepts a list copy rated 1, 7 or 10 and an unrated copy` | PASS |
| shared-book-lists | Books Are Copies | Copy independence | `ListDetailViewModelTest` `copying a personal book stores an identical independent copy in the list` (unchanged) | PASS (preserved) |
| shared-book-lists | Books Are Copies | Edit copy only | Unchanged by this change; firebase-cloud-sync evidence | PASS (preserved) |
| shared-book-lists | Books Are Copies | Review visible | Unchanged by this change; firebase-cloud-sync evidence | PASS (preserved) |
| shared-book-lists | Books Are Copies | Copy has no adder identity | `listBooks.test.js` `denies a field that identifies the adder` | PASS (preserved) |
| shared-book-lists | Books Are Copies | Unrated copy | `BookRepositoryForListTest` `an unrated book copied to a list stays unrated`; `ListsScreenTest` `detail_rowsShowTheSameRatingBadgeAsTheBookList`; manual check L18 | PASS |
| app-theme | Rating Band Colors | Band colors from the theme | `RatingColorsTest` `insideTheme_exposesDarkBandTokensAndNeutralRoles`, `outsideTheme_fallsBackToTheDarkDefaults`; `RatingBadgeTest` `colorsComeFromTheTheme` | PASS |
| app-theme | Rating Band Colors | Contrast | `RatingColorsTest` `textOnBandFills_meetsTextContrast`, `bandLineColors_meetTextContrastOnBothBackgrounds`, `midFill_meetsNonTextContrastOnBothBackgrounds` | PASS |
| e2e-testing | Test Tag Naming | List screen tagged | `BookListScreenTest` `tags_actionsAndFilters_existWithStableNames`, `minRatingChips_areLabelledTaggedAndAllIsSelectedByDefault`, `rows_showATaggedRatingBadge_ratedAndUnrated`; `e2e/src/pages/tags.test.ts` `each list row has its own rating badge tag`, `each minimum-rating option mirrors the Kotlin tag` | PASS |
| e2e-testing | Test Tag Naming | Edit screen tagged | `BookEditScreenTest` `tags_formControls_existWithStableNames`, `newBook_ratingSliderStartsEmpty_withTagsAndNoHalfStarTargets`, `ratedBook_clearButtonIsTagged_andEmptiesTheRating`; `tags.test.ts` `the rating slider, readout and clear action mirror the Kotlin tags`, `the half-star rating tags are gone` | PASS |
| e2e-testing | Test Tag Naming | Delete dialog tagged | `BookListScreenTest` `tags_deleteDialog_hasDialogAndBothButtonTags` (unchanged) | PASS (preserved) |
| e2e-testing | Test Tag Naming | Per-item tags are unique | `BookListScreenTest` `tags_twoBooks_haveDistinctItemAndRemoveTags`; `tags.test.ts` `each list row has its own rating badge tag` (distinct ids) | PASS |
| e2e-testing | Test Tag Naming | String id in tag | `tags.test.ts` `per-item list tags embed the string id`; `BookListScreenTest` `tags_uuidAndSeparatorIds_produceItemAndRemoveTags` | PASS |
| e2e-testing | Happy-Path Flow | Full flow passes | `e2e/src/tests/bookLifecycle.e2e.ts` `adds, edits and deletes a book ending on the empty state` (asserts "Rating 7 of 10", then "Not rated"); CI `e2e-tests` green on #176 and #177 | PASS |
| e2e-testing | Happy-Path Flow | Cancel keeps the book | `bookLifecycle.e2e.ts` `keeps the book when the delete dialog is cancelled` | PASS |

Removed requirements: book-entry "Validate Half-Star Rating" and "Require Rating on Save" (no `MISSING_RATING` or "Rating is required." path is left, per `BookEditViewModelTest` and `SaveBookUseCaseTest`); star-rating "Render Graphical Star Rating" and "Set Rating via Graphical Star Input" (`StarRating.kt` and `StarRatingTest.kt` deleted; `grep StarRating app/src` is empty). Verdict: PASS.

Totals: 18 requirements and 70 scenarios across 8 delta specs: rating-scale 5/16, book-entry 2/5 (+2 removed), book-library 4/16, cloud-book-sync 2/9, firestore-security-rules 1/10, shared-book-lists 1/5, app-theme 1/2, e2e-testing 2/7. star-rating has 2 removed requirements.

### Correctness
All requirements are implemented per `apply-progress.md`. A rating is an integer from 1 to 10, or absent, in the domain, in Firestore and in the rules. Rules and app shipped in the same PR (#176). The rules are deployed to `rincon-de-lectura-b22af`, and the indexes were deployed after #178.

### Coherence (Design)
No design deviation breaks a spec. D4 gained a strict guard against `Long` overflow (verifier advisory, RED then GREEN). The count-line singular rule came up during apply and was written into the book-library delta.

### Issues Found
**CRITICAL**: None
**WARNING**:
- `FirebaseSpikeTest` fails locally with the real debug `google-services.json` (#160); CI is unaffected.
- The adapter emulator ITs run only locally (they need JDK 21), not in CI.
- No sort control is rendered on the list screen, so the rating sort is reachable only through the ViewModel. It is out of scope, with ascending sort tracked in #16.
- The metadata `expiresAt` TTL override was removed in #178 while #29 is paused and must be restored when #29 resumes on Blaze.
**SUGGESTION**:
- Kotlin/CodeQL alert follow-up #155 (unrelated to this change).

### Verdict
PASS WITH WARNINGS
All 36 tasks are done, CI is green (including Appium e2e on #176 and #177), the rules suite passes 143/143 and the manual check in dev passed. The warnings are known follow-ups outside this change.
