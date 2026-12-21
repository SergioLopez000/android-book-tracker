package com.librosleidos.domain.model

import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * movies-section task 1.1.1 (design D1, D3): the filter, sort and search are
 * shared by every [LoggedEntry], so books and movies follow one rule. Spec:
 * cloud-book-sync "Client-Side Filter and Sort" (shared rule), movie-library
 * "Sort Movies" (foundation).
 */
class LoggedEntryQueryTest {

    private fun entry(
        id: String,
        title: String = "Title",
        rating: Int? = 8,
        date: LocalDate = LocalDate.of(2024, 1, 1),
        searchFields: List<String> = listOf(title)
    ) = TestEntry(id, title, rating?.let(::Rating), date, searchFields)

    private fun ids(entries: List<TestEntry>) = entries.map { it.id }

    private fun wish(id: String, title: String, addedAt: Instant?) =
        TestEntry(id, title, null, null, status = EntryStatus.WISHLIST, addedAt = addedAt)

    private val monday = Instant.parse("2026-03-02T10:00:00Z")
    private val tuesday = Instant.parse("2026-03-03T10:00:00Z")
    private val wednesday = Instant.parse("2026-03-04T10:00:00Z")
    private val friday = Instant.parse("2026-03-06T10:00:00Z")

    /** want-to-read task 2b.1 (design D4): FINISHED is the default and drops wishlist entries. */
    @Test
    fun `the finished status is the default and drops wishlist entries`() {
        val entries = listOf(
            entry("old", title = "Alpha", date = LocalDate.of(2020, 1, 1)),
            wish("w", "Kindred", monday),
            entry("new", title = "Zorro", date = LocalDate.of(2025, 1, 1)),
            wish("pending", "Zami", null)
        )

        val byDefault = filterAndSort(entries, BookSort.DATE_FINISHED_DESC, null, null)
        val finished = filterAndSort(
            entries,
            BookSort.DATE_FINISHED_DESC,
            null,
            null,
            EntryStatus.FINISHED
        )

        assertEquals(listOf("new", "old"), ids(byDefault))
        assertEquals(listOf("new", "old"), ids(finished))
    }

    /** want-to-read task 2b.1 (design D6, S16): the wishlist is a queue, oldest added first. */
    @Test
    fun `the wishlist keeps only wishlist entries oldest added first`() {
        val entries = listOf(
            wish("wed", "Beloved", wednesday),
            entry("read", title = "Annihilation"),
            wish("mon", "Annihilation", monday),
            wish("tue", "kindred", tuesday)
        )

        val result = filterAndSort(
            entries,
            BookSort.DATE_FINISHED_DESC,
            null,
            null,
            EntryStatus.WISHLIST
        )

        assertEquals(listOf("mon", "tue", "wed"), ids(result))
    }

    @Test
    fun `wishlist entries added at the same instant are ordered by title ignoring case then id`() {
        val entries = listOf(
            wish("k", "Kindred", monday),
            wish("b", "beloved", monday),
            wish("a", "Annihilation", monday),
            wish("a2", "annihilation", monday),
            wish("a1", "annihilation", monday)
        )

        val result = filterAndSort(entries, BookSort.RATING_DESC, null, null, EntryStatus.WISHLIST)

        assertEquals(listOf("a", "a1", "a2", "b", "k"), ids(result))
    }

    @Test
    fun `wishlist entries without a date added go last by title ignoring case then id`() {
        val entries = listOf(
            wish("zami", "Zami", null),
            wish("kindred", "kindred", null),
            wish("beloved", "Beloved", monday),
            wish("anansi-2", "Anansi", null),
            wish("anansi-1", "Anansi", null)
        )

        val result = filterAndSort(
            entries,
            BookSort.DATE_FINISHED_DESC,
            null,
            null,
            EntryStatus.WISHLIST
        )

        assertEquals(listOf("beloved", "anansi-1", "anansi-2", "kindred", "zami"), ids(result))
    }

    @Test
    fun `a wishlist entry re-added later goes to the end of the queue`() {
        val entries = listOf(
            wish("annihilation", "Annihilation", friday),
            wish("beloved", "Beloved", monday),
            wish("kindred", "Kindred", wednesday)
        )

        val result = filterAndSort(
            entries,
            BookSort.DATE_FINISHED_DESC,
            null,
            null,
            EntryStatus.WISHLIST
        )

        assertEquals(listOf("beloved", "kindred", "annihilation"), ids(result))
    }

    @Test
    fun `the wishlist ignores the minimum rating, the date bound and the sort`() {
        val entries = listOf(
            wish("tue", "Beloved", tuesday),
            wish("mon", "Zami", monday),
            wish("pending", "Anansi", null)
        )
        val bound = LocalDate.of(2026, 3, 1).toEpochDay()

        val plain = filterAndSort(
            entries,
            BookSort.DATE_FINISHED_DESC,
            null,
            null,
            EntryStatus.WISHLIST
        )
        val filtered = filterAndSort(entries, BookSort.RATING_DESC, 8, bound, EntryStatus.WISHLIST)

        assertEquals(listOf("mon", "tue", "pending"), ids(plain))
        assertEquals(ids(plain), ids(filtered))
    }

    @Test
    fun `minimum rating 5 keeps 6 and 9 and drops lower and unrated entries`() {
        val entries = listOf(
            entry("three", rating = 3),
            entry("six", rating = 6),
            entry("unrated", rating = null),
            entry("nine", rating = 9)
        )

        val result = filterAndSort(entries, BookSort.RATING_DESC, 5, null)

        assertEquals(listOf("nine", "six"), ids(result))
    }

    @Test
    fun `fromEpochDay keeps entries logged on or after the bound`() {
        val bound = LocalDate.of(2024, 3, 1)
        val entries = listOf(
            entry("before", date = bound.minusDays(1)),
            entry("on", date = bound),
            entry("after", date = bound.plusDays(1))
        )

        val result = filterAndSort(entries, BookSort.DATE_FINISHED_DESC, null, bound.toEpochDay())

        assertEquals(listOf("after", "on"), ids(result))
    }

    @Test
    fun `date sort is newest first with title then id tie-breaks`() {
        val same = LocalDate.of(2024, 5, 5)
        val entries = listOf(
            entry("old", title = "Alpha", date = LocalDate.of(2020, 1, 1)),
            entry("c", title = "Dune", date = same),
            entry("b", title = "Dune", date = same),
            entry("a", title = "Zorro", date = same),
            entry("new", title = "Zorro", date = LocalDate.of(2025, 1, 1))
        )

        val result = filterAndSort(entries, BookSort.DATE_FINISHED_DESC, null, null)

        assertEquals(listOf("new", "b", "c", "a", "old"), ids(result))
    }

    @Test
    fun `rating sort puts unrated last and orders equal ratings by date newest first`() {
        val entries = listOf(
            entry("unrated-old", rating = null, date = LocalDate.of(2020, 1, 1)),
            entry("seven-old", rating = 7, date = LocalDate.of(2025, 1, 10)),
            entry("three", rating = 3),
            entry("unrated-new", rating = null, date = LocalDate.of(2024, 6, 1)),
            entry("seven-new", rating = 7, date = LocalDate.of(2025, 3, 2)),
            entry("nine", rating = 9)
        )

        val result = filterAndSort(entries, BookSort.RATING_DESC, null, null)

        assertEquals(
            listOf("nine", "seven-new", "seven-old", "three", "unrated-new", "unrated-old"),
            ids(result)
        )
    }

    @Test
    fun `search matches any search field ignoring case and accents`() {
        val entries = listOf(
            entry("by-title", title = "García", searchFields = listOf("García", "X")),
            entry("by-second", title = "Other", searchFields = listOf("Other", "Gabriel Garcia")),
            entry("none", title = "Nothing", searchFields = listOf("Nothing", "Nobody"))
        )

        assertEquals(listOf("by-title", "by-second"), ids(searchEntries(entries, "garcia")))
        assertEquals(listOf("by-title", "by-second"), ids(searchEntries(entries, "GARCÍA")))
    }

    @Test
    fun `search keeps n with tilde distinct from n`() {
        val entries = listOf(entry("cien", title = "Cien años de soledad"))

        assertEquals(emptyList<String>(), ids(searchEntries(entries, "anos")))
        assertEquals(listOf("cien"), ids(searchEntries(entries, "AÑOS")))
    }

    @Test
    fun `search only reads the search fields`() {
        val hidden = entry("hidden", title = "Secret", searchFields = listOf("Visible"))

        assertEquals(false, hidden.matchesSearch("secret"))
        assertEquals(true, hidden.matchesSearch("visib"))
    }

    @Test
    fun `a blank query keeps every entry in its order`() {
        val entries = listOf(entry("b"), entry("a"), entry("c"))

        assertEquals(listOf("b", "a", "c"), ids(searchEntries(entries, "   ")))
        assertEquals(listOf("b", "a", "c"), ids(searchEntries(entries, "")))
    }
}
