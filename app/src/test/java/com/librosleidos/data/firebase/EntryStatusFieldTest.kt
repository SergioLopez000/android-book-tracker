package com.librosleidos.data.firebase

import com.librosleidos.domain.model.EntryStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * want-to-read design D7, D8; specs cloud-book-sync "Stored Entry Status" and
 * "Reading the Entry Status" (S11, S12): the stored `status` field. Pure JVM.
 */
class EntryStatusFieldTest {

    @Test
    fun `a finished entry is written without status and a wishlist entry as wishlist`() {
        assertEquals("status", EntryStatusField.KEY)
        assertNull(EntryStatusField.encode(EntryStatus.FINISHED))
        assertEquals("wishlist", EntryStatusField.encode(EntryStatus.WISHLIST))
    }

    @Test
    fun `an absent, null or finished status reads as finished and wishlist as wishlist`() {
        assertEquals(EntryStatus.FINISHED, EntryStatusField.decode(null))
        assertEquals(EntryStatus.FINISHED, EntryStatusField.decode("finished"))
        assertEquals(EntryStatus.WISHLIST, EntryStatusField.decode("wishlist"))
    }

    @Test
    fun `an unknown or wrongly typed status is not a status`() {
        listOf<Any>("reading", "WISHLIST", "", 1, 1L, true).forEach { stored ->
            assertNull("status $stored", EntryStatusField.decode(stored))
        }
    }
}
