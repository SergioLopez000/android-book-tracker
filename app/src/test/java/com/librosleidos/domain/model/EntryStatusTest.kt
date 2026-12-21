package com.librosleidos.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * want-to-read task 2a.1 (design D1). Spec: book-entry "Book Status",
 * movie-entry "Movie Status" (S3: exactly two statuses, shared by books and
 * movies).
 */
class EntryStatusTest {

    @Test
    fun `there are exactly two statuses, finished and wishlist`() {
        assertEquals(
            listOf(EntryStatus.FINISHED, EntryStatus.WISHLIST),
            EntryStatus.entries.toList()
        )
    }
}
