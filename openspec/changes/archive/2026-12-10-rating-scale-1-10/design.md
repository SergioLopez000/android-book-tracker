# Design: Rating Scale 1–10

## Technical Approach

`Rating` becomes a validated `Int` value class 1..10 and `Book.rating` becomes `Rating?`. The save use case accepts `Int?`, treats null as "unrated" and rejects values outside 1..10. The client-side query takes `minRating: Int?` (null = All), hides unrated books when a minimum is set, and sorts by rating with unrated last and ties by date finished. The Firestore adapter maps `Rating?` to an optional `Long` field; the rules accept an absent field or an int 1..10. In the UI, two stateless components replace `StarRating`: `RatingBadge` (display) and `RatingSlider` (input, Material3 `Slider` with an empty state), both colored by band tokens added to `ui/theme`. The list screen gains All/5+/8+ chips. The domain stays free of Android, Compose and Firebase.

## Architecture Decisions

| # | Topic | Choice | Rejected | Rationale |
|---|---|---|---|---|
| D1 | Domain type | `@JvmInline value class Rating(val value: Int)` with `require(value in MIN..MAX)`, `MIN = 1`, `MAX = 10`; `Book.rating: Rating?` | `Int?` on `Book`; keep `Float` | Keeps the existing "invalid rating cannot exist" invariant (Rating.kt:3-14) with an integer type, so fractions are unrepresentable (book-entry "Validate 1–10 Rating"). Nullable on `Book` expresses S8 without a sentinel |
| D2 | Save use case | `SaveBookRequest.rating: Int?`; `null` → `Book(rating = null)`; non-null → `Rating(v)`, `IllegalArgumentException` → `INVALID_RATING`. Remove `MISSING_RATING` from `SaveBookRejection`. `BookEditViewModel` drops the "Rating is required." branch and maps `INVALID_RATING` to "Rating must be a whole number from 1 to 10." | Keep `MISSING_RATING` unused | S8. A dead enum value would keep a dead UI branch. The invalid message is unreachable from the slider but stays as the use case's contract (copy in English, S7) |
| D3 | Filter and sort | New pure `enum class MinRatingFilter(val minimum: Int?) { ALL(null), FIVE_PLUS(5), EIGHT_PLUS(8) }` in `domain/model`. Port and `filterAndSort` take `minRating: Int?`: `null` keeps all; otherwise `rating != null && rating.value >= minRating`. `RATING_DESC` comparator: `compareBy<Book> { it.rating == null }.thenByDescending { it.rating?.value }.thenByDescending { it.dateFinished }`, then the existing `thenBy title, thenBy id`. Date sort unchanged | `Float` with 0 sentinel; filter in the ViewModel | Mirrors `DateRangeFilter` (enum consumed by `GetBooksUseCase`); one tested pure function serves Firestore, in-memory and fake repositories (BookQuery.kt:12-28). Explicit null-first key avoids relying on Kotlin's null ordering |
| D4 | DTO and mapper | `BookDto.rating: Long?`. `toDto`: `rating?.value?.toLong()`. `toFields`: put `rating` only when non-null (never `null`), otherwise the map has no `rating` key. `toBookDto`: absent or `null` → `null`; a `Long`/`Int` → that value; any other type (for example a `Double` 3.5 from a pre-change dev document or a string) → return `null` (skip document). `toDomain`: `rating?.let { Rating(it.toInt()) }`; out-of-range throws and `toBookOrNull` (FirestoreBookRepository.kt:44-49) keeps skipping the document | Coerce doubles; treat invalid as unrated; write `null` | Rules reject `null`, so omission is the only valid unrated write. `set` without merge (FirestoreBooksRemote.kt:42-45) already removes a cleared field. Skipping keeps today's "malformed document never breaks the listener" contract; leftover half-star dev docs vanish, accepted by S9 |
| D5 | Rules | In `validBook()`: drop `'rating'` from `hasAll` (keep it in `hasOnly`); replace the rating clause with `(!('rating' in data) \|\| (data.rating is int && data.rating >= 1 && data.rating <= 10))` | Accept `null`; accept floats with integral value | Smallest change to the security surface; `is int` rejects 7.5 and "7"; absence is the only unrated form, matching D4. Applies to `users/*/books` and `lists/*/books` (firestore.rules:77,114) |
| D6 | Rules tests | `helpers.js` `validBook()` uses `rating: 7`. `validation.test.js` rating block: accepts 1, 7, 10 and a book without `rating`; rejects 0, 11, 7.5, -1, "7", `null`; the "rejects a book without field" loop drops `rating`. `listBooks.test.js`: rejects 11 and 7.5, accepts no rating | — | One allow and one deny case per requirement (firestore-security-rules "Emulator Rules Tests") |
| D7 | `RatingSlider` | `@Composable fun RatingSlider(value: Int?, onValueChange: (Int?) -> Unit, modifier)`. Wraps `Slider(value = (value ?: 1).toFloat(), valueRange = 1f..10f, steps = 8, onValueChange = { onValueChange(it.roundToInt()) })`. Empty state: custom `thumb` slot draws nothing and `track` slot draws the neutral rail only when `value == null`; otherwise the track fills up to the value in the current band color (band segments 1–4, 5–7, 8–10) and the thumb takes the band line color. Semantics on the slider: `stateDescription = value?.let { "$it of 10" } ?: "Not rated"`. Above it, a row with the large readout (band badge style, `clearAndSetSemantics {}` so it is not announced twice) and either "Not rated" text (empty) or a 48dp `TextButton("Clear")` with `contentDescription = "Clear rating"` that calls `onValueChange(null)` and requests focus on the slider through a `FocusRequester`. Rounding guards against float drift; output is always 1..10 | Custom canvas slider; keep stars | Material3 `Slider` already gives drag, tap, keys, `SetProgress` semantics and 48dp height. Risk: a tap at stop 1 while empty may not call `onValueChange` because the internal value is already 1f; the RED test covers it, and the fallback is an `interactionSource` press observer that sets the tapped value when `value == null` |
| D8 | `RatingBadge` | `@Composable fun RatingBadge(rating: Int?, modifier, size = Small/Large)`. Pure `internal fun ratingBand(value: Int): RatingBand` (`LOW` 1..4, `MID` 5..7, `HIGH` 8..10) in `ui/components`. Shapes: LOW 1.5dp outline, 8dp corners, transparent fill; MID filled 8dp corners with 1.5dp border in the container color; HIGH solid pill (fully rounded); unrated 1.5dp dashed outline (`outline`) with "—". Text: number (16sp, 45sp in the large readout) plus "/10" (12sp/16sp). Semantics: `clearAndSetSemantics { contentDescription = "Rating $n of 10" or "Not rated" }`. Min width 56dp, height 32dp in rows | Band as a domain concept | The band is presentation only (S6: no names), so it stays in the UI layer; the enum name is never shown or announced |
| D9 | Theme tokens | Add to `ui/theme/Color.kt`: `BandLow = 0xFFFFB4AB`, `BandMidContainer = 0xFF3D70B2`, `OnBandMidContainer = 0xFFFFFFFF`, `BandMid = 0xFF9ECAFF`, `BandHigh = 0xFF8FD69A`, `OnBandHigh = 0xFF00391A`. Expose them as an immutable `RatingColors` data class through `staticCompositionLocalOf` provided by `RinconDeLecturaTheme` (Theme.kt:20; default = dark values), read by both components; unrated uses `MaterialTheme.colorScheme.outline` (#938F99) and `onSurfaceVariant` (#CAC4D0). Contrast from the artboard: BandLow 10.95:1 on #141218, 9.60:1 on #211F26; OnBandMidContainer on BandMidContainer 5.05:1, BandMidContainer fill 3.68:1 / 3.23:1, BandMid 10.93:1 / 9.58:1; BandHigh 10.85:1 / 9.51:1 with OnBandHigh 7.66:1; outline 5.87:1 / 5.14:1, "—" 10.91:1 | Reuse `error`/`primary`; literals inside components | M3 has no success or info role, and the red reuses the M3 error tone 80. A theme-level holder keeps the colors in one place, testable and swappable if a light theme arrives later (out of scope) |
| D10 | Test tags and e2e | Edit: `BookEditTags.RATING_SLIDER = "book_edit_rating_slider"`, `RATING_READOUT = "book_edit_rating_readout"`, `RATING_CLEAR_BUTTON = "book_edit_rating_clear_button"`; remove `RATING_PREFIX`. List: `BookListTags.ratingBadge(id) = "book_list_rating_badge_$id"`, `minRating(filter) = "book_list_min_rating_${filter.name.lowercase()}"` (`..._all`, `..._five_plus`, `..._eight_plus`), `FILTER_EMPTY = "book_list_filter_empty"`. Shared list: `ListsTags.bookRating(id) = "list_detail_book_rating_$id"` (next to `book(id) = "list_detail_book_$id"`, ListsTags.kt:55). E2e: `tags.ts` mirrors them and drops `ratingTagSuffix`; `bookEdit.page.ts` `setRating(n)` taps the single slider node at `x = left + inset + (width - 2*inset) * (n-1)/9` (inset = half the thumb width, read once from the node bounds in a spike) and asserts the readout text equals `n`; `clearRating()` taps the clear tag; `bookList.page.ts` `assertBookRating(title, n \| null)` matches "Rating n of 10" or "Not rated" on the badge. Fixtures: `rating: 7` then `rating: null` (cleared) | Keep per-value tags | One node per control has reliable bounds (the half-star problem in SP2 came from ten overlapping children). The readout check turns a mis-tap into a clear failure |
| D11 | List screen placement | Below the date-range row in `BookListScreen`: label "Minimum rating" and a `Row` of three `FilterChip`s ("All", "5+", "8+"), single-select, with a leading check icon when selected (selection not shown by color alone); 5+ and 8+ use their band line color for the border and band fill when selected. `BookListUiState.minRating: MinRatingFilter = ALL`; `onMinRatingSelected(MinRatingFilter)`. When `books` is empty and `minRating != ALL`, show the filter-empty message (book-library "Filter yields no matches") instead of the empty-library text | Dropdown; stepper | Matches design 02 and S3; chips give 48dp targets and announce selected state natively |
| D12 | Accessibility | Badge: one node, "Rating N of 10" / "Not rated", no band words (S6). Slider: `stateDescription` "N of 10" / "Not rated" (S2); readout hidden from semantics. Clear: label "Clear rating", 48dp, focus back to the slider. Chips: selected state from `FilterChip`. Colors are never the only signal (number always written, shape and fill per band) | — | rating-scale "Rating Accessibility Text", "Stepped Slider Input", "Empty Rating and Clear" |

## Data Flow

    BookEditScreen --RatingSlider(Int?)--> BookEditViewModel.onRatingChanged(Int?)
        --> SaveBookUseCase(SaveBookRequest(rating: Int?)) --> Book(rating: Rating?)
        --> BookRepository.save --> BookMapper.toDto (Long?) --> toFields (omit when null)
        --> Firestore users/{uid}/books/{id}  [rules: absent || int 1..10]

    Firestore snapshot --> toBookDto (Long | absent/null; other types skip) --> toDomain (Rating? ; out of range skips)
        --> filterAndSort(sort, minRating: Int?, fromEpochDay) --> BookListUiState --> RatingBadge(Int?)

## File Changes

| File | Action | Description |
|---|---|---|
| `main/domain/model/Rating.kt` | Modify | `Int` 1..10 |
| `main/domain/model/Book.kt` | Modify | `rating: Rating?` |
| `main/domain/model/MinRatingFilter.kt` | Create | All/5+/8+ |
| `main/domain/model/BookQuery.kt` | Modify | `minRating: Int?`, rating sort with unrated last, ties by date |
| `main/domain/port/BookRepository.kt` | Modify | `minRating: Int?` |
| `main/domain/usecase/{SaveBookUseCase,GetBooksUseCase}.kt` | Modify | `Int?` rating, no `MISSING_RATING`; `MinRatingFilter` |
| `main/data/firebase/{BookDto,BookMapper}.kt` | Modify | `Long?`, omit when null, strict read |
| `main/data/firebase/{FirestoreBookRepository,UidScopedBookRepository}.kt`, `app/src/e2e/.../InMemoryBookRepository.kt` | Modify | Port signature |
| `firebase/firestore.rules`, `firebase/tests/{helpers.js,validation.test.js,listBooks.test.js}` | Modify | D5, D6 |
| `main/ui/theme/{Color,Theme}.kt` | Modify | D9 tokens and `LocalRatingColors` |
| `main/ui/components/{RatingBadge,RatingSlider}.kt` | Create | D7, D8 |
| `main/ui/components/StarRating.kt`, `test/ui/components/StarRatingTest.kt` | Delete | Pure deletions, reported separately |
| `main/ui/edit/{BookEditScreen,BookEditUiState,BookEditViewModel,BookEditTags}.kt` | Modify | Slider, `Int?`, messages, tags |
| `main/ui/list/{BookListScreen,BookListUiState,BookListViewModel,BookListTags}.kt` | Modify | Badge, chips, filter-empty message |
| `main/ui/lists/{ListDetailScreen,ListDetailViewModel,ListsTags}.kt` | Modify | Badge, `minRating = null` |
| `e2e/src/{pages/tags.ts,pages/tags.test.ts,pages/bookEdit.page.ts,pages/bookList.page.ts,data/books.ts,tests/bookLifecycle.e2e.ts}`, `e2e/README.md` | Modify | D10 |
| `README.md` | Modify | Feature, model and component mentions (Spanish text stays Spanish) |

## Testing Strategy

| Layer | What | How |
|---|---|---|
| Unit (JVM) | `Rating`, `SaveBookUseCase`, `filterAndSort`, `GetBooksUseCase`, `MinRatingFilter`, mapper, `FirestoreBookRepository`, ViewModels, `ratingBand` | `./gradlew :app:testDebugUnitTest` |
| UI (Robolectric) | Badge text/shape-by-band/semantics, slider steps/empty/first tap/Clear/focus/stateDescription, edit save unrated, list chips and filter-empty message, list detail badge | Compose UI test; `SemanticsActions.SetProgress` for exact values |
| Rules | D6 cases on personal books and list copies | rules command from `openspec/config.yaml` |
| Adapter IT (local) | `FirestoreEmulatorIT` round trip of rated and unrated books | `EMULATOR_JAVA_HOME=<jdk21> bash scripts/run-firestore-adapter-it.sh` |
| E2e (non-gating) | Happy path with slider, Clear and badge | Appium suite in `e2e/` |

## Migration / Rollout

No data migration (S9). The rules and the app must reach dev together: merge PR2, then deploy the rules immediately ([USER] step with `firebase deploy --only firestore:rules,firestore:indexes`). Old APKs on dev devices will have their writes rejected; reinstall. Leftover half-star documents in the dev project are skipped by the reader and can be removed from the console.

## Open Questions

- Band legend: not included (user). Range labels under the slider: included, decorative. Filter count line: included in slice 3 (user). Sort control: out of scope (see `proposal.md` Open Question 3, and #16).
- D7 fallback (press observer) is needed only if the RED test shows the first tap at stop 1 does not fire `onValueChange`.
