# Apply progress: rating-scale-1-10

Issue #9. Mode: Strict TDD. Sources: `odd/tasks/rating-scale.md` (Log L12–L18), the slice PR descriptions and `tasks.md` (36/36 ticked at close). Each slice PR was squash-merged into `dev`. Plan: PR #173, merged `e6dcb8b9`.

## Slice 1a (band tokens, band mapping, `RatingBadge`): tasks 1.1–1.3, PR #174, merged `2abaf60e`

Deviation: slice 1 came to ~1,310 authored lines against the 800 budget, so the user chose "Dos PRs encadenados" (L12). 1a (~730 lines) carries the tokens, the band mapping and the badge. 1b (~580 lines) carries the slider.

### TDD Cycle Evidence
| Task | Test file | Layer | RED | GREEN | TRIANGULATE / REFACTOR |
|------|-----------|-------|-----|-------|------------------------|
| 1.1.1 / 1.1.2 | `test/ui/theme/RatingColorsTest.kt` | Unit (Robolectric) | Dark band tokens and contrast cases written before `RatingColors` existed | `Color.kt` constants, `RatingColors` holder through `staticCompositionLocalOf`, provided in `RinconDeLecturaTheme` | `outsideTheme_fallsBackToTheDarkDefaults` |
| 1.2.1 / 1.2.2 | `test/ui/components/RatingBandTest.kt` | Unit | Band boundary cases (1, 4, 5, 7, 8, 10) | `internal enum class RatingBand`, `ratingBand(value)` | `outOfRange_throws` (0 and 11) |
| 1.3.1 / 1.3.2 | `test/ui/components/RatingBadgeTest.kt` | Unit (Robolectric Compose) | Low, mid, high, boundary, unrated, no-band-name and theme-color cases | `RatingBadge(rating: Int?, modifier, size)` with four shapes | Large size renders the same text, band and description; shape and color selection shared in one function |

### Work Unit Evidence
| Evidence | Value |
|---|---|
| Full suite | `./gradlew :app:testDebugUnitTest`: only the 2 known `FirebaseSpikeTest` failures (#160, local real `google-services.json`) |
| Gates | spotless, lint, kover and detekt run per task 1.5.1 |
| Notes | `RatingColors.kt` keeps `@Suppress("ComposeCompositionLocalUsage")` because D9 needs the CompositionLocal |

## Slice 1b (`RatingSlider`): task 1.4, PR #175, merged `cb6881db`

### TDD Cycle Evidence
| Task | Test file | Layer | RED | GREEN | TRIANGULATE / REFACTOR |
|------|-----------|-------|-----|-------|------------------------|
| 1.4.1 / 1.4.2 | `test/ui/components/RatingSliderTest.kt` | Unit (Robolectric Compose, stateful host) | Range labels, empty start, SetProgress 7, first tap from empty at stops 1, 3 and 10, fractional progress, bounds, drag, Clear with focus | `RatingSlider` wrapping `Slider(1f..10f, steps = 8)` with custom thumb and track for the empty state, `RatingBadge` readout, "Not rated"/"Clear" row, `FocusRequester` | `readoutFollowsTheBand_from4To8`; thumb hidden when `null` |

### Work Unit Evidence
| Evidence | Value |
|---|---|
| Full suite | Only the 2 known `FirebaseSpikeTest` failures (#160) |
| Follow-ups for slice 2 (writer) | The slider needs tag parameters for D10. The readout is hidden from accessibility, so the Appium readout check uses the slider `stateDescription`. Slider semantics bounds are wider than the touch area |

## Slice 2 (optional 1–10 rating end to end) [HIGH RISK]: tasks 2.1–2.8, PR #176, merged `ad42eb62`

Deviation: delivered as **one PR with 6 work-unit commits** by user decision ("Un PR con 6 commits", L14). It came to ~1,176 authored lines plus 335 deleted (`StarRating.kt`, `StarRatingTest.kt`), over the 800 budget. Splitting off e2e and docs would have left the Appium suite broken between merges, and commits 1–4 had to ship together. The commits were `feat(domain)!`, `feat(data)`, `feat(rules)!`, `feat(ui)`, `test(e2e)` and `docs`, all with `Refs #9` (task 2.9.0).

Deviation (writer restart, L13–L14): the first slice 2 writer stopped on an HTTP 429 rate limit mid-work. It left 37 tracked files modified (+229/-179), uncommitted and unverified. The checkpoint recorded 2.1 done, 2.2 pending and 2.3 in RED: 83 domain tests ran with the 2 expected RED failures, `equal ratings are ordered by date finished most recent first` and `two unrated books are ordered by date finished most recent first`. A relaunched writer inspected the diff and finished 2.1–2.8.

### TDD Cycle Evidence
| Task | Test file | Layer | RED | GREEN | TRIANGULATE / REFACTOR |
|------|-----------|-------|-----|-------|------------------------|
| 2.1 | `test/domain/model/RatingTest.kt` | Unit | Boundaries 1 and 10; 0, 11 and -1 rejected | `Rating(val value: Int)` 1..10, `Book.rating: Rating?` | Fixtures moved from `Rating(4.5f)` to integers |
| 2.2 | `test/domain/usecase/SaveBookUseCaseTest.kt` | Unit | Unrated save, 7, boundaries, 0 and 11 rejected with the repository unchanged, clear on edit | `SaveBookRequest.rating: Int?`, `MISSING_RATING` removed | PRESERVE: blank title and future date keep their order |
| 2.3 | `test/domain/model/BookQueryTest.kt`, `GetBooksUseCaseTest`, `BookListViewModelTest` | Unit | The 2 tie-break cases above failed (observed in the L13 checkpoint) | D3 comparator (unrated last, rating desc, then date desc) and `rating != null && rating.value >= minRating` | AND with the date range; date sort tie-break unchanged |
| 2.4 | `test/data/firebase/BookMapperTest.kt`, `FirestoreBookRepositoryTest`, `BookRepositoryForListTest` | Unit | Integer write, field omission, absent/null read, fractional/string skip, 0/11 skipped, clear removes the field, unrated list copy | `BookDto.rating: Long?`, mapper per D4 | `Int` stored value accepted; emulator IT fixtures moved to integer and unrated |
| 2.4 (verifier advisory) | `BookMapperTest` `a stored rating beyond the Int range is rejected instead of truncated` | Unit | RED: a `Long` beyond `Int` range was truncated by `toInt()` | The mapper rejects values outside `Int` before converting (Long-overflow fix, by the parent) | n/a |
| 2.5 | `firebase/tests/{helpers,validation.test,listBooks.test}.js` | Rules (emulator) | New allow cases (1..10, absent) failed against the old rules | `validBook()`: `rating` out of `hasAll`, kept in `hasOnly`, optional int 1..10 | Bound widened to 11 locally made the suite fail, then restored (not committed) |
| 2.6 | `BookEditScreenTest`, `BookEditViewModelTest`, `BookListScreenTest`, `ListsScreenTest` | Unit (Robolectric Compose) | Slider tags and empty state, unrated save, Clear, whole-number message, badge per row and in list detail | `RatingSlider` on the edit screen, `RatingBadge` on list and list-detail rows, tags | `StarRating.kt` and `StarRatingTest.kt` deleted by the parent (`git rm`); `grep StarRating app/src` empty |
| 2.7 | `e2e/src/pages/tags.test.ts`, `bookLifecycle.e2e.ts` | Unit (`node --test`) + Appium | Slider, readout, clear and badge tags; `ratingTagSuffix` gone | `tags.ts`, `setRating(n)`, `clearRating()`, `assertBookRating(title, n \| null)`, fixtures `rating: 7` / `null` | `npm run typecheck`; Appium run in CI |
| 2.8 | `README.md`, `e2e/README.md` | Docs | n/a (passive docs) | Optional 1–10 rating, `RatingBadge`/`RatingSlider` | `grep -n "StarRating\|0.5" README.md`: no rating hits |

### Work Unit Evidence
| Evidence | Value |
|---|---|
| Full suite | `./gradlew :app:testDebugUnitTest`: 452 tests, only the 2 known `FirebaseSpikeTest` failures (#160) |
| Rules | Emulator rules suite green |
| Independent verify | Pass: a 44-case rules probe, mutations caught, adapter ITs (`scripts/run-firestore-adapter-it.sh`) 10/10 |
| detekt baseline | The parent updated 2 baseline signatures (`Float` to `Int?`) and removed 5 stale `StarRating` entries |
| Deploy ([USER] 2.9.1) | Rules deployed with `--only firestore:rules` (L15). `firestore:indexes` failed on Spark (403 "billing disabled") because of the `metadataRateLimits.expiresAt` TTL override from #29 |

## Slice 3 (minimum-rating filter UI): tasks 3.1–3.3, PR #177, merged `cb1e6a5b`

### TDD Cycle Evidence
| Task | Test file | Layer | RED | GREEN | TRIANGULATE / REFACTOR |
|------|-----------|-------|-----|-------|------------------------|
| 3.1 | `test/domain/usecase/GetBooksUseCaseTest.kt` | Unit | `ALL` gives `null`, `FIVE_PLUS` gives 5, `EIGHT_PLUS` gives 8, default `ALL` | `enum class MinRatingFilter(val minimum: Int?)`, `GetBooksUseCase(sort, minRating = ALL, range)` | `EIGHT_PLUS and LAST_MONTH narrow the results together` |
| 3.2 | `BookListViewModelTest`, `BookListScreenTest` | Unit (Robolectric Compose) | Chips, labels and tags, selected state, callback, filter-empty message, PRESERVE empty library, count line as a polite live region | `BookListUiState.minRating`, `onMinRatingSelected`, chip row with a check icon and band borders, count line | Date-range and delete dialog tests still green |
| 3.2 (count line singular) | `BookListScreenTest` `countLine_withOneBook_usesTheSingular`, `countLine_withOneBookInRangeAndFivePlus_usesTheSingular` | Unit | RED: the screen read "1 books" | Singular noun when M is 1 (parent fix); the rule was added to the book-library delta spec | Suite 469 → 471 |
| 3.3 | `e2e/src/pages/tags.test.ts` | Unit (`node --test`) | `bookListTags.minRating("five_plus")` missing | Added to `tags.ts` | `npm run typecheck` |

### Work Unit Evidence
| Evidence | Value |
|---|---|
| Full suite | `./gradlew :app:testDebugUnitTest`: 471 tests, only the 2 known `FirebaseSpikeTest` failures (#160) |
| e2e unit | `cd e2e && npm run test:unit`: 23/23 |
| Commits | `feat(library): filter the list by minimum rating All, 5+ or 8+` and `test(e2e): mirror the minimum-rating filter tags`, both with `Refs #9` |

## Related change outside #9: PR #178, merged `97b99e56`

#178 removed the `metadataRateLimits.expiresAt` TTL override from `firebase/firestore.indexes.json` while #29 is paused. After it, `firebase deploy --only firestore:indexes` succeeds on Spark (L17). The override must come back when #29 resumes on Blaze.

## Manual check ([USER] 2.9.2, 3.4.2)

The user tested the dev APK at `97b99e56` manually: "todo correcto" (L18). The result is commented on #9, and #9 has `qa:approved`.

## Deviations from design

- None that change a spec. The count-line singular rule came up during apply and was written into the book-library delta before archive.
