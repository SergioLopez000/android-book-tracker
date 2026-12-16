package com.librosleidos.data.firebase

import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * Spec cloud-book-sync "Stored Movie Fields" (movies-section design D6):
 * [Movie] <-> [MovieDto] <-> the field map written to
 * `users/{uid}/movies/{movieId}`, exactly the set the rules accept. Unset
 * `year` and `rating` are omitted, never null; absent or null reads as unset;
 * a wrongly typed or missing field skips the document. Pure JVM.
 */
class MovieMapperTest {

    private val pastLives = Movie(
        id = "m-1",
        title = "Past Lives",
        director = "Celine Song",
        year = 2023,
        rating = Rating(8),
        review = "Quiet and devastating",
        dateWatched = LocalDate.of(2025, 2, 22)
    )

    private fun stored(movie: Movie = pastLives, updatedAt: Any = "server-time") =
        movie.toDto().toFields(updatedAt = updatedAt)

    @Test
    fun `fields hold exactly the rule fields and the given updatedAt marker`() {
        val marker = Any()

        val fields = stored(updatedAt = marker)

        assertEquals(
            setOf(
                "title",
                "director",
                "year",
                "rating",
                "review",
                "dateWatchedEpochDay",
                "updatedAt"
            ),
            fields.keys
        )
        assertEquals(marker, fields["updatedAt"])
        assertEquals("Past Lives", fields["title"])
        assertEquals("Celine Song", fields["director"])
        assertEquals(2023L, fields["year"])
        assertEquals(8L, fields["rating"])
        assertEquals("Quiet and devastating", fields["review"])
        assertEquals(LocalDate.of(2025, 2, 22).toEpochDay(), fields["dateWatchedEpochDay"])
    }

    @Test
    fun `an unrated movie without a year omits both fields, never null`() {
        val bare = pastLives.copy(rating = null, year = null, director = "")

        val fields = stored(bare)

        assertFalse(fields.containsKey("rating"))
        assertFalse(fields.containsKey("year"))
        assertEquals(
            setOf("title", "director", "review", "dateWatchedEpochDay", "updatedAt"),
            fields.keys
        )
        assertEquals("", fields["director"])
        assertEquals(bare, bare.toDto().toDomain("m-1"))
    }

    @Test
    fun `a movie round trips through the stored fields under its id`() {
        assertEquals(pastLives, stored().toMovieDto()!!.toDomain("m-1"))
    }

    @Test
    fun `reading ignores unknown extra fields and the server updatedAt`() {
        assertEquals(pastLives.toDto(), (stored() + ("futureField" to 42)).toMovieDto())
    }

    @Test
    fun `Int stored rating, year and date read like Long`() {
        val ints = stored() + mapOf("rating" to 7, "year" to 1999, "dateWatchedEpochDay" to 19000)

        val movie = ints.toMovieDto()!!.toDomain("m-1")

        assertEquals(Rating(7), movie.rating)
        assertEquals(1999, movie.year)
        assertEquals(LocalDate.ofEpochDay(19000), movie.dateWatched)
    }

    @Test
    fun `an absent or null stored rating or year reads as unset`() {
        val absent = (stored() - "rating" - "year").toMovieDto()!!.toDomain("m-1")
        val nulls = (stored() + mapOf("rating" to null, "year" to null)).toMovieDto()!!
            .toDomain("m-1")

        assertNull(absent.rating)
        assertNull(absent.year)
        assertNull(nulls.rating)
        assertNull(nulls.year)
    }

    @Test
    fun `a fractional or string rating or a string year skips the document`() {
        assertNull((stored() + ("rating" to 3.5)).toMovieDto())
        assertNull((stored() + ("rating" to "7")).toMovieDto())
        assertNull((stored() + ("year" to "2023")).toMovieDto())
        assertNull((stored() + ("year" to 2023.5)).toMovieDto())
    }

    @Test
    fun `a document missing a required field is skipped`() {
        listOf("title", "director", "review", "dateWatchedEpochDay").forEach { field ->
            assertNull("missing $field", (stored() - field).toMovieDto())
        }
    }

    @Test
    fun `a stored rating outside 1 to 10 makes toDomain throw, so the repository skips it`() {
        val dto = (stored() + ("rating" to 11L)).toMovieDto()!!

        assertThrows(IllegalArgumentException::class.java) { dto.toDomain("m-1") }
    }

    @Test
    fun `a stored rating or year beyond the Int range is rejected instead of truncated`() {
        // 4294967303 truncates to 7 with toInt(); it must be rejected.
        val rating = (stored() + ("rating" to 4_294_967_303L)).toMovieDto()!!
        val year = (stored() + ("year" to 4_294_969_319L)).toMovieDto()!!

        assertThrows(IllegalArgumentException::class.java) { rating.toDomain("m-1") }
        assertThrows(IllegalArgumentException::class.java) { year.toDomain("m-1") }
    }

    @Test
    fun `malformed documents are skipped and only the valid movie is decoded`() {
        val documents = listOf(
            stored() + ("rating" to 3.5),
            stored() + ("year" to "2023"),
            stored() - "title",
            stored() + ("rating" to Double.NaN),
            stored() + ("title" to 5L),
            stored()
        )

        assertEquals(listOf(pastLives.toDto()), documents.mapNotNull(MovieCodec::decode))
    }

    @Test
    fun `the repository skips extreme stored values and still emits the valid movie`() = runTest {
        val remote = FakeEntriesRemote<MovieDto>()
        val repository = FirestoreMovieRepository(remote, "users/u/movies")
        remote.seed("users/u/movies", "max", pastLives.toDto().copy(rating = Long.MAX_VALUE))
        remote.seed("users/u/movies", "min", pastLives.toDto().copy(year = Long.MIN_VALUE))
        remote.seed("users/u/movies", "zero", pastLives.toDto().copy(rating = 0L))
        remote.seed("users/u/movies", "m-1", pastLives.toDto())

        assertEquals(
            listOf(pastLives),
            repository.observe(BookSort.DATE_FINISHED_DESC, null, null).first()
        )
    }

    @Test
    fun `the codec decodes and encodes through the mapper`() {
        val fields = MovieCodec.encode(pastLives.toDto(), updatedAt = "marker")

        assertEquals(stored(updatedAt = "marker"), fields)
        assertEquals(pastLives.toDto(), MovieCodec.decode(fields))
        assertNull(MovieCodec.decode(fields - "title"))
    }

    @Test
    fun `the movie repository saves under its collection and skips an out-of-range rating`() =
        runTest {
            val remote = FakeEntriesRemote<MovieDto>()
            val repository = FirestoreMovieRepository(remote, "users/u/movies")
            remote.seed("users/u/movies", "bad", pastLives.toDto().copy(rating = 11L))

            repository.save(pastLives)

            assertEquals(pastLives.toDto(), remote.stored("users/u/movies", "m-1"))
            assertEquals(
                listOf(pastLives),
                repository.observe(BookSort.DATE_FINISHED_DESC, null, null).first()
            )
        }

    private val poster = "https://image.tmdb.org/t/p/w185/abc_1-2.jpg"

    @Test
    fun `a poster url round trips and is written unchanged under posterUrl`() {
        val movie = pastLives.copy(posterUrl = poster)

        assertEquals(poster, stored(movie)["posterUrl"])
        assertEquals(movie, stored(movie).toMovieDto()!!.toDomain("m-1"))
        assertEquals(
            movie,
            MovieCodec.decode(MovieCodec.encode(movie.toDto(), "x"))!!.toDomain("m-1")
        )
        assertEquals(poster, movie.copy(title = "Other").posterUrl)
    }

    @Test
    fun `a movie without a poster has no posterUrl key and reads as null`() {
        val fields = stored()

        assertFalse(fields.containsKey("posterUrl"))
        assertEquals(
            setOf(
                "title",
                "director",
                "year",
                "rating",
                "review",
                "dateWatchedEpochDay",
                "updatedAt"
            ),
            fields.keys
        )
        assertNull(fields.toMovieDto()!!.toDomain("m-1").posterUrl)
        assertNull((fields + ("posterUrl" to null)).toMovieDto()!!.toDomain("m-1").posterUrl)
    }

    @Test
    fun `a stored poster that is not a valid tmdb url is dropped and the movie still loads`() {
        val invalid = listOf(
            42L,
            true,
            "",
            "http://image.tmdb.org/t/p/w185/a.jpg",
            "https://evil.example/t/p/w185/a.jpg",
            "https://image.tmdb.org.evil.example/t/p/a.jpg",
            "https://image.tmdb.org@evil.example/t/p/a.jpg",
            "https://image.tmdb.org/t/p/a.jpg?x=1",
            "https://image.tmdb.org/t/p/a b.jpg",
            "https://image.tmdb.org/t/p/" + "a".repeat(300)
        )
        for (value in invalid) {
            val movie = (stored() + ("posterUrl" to value)).toMovieDto()!!.toDomain("m-1")
            assertNull("$value", movie.posterUrl)
            assertEquals(pastLives, movie)
        }
        val max = "https://image.tmdb.org/t/p/" + "a".repeat(300 - 27)
        assertEquals(max, (stored() + ("posterUrl" to max)).toMovieDto()!!.posterUrl)
    }

    @Test
    fun `the movie repository keeps the poster on save and observe`() = runTest {
        val remote = FakeEntriesRemote<MovieDto>()
        val repository = FirestoreMovieRepository(remote, "lists/l/movies")
        val movie = pastLives.copy(posterUrl = poster)

        repository.save(movie)

        assertEquals(poster, remote.stored("lists/l/movies", "m-1")!!.posterUrl)
        assertEquals(
            listOf(movie),
            repository.observe(BookSort.DATE_FINISHED_DESC, null, null).first()
        )
    }
}
