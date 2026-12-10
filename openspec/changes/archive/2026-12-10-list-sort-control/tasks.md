# Tasks: list-sort-control

Strict TDD (RED -> GREEN -> TRIANGULATE). Issue #181. Tests: `app/src/test/java/com/librosleidos/ui/list/` and `e2e/src/pages/tags.test.ts`.

- [x] 1.1 RED: `BookListScreenTest` sort tests fail (no "Sort by" node, no `book_list_sort_*` tags): `sortChips_offerExactlyDateAndRating_withDateSelectedByDefault`, `sortChips_selectedStateFollowsTheState`, `clickingRating_callsBackWithRatingDesc`, `clickingDate_withRatingSelected_callsBackWithDateFinishedDesc`, `ratingSort_keepsTheMinRatingChipsAndTheCountLineUnchanged`, `choosingRating_reordersTheRows_highestFirstUnratedLast_andDateRestoresIt`.
- [x] 1.2 GREEN: `BookListTags.sort(BookSort)` (`sortTagBuilder_producesExpectedNames`) and the `SortChips` row in `BookListScreen`, wired to `onSortSelected`.
- [x] 1.3 TRIANGULATE: `BookListViewModelTest` `rating sort orders highest first, unrated last, ties most recent first, date restores` and `rating sort combines with FIVE_PLUS and last month and keeps the total count`.
- [x] 1.4 Stale detekt baseline entry `UnusedParameter:BookListScreen.kt$onSortSelected` removed.
- [x] 1.5 E2e tag mirror: `bookListTags.sort` in `e2e/src/pages/tags.ts`; test "each sort option mirrors the Kotlin tag".
- [x] 1.6 Delta merged into `openspec/specs/book-library/spec.md` ("Sort Book List" replaced in place).
