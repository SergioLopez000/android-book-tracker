package com.librosleidos.data.local

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.Rating
import java.time.LocalDate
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
 * Task 3.5: [BookRepositoryImpl] implements [com.librosleidos.domain.port.BookRepository]
 * against [BookDao]; `observeBooks` reflects sort/minRating changes. Uses a
 * real in-memory Room database under Robolectric — no DAO fakes, so the
 * mapper and query wiring are exercised end to end (design: Testing
 * Strategy).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BookRepositoryImplTest {

    private lateinit var database: BooksDatabase
    private lateinit var repository: BookRepositoryImpl

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            BooksDatabase::class.java
        ).allowMainThreadQueries().build()
        repository = BookRepositoryImpl(database.bookDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `save persists a book under its client-generated id`() = runTest {
        repository.save(book(id = "dune-1", title = "Dune"))

        val found = repository.findById("dune-1")

        assertEquals("Dune", found?.title)
        assertEquals("dune-1", found?.id)
    }

    @Test
    fun `save updates an existing book and keeps a single row`() = runTest {
        repository.save(book(id = "x", title = "Original"))

        repository.save(book(id = "x", title = "Updated"))

        assertEquals("Updated", repository.findById("x")?.title)
        val all = repository.observeBooks(BookSort.DATE_FINISHED_DESC, 0f, null).first()
        assertEquals(1, all.size)
    }

    @Test
    fun `findById returns null for a book that does not exist`() = runTest {
        val found = repository.findById("missing")

        assertNull(found)
    }

    @Test
    fun `delete removes the book from persistence`() = runTest {
        repository.save(book(id = "gone", title = "ToDelete"))

        repository.delete("gone")

        assertNull(repository.findById("gone"))
    }

    @Test
    fun `observeBooks breaks ties by title then id`() = runTest {
        repository.save(book(id = "b", title = "Same"))
        repository.save(book(id = "a", title = "Same"))
        repository.save(book(id = "c", title = "Alpha"))

        val result = repository.observeBooks(BookSort.DATE_FINISHED_DESC, 0f, null).first()

        assertEquals(listOf("c", "a", "b"), result.map { it.id })
    }

    @Test
    fun `observeBooks reflects a sort change from date to rating`() = runTest {
        repository.save(
            book(
                id = "low",
                title = "LowRatingRecent",
                rating = 2.0f,
                date = LocalDate.of(2024, 1, 1)
            )
        )
        repository.save(
            book(
                id = "high",
                title = "HighRatingOld",
                rating = 4.5f,
                date = LocalDate.of(2020, 1, 1)
            )
        )

        val byDate = repository.observeBooks(
            BookSort.DATE_FINISHED_DESC,
            minRating = 0f,
            fromEpochDay = null
        ).first()
        val byRating = repository.observeBooks(
            BookSort.RATING_DESC,
            minRating = 0f,
            fromEpochDay = null
        ).first()

        assertEquals(listOf("LowRatingRecent", "HighRatingOld"), byDate.map { it.title })
        assertEquals(listOf("HighRatingOld", "LowRatingRecent"), byRating.map { it.title })
    }

    @Test
    fun `observeBooks reflects a minRating filter change`() = runTest {
        repository.save(book(id = "below", title = "Below", rating = 2.0f))
        repository.save(book(id = "edge", title = "AtMinimum", rating = 3.5f))

        val unfiltered = repository.observeBooks(
            BookSort.RATING_DESC,
            minRating = 0f,
            fromEpochDay = null
        ).first()
        val filtered = repository.observeBooks(
            BookSort.RATING_DESC,
            minRating = 3.5f,
            fromEpochDay = null
        ).first()

        assertEquals(listOf("AtMinimum", "Below"), unfiltered.map { it.title })
        assertEquals(listOf("AtMinimum"), filtered.map { it.title })
    }

    private fun book(
        id: String,
        title: String,
        rating: Float = 4.0f,
        date: LocalDate = LocalDate.of(2023, 5, 1)
    ) = Book(
        id = id,
        title = title,
        author = "Author",
        coverUrl = null,
        rating = Rating(rating),
        review = "",
        dateFinished = date
    )
}
