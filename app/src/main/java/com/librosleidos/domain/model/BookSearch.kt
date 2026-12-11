package com.librosleidos.domain.model

import java.text.Normalizer
import java.util.Locale

/**
 * Every combining mark except a tilde (U+0303) right after "n"/"N" (design D2):
 * the user keeps "ñ" distinct from "n" ("No, la ñ es distinta").
 */
private val DROPPED_MARKS = Regex("[\\p{M}&&[^\\u0303]]|(?<![nN])\\u0303")

/**
 * Folds [text] for search (design D2): NFD, drop every combining mark but the
 * tilde on "n"/"N", recompose to NFC (so "n" + U+0303 becomes one "ñ") and
 * lowercase with [Locale.ROOT]. "García" -> "garcia", "AÑOS" -> "años".
 */
fun foldForSearch(text: String): String {
    val decomposed = Normalizer.normalize(text, Normalizer.Form.NFD)
    val stripped = decomposed.replace(DROPPED_MARKS, "")
    return Normalizer.normalize(stripped, Normalizer.Form.NFC).lowercase(Locale.ROOT)
}

/**
 * True when any of the [LoggedEntry.searchFields] (title and author for a
 * book) contains [query] as a substring, ignoring case and accents (design
 * D1). The review is never read. [query] is used as given: [searchEntries]
 * trims it.
 */
fun LoggedEntry.matchesSearch(query: String): Boolean {
    val folded = foldForSearch(query)
    return searchFields.any { foldForSearch(it).contains(folded) }
}

/**
 * The entries whose search fields contain the trimmed [query], in their
 * incoming order (movies-section design D1). A blank query returns [entries]
 * unchanged.
 */
fun <T : LoggedEntry> searchEntries(entries: List<T>, query: String): List<T> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return entries
    return entries.filter { it.matchesSearch(trimmed) }
}

/**
 * The books whose title or author contains the trimmed [query], in their
 * incoming order (design D1). A blank query returns [books] unchanged.
 */
fun searchBooks(books: List<Book>, query: String): List<Book> = searchEntries(books, query)
