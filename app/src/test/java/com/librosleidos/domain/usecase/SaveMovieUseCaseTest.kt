package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import java.time.Clock
import java.time.Instant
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

    // want-to-read slice 3 (design D5; spec movie-entry "Movie Status", shared-book-lists "Only
    // Finished Entries in Lists").

    private val listUseCase = SaveMovieUseCase(
        repository,
        newId = { "generated-${++counter}" },
        clock = clock,
        allowWishlist = false
    )
    private val added = Instant.parse("2026-03-01T10:00:00.123456Z")
    private val poster = "https://image.tmdb.org/t/p/w185/a.jpg"

    private fun wishlistRequest(
        title: String = "Past Lives",
        year: Int? = 2023,
        rating: Int? = null,
        review: String = "",
        dateWatched: LocalDate? = null,
        addedAt: Instant? = null
    ) = SaveMovieRequest(
        title = title,
        director = "Celine Song",
        year = year,
        rating = rating,
        review = review,
        dateWatched = dateWatched,
        posterUrl = poster,
        status = EntryStatus.WISHLIST,
        addedAt = addedAt
    )

    private fun pastLives(addedAt: Instant? = null) = Movie(
        id = "generated-1",
        title = "Past Lives",
        director = "Celine Song",
        year = 2023,
        rating = null,
        review = "",
        dateWatched = null,
        posterUrl = poster,
        status = EntryStatus.WISHLIST,
        addedAt = addedAt
    )

    @Test
    fun `a wishlist request with a rating, a date or a comment is rejected and saves nothing`() =
        runTest {
            val hasFields = rejected(SaveMovieRejection.WISHLIST_HAS_FINISHED_FIELDS)

            assertEquals(hasFields, useCase(wishlistRequest(rating = 6)))
            assertEquals(hasFields, useCase(wishlistRequest(dateWatched = today)))
            assertEquals(hasFields, useCase(wishlistRequest(review = "Loved it")))
            assertNothingSaved()
        }

    @Test
    fun `a wishlist movie keeps its year, poster and date added`() = runTest {
        assertEquals(SaveMovieOutcome.Saved("generated-1"), useCase(wishlistRequest()))
        assertEquals(listOf(pastLives()), repository.stored)

        val edit = wishlistRequest(addedAt = added).copy(id = "generated-1")
        assertEquals(SaveMovieOutcome.Saved("generated-1"), useCase(edit))
        assertEquals(listOf(pastLives(addedAt = added)), repository.stored)
    }

    /** Carry-over A1: a whitespace-only comment is no comment (D5 rejects only non-blank). */
    @Test
    fun `a whitespace-only comment on a wishlist movie is saved as no comment`() = runTest {
        val blank = useCase(wishlistRequest(review = " "))
        assertEquals(SaveMovieOutcome.Saved("generated-1"), blank)
        val tab = wishlistRequest(review = "\t").copy(id = "generated-1")
        assertEquals(SaveMovieOutcome.Saved("generated-1"), useCase(tab))

        assertEquals(listOf(pastLives()), repository.stored)
    }

    @Test
    fun `the year is still validated on a wishlist movie`() = runTest {
        val nextYear = useCase(wishlistRequest(year = 2027))
        assertEquals(rejected(SaveMovieRejection.INVALID_YEAR), nextYear)
        assertNothingSaved()
    }

    @Test
    fun `a watched request drops the date added it carries`() = runTest {
        useCase(request().copy(addedAt = added))

        val stored = repository.stored.single()
        assertEquals(EntryStatus.FINISHED, stored.status)
        assertEquals(null, stored.addedAt)
        assertEquals(today, stored.dateWatched)
    }

    @Test
    fun `a watched request without a date is rejected and saves nothing`() = runTest {
        val outcome = useCase(request().copy(dateWatched = null))

        assertEquals(rejected(SaveMovieRejection.MISSING_DATE_WATCHED), outcome)
        assertNothingSaved()
    }

    @Test
    fun `a list use case rejects the wishlist and still saves watched movies`() = runTest {
        val wishlist = listUseCase(wishlistRequest())
        assertEquals(rejected(SaveMovieRejection.WISHLIST_NOT_ALLOWED), wishlist)
        assertNothingSaved()

        assertEquals(SaveMovieOutcome.Saved("generated-1"), listUseCase(request()))
        assertEquals(EntryStatus.FINISHED, repository.stored.single().status)
    }

    @Test
    fun `status rules run after title and year and before rating and date`() = runTest {
        val everything =
            wishlistRequest(title = " ", year = 1887, rating = 0, review = "Loved it")

        assertEquals(rejected(SaveMovieRejection.BLANK_TITLE), listUseCase(everything))
        val titled = everything.copy(title = "Past Lives")
        assertEquals(rejected(SaveMovieRejection.INVALID_YEAR), listUseCase(titled))
        val dated = titled.copy(year = 2023)
        assertEquals(rejected(SaveMovieRejection.WISHLIST_NOT_ALLOWED), listUseCase(dated))
        assertEquals(rejected(SaveMovieRejection.WISHLIST_HAS_FINISHED_FIELDS), useCase(dated))
        val watchedNoDate = request(rating = 11).copy(dateWatched = null)
        assertEquals(rejected(SaveMovieRejection.INVALID_RATING), useCase(watchedNoDate))
        assertEquals(
            rejected(SaveMovieRejection.MISSING_DATE_WATCHED),
            useCase(watchedNoDate.copy(rating = 7))
        )
        assertNothingSaved()
    }
}
