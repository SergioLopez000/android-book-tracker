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

    private fun book(id: String, rating: Float, finished: LocalDate) =
        Book(id, "Title $id", "Author", null, Rating(rating), "", finished)

    @Test
    fun `stores the books under the list collection`() = runTest {
        lists.bookRepositoryFor("l1").save(book("b1", 4.0f, LocalDate.of(2024, 1, 1)))

        assertEquals(listOf("b1"), books.idsIn("lists/l1/books"))
        assertEquals(emptyList<String>(), books.idsIn("users/me/books"))
    }

    @Test
    fun `applies filter and sort like the personal repository`() = runTest {
        val repository = lists.bookRepositoryFor("l1")
        repository.save(book("a", 2.0f, LocalDate.of(2024, 1, 1)))
        repository.save(book("b", 4.0f, LocalDate.of(2024, 3, 1)))
        repository.save(book("c", 5.0f, LocalDate.of(2024, 2, 1)))

        val result = repository.observeBooks(BookSort.DATE_FINISHED_DESC, 3.0f, null).first()

        assertEquals(listOf("b", "c"), result.map { it.id })
    }

    @Test
    fun `lists do not see each other's books`() = runTest {
        lists.bookRepositoryFor("l1").save(book("a", 4.0f, LocalDate.of(2024, 1, 1)))

        assertEquals(null, lists.bookRepositoryFor("l2").findById("a"))
    }
}
