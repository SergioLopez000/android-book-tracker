package com.librosleidos.data.firebase

import com.google.firebase.Timestamp
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * want-to-read slice 4b regression (S11, S12, S15; design D6, D7, D8): a finished movie is
 * stored with exactly the field list and key order of dev c8de6271 (before the status), a
 * wishlist movie with the `validWishlistMovie()` shape, and stored documents read back as
 * cloud-book-sync "Reading the Entry Status" requires. Pure JVM.
 */
class MovieStoredShapeRegressionTest {

    private val marker = Any()
    private val day = LocalDate.of(2025, 2, 22)
    private val poster = "https://image.tmdb.org/t/p/w185/abc_1-2.jpg"

    private fun finished(year: Int?, rating: Int?, posterUrl: String?, review: String) = Movie(
        id = "m-1",
        title = "Past Lives",
        director = "Celine Song",
        year = year,
        rating = rating?.let(::Rating),
        review = review,
        dateWatched = day,
        posterUrl = posterUrl
    )

    /** The field list `MovieMapper.toFields` wrote at dev c8de6271, in its key order. */
    private fun legacyFields(movie: Movie): List<Pair<String, Any?>> = buildList {
        add("title" to movie.title)
        add("director" to movie.director)
        movie.year?.let { add("year" to it.toLong()) }
        movie.rating?.let { add("rating" to it.value.toLong()) }
        add("review" to movie.review)
        add("dateWatchedEpochDay" to day.toEpochDay())
        movie.posterUrl?.let { add("posterUrl" to it) }
        add("updatedAt" to marker)
    }

    @Test
    fun `every finished movie shape encodes to the pre-status field list in its key order`() {
        val movies = listOf(null, 1888).flatMap { year ->
            listOf(null, 1).flatMap { rating ->
                listOf(null, poster).flatMap { posterUrl ->
                    listOf("", "x").map { review -> finished(year, rating, posterUrl, review) }
                }
            }
        }

        assertEquals(16, movies.toSet().size)
        movies.forEach { movie ->
            val fields = movie.toDto().toFields(updatedAt = marker)

            assertEquals("$movie", legacyFields(movie), fields.toList())
        }
    }

    private val aftersun = Movie(
        id = "m-2",
        title = "Aftersun",
        director = "Charlotte Wells",
        year = 2022,
        rating = null,
        review = "",
        dateWatched = null,
        posterUrl = poster,
        status = EntryStatus.WISHLIST
    )

    @Test
    fun `a wishlist movie is stored in the wishlist key order with the marker as date added`() {
        val fields = aftersun.toDto().toFields(updatedAt = marker)

        assertEquals(
            listOf("title", "director", "year", "posterUrl", "status", "addedAt", "updatedAt"),
            fields.keys.toList()
        )
        assertEquals("wishlist", fields["status"])
        assertSame(marker, fields["addedAt"])
        assertSame(marker, fields["updatedAt"])
    }

    @Test
    fun `a microsecond date added encodes to the exact timestamp and decodes back`() {
        val addedAt = Instant.parse("2026-03-01T10:00:00.123456Z")
        val stamped = aftersun.copy(addedAt = addedAt)

        val fields = stamped.toDto().toFields(updatedAt = marker)

        assertEquals(Timestamp(addedAt.epochSecond, addedAt.nano), fields["addedAt"])
        assertEquals(stamped, fields.toMovieDto()?.toDomain("m-2"))
    }

    private val legacyDocument = mapOf<String, Any?>(
        "title" to "Past Lives",
        "director" to "Celine Song",
        "year" to 2023L,
        "rating" to 8L,
        "review" to "Quiet",
        "dateWatchedEpochDay" to day.toEpochDay(),
        "updatedAt" to "server-time"
    )
    private val legacyMovie = Movie(
        id = "m-1",
        title = "Past Lives",
        director = "Celine Song",
        year = 2023,
        rating = Rating(8),
        review = "Quiet",
        dateWatched = day
    )

    @Test
    fun `a legacy finished document with a null status reads as the finished movie`() {
        assertEquals(
            legacyMovie,
            (legacyDocument + ("status" to null)).toMovieDto()?.toDomain("m-1")
        )
    }

    @Test
    fun `an overlong or foreign poster on a finished document reads as unset`() {
        listOf(
            "https://image.tmdb.org/t/p/" + "a".repeat(300),
            "https://evil.example/t/p/w185/a.jpg"
        ).forEach { posterUrl ->
            assertEquals(
                posterUrl,
                legacyMovie,
                (legacyDocument + ("posterUrl" to posterUrl)).toMovieDto()?.toDomain("m-1")
            )
        }
    }

    @Test
    fun `a finished document with a wishlist or unknown status is skipped`() {
        listOf("wishlist", "pending").forEach { status ->
            assertNull(status, (legacyDocument + ("status" to status)).toMovieDto())
        }
    }

    @Test
    fun `a wishlist document with a bad poster and date added keeps its year`() {
        val stored = mapOf<String, Any?>(
            "title" to "Aftersun",
            "director" to "Charlotte Wells",
            "year" to 2000L,
            "posterUrl" to "javascript:x",
            "status" to "wishlist",
            "addedAt" to 5L,
            "updatedAt" to "server-time"
        )

        val movie = stored.toMovieDto()?.toDomain("m-2")

        assertEquals(aftersun.copy(year = 2000, posterUrl = null, addedAt = null), movie)
        assertEquals(EntryStatus.WISHLIST, movie?.status)
        assertNull(movie?.posterUrl)
        assertNull(movie?.addedAt)
    }
}
