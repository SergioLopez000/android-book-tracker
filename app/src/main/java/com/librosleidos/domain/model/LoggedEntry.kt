package com.librosleidos.domain.model

import java.time.Instant
import java.time.LocalDate

/**
 * An entry the user logs in one of the library sections (movies-section
 * design D1): a read book or a watched movie. The shared filter, sort and
 * search ([filterAndSort], [searchEntries]) read only these properties, so
 * every section follows the same rules.
 *
 * [loggedOn] is the entry's date (finished for books, watched for movies) and
 * [searchFields] are the texts the search matches (title and author for books,
 * title and director for movies).
 *
 * want-to-read design D2: [status] is finished or wishlist, and [loggedOn] is
 * `null` exactly when the entry is on the wishlist. [addedAt] is when a
 * wishlist entry was added, as set by the server; it is `null` on a finished
 * entry and on a wishlist entry the server has not stamped yet (design D6).
 */
interface LoggedEntry {
    val id: String
    val title: String
    val rating: Rating?
    val loggedOn: LocalDate?
    val searchFields: List<String>
    val status: EntryStatus
    val addedAt: Instant?
}
