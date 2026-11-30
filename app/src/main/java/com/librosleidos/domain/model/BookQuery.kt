package com.librosleidos.domain.model

/**
 * Pure client-side filter and sort over a list of books (design D3, spec:
 * "Client-Side Filter and Sort"). Keeps books rated at least [minRating]
 * and finished on or after [fromEpochDay] (`null` means no date bound),
 * then orders them by [sort] descending.
 *
 * Ties on the primary key are broken by title ascending, then id ascending,
 * so equal books keep a stable order across devices and reloads.
 */
fun filterAndSort(
    books: List<Book>,
    sort: BookSort,
    minRating: Float,
    fromEpochDay: Long?
): List<Book> {
    val primary: Comparator<Book> = when (sort) {
        BookSort.DATE_FINISHED_DESC -> compareByDescending { it.dateFinished }
        BookSort.RATING_DESC -> compareByDescending { it.rating.value }
    }
    return books
        .filter { book ->
            book.rating.value >= minRating &&
                (fromEpochDay == null || book.dateFinished.toEpochDay() >= fromEpochDay)
        }
        .sortedWith(primary.thenBy { it.title }.thenBy { it.id })
}
