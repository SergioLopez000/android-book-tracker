package com.librosleidos.data.firebase

import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.Rating
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * Spec cloud-book-sync "Per-User Book Storage", design D1: [Book] <-> [BookDto]
 * <-> the field map written to `users/{uid}/books/{bookId}`. The field names are
 * the exact set the Firestore rules accept. Pure JVM.
 *
 * Spec cloud-book-sync "Stored Rating Field" (design D4): the rating is written
 * as a `Long` or omitted when unrated (never null); absent or null reads as
 * unrated; any other stored type skips the document.
 */
class BookMapperTest {

    private val dune = Book(
        id = "id-1",
        title = "Dune",
        author = "Frank Herbert",
        coverUrl = "https://example.com/dune.jpg",
        rating = Rating(9),
        review = "Excellent",
        dateFinished = LocalDate.of(2024, 3, 15)
    )

    @Test
    fun `a book becomes a DTO and returns to the same book under its id`() {
        val dto = dune.toDto()

        assertEquals("Dune", dto.title)
        assertEquals(9L, dto.rating)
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
        assertEquals(dune.dateFinished?.toEpochDay(), fields["dateFinishedEpochDay"])
    }

    @Test
    fun `a rated book writes its rating as the integer value`() {
        val fields = dune.copy(rating = Rating(7)).toDto().toFields(updatedAt = Any())

        assertEquals(7L, fields["rating"])
    }

    @Test
    fun `an unrated book is written without the rating field`() {
        val unrated = dune.copy(rating = null)

        val fields = unrated.toDto().toFields(updatedAt = Any())

        assertEquals(false, fields.containsKey("rating"))
        assertEquals(
            setOf("title", "author", "coverUrl", "review", "dateFinishedEpochDay", "updatedAt"),
            fields.keys
        )
        assertEquals(unrated, unrated.toDto().toDomain("id-1"))
    }

    @Test
    fun `an absent or null stored rating reads as unrated`() {
        val stored = dune.copy(rating = null).toDto().toFields(updatedAt = "server-time")

        val absent = stored.toBookDto()!!
        val explicitNull = (stored + ("rating" to null)).toBookDto()!!

        assertNull(absent.rating)
        assertNull(explicitNull.rating)
        assertNull(absent.toDomain("id-1").rating)
        assertNull(explicitNull.toDomain("id-1").rating)
    }

    @Test
    fun `a fractional or string stored rating skips the document`() {
        val stored = dune.toDto().toFields(updatedAt = Any())

        assertNull((stored + ("rating" to 3.5)).toBookDto())
        assertNull((stored + ("rating" to "7")).toBookDto())
    }

    @Test
    fun `a stored rating beyond the Int range is rejected instead of truncated`() {
        // 4294967303 truncates to 7 with toInt(); it must be rejected like 0 or 11.
        val stored = dune.toDto().toFields(updatedAt = Any()) + ("rating" to 4_294_967_303L)
        val dto = stored.toBookDto()!!

        assertThrows(IllegalArgumentException::class.java) { dto.toDomain("id-1") }
    }

    @Test
    fun `an Int stored rating is accepted like a Long`() {
        val stored = dune.toDto().toFields(updatedAt = Any()) + ("rating" to 7)

        assertEquals(Rating(7), stored.toBookDto()!!.toDomain("id-1").rating)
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
            "rating" to 8L,
            "review" to "",
            "dateFinishedEpochDay" to 19000L
        )

        val book = stored.toBookDto()!!.toDomain("id-2")

        assertEquals(Rating(8), book.rating)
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
