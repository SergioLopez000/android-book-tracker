package com.librosleidos.data.firebase

import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.Rating
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Spec cloud-book-sync "Per-User Book Storage", design D1: [Book] <-> [BookDto]
 * <-> the field map written to `users/{uid}/books/{bookId}`. The field names are
 * the exact set the Firestore rules accept. Pure JVM.
 */
class BookMapperTest {

    private val dune = Book(
        id = "id-1",
        title = "Dune",
        author = "Frank Herbert",
        coverUrl = "https://example.com/dune.jpg",
        rating = Rating(4.5f),
        review = "Excellent",
        dateFinished = LocalDate.of(2024, 3, 15)
    )

    @Test
    fun `a book becomes a DTO and returns to the same book under its id`() {
        val dto = dune.toDto()

        assertEquals("Dune", dto.title)
        assertEquals(4.5, dto.rating, 0.0)
        assertEquals(LocalDate.of(2024, 3, 15).toEpochDay(), dto.dateFinishedEpochDay)
        assertEquals(dune, dto.toDomain("id-1"))
    }

    @Test
    fun `a null cover URL survives the round trip`() {
        val noCover = dune.copy(coverUrl = null)

        assertNull(noCover.toDto().coverUrl)
        assertEquals(noCover, noCover.toDto().toDomain("id-1"))
    }

    @Test
    fun `fields hold exactly the rule fields and the given updatedAt marker`() {
        val marker = Any()

        val fields = dune.toDto().toFields(updatedAt = marker)

        assertEquals(
            setOf(
                "title",
                "author",
                "coverUrl",
                "rating",
                "review",
                "dateFinishedEpochDay",
                "updatedAt"
            ),
            fields.keys
        )
        assertEquals(marker, fields["updatedAt"])
        assertEquals("Frank Herbert", fields["author"])
        assertEquals(dune.dateFinished.toEpochDay(), fields["dateFinishedEpochDay"])
    }

    @Test
    fun `a null cover URL is written as an explicit null`() {
        val fields = dune.copy(coverUrl = null).toDto().toFields(updatedAt = Any())

        assertEquals(true, fields.containsKey("coverUrl"))
        assertNull(fields["coverUrl"])
    }

    @Test
    fun `reading ignores unknown extra fields and the server updatedAt`() {
        val stored = dune.toDto().toFields(updatedAt = "server-time") + ("futureField" to 42)

        assertEquals(dune.toDto(), stored.toBookDto())
    }

    @Test
    fun `an integer rating and epoch day read back as a book`() {
        val stored = mapOf<String, Any?>(
            "title" to "Emma",
            "author" to "Jane Austen",
            "coverUrl" to null,
            "rating" to 4L,
            "review" to "",
            "dateFinishedEpochDay" to 19000L
        )

        val book = stored.toBookDto()!!.toDomain("id-2")

        assertEquals(Rating(4.0f), book.rating)
        assertEquals(LocalDate.ofEpochDay(19000), book.dateFinished)
    }

    @Test
    fun `a document missing a required field is skipped`() {
        val incomplete = dune.toDto().toFields(updatedAt = Any()) - "title"

        assertNull(incomplete.toBookDto())
    }

    @Test
    fun `a document with a wrongly typed field is skipped`() {
        val wrongType = dune.toDto().toFields(updatedAt = Any()) + ("rating" to "five")

        assertNull(wrongType.toBookDto())
    }
}
