package com.librosleidos.data.firebase

import com.librosleidos.domain.model.ListKind
import com.librosleidos.domain.model.SharedList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Movies-section design D8, D9; spec shared-book-lists "List Kind": the stored `kind` field. Pure JVM. */
class ListKindFieldTest {

    @Test
    fun `every kind is written as the value the rules accept`() {
        assertEquals("books", ListKindField.encode(ListKind.BOOKS))
        assertEquals("movies", ListKindField.encode(ListKind.MOVIES))
        assertEquals("kind", ListKindField.KEY)
    }

    @Test
    fun `an absent kind is a book list and both stored kinds read back`() {
        assertEquals(ListKind.BOOKS, ListKindField.decode(null))
        assertEquals(ListKind.BOOKS, ListKindField.decode("books"))
        assertEquals(ListKind.MOVIES, ListKindField.decode("movies"))
    }

    @Test
    fun `an unknown or wrongly typed kind is not a kind`() {
        listOf("games", "Movies", "", 1L, true).forEach { stored ->
            assertNull("kind $stored", ListKindField.decode(stored))
        }
    }

    @Test
    fun `a stored list maps to a shared list only with a name and a known kind`() {
        assertEquals(SharedList("l1", "Club"), sharedListOrNull("l1", "Club", null))
        assertEquals(
            SharedList("l1", "Films", ListKind.MOVIES),
            sharedListOrNull("l1", "Films", "movies")
        )
        assertNull(sharedListOrNull("l1", null, "movies"))
        assertNull(sharedListOrNull("l1", "Games", "games"))
    }
}
