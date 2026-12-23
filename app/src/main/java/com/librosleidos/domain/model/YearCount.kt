package com.librosleidos.domain.model

/** Number of entries logged in [year] (reading-stats design D1). */
data class YearCount(val year: Int, val count: Int)

/**
 * Counts [entries] by the year of [LoggedEntry.loggedOn] (date finished for
 * books, watched for movies). Only years with at least one entry appear, most
 * recent first. Spec: library-statistics "Per-Year Count".
 *
 * want-to-read design D4, D14: only finished entries with a date are counted
 * (defensive; its caller already passes finished entries).
 */
fun <T : LoggedEntry> countByYear(entries: List<T>): List<YearCount> =
    entries.filter { it.status == EntryStatus.FINISHED }
        .mapNotNull { it.loggedOn }
        .groupingBy { it.year }
        .eachCount()
        .map { (year, count) -> YearCount(year, count) }
        .sortedByDescending { it.year }
