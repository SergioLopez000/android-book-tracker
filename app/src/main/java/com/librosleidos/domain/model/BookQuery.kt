package com.librosleidos.domain.model

/**
 * Pure client-side filter and sort over a list of books (design D3, spec:
 * "Client-Side Filter and Sort"). Keeps books rated at least [minRating]
 * (`null` keeps every book; any minimum hides unrated books) and finished on
 * or after [fromEpochDay] (`null` means no date bound), then orders them by
 * [sort] descending. The rating sort puts unrated books last and breaks
 * rating ties (including two unrated books) by date finished, newest first.
 *
 * Remaining ties are broken by title ascending, then id ascending, so equal
 * books keep a stable order across devices and reloads.
 */
fun filterAndSort(
    books: List<Book>,
    sort: BookSort,
    minRating: Int?,
    fromEpochDay: Long?
): List<Book> {
    val primary: Comparator<Book> = when (sort) {
        BookSort.DATE_FINISHED_DESC -> compareByDescending { it.dateFinished }

        BookSort.RATING_DESC ->
            compareBy<Book> { it.rating == null }
                .thenByDescending { it.rating?.value }
                .thenByDescending { it.dateFinished }
    }
    return books
        .filter { book ->
            (minRating == null || (book.rating != null && book.rating.value >= minRating)) &&
                (fromEpochDay == null || book.dateFinished.toEpochDay() >= fromEpochDay)
        }
        .sortedWith(primary.thenBy { it.title }.thenBy { it.id })
}
