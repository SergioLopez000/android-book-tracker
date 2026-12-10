# Tasks: rating-scale-1-10

Strict TDD is active: in every behavior unit the failing test (RED) comes first, then the minimal implementation (GREEN), then triangulation and refactor (TRIANGULATE). Android tests are JVM/Robolectric (`./gradlew :app:testDebugUnitTest`); rules tests run under the Firestore emulator. Tasks flagged **[USER]** are manual steps (rules deploy, device checks) that the apply phase does not perform. Package root: `app/src/main/java/com/librosleidos/` (`main/`) and `app/src/test/java/com/librosleidos/` (`test/`).

Commit rule for every unit: `lefthook` pre-commit and commit-msg hooks MUST run, `--no-verify` is forbidden, Conventional Commits only, footer `Refs #9`, no AI attribution or Co-Authored-By. Each unit below is one reviewable commit inside its slice PR, with its tests and docs in the same commit.

Spec refs: `RS` rating-scale, `SR` star-rating, `BE` book-entry, `BL` book-library, `CBS` cloud-book-sync, `FSR` firestore-security-rules, `SBL` shared-book-lists, `AT` app-theme, `E2E` e2e-testing. Design refs `D1`..`D12`.

## Review Workload Forecast

Authored changed lines (production + tests + docs), excluding generated files. Pure deletions (`StarRating.kt` 168 lines, `StarRatingTest.kt` 167 lines) are reported separately.

| Slice (PR) | Content | Est. authored lines | Pure deletions |
|---|---|---|---|
| 1 | Band tokens, `RatingColors`, `RatingBadge`, `RatingSlider` (unwired) + tests | ~420 | 0 |
| 2 | Optional 1–10 contract end to end: domain, use case, query, mapper, rules + rules tests, screen wiring, e2e, README; `StarRating` removed | ~580 | ~335 |
| 3 | `MinRatingFilter`, All/5+/8+ chips, filter-empty message, tags + tests | ~300 | 0 |
| **Total** | | **~1300** | **~335** |

| Field | Value |
|---|---|
| Chained PRs recommended | Yes: 3 slice PRs (1 -> 2 -> 3) |
| 400-line budget risk | Medium: PR1 (~420) is near; PR2 (~580) is over 400 because the type change breaks every rating usage at once (exploration §8) and must stay compiling |
| 800-line budget risk | Low: no slice is estimated over 800. If PR2 crosses 800 at apply, move the e2e unit (2.7) and the README unit (2.8) into a PR2b that merges right after PR2 (e2e is non-gating), instead of requesting `size:exception` |
| High-risk items | PR2: Firestore rules (security item) and the stored-field contract change (`rating` Double required → Long optional). Rules and app must ship together |
| Decision needed before apply | Yes (`delivery_strategy: ask-on-risk`): the orchestrator confirms with the user (a) the chain strategy and (b) approval to apply PR2, the high-risk slice. Proposal: sequential PRs to `dev` (each opens after the previous merged); every slice leaves `dev` green |

### Slice order and dependencies

- 1 -> 2 -> 3. PR1 is inert (components not wired). PR2 needs PR1's components. PR3 needs PR2's `minRating: Int?` port.
- PR2 merge gates the rules deploy ([USER] 2.9.1) and the manual check in dev ([USER] 2.9.2). PR3 gates the final manual check ([USER] 3.4.2).

---

## Slice 1 (PR1): Rating components and band tokens (~420 lines)

Start: only `StarRating` exists; `Color.kt` has no band colors. End: `RatingBadge` and `RatingSlider` exist, take `Int?`, read colors from the theme, and are fully tested; nothing uses them yet. Files: `main/ui/theme/{Color,Theme}.kt`, `main/ui/theme/RatingColors.kt` (new), `main/ui/components/{RatingBand,RatingBadge,RatingSlider}.kt` (new), `test/ui/components/{RatingBandTest,RatingBadgeTest,RatingSliderTest}.kt` (new), `test/ui/theme/RatingColorsTest.kt` (new).

### 1.1 Band tokens (D9)

- [x] 1.1.1 RED: `RatingColorsTest`: inside `RinconDeLecturaTheme`, `LocalRatingColors.current` exposes low `#FFB4AB`, mid container `#3D70B2`, on-mid `#FFFFFF`, mid line `#9ECAFF`, high `#8FD69A`, on-high `#00391A`; a pure contrast helper confirms on-mid/mid ≥ 4.5:1 and on-high/high ≥ 4.5:1, and low, mid line and high ≥ 4.5:1 on `#141218`. Spec: AT Rating Band Colors (Band colors from the theme, Contrast).
- [x] 1.1.2 GREEN: add the constants to `Color.kt`, the immutable `RatingColors` holder with `staticCompositionLocalOf` (dark defaults), provide it in `RinconDeLecturaTheme`. TRIANGULATE: a composable outside the theme still gets the dark defaults.

### 1.2 Band mapping (D8)

- [x] 1.2.1 RED: `RatingBandTest`: `ratingBand(1)`, `(4)` = LOW; `(5)`, `(7)` = MID; `(8)`, `(10)` = HIGH. Spec: RS Rating Band Badge (Band boundaries).
- [x] 1.2.2 GREEN: `internal enum class RatingBand` and `internal fun ratingBand(value: Int)`. TRIANGULATE: 0 and 11 throw `IllegalArgumentException` (the badge never receives them from a valid `Rating`).

### 1.3 `RatingBadge` (D8, D12)

- [x] 1.3.1 RED: `RatingBadgeTest` (Robolectric): rating 3 shows "3" and "/10" and has content description "Rating 3 of 10"; 6 and 10 likewise; `null` shows "—" with description "Not rated"; the node is a single merged node (`clearAndSetSemantics`), and no text contains "low", "mid", "high" or any band word; the badge exposes its band through a test-only semantics property (or the drawn color via `captureToImage` pixel sample) matching low/mid/high/unrated tokens. Spec: RS Rating Band Badge (Low band, Mid band, High band, Band boundaries), RS Unrated Display (Unrated row), RS Rating Accessibility Text (Rated announcement, Unrated announcement).
- [x] 1.3.2 GREEN: implement `RatingBadge(rating: Int?, modifier, size)` with the four shapes. TRIANGULATE: large size used by the readout renders the same text and band; REFACTOR shared shape/colour selection into one function.

### 1.4 `RatingSlider` (D7, D12)

- [x] 1.4.1 RED: `RatingSliderTest` (Robolectric, stateful host): the range labels "1–4", "5–7", "8–10" are displayed under the track and are not in the merged semantics tree (decorative); with `value = null` the readout shows "—", "/10" and "Not rated", "Clear" is absent, the slider `StateDescription` is "Not rated"; `performSemanticsAction(SetProgress) { it(7f) }` → callback receives 7, readout "7", state description "7 of 10", readout node has no own description (not announced twice); a tap (`performTouchInput { click(percentOffset(0f, .5f)) }`) on the first stop while empty yields 1, and a tap at the last stop yields 10; SetProgress with 7.4f yields 7 (integer only); "Clear" (content description "Clear rating") yields `null` and the slider is focused afterwards. Spec: RS Stepped Slider Input (Set a value, Bounds, Readout follows the band), RS Empty Rating and Clear (New book starts empty, First tap from empty, Clear empties the rating).
- [x] 1.4.2 GREEN: implement `RatingSlider` wrapping `Slider(1f..10f, steps = 8)` with custom thumb/track for the empty state and band colors, readout via `RatingBadge` large, "Not rated"/"Clear" row, `FocusRequester`. If the first-tap-at-1 case stays RED, add the D7 press-observer fallback. TRIANGULATE: 4 → 8 changes the readout band (Readout follows the band); thumb hidden when `null`.

### 1.5 Verify and commit

- [x] 1.5.1 Run `./gradlew :app:testDebugUnitTest`, then `./gradlew spotlessCheck :app:lintDebug koverHtmlReportDebug`, then `detekt --input app/src --config config/detekt/detekt.yml --build-upon-default-config --baseline config/detekt/baseline.xml`. Record exact results.
- [x] 1.5.2 Commits: (1) `feat(ui): add rating band color tokens to the theme` + `Refs #9`; (2) `feat(ui): add the rating badge and stepped rating slider components` + `Refs #9`.

---

## Slice 2 (PR2): Optional 1–10 rating end to end (~580 lines) [HIGH RISK: rules + stored contract]

Start: `Rating(Float)` 0.5..5 required; rules require a half-star `rating`; screens use `StarRating`. End: `Rating(Int)` 1..10 optional across domain, Firestore and rules; list, shared-list detail and edit screens use the new components; `StarRating` deleted; e2e and README updated. Rules and app deploy together.

### 2.1 Domain rating (D1)

- [x] 2.1.1 RED: rewrite `test/domain/model/RatingTest.kt`: `Rating(1)`, `Rating(7)`, `Rating(10)` construct; `Rating(0)`, `Rating(11)`, `Rating(-1)` throw `IllegalArgumentException`. (Fractions are not representable: `Int` parameter.) Spec: BE Validate 1–10 Rating (Boundary values accepted, Out-of-range value rejected).
- [x] 2.1.2 GREEN: `Rating(val value: Int)`, `MIN = 1`, `MAX = 10`; `Book.rating: Rating?`. Update KDoc. Fix compile in fixtures (`Rating(4.5f)` → `Rating(7)` etc. in the ~15 test files listed in exploration §5).

### 2.2 Save use case (D2)

- [x] 2.2.1 RED: `SaveBookUseCaseTest`: rating `null` → `Saved` and the repository holds a book with `rating == null` (BE Optional Rating: Save unrated new book); 7 → `Saved` with `Rating(7)` (BE Valid value); 1 and 10 → `Saved` (BE Boundary values accepted); 0 and 11 → `Rejected(INVALID_RATING)` and the repository is unchanged (BE Out-of-range value rejected); an edit of a rated book with `rating = null` stores it unrated (BE Optional Rating: Clear on edit).
- [x] 2.2.2 GREEN: `SaveBookRequest.rating: Int?`; remove `MISSING_RATING`. TRIANGULATE: blank title and future date still win in their existing order (PRESERVE existing rejections).

### 2.3 Query: filter and sort (D3)

- [x] 2.3.1 RED: `BookQueryTest`: `minRating = null` keeps rated and unrated; `5` on {3, 6, 9, unrated} keeps {6, 9}; `8` on {7, 8, 10, unrated} keeps {8, 10}; `RATING_DESC` on {3, 9, 6} → 9, 6, 3; unrated after every rated book; two books rated 7 ordered by `dateFinished` desc; equal rating and date → title, then id; two unrated books ordered by date desc; date sort tie-break unchanged (PRESERVE). Spec: BL Sort Book List (Sort by rating, Unrated last, Equal ratings by date finished); CBS Client-Side Filter and Sort (Filter and sort combined, Tie-break by title then id, Tie-break under rating sort, Unrated last under rating sort); BL Filter by Minimum Rating (Filter narrows results, Eight plus).
- [x] 2.3.2 GREEN: `filterAndSort(books, sort, minRating: Int?, fromEpochDay)`; port `observeBooks(sort, minRating: Int?, fromEpochDay)`; `GetBooksUseCase`, `FirestoreBookRepository`, `UidScopedBookRepository`, `InMemoryBookRepository`, `FakeBookRepository`, `BookListUiState/ViewModel` (`minRating: Int? = null`), `ListDetailViewModel` (`null`). TRIANGULATE: `GetBooksUseCaseTest` and `BookListViewModelTest` (`onMinRatingSelected(5)`) forward `Int?`; date and rating filters combine with AND (BL Combine Date-Range and Minimum-Rating Filters: Both filters narrow results together).

### 2.4 DTO and mapper (D4)

- [x] 2.4.1 RED: `BookMapperTest`: `Rating(7)` → `toFields()["rating"] == 7L`; unrated → `toFields()` has no `"rating"` key (CBS Rated book written as an integer, Unrated book written without the field); `toBookDto` with no `rating` and with `rating = null` → `rating == null` and `toDomain` unrated (CBS Absent or null read as unrated); `rating = 3.5` (Double) or `"7"` → `toBookDto() == null`. `FirestoreBookRepositoryTest`: documents with `rating` 3.5, 0 and 11 are skipped while a valid one is shown (CBS Invalid stored rating skipped); saving a rated book then saving it unrated sends fields without `rating` (CBS Clearing removes the field). `BookRepositoryForListTest`: an unrated book copied to a list stays unrated (SBL Books Are Copies: Unrated copy).
- [x] 2.4.2 GREEN: `BookDto.rating: Long?`, mapper per D4. TRIANGULATE: `Int` stored value (some SDK paths) is accepted; update `FirestoreEmulatorIT`/`FirestoreListsEmulatorIT` fixtures to integer and unrated cases (run locally, step 2.10.1).

### 2.5 Firestore rules (D5, D6) [security item]

- [x] 2.5.1 RED: `firebase/tests/helpers.js` `validBook()` → `rating: 7`. `validation.test.js` rating block: accepts 1, 7, 10 and a book with `rating: undefined` (removed); rejects 0, 11, -1, 7.5, `"7"`, `null`; the "rejects a book without <field>" loop no longer lists `rating`. `listBooks.test.js`: list copy rejects 11 and 7.5, accepts 7 and no rating. Run the rules command and see the new allow cases (1..10, absent) FAIL against the current rules. Spec: FSR Data Validation and Size Limits (Valid book, Rating boundaries, Unrated book, Invalid rating, Missing required field, List copy validated alike).
- [x] 2.5.2 GREEN: in `validBook()` remove `'rating'` from `hasAll`, keep it in `hasOnly`, replace the rating clause with `(!('rating' in data) || (data.rating is int && data.rating >= 1 && data.rating <= 10))`. TRIANGULATE: temporarily widen the upper bound to 11 locally and confirm the suite fails (do not commit), then restore (FSR Emulator Rules Tests: Weakened rule fails).

### 2.6 Screen wiring (D2, D8, D10, D12)

- [x] 2.6.1 RED: `BookEditScreenTest`: new book shows the slider tagged `book_edit_rating_slider` with state "Not rated" and no `book_edit_rating_*_*` half-star tags; setting 7 then Save emits `SaveCompleted` with rating 7; saving with an empty rating emits `SaveCompleted` and shows no `book_edit_error_rating` (RS Empty Rating and Clear: Save without a rating); Clear tagged `book_edit_rating_clear_button`. `BookEditViewModelTest`: loading a stored unrated book yields `rating == null` (RS Unrated book opens empty); loading `Rating(7)` yields 7; `INVALID_RATING` maps to "Rating must be a whole number from 1 to 10."; no "Rating is required." path remains. `BookListScreenTest`: each row has `book_list_rating_badge_<id>` with "Rating 7 of 10" / "Not rated" (BL List Read Books: Books present). `ListsScreenTest`/list detail test: `list_detail_book_rating_<id>` shows the same badge (RS Same badge in a shared list).
- [x] 2.6.2 GREEN: `BookEditUiState.rating: Int?`, `onRatingChanged(Int?)`, `RatingSlider` in `BookEditScreen`; `RatingBadge` in `BookListScreen` and `ListDetailScreen`; tags in `BookEditTags`, `BookListTags`, `ListsTags`. Delete `StarRating.kt` and `StarRatingTest.kt` (pure deletion; SR both requirements removed). TRIANGULATE: `grep -rn "StarRating\|RATING_PREFIX\|half-star" app/src` returns no hits; `E2eRootDebugTest` still passes.

### 2.7 E2e (D10)

- [x] 2.7.1 RED: `e2e/src/pages/tags.test.ts`: `bookEditTags.ratingSlider === "book_edit_rating_slider"`, `ratingReadout`, `ratingClearButton`, `bookListTags.ratingBadge("x") === "book_list_rating_badge_x"`; `ratingTagSuffix` is gone. Run `cd e2e && npm run test:unit` and see it fail. Spec: E2E Test Tag Naming (Edit screen tagged, List screen tagged, Per-item tags are unique).
- [x] 2.7.2 GREEN: `tags.ts`; `bookEdit.page.ts` `setRating(n)` (single-node coordinate tap + readout assertion) and `clearRating()`; `bookList.page.ts` `assertBookRating(title, n | null)` ("Rating n of 10" / "Not rated"); `books.ts` fixtures `rating: 7` and revised `rating: null`; `bookLifecycle.e2e.ts` asserts "Rating 7 of 10" then "Not rated". `e2e/README.md:33`: replace the half-star note with the slider tap and readout check. Spec: E2E Happy-Path Flow (Full flow passes, Cancel keeps the book). Also run `cd e2e && npm run typecheck`. TRIANGULATE: run the Appium suite locally on an emulator (`./gradlew :app:assembleE2e`, then the suite per `e2e/README.md`); if the tap lands off by one, measure the slider inset and fix the formula (spike).

### 2.8 Docs

- [x] 2.8.1 `README.md:17,32,39,49`: replace the `StarRating` half-star bullet, the component list entry and the `Rating` 0.5–5.0 paragraph with the optional 1–10 rating, `RatingBadge`/`RatingSlider` (Spanish text stays Spanish). Verify with `grep -n "StarRating\|0.5" README.md`: no rating hits.

### 2.9 Commit, deploy and manual check

- [x] 2.9.0 Commits: (1) `feat(domain)!: make the book rating an optional integer from 1 to 10` (2.1–2.3, `BREAKING CHANGE:` stored rating contract) + `Refs #9`; (2) `feat(data): store the rating as an optional integer` (2.4) + `Refs #9`; (3) `feat(rules)!: accept an absent rating or an integer from 1 to 10` (2.5) + `Refs #9`; (4) `feat(ui): show the rating badge and set the rating with a slider` (2.6, includes the `StarRating` deletion) + `Refs #9`; (5) `test(e2e): drive the rating slider and assert the rating badge` (2.7) + `Refs #9`; (6) `docs: describe the 1–10 rating` (2.8) + `Refs #9`. Commits (1)–(4) must not be split across PRs: rules and app deploy together.
- [x] 2.9.1 **[USER]** (Done: rules deployed to `rincon-de-lectura-b22af` with `--only firestore:rules` after #176 merged; `firestore:indexes` first failed on Spark because of the #29 TTL override and succeeded after #178 removed it; dev APK reinstalled. Log L15, L17.) Right after PR2 merges to `dev`, deploy the rules: `firebase/node_modules/.bin/firebase deploy --only firestore:rules,firestore:indexes --project rincon-de-lectura-b22af`. Reinstall the dev build on every dev device (old APKs write half-star doubles, now rejected). Optionally delete leftover half-star documents from the console (they are skipped by the reader; S9).
- [x] 2.9.2 **[USER]** (Done: the user's manual test on the dev APK at `97b99e56` passed, "todo correcto"; result commented on #9, `qa:approved` added. Log L18.) Manual/exploratory test in dev (issue DoD): add a book without touching the rating → saves, row shows dashed "—", TalkBack "Not rated"; rate 3, 6, 9 → red outline, blue fill, green pill, number written, TalkBack "Rating N of 10", no band names; on the edit screen the slider announces "7 of 10", "Clear" empties it; copy a rated and an unrated book to a shared list → same badges; offline save of a rated book syncs on reconnect; check the Firestore console shows `rating` as an integer or absent.

### 2.10 Verify

- [x] 2.10.1 Run `./gradlew :app:testDebugUnitTest`; `./gradlew spotlessCheck :app:lintDebug koverHtmlReportDebug`; `cd firebase && node_modules/.bin/firebase emulators:exec --only firestore --project demo-libros "npm test"` (JDK 21, Node from `.nvmrc`, after `npm ci`); `bash scripts/test-rules-ci-config.sh`; `EMULATOR_JAVA_HOME=<jdk21> bash scripts/run-firestore-adapter-it.sh` (local only); detekt command from `openspec/config.yaml`; `bash scripts/test-release-no-test-tags.sh`; `bash scripts/test-release-no-e2e-wiring.sh`; `bash scripts/test-e2e-ci-config.sh`. Record exact results.

---

## Slice 3 (PR3): Minimum-rating filter UI (~300 lines)

Start: the filter exists only in the ViewModel (`minRating: Int?`), no control is rendered. End: "Minimum rating" chips All/5+/8+ on the list screen, unrated hidden by 5+/8+, filter-empty message. Files: `main/domain/model/MinRatingFilter.kt` (new), `main/domain/usecase/GetBooksUseCase.kt`, `main/ui/list/{BookListScreen,BookListUiState,BookListViewModel,BookListRoute,BookListTags}.kt`, tests.

### 3.1 Domain filter (D3)

- [x] 3.1.1 RED: `MinRatingFilterTest`/`GetBooksUseCaseTest`: `ALL` → repository receives `null`; `FIVE_PLUS` → 5; `EIGHT_PLUS` → 8; default argument is `ALL`. Spec: BL Filter by Minimum Rating (Default is All, Filter narrows results, Eight plus).
- [x] 3.1.2 GREEN: `enum class MinRatingFilter(val minimum: Int?)`; `GetBooksUseCase(sort, minRating: MinRatingFilter = ALL, range)`. TRIANGULATE: AND with `LAST_MONTH` (BL Combine Date-Range and Minimum-Rating Filters: Both filters narrow results together, Combination yields zero results).

### 3.2 ViewModel and screen (D11, D12)

- [x] 3.2.1 RED: `BookListViewModelTest`: initial `minRating == ALL`; `onMinRatingSelected(EIGHT_PLUS)` re-queries; back to `ALL` shows unrated again (BL Back to All). `BookListScreenTest`: label "Minimum rating" and chips tagged `book_list_min_rating_all|five_plus|eight_plus` with texts "All", "5+", "8+"; "All" is selected by default and announces selected state; clicking "5+" calls back with `FIVE_PLUS`; with `minRating = EIGHT_PLUS` and no books the text "No books match this minimum rating. Choose All to see your whole library." (tag `book_list_filter_empty`) is shown and the empty-library text is not (BL Filter yields no matches); with `ALL` and no books the empty-library text stays (BL Empty library, PRESERVE). Count line (user decision, proposal Q2): with 5 books and `FIVE_PLUS` showing 3, the text "3 of 5 books rated 5+" (tag `book_list_count`) is shown with `liveRegion = Polite`; with `ALL` it shows "5 books" (BL Count line).
- [x] 3.2.2 GREEN: `BookListUiState.minRating: MinRatingFilter`, `onMinRatingSelected(MinRatingFilter)`, route wiring, chip row under the date-range row with a check icon when selected and band borders for 5+/8+. TRIANGULATE: date-range buttons and delete dialog behave as before (existing tests green).

### 3.3 E2e tag mirror

- [x] 3.3.1 RED then GREEN: `tags.test.ts` asserts `bookListTags.minRating("five_plus") === "book_list_min_rating_five_plus"`; add it to `tags.ts` (no new e2e flow); run `cd e2e && npm run test:unit` and `npm run typecheck`. Spec: E2E Test Tag Naming (List screen tagged).

### 3.4 Verify, commit and manual check

- [x] 3.4.1 Run `./gradlew :app:testDebugUnitTest`; `./gradlew spotlessCheck :app:lintDebug koverHtmlReportDebug`; detekt; `bash scripts/test-release-no-test-tags.sh`; `bash scripts/test-e2e-ci-config.sh`. Commits: (1) `feat(library): filter the list by minimum rating All, 5+ or 8+` + `Refs #9`; (2) `test(e2e): mirror the minimum-rating filter tags` + `Refs #9`.
- [x] 3.4.2 **[USER]** (Done: covered by the same manual test in dev, "todo correcto". Log L18.) Manual/exploratory test in dev: with books rated 3, 6, 9 and one unrated, "All" shows four, "5+" shows 6 and 9, "8+" shows 9; combine "8+" with "Last Month"; with no match, the filter-empty message appears; TalkBack announces chip selection.

---

## Traceability

| Spec | Requirement | Tasks |
|---|---|---|
| RS | Rating Band Badge | 1.2.1, 1.3.1, 2.6.1 |
| RS | Unrated Display | 1.3.1, 2.6.1 |
| RS | Rating Accessibility Text | 1.3.1, 2.6.1, 2.9.2 |
| RS | Stepped Slider Input | 1.4.1, 2.6.1, 2.9.2 |
| RS | Empty Rating and Clear | 1.4.1, 2.6.1, 2.7.2 |
| SR | (removed) | 2.6.2 |
| BE | Validate 1–10 Rating | 2.1.1, 2.2.1 |
| BE | Optional Rating | 2.2.1, 2.6.1 |
| BL | List Read Books | 2.6.1 |
| BL | Sort Book List | 2.3.1 |
| BL | Filter by Minimum Rating | 2.3.1, 3.1.1, 3.2.1 |
| BL | Combine Date-Range and Minimum-Rating Filters | 2.3.2, 3.1.2 |
| CBS | Stored Rating Field | 2.4.1 |
| CBS | Client-Side Filter and Sort | 2.3.1 |
| FSR | Data Validation and Size Limits | 2.5.1, 2.5.2 |
| SBL | Books Are Copies | 2.4.1, 2.9.2 |
| AT | Rating Band Colors | 1.1.1 |
| E2E | Test Tag Naming | 2.7.1, 3.3.1 |
| E2E | Happy-Path Flow | 2.7.2 |
