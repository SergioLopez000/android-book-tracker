package com.librosleidos.data.firebase

import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.Rating
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Specs shared-book-lists "Books Are Copies", cloud-book-sync "Storage Behind a Port"; design D12. */
class BookRepositoryForListTest {

    private val books = FakeBooksRemote()
    private val lists = FirestoreSharedListRepository(FakeListsRemote(), books, "me")

    private fun book(id: String, rating: Int?, finished: LocalDate) =
        Book(id, "Title $id", "Author", null, rating?.let(::Rating), "", finished)

    @Test
    fun `stores the books under the list collection`() = runTest {
        lists.bookRepositoryFor("l1").save(book("b1", 8, LocalDate.of(2024, 1, 1)))

        assertEquals(listOf("b1"), books.idsIn("lists/l1/books"))
        assertEquals(emptyList<String>(), books.idsIn("users/me/books"))
    }

    @Test
    fun `applies filter and sort like the personal repository`() = runTest {
        val repository = lists.bookRepositoryFor("l1")
        repository.save(book("a", 4, LocalDate.of(2024, 1, 1)))
        repository.save(book("b", 8, LocalDate.of(2024, 3, 1)))
        repository.save(book("c", 10, LocalDate.of(2024, 2, 1)))

        val result = repository.observeBooks(BookSort.DATE_FINISHED_DESC, 6, null).first()

        assertEquals(listOf("b", "c"), result.map { it.id })
    }

    @Test
    fun `an unrated book copied to a list stays unrated`() = runTest {
        val personal = FirestoreBookRepository(books, "users/me/books")
        val unrated = book("u1", null, LocalDate.of(2024, 1, 1))
        personal.save(unrated)

        lists.bookRepositoryFor("l1").save(personal.findById("u1")!!)

        val copy = lists.bookRepositoryFor("l1").findById("u1")
        assertEquals(unrated, copy)
        assertEquals(null, copy?.rating)
        assertEquals(false, books.storedFields("lists/l1/books", "u1")!!.containsKey("rating"))
    }

    @Test
    fun `lists do not see each other's books`() = runTest {
        lists.bookRepositoryFor("l1").save(book("a", 8, LocalDate.of(2024, 1, 1)))

        assertEquals(null, lists.bookRepositoryFor("l2").findById("a"))
    }
}
