package com.librosleidos.data.local

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [BookDao] stores rows keyed by a client-generated String id (Room v2).
 * Sorting and filtering moved to the pure `filterAndSort` (design D3), so
 * the DAO only reads everything, finds by id, upserts and deletes. Uses a
 * real in-memory Room database under Robolectric (design: Testing Strategy).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BookDaoTest {

    private lateinit var database: BooksDatabase
    private lateinit var dao: BookDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            BooksDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = database.bookDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `observeAll emits every stored book`() = runTest {
        dao.upsert(bookEntity(id = "a", title = "First"))
        dao.upsert(bookEntity(id = "b", title = "Second"))

        val result = dao.observeAll().first()

        assertEquals(setOf("First", "Second"), result.map { it.title }.toSet())
        assertEquals(2, result.size)
    }

    @Test
    fun `upsert with an existing id replaces the row instead of adding one`() = runTest {
        dao.upsert(bookEntity(id = "a", title = "Original"))
        dao.upsert(bookEntity(id = "a", title = "Updated"))

        val result = dao.observeAll().first()

        assertEquals(listOf("Updated"), result.map { it.title })
    }

    @Test
    fun `upsert stores a string id and findById returns it`() = runTest {
        dao.upsert(bookEntity(id = "7f3c-uuid_01", title = "Fresh"))

        val found = dao.findById("7f3c-uuid_01")

        assertEquals("Fresh", found?.title)
    }

    @Test
    fun `findById returns null for an unknown id`() = runTest {
        dao.upsert(bookEntity(id = "a", title = "Present"))

        assertNull(dao.findById("missing"))
    }

    @Test
    fun `deleteById removes only the matching book`() = runTest {
        dao.upsert(bookEntity(id = "keep", title = "Keep"))
        dao.upsert(bookEntity(id = "drop", title = "Drop"))

        dao.deleteById("drop")

        assertNull(dao.findById("drop"))
        assertEquals("Keep", dao.findById("keep")?.title)
    }

    private fun bookEntity(id: String, title: String) = BookEntity(
        id = id,
        title = title,
        author = "Author",
        coverUrl = null,
        rating = 3.0f,
        review = "",
        dateFinishedEpochDay = 100
    )
}
