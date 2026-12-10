package com.librosleidos.domain.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tasks 1.1.1 / 1.1.2 (design D1, D2). Spec: book-search "Match by Title or
 * Author" (every scenario, including the "ñ" ones). S3.
 */
class BookSearchTest {

    private fun book(
        id: String,
        title: String = "Title",
        author: String = "Author",
        review: String = ""
    ) = Book(
        id = id,
        title = title,
        author = author,
        coverUrl = null,
        rating = null,
        review = review,
        dateFinished = LocalDate.of(2024, 1, 1)
    )

    private fun ids(books: List<Book>) = books.map { it.id }

    private val cien = book("cien", title = "Cien años de soledad")

    @Test
    fun `accent-insensitive author`() {
        val books = listOf(book("gm", author = "Gabriel García Márquez"))

        assertEquals(listOf("gm"), ids(searchBooks(books, "garcia")))
    }

    @Test
    fun `substring of the title`() {
        assertEquals(listOf("cien"), ids(searchBooks(listOf(cien), "soledad")))
    }

    @Test
    fun `case-insensitive`() {
        assertEquals(listOf("cien"), ids(searchBooks(listOf(cien), "SOLEDAD")))
    }

    @Test
    fun `accented query on unaccented data`() {
        val books = listOf(book("js", author = "Jose Saramago"))

        assertEquals(listOf("js"), ids(searchBooks(books, "José")))
    }

    @Test
    fun `ñ is not an accented n`() {
        assertEquals(emptyList<String>(), ids(searchBooks(listOf(cien), "anos")))
        assertFalse(cien.matchesSearch("anos"))
    }

    @Test
    fun `n does not match ñ in either direction`() {
        val books = listOf(
            book("tilde", author = "Ana Nuñez"),
            book("plain", author = "Ana Nunez")
        )

        assertEquals(listOf("plain"), ids(searchBooks(books, "nunez")))
        assertEquals(listOf("tilde"), ids(searchBooks(books, "nuñez")))
    }

    @Test
    fun `ñ is case-insensitive`() {
        val books = listOf(
            book("lower", title = "Años de luz"),
            book("upper", title = "AÑOS DE LUZ")
        )

        assertEquals(listOf("lower", "upper"), ids(searchBooks(books, "años")))
        assertEquals(listOf("lower", "upper"), ids(searchBooks(books, "AÑOS")))
    }

    @Test
    fun `ñ and other accents together`() {
        val books = listOf(book("ano", title = "El año de García"))

        assertEquals(emptyList<String>(), ids(searchBooks(books, "ano de garcia")))
        assertEquals(listOf("ano"), ids(searchBooks(books, "año de garcia")))
    }

    @Test
    fun `trimmed query`() {
        assertEquals(listOf("cien"), ids(searchBooks(listOf(cien), "  soledad  ")))
    }

    @Test
    fun `inner spaces kept`() {
        val books = listOf(cien, book("soledad", title = "Soledad y cien"))

        assertEquals(listOf("cien"), ids(searchBooks(books, "cien años")))
    }

    @Test
    fun `empty or blank query keeps every book in order`() {
        val books = listOf(book("a"), book("b"), book("c"))

        assertEquals(books, searchBooks(books, ""))
        assertEquals(books, searchBooks(books, "   "))
    }

    @Test
    fun `review is not searched`() {
        val books = listOf(book("r", title = "Rayuela", author = "Cortázar", review = "a dragon"))

        assertEquals(emptyList<String>(), ids(searchBooks(books, "dragon")))
    }

    @Test
    fun `order kept`() {
        val books = listOf(
            book("A", title = "Match one"),
            book("B", title = "Other"),
            book("C", title = "Match two")
        )

        assertEquals(listOf("A", "C"), ids(searchBooks(books, "match")))
    }

    @Test
    fun `folds case and accents but keeps ñ`() {
        assertEquals("aeiouuñ", foldForSearch("ÁÉÍÓÚÜÑ"))
        assertEquals("a", foldForSearch("ã"))
        assertEquals("c", foldForSearch("ç"))
    }

    @Test
    fun `decomposed text folds like precomposed text`() {
        val decomposed = "An\u0303os"

        assertEquals("años", foldForSearch(decomposed))
        assertEquals(4, foldForSearch(decomposed).length)
        val stored = book("nfd", title = decomposed)
        assertFalse(stored.matchesSearch("an"))
        assertTrue(stored.matchesSearch("años"))
        assertTrue(stored.matchesSearch("AÑO"))
    }

    @Test
    fun `title-only and author-only matches are each kept`() {
        val books = listOf(
            book("title", title = "Rayuela", author = "Julio Cortázar"),
            book("author", title = "Other", author = "Ray Bradbury"),
            book("none", title = "Dune", author = "Frank Herbert")
        )

        assertEquals(listOf("title", "author"), ids(searchBooks(books, "ray")))
    }
}
