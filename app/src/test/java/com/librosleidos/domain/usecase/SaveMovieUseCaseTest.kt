package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * movies-section task 3.3 (design D13). Spec: movie-entry "Validate Movie
 * Fields", "Add Movie Manually" (Id assigned), "Edit Existing Movie". The
 * clock is fixed at 2026-06-15, so the current year is 2026.
 */
class SaveMovieUseCaseTest {

    private val today = LocalDate.of(2026, 6, 15)
    private val clock = Clock.fixed(today.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
    private val repository = FakeMovieRepository()
    private var counter = 0
    private val useCase =
        SaveMovieUseCase(repository, newId = { "generated-${++counter}" }, clock = clock)

    private fun request(
        title: String = "Past Lives",
        director: String = "Celine Song",
        year: Int? = 2023,
        rating: Int? = 8,
        dateWatched: LocalDate = today
    ) = SaveMovieRequest(
        title = title,
        director = director,
        year = year,
        rating = rating,
        review = "Quiet and precise.",
        dateWatched = dateWatched
    )

    private fun rejected(reason: SaveMovieRejection) = SaveMovieOutcome.Rejected(reason)

    private fun assertNothingSaved() {
        assertEquals(0, repository.saveCount)
        assertEquals(emptyList<Movie>(), repository.stored)
    }

    @Test
    fun `carries the poster url to the repository and saves none by default`() = runTest {
        val url = "https://image.tmdb.org/t/p/w185/a.jpg"
        val withPoster =
            SaveMovieRequest(title = "Past Lives", dateWatched = today, posterUrl = url)

        useCase(withPoster)
        useCase(withPoster.copy(posterUrl = null))

        assertEquals(listOf(url, null), repository.stored.map { it.posterUrl })
    }

    @Test
    fun `saves a valid movie with every field and returns its new id`() = runTest {
        val outcome = useCase(request())

        assertEquals(SaveMovieOutcome.Saved("generated-1"), outcome)
        val expected = Movie(
            id = "generated-1",
            title = "Past Lives",
            director = "Celine Song",
            year = 2023,
            rating = Rating(8),
            review = "Quiet and precise.",
            dateWatched = today
        )
        assertEquals(listOf(expected), repository.stored)
    }

    @Test
    fun `rejects an empty or blank title and saves nothing`() = runTest {
        assertEquals(rejected(SaveMovieRejection.BLANK_TITLE), useCase(request(title = "")))
        assertEquals(rejected(SaveMovieRejection.BLANK_TITLE), useCase(request(title = "   ")))
        assertNothingSaved()
    }

    @Test
    fun `accepts the year boundaries 1888 and the current year`() = runTest {
        assertEquals(SaveMovieOutcome.Saved("generated-1"), useCase(request(year = 1888)))
        assertEquals(SaveMovieOutcome.Saved("generated-2"), useCase(request(year = 2026)))

        assertEquals(listOf(1888, 2026), repository.stored.map { it.year })
    }

    @Test
    fun `rejects the years 1887 and next year and saves nothing`() = runTest {
        assertEquals(rejected(SaveMovieRejection.INVALID_YEAR), useCase(request(year = 1887)))
        assertEquals(rejected(SaveMovieRejection.INVALID_YEAR), useCase(request(year = 2027)))
        assertNothingSaved()
    }

    @Test
    fun `saves an empty year and an empty director as unset`() = runTest {
        useCase(request(director = "", year = null))

        val stored = repository.findById("generated-1")
        assertEquals("", stored?.director)
        assertEquals(null, stored?.year)
    }

    @Test
    fun `rejects ratings 0 and 11 and saves nothing`() = runTest {
        assertEquals(rejected(SaveMovieRejection.INVALID_RATING), useCase(request(rating = 0)))
        assertEquals(rejected(SaveMovieRejection.INVALID_RATING), useCase(request(rating = 11)))
        assertNothingSaved()
    }

    @Test
    fun `saves rating boundaries 1 and 10 and a null rating as unrated`() = runTest {
        useCase(request(rating = 1))
        useCase(request(rating = 10))
        useCase(request(rating = null))

        assertEquals(listOf(Rating(1), Rating(10), null), repository.stored.map { it.rating })
    }

    @Test
    fun `rejects a date watched of tomorrow and saves nothing`() = runTest {
        val outcome = useCase(request(dateWatched = today.plusDays(1)))

        assertEquals(rejected(SaveMovieRejection.FUTURE_DATE_WATCHED), outcome)
        assertNothingSaved()
    }

    @Test
    fun `saves a date watched of today`() = runTest {
        assertEquals(SaveMovieOutcome.Saved("generated-1"), useCase(request(dateWatched = today)))
        assertEquals(today, repository.findById("generated-1")?.dateWatched)
    }

    @Test
    fun `editing keeps the id and replaces the stored movie`() = runTest {
        useCase(request(rating = 6))

        val outcome =
            useCase(request(rating = 9).copy(id = "generated-1", review = "Better twice."))

        assertEquals(SaveMovieOutcome.Saved("generated-1"), outcome)
        assertEquals(1, repository.stored.size)
        assertEquals(Rating(9), repository.stored.single().rating)
        assertEquals("Better twice.", repository.stored.single().review)
    }

    @Test
    fun `two saves of the same title get distinct ids`() = runTest {
        val first = useCase(request(title = "Dune", dateWatched = today.minusDays(30)))
        val second = useCase(request(title = "Dune", dateWatched = today))

        assertNotEquals(first, second)
        assertEquals(listOf("Dune", "Dune"), repository.stored.map { it.title })
        assertEquals(2, repository.stored.map { it.id }.toSet().size)
    }

    @Test
    fun `stores the title and director as typed`() = runTest {
        useCase(request(title = " Dune ", director = " Denis Villeneuve "))

        assertEquals(" Dune ", repository.stored.single().title)
        assertEquals(" Denis Villeneuve ", repository.stored.single().director)
    }

    @Test
    fun `default id generator yields a UUID string`() = runTest {
        val outcome =
            SaveMovieUseCase(repository, clock = clock)(request()) as SaveMovieOutcome.Saved

        assertEquals(outcome.id, UUID.fromString(outcome.id).toString())
    }

    @Test
    fun `rejections are checked in the order title then year then rating then date`() = runTest {
        val tomorrow = today.plusDays(1)

        assertEquals(
            rejected(SaveMovieRejection.BLANK_TITLE),
            useCase(request(title = " ", year = 1887, rating = 0, dateWatched = tomorrow))
        )
        assertEquals(
            rejected(SaveMovieRejection.INVALID_YEAR),
            useCase(request(year = 1887, rating = 0, dateWatched = tomorrow))
        )
        assertEquals(
            rejected(SaveMovieRejection.INVALID_RATING),
            useCase(request(rating = 0, dateWatched = tomorrow))
        )
        assertNothingSaved()
    }
}
