# Exploration: review-box

Tracking issue: #13. Feature doc: `odd/tasks/review-box.md` (S1–S15, L1–L3; L3 = user form "issue-13-decisions v2", every recommended option). Goal: the review field of the book and movie forms becomes one shared multi-line "Review" field with a 5000-character limit and an always-visible "123 / 5000" counter; the save use cases reject a longer review; the user-facing word "Comment" becomes "Review"; guard tests pin that a review is shown as plain text and never reaches the logs.

Branch: `docs/13-review-box-plan` from `dev` `71ccc1fe`. Package root `app/src/main/java/com/librosleidos/` = `A/`; JVM tests `app/src/test/java/com/librosleidos/` = `T/`. Every L2 claim was re-checked in the code; corrections are in §9.

## 1. The review field today

- Book form: `A/ui/edit/BookEditScreen.kt:192-197`, inside `FinishedFields` (`:165-199`, shown only while "Read" is selected): `OutlinedTextField(value = state.review, onValueChange = onReviewChanged, modifier = Modifier.testTag(BookEditTags.REVIEW_FIELD), label = { Text("Comment") })`. No `fillMaxWidth` (`:195`), no `minLines`/`maxLines`, no limit, no counter, no error slot.
- Movie form: `A/ui/movieedit/MovieEditScreen.kt:191-196`, inside `WatchedFields` (`:163-198`): the same field with `Modifier.fillMaxWidth().testTag(MovieEditTags.REVIEW_FIELD)` (`:194`) and `label = { Text("Comment") }` (`:195`). No limit, no counter.
- The two fields are separate copies; there is no shared review composable in `A/ui/components/` (it holds `EntryDateField`, `RatingSlider`, `BookCoverImage`, ...). `EntryDateField` + `EntryDateFieldTags` (`A/ui/components/EntryDateField.kt`, `EntryDateFieldTags.kt`) is the precedent for one component shared by both forms with per-form tags.
- State: `BookEditUiState.review: String = ""` (`A/ui/edit/BookEditUiState.kt:32`), `MovieEditUiState.review` (`A/ui/movieedit/MovieEditUiState.kt:27`); `onReviewChanged(review)` stores the text as typed (`A/ui/edit/BookEditViewModel.kt:144-145`, `A/ui/movieedit/MovieEditViewModel.kt:141-142`); loaded from the entry (`BookEditViewModel.kt:107`, `MovieEditViewModel.kt:97`); sent as `review` in the request (`BookEditViewModel.kt:212`, `MovieEditViewModel.kt:233`, `""` for a wishlist save).
- Form fields with errors: `enum class BookEditField { TITLE, RATING, DATE_FINISHED, STATUS }` (`BookEditUiState.kt:64`), `enum class MovieEditField { TITLE, YEAR, RATING, DATE_WATCHED, STATUS }` (`MovieEditUiState.kt:49`). No `REVIEW` field. Error tags come from `BookEditTags.error(field)` / `MovieEditTags.error(field)` = `*_edit_error_<field lowercase>` (`A/ui/movieedit/MovieEditTags.kt:34`), so a `REVIEW` field gives `book_edit_error_review` / `movie_edit_error_review` for free.
- Tags: `BookEditTags.REVIEW_FIELD = "book_edit_review_field"` (`A/ui/edit/BookEditTags.kt:14`), `MovieEditTags.REVIEW_FIELD = "movie_edit_review_field"` (`MovieEditTags.kt:18`); mirrored in `e2e/src/pages/tags.ts:65,136` and pinned by `e2e/src/pages/tags.test.ts:156`.
- The same forms serve shared-list entries: `A/di/AppContainer.kt:155-158` (`saveBookUseCaseFor(listId, books)` = `SaveBookUseCase(books, clock, allowWishlist = listId == null)`) and `:164-167` (`saveMovieUseCaseFor`), so one field change covers personal and list forms.

## 2. Domain: no review limit

- `A/domain/usecase/SaveBookUseCase.kt:64-80` `rejectionOf`: title, status rules, rating, missing date, future date. Nothing checks `review`. `SaveBookRejection` (`:118-125`): `BLANK_TITLE, INVALID_RATING, FUTURE_DATE_FINISHED, MISSING_DATE_FINISHED, WISHLIST_HAS_FINISHED_FIELDS, WISHLIST_NOT_ALLOWED`.
- `A/domain/usecase/SaveMovieUseCase.kt:63-82`: title, year, status rules, rating, missing date, future date; `SaveMovieRejection` (`:125-133`). Nothing checks `review`.
- Shared status helpers: `A/domain/usecase/EntryStatusRules.kt:15-31` (`hasFinishedFields`, `normalizedReview`, `normalizedAddedAt`).
- Rejection → message mapping lives in the ViewModels: `bookEditFieldError` (`A/ui/edit/BookEditViewModel.kt:219-240`) and `movieEditFieldError` (`A/ui/movieedit/MovieEditViewModel.kt:242-265`), both exhaustive `when`s, so a new rejection must be mapped in the same slice that adds it.
- Use-case construction sites (all go through the use case, so one check covers them): personal movie `A/di/AppContainer.kt:75`, book form (personal and list) `:158`, list movie form `:167`.
- The list copy path does not go through a use case: `A/ui/lists/ListDetailViewModel.kt:112-118` `onCopyEntry` saves the personal entry found by id as is. The source entry was itself stored under the rules' limit (§3), so no new path for a longer review exists there.

## 3. Backend: Firestore rules already cap the review

- `firebase/firestore.rules:43` (`validFinishedBook`): `data.review is string && data.review.size() <= 5000`; `:96` (`validFinishedMovie`): the same. The wishlist shapes forbid `review` entirely (comments `:59`, `:101`; `hasOnly` of `validWishlistBook` from `:60` and `validWishlistMovie` from `:102`).
- Paths: personal books `:156-158`, personal movies `:161-163`, list books `:202-204`, list movies `:207-209`; the list paths reuse `validFinishedBook()` / `validFinishedMovie()`, so the limit is identical on all four.
- Rules tests: `firebase/tests/validation.test.js:32-36` (book: 5000 allowed, 5001 denied, non-string denied), `firebase/tests/movieValidation.test.js:54-56` (movie), `firebase/tests/listBooks.test.js:40-41` (list copy). Every case uses `"r".repeat(n)`: ASCII only, so one character = one UTF-16 unit = one code point = one UTF-8 byte. **No test shows what `string.size()` counts** for emoji or other non-BMP characters (S10).
- A denied write surfaces only as a failure callback: writes are fire-and-forget (`A/data/firebase/FirestoreEntryRepository.kt:43-47`), and the failure is logged by id (§6). So "rejects longer text" in S5 means the rules deny it with `permission-denied`; there is no HTTP 400 in this architecture, which is why S5 was reworded (no new UI).
- No Cloud Function reads or writes reviews: `functions/src` has no reference to `review` (checked with grep).

## 4. Counting units

- Kotlin `String.length` counts UTF-16 code units: "😀" has length 2. `String.codePointCount(0, length)` counts Unicode code points: "😀" = 1. Both are plain JVM (`java.lang.String`), so the domain can use them without Android.
- S10 ("Por caracteres reales, un emoji = 1 ... lo verifico contra el emulador para que coincida con las reglas") asks for one character per emoji and an emulator check. Code points give 1 for a single emoji such as "😀" but more than 1 for compound emoji: a flag (two regional indicators) = 2, an emoji with a skin-tone modifier = 2, a ZWJ family = up to 7. Counting grapheme clusters (what a person sees as one emoji) is not possible in the Firestore rules language, so the rules and the app can only agree on a unit the rules expose.
- What `string.size()` counts in the rules is not proven by any repository test (§3). It must be measured on the emulator before the app's counting is built (design D2).

## 5. Display of reviews

- Book Read row: `A/ui/list/BookListScreen.kt:288-290`: `if (book.review.isNotBlank()) { Text(text = book.review) }` inside `BookListItem` (`:275-296`).
- Movie Watched row: `A/ui/movies/MovieListScreen.kt:280-282`: the same `Text(text = movie.review)`.
- Both are plain `String` `Text`s: no `AnnotatedString`, no `LinkAnnotation`, no `Linkify`, no HTML or Markdown parser anywhere in `A/` (grep for `linkify`, `AnnotatedString`, `LinkAnnotation`, `autoLink`, `Html`, `markdown`, `ClickableText`: no match).
- The whole row is one click target that opens the edit form (`BookListScreen.kt:304-318`, `.clickable { onClicked(book.id) }`; `MovieRow` `MovieListScreen.kt:244`), so tapping a URL inside a review opens the app's own edit form, never a browser.
- Wishlist rows show no review (`WishlistBookItem`, `BookListScreen.kt:252-272`; `MovieListScreen.kt:214-218`).
- Shared-list detail rows show title, author/credit line and rating badge only (`A/ui/lists/ListDetailScreen.kt:43-49`, `A/ui/lists/MovieListDetail.kt:44-50`); a list copy's review is visible in its edit form (the same review field), matching `shared-book-lists` "Review visible" ("when another member opens it").

## 6. Logging and crash reporting

- Every log call in `A/`: `A/data/firebase/FirestoreBookRepository.kt:29` (`"Write of book $id was rejected"`, error), `A/data/firebase/FirestoreMovieRepository.kt:32` (movie), `A/data/firebase/FirestoreEntryRepository.kt:64` (generic entry), `A/data/firebase/FirestoreEntriesRemote.kt:37` (`"Listener on $collection ended"`, error). They log an id or a collection path plus the `Throwable`; none formats an entity (`Book`/`Movie` are data classes, `A/domain/model/Book.kt:24`, so `"$book"` would print the review).
- The write-failure path is driven by `FakeEntriesRemote.failPendingWrites(error)` (`T/data/firebase/FakeEntriesRemote.kt`), which invokes the repository's `onWriteFailed` callback; the default callback is the logging function above, so a Robolectric test can capture the real `Log.w` output.
- No crash-reporting or logging library: no Crashlytics or Timber in `app/build.gradle.kts`, `build.gradle.kts` or `gradle/libs.versions.toml`. No `ShadowLog` test exists yet in `T/`.
- `app/src/e2e` and `app/src/debug` contain no `Log` calls.

## 7. Where "Comment" / "comment" is user-facing

| Place | Text today |
|---|---|
| `A/ui/edit/BookEditScreen.kt:196` | label "Comment" |
| `A/ui/movieedit/MovieEditScreen.kt:195` | label "Comment" |
| `A/ui/edit/BookEditScreen.kt:112` | warning "Saving as want to read removes the date finished, the rating and the comment." |
| `A/ui/movieedit/MovieEditScreen.kt:112` | warning "Saving as want to watch removes the date watched, the rating and the comment." |
| `A/ui/edit/BookEditViewModel.kt:234` | error "Want to read items cannot have a date, rating or comment." |
| `A/ui/movieedit/MovieEditViewModel.kt:260` | error "Want to watch items cannot have a date, rating or comment." |

Tests asserting these strings: `T/ui/movieedit/MovieEditScreenTest.kt:79` (label), `T/ui/edit/BookEditScreenTest.kt:478` and `T/ui/movieedit/MovieEditScreenTest.kt:339` (warnings), `T/ui/edit/BookEditViewModelTest.kt:529` and `T/ui/movieedit/MovieEditViewModelTest.kt:573` (errors). Everything else containing "comment" in `A/` and `T/` is a KDoc comment or a test name (e.g. `EntryStatusRules.kt:13-21`, `BookEditUiState.kt:45`), not user-facing.

Specs using "comment" for the review: `openspec/specs/book-entry/spec.md` ("Add Book Manually" `:17,33`, "Edit Existing Book" `:42,45`, "Book Status" `:111-136`, "Mark a Book as Read" `:169-174`, "Move a Book Back to Want to Read" `:188-203`), `openspec/specs/movie-entry/spec.md` ("Add Movie Manually" `:11,15,37`, "Validate Movie Fields" `:41`, "Edit Existing Movie" `:92-95`, "Movie Entry Accessibility and Tags" `:115`, "Movie Status" `:207-215`, "Mark a Movie as Watched" `:236-241`, "Move a Movie Back to Want to Watch" `:250-260`), `openspec/specs/shared-book-lists/spec.md:320` ("Only Finished Entries in Lists"), `openspec/specs/e2e-testing/spec.md:299` ("Want-to-Read Flow").

e2e: the suite reaches the field by tag only (`e2e/src/pages/bookEdit.page.ts:21-22,129-130`, `movieEdit.page.ts:46-47,207-208`); no e2e file asserts the text "Comment" or the warning text (`bookEdit.page.ts:64-68` checks the warning by tag). The word appears only in e2e comments and names: `e2e/src/tests/wantToRead.e2e.ts:62`, `e2e/src/pages/bookList.page.ts:191-196` (`assertNoComment`), `e2e/src/data/books.ts:25`, `bookEdit.page.ts:63,114`, `movieEdit.page.ts:105`. `README.md:22,25` describe the feature in Spanish ("comentario").

## 8. Layout notes

- `OutlinedTextField` (Material3, Compose BOM `2026.12.00`, `gradle/libs.versions.toml:4`) supports `minLines`, `maxLines` (scrolls internally beyond it) and a `supportingText` slot below the field; no new dependency.
- The forms are vertically scrolling columns already used at 320x640 (e2e emulator); a 3-line field makes the finished-fields block taller, and the e2e Page Objects already `reveal` (scroll to) an element before using it (`bookEdit.page.ts:56,65`).

## 9. Corrections and additions to L2

1. **Exact lines.** The display `Text` is at `BookListScreen.kt:289` and `MovieListScreen.kt:281` (L2's `:288`/`:280` are the `isNotBlank` checks). Field locations, warning lines, error lines, rules lines and `MovieEditScreenTest.kt:79` are as L2 says.
2. **More tests assert the renamed strings** than L2 lists: also `BookEditScreenTest.kt:478`, `MovieEditScreenTest.kt:339`, `BookEditViewModelTest.kt:529`, `MovieEditViewModelTest.kt:573`.
3. **The specs to reword** (S13 "y las specs") were not listed by L2: §7 lists them, including `shared-book-lists` and `e2e-testing`.
4. **"No logging of entities"** holds, but four `Log.w` calls do exist and each logs a `Throwable` whose message comes from the Firebase SDK (§6). The guard test can pin the app's own log messages; it cannot prove what an SDK exception message contains (design D9).
5. **The rules tests do not settle the counting unit**: every length case is ASCII (§3), so "rules tests 5000 ok / 5001 denied" says nothing about emoji (S10).
6. **Compound emoji** are more than one code point (§4); S10's "un emoji = 1" holds exactly for single-code-point emoji only.
7. **Shared-list detail rows do not show reviews** (§5); the guard for S6 therefore targets the Read and Watched rows, which are the only list rows that display review text.
8. **The list copy path bypasses the save use case** (`ListDetailViewModel.kt:112-118`); it copies an already stored entry, so it needs no new check (§2).
