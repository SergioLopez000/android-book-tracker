package com.librosleidos.domain.model

import java.time.LocalDate

/**
 * Pure client-side filter and sort over a list of entries (design D3, spec:
 * "Client-Side Filter and Sort"). Keeps books rated at least [minRating]
 * (`null` keeps every book; any minimum hides unrated books) and finished on
 * or after [fromEpochDay] (`null` means no date bound), then orders them by
 * [sort] descending. The rating sort puts unrated books last and breaks
 * rating ties (including two unrated books) by date finished, newest first.
 *
 * Remaining ties are broken by title ascending, then id ascending, so equal
 * books keep a stable order across devices and reloads.
 *
 * movies-section design D1: generic over every [LoggedEntry], reading
 * [LoggedEntry.loggedOn] as the date (finished for books, watched for
 * movies), so books and movies share one rule.
 *
 * want-to-read design D4, D6: only entries of [status] are kept (finished by
 * default), so every repository and fake shares one status filter. The
 * wishlist ignores [sort], [minRating] and [fromEpochDay] and reads as a
 * queue: oldest [LoggedEntry.addedAt] first, entries not yet stamped last,
 * ties by title ignoring case, then id.
 */
fun <T : LoggedEntry> filterAndSort(
    entries: List<T>,
    sort: BookSort,
    minRating: Int?,
    fromEpochDay: Long?,
    status: EntryStatus = EntryStatus.FINISHED
): List<T> {
    val matching = entries.filter { it.status == status }
    return when (status) {
        EntryStatus.FINISHED -> filterAndSortFinished(matching, sort, minRating, fromEpochDay)
        EntryStatus.WISHLIST -> matching.sortedWith(wishlistOrder())
    }
}

private fun <T : LoggedEntry> filterAndSortFinished(
    entries: List<T>,
    sort: BookSort,
    minRating: Int?,
    fromEpochDay: Long?
): List<T> {
    val primary: Comparator<T> = when (sort) {
        BookSort.DATE_FINISHED_DESC -> compareByDescending { it.loggedOn }

        BookSort.RATING_DESC ->
            compareBy<T> { it.rating == null }
                .thenByDescending { it.rating?.value }
                .thenByDescending { it.loggedOn }
    }
    return entries
        .filter { entry ->
            val rating = entry.rating
            (minRating == null || (rating != null && rating.value >= minRating)) &&
                (fromEpochDay == null || entry.loggedOn.isOnOrAfter(fromEpochDay))
        }
        .sortedWith(primary.thenBy { it.title }.thenBy { it.id })
}

// Design D6: a null addedAt (not yet stamped by the server) counts as just added.
private fun <T : LoggedEntry> wishlistOrder(): Comparator<T> = compareBy<T> { it.addedAt == null }
    .thenBy { it.addedAt }
    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
    .thenBy { it.id }

private fun LocalDate?.isOnOrAfter(epochDay: Long): Boolean =
    this != null && toEpochDay() >= epochDay
