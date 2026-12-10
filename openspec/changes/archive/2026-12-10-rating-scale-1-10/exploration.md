# Exploration: rating-scale-1-10

Tracking issue: #9. Feature doc: `odd/tasks/rating-scale.md` (S1–S9, L1–L8). Goal: replace the half-star `StarRating` (0.5..5, required) with an optional integer rating 1–10, shown as a band badge, set with a stepped slider, filtered by a minimum-rating control. Chosen design: `design/rating-scale/02-insignia-por-tramo.html`.

Package root: `app/src/main/java/com/librosleidos/` (`main/`), tests `app/src/test/java/com/librosleidos/` (`test/`).

## 1. Domain

- `main/domain/model/Rating.kt:15-30`: `@JvmInline value class Rating(val value: Float)`, `require(value in 0.5f..5.0f)` and `(value * 2) % 1f == 0f` at construction. `RatingTest.kt` (55 lines).
- `main/domain/model/Book.kt:18`: `val rating: Rating` (required, non-null).
- `main/domain/usecase/SaveBookUseCase.kt:33-39`: `request.rating ?: MISSING_RATING`, then `Rating(ratingValue)` with `IllegalArgumentException` mapped to `INVALID_RATING`. `SaveBookRequest.rating: Float?` (:68). `SaveBookRejection` = `BLANK_TITLE, MISSING_RATING, INVALID_RATING, FUTURE_DATE_FINISHED` (:78-83).
- `main/domain/model/BookQuery.kt:12-28`: `filterAndSort(books, sort, minRating: Float, fromEpochDay)`; filter `book.rating.value >= minRating`; `RATING_DESC` = `compareByDescending { it.rating.value }`; ties by title then id (:27). `BookSort.kt:6-9` has only `DATE_FINISHED_DESC` and `RATING_DESC` (no ascending orders, although the `book-library` spec says "ascending or descending").
- `main/domain/usecase/GetBooksUseCase.kt:27-38` and port `main/domain/port/BookRepository.kt:17`: `observeBooks(sort, minRating: Float, fromEpochDay)`. Implementations forward it: `FirestoreBookRepository.kt:26-30`, `UidScopedBookRepository.kt:25-33`, `app/src/e2e/.../InMemoryBookRepository.kt:20-25`, `test/.../domain/usecase/FakeBookRepository.kt`.

## 2. Data (Firestore)

- `main/data/firebase/BookDto.kt:13`: `val rating: Double` (comment: Firestore numbers read back as long or double).
- `main/data/firebase/BookMapper.kt`: write `rating.value.toDouble()` (:22), read `Rating(rating.toFloat())` (:32), `toFields` always writes `rating` (:46), `toBookDto` returns `null` when `rating` is missing or not a `Number` (:61).
- `main/data/firebase/FirestoreBookRepository.kt:44-49`: `toBookOrNull` catches `IllegalArgumentException`, so a stored rating outside the domain range skips the document ("a tampered document skips the book").
- `main/data/firebase/FirestoreBooksRemote.kt:42-45`: `document(id).set(dto.toFields(...))` without `SetOptions.merge()`, so a save replaces the whole document: omitting `rating` removes a previous value.
- Personal books live in `users/{uid}/books`, list copies in `lists/{listId}/books`; both go through the same mapper (`BookRepositoryForListTest.kt`).

## 3. Firestore rules and rules tests

- `firebase/firestore.rules:16-33` `validBook()`: `hasOnly([... 'rating' ...])` (:18-20) and `hasAll([... 'rating' ...])` (:21-23); `(data.rating is int || data.rating is float) && data.rating >= 0.5 && data.rating <= 5 && data.rating * 2 == int(data.rating * 2)` (:28-30). Used by personal books (:77) and list copies (:114).
- `firebase/tests/helpers.js:33`: `validBook()` fixture has `rating: 4.5`; reused by `users`, `cascade`, `deletion`, `listBooks` tests.
- `firebase/tests/validation.test.js:45-53`: accepts 0.5, 3.5, 5; rejects 0, 0.7, 4.3, 5.5, 6, -1 and `"4"`. `:63-65` rejects a book missing any field, including `rating`.
- `firebase/tests/listBooks.test.js:44-45`: list copy rejects ratings 4.3 and 6.
- Rules are deployed by hand (`README.md:158`: `firebase deploy --only firestore:rules,firestore:indexes`). `rules-tests` gates `ci-gate`.

## 4. UI

- `main/ui/components/StarRating.kt:48-78`: display mode (content description `"Rating %.1f out of 5"`) and input mode (ten half-width tap targets tagged `<prefix>_<n_n>`, `"Set rating N"`). `StarRatingTest.kt` (167 lines).
- Usages: list row `main/ui/list/BookListScreen.kt:161`, shared list detail `main/ui/lists/ListDetailScreen.kt:102`, edit `main/ui/edit/BookEditScreen.kt:88-93` (tag prefix `BookEditTags.RATING_PREFIX = "book_edit_rating"`, `BookEditTags.kt:15`, plus the rating error text).
- Edit state: `BookEditUiState.rating: Float? = null` (:21), so a new book already starts without a rating; `BookEditViewModel.kt:78` loads `book.rating.value`, `:95` `onRatingChanged(Float?)`, `:165-172` messages `"Rating is required."` and `"Rating must be a half-star value between 0.5 and 5.0."`.
- Min-rating filter: `BookListUiState.minRating: Float = 0f` (:18), `BookListViewModel.onMinRatingSelected(Float)` (:75-77) and `BookListRoute.kt:30` wire it, and `BookListScreen` takes `onMinRatingSelected` (:45) but renders no control for it. Only date-range buttons exist (:60-80, tags `book_list_filter_<range>`, `BookListTags.kt:20`). `BookListViewModelTest.kt:97-99` covers `onMinRatingSelected(3.5f)`.
- No sort control is rendered either: `onSortSelected` (:44) has no UI, so the list is always `DATE_FINISHED_DESC` for the user.
- An empty result (`isEmpty = books.isEmpty()`, `BookListViewModel.kt:59`) always shows `"No books yet. Add one to get started."` (`BookListScreen.kt:90-95`), even when a filter caused it.
- `ListDetailViewModel.kt:46,49` call `observeBooks(DATE_FINISHED_DESC, 0f, null)`.
- Theme: `main/ui/theme/Color.kt:12-24` defines only `Purple80/PurpleGrey80/Pink80` (plus unused `*40`) and `DarkColorScheme(primary, secondary, tertiary)`; dark-only (`Theme.kt:22`). No success/info roles exist.

## 5. Tests touching the rating (Robolectric/JVM)

`StarRatingTest` (38 rating refs), `BookQueryTest` (26), `BookEditScreenTest` (18; tags `book_edit_rating_4_5/0_5/5_0` at :194-196), `SaveBookUseCaseTest` (14), `BookEditViewModelTest` (13), `BookListScreenTest` (12), `GetBooksUseCaseTest` (12), `RatingTest` (12), `BookListViewModelTest` (10), `FirestoreBookRepositoryTest` (10), `BookMapperTest` (8), plus fixtures with `Rating(4.5f)` in about ten more files (for example `E2eRootDebugTest.kt:92`, `FirestoreEmulatorIT.kt:133`).

## 6. E2e (Appium)

- `e2e/src/pages/bookEdit.page.ts:6-7,40-61`: `setRating` computes a coordinate tap over ten 16 dp half-star targets from `book_edit_rating_<n_n>`, because uiautomator reports half-star bounds out of line with touches (SP2); `fillAndSave` always sets a rating (:73).
- `e2e/src/pages/bookList.page.ts:88-96`: `assertBookRating` looks for content description `"Rating <x.x> out of 5"` inside the item.
- `e2e/src/pages/tags.ts:7-10,38` (`ratingTagSuffix`, `bookEditTags.rating`) and `tags.test.ts:24-30` pin the half-star tags.
- `e2e/src/data/books.ts:5,12,19`: fixtures rated 3.5 and 4.5. `e2e/src/tests/bookLifecycle.e2e.ts:27,32` assert them.
- `e2e/README.md:33` documents the half-star coordinate tap.

## 7. Docs

- `README.md:17` (feature bullet: half-star `StarRating` 0.5 to 5.0), `:32` (`Rating` model), `:39` (`StarRating` component), `:49` (`Rating` validated 0.5-5.0, 0.5 steps). README is in Spanish.

## 8. Observations that shape the plan

- Changing `Rating` to `Int` breaks every `book.rating.value` Float usage in the UI at once (list, detail, edit), so the domain contract change and the screen wiring must land in the same slice for the build to stay green; the new components can land earlier, unwired.
- The rules and the app must change together: old rules reject 7 (> 5) and new rules reject 3.5; no real data exists (S9), so no migration or dual-format window is needed.
- Writing `rating: null` would fail a rule of the shape `!('rating' in data) || (data.rating is int && ...)`; the mapper must omit the key for an unrated book. Full-document `set` already removes a cleared rating.
- Firestore Android reads integers as `Long`; the JS SDK writes `7` as an integer and `7.5` as a double, so rules tests can exercise `is int` directly.
- Open in the design but not in S1–S9/L7: the list legend, the filter count line ("3 of 5 books rated 5+"), and the merged TalkBack row text. See the open questions in `proposal.md`.
