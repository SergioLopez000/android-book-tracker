# Proposal: List Sort Control

Issue: #181. Context: #16 (sort the list ascending or descending) was closed by the user ("Cerrar #16 y agregar un control de orden"): descending orders only, plus a visible control.

## Intent

"As a reader, I want to choose how my list is sorted, by date finished or by rating, so that I can find my best books first." Both orders exist in the domain and query (`BookSort.DATE_FINISHED_DESC`, `BookSort.RATING_DESC`, the latter from #9) and `BookListViewModel.onSortSelected` is wired, but the list screen renders no control, so the rating sort is unreachable.

## Scope

### In Scope
- A compact "Sort by" chip row on the book list with "Date" (default) and "Rating", single-select, check icon on the selected chip, selection announced; neutral chip colors.
- Stable tags `book_list_sort_date_finished_desc` and `book_list_sort_rating_desc`, mirrored in `e2e/src/pages/tags.ts`.
- Combines with the date-range and minimum-rating filters; the count line is unchanged.

### Out of Scope
- Ascending orders (decided in #16). No domain, query or storage change.

## Modified Capabilities
- `book-library`: "Sort Book List" gains the control and the "Choose the rating sort" scenario.
