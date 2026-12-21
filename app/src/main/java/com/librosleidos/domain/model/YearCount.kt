package com.librosleidos.domain.model

/** Number of entries logged in [year] (reading-stats design D1). */
data class YearCount(val year: Int, val count: Int)

/**
 * Counts [entries] by the year of [LoggedEntry.loggedOn] (date finished for
 * books, watched for movies). Only years with at least one entry appear, most
 * recent first. Spec: library-statistics "Per-Year Count".
 */
fun <T : LoggedEntry> countByYear(entries: List<T>): List<YearCount> =
    entries.mapNotNull { it.loggedOn }
        .groupingBy { it.year }
        .eachCount()
        .map { (year, count) -> YearCount(year, count) }
        .sortedByDescending { it.year }
