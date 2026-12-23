package com.librosleidos.domain.model

import java.time.Instant
import java.time.LocalDate
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * want-to-read slice 2b regression (design D3, D4, D6): moving the status
 * filter into [filterAndSort] keeps the finished results of the pre-status
 * rule exactly, and the wishlist queue depends only on its entries.
 */
class FilterAndSortContractTest {

    @Test
    fun `finished results match the pre-status rule on random lists`() {
        val random = Random(SEED)
        repeat(LISTS) { list ->
            val entries = List(random.nextInt(MAX_SIZE + 1)) { randomEntry(random) }
            for (sort in BookSort.entries) {
                for (min in listOf(null, 5, 10)) {
                    for (from in listOf(null, 7L, 30L)) {
                        assertEquals(
                            "list $list, $sort, min $min, from $from",
                            legacyFilterAndSort(
                                entries.filter { it.status == EntryStatus.FINISHED },
                                sort,
                                min,
                                from
                            ),
                            filterAndSort(entries, sort, min, from)
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `wishlist queue is independent of input order, sort and filters`() {
        val t1 = Instant.parse("2026-03-02T10:00:00Z")
        val entries = listOf(
            wish("n2", "aaa", null),
            wish("n1", "aaa", null),
            wish("nz", "ZZZ", null),
            wish("s2", "Beloved", t1.plusNanos(1)),
            wish("s1z", "zz", t1),
            wish("s1a2", "annihilation", t1),
            wish("s1a1", "Annihilation", t1)
        )
        val expected = listOf("s1a1", "s1a2", "s1z", "s2", "n1", "n2", "nz")
        val random = Random(SEED)
        for (sort in BookSort.entries) {
            for (min in listOf(null, 10)) {
                val shuffled = entries.shuffled(random)

                val result =
                    filterAndSort(shuffled, sort, min, Long.MAX_VALUE, EntryStatus.WISHLIST)

                assertEquals("$sort, min $min", expected, result.map { it.id })
            }
        }
    }

    private fun wish(id: String, title: String, addedAt: Instant?) =
        TestEntry(id, title, null, null, status = EntryStatus.WISHLIST, addedAt = addedAt)

    private fun randomEntry(random: Random): TestEntry {
        val id = IDS[random.nextInt(IDS.size)]
        val title = TITLES[random.nextInt(TITLES.size)]
        return if (random.nextInt(3) == 0) {
            val stamped = random.nextBoolean()
            wish(id, title, Instant.ofEpochSecond(random.nextLong(3)).takeIf { stamped })
        } else {
            val rating = if (random.nextInt(4) == 0) null else Rating(random.nextInt(1, 11))
            TestEntry(id, title, rating, LocalDate.ofEpochDay(random.nextLong(MAX_DAY + 1)))
        }
    }

    /** A copy of the rule of `BookQuery.kt` at dev ddfdc283, before the status parameter. */
    private fun <T : LoggedEntry> legacyFilterAndSort(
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
                val date = entry.loggedOn
                (minRating == null || (rating != null && rating.value >= minRating)) &&
                    (fromEpochDay == null || (date != null && date.toEpochDay() >= fromEpochDay))
            }
            .sortedWith(primary.thenBy { it.title }.thenBy { it.id })
    }

    private companion object {
        const val SEED = 42
        const val LISTS = 500
        const val MAX_SIZE = 12
        const val MAX_DAY = 40L
        val IDS = listOf("a", "b", "c", "d")
        val TITLES = listOf("dune", "Dune", "DUNE", "emma", "Emma", "Zami")
    }
}
