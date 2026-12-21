package com.librosleidos.domain.model

import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * reading-stats task 1.1.1. Spec: library-statistics "Per-Year Count"
 * (S1, S5): rows by year of [LoggedEntry.loggedOn], most recent first, only
 * years with at least one entry.
 */
class EntryStatsTest {

    private fun entry(id: String, date: String) = TestEntry(id, "t$id", null, LocalDate.parse(date))

    @Test
    fun `counts per year most recent first whatever the input order`() {
        val entries = listOf(
            entry("1", "2023-06-01"),
            entry("2", "2024-01-05"),
            entry("3", "2024-12-31")
        )

        assertEquals(listOf(YearCount(2024, 2), YearCount(2023, 1)), countByYear(entries))
    }

    @Test
    fun `years without entries are not filled in`() {
        val entries = listOf(entry("1", "2020-03-03"), entry("2", "2024-03-03"))

        assertEquals(listOf(2024, 2020), countByYear(entries).map { it.year })
    }

    @Test
    fun `no entries gives no rows`() {
        assertTrue(countByYear(emptyList<TestEntry>()).isEmpty())
    }

    @Test
    fun `one entry gives one row`() {
        assertEquals(listOf(YearCount(2024, 1)), countByYear(listOf(entry("1", "2024-05-05"))))
    }

    /** want-to-read task 2b.1 (design D4, S8): only finished entries are counted. */
    @Test
    fun `wishlist entries are not counted`() {
        val entries = listOf(
            entry("1", "2024-05-05"),
            TestEntry(
                "w1",
                "Kindred",
                null,
                null,
                status = EntryStatus.WISHLIST,
                addedAt = Instant.parse("2024-05-01T10:00:00Z")
            ),
            TestEntry(
                "w2",
                "Zami",
                null,
                LocalDate.parse("2024-06-06"),
                status = EntryStatus.WISHLIST
            )
        )

        assertEquals(listOf(YearCount(2024, 1)), countByYear(entries))
    }

    @Test
    fun `the year boundary splits entries`() {
        val entries = listOf(entry("1", "2024-12-31"), entry("2", "2025-01-01"))

        assertEquals(listOf(YearCount(2025, 1), YearCount(2024, 1)), countByYear(entries))
    }
}
