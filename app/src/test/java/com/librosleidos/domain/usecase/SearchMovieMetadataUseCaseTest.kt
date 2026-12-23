package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.MovieMetadata
import com.librosleidos.domain.port.MovieMetadataSource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchMovieMetadataUseCaseTest {

    private class Source(val result: Result<List<MovieMetadata>>) : MovieMetadataSource {
        val queries = mutableListOf<String>()
        override suspend fun search(query: String): Result<List<MovieMetadata>> {
            queries += query
            return result
        }
    }

    private val dune = MovieMetadata("Dune", 2021, null)

    @Test
    fun `success returns items and is not unavailable`() = runTest {
        val source = Source(Result.success(listOf(dune)))
        val outcome = SearchMovieMetadataUseCase(source)("  dune ")

        assertEquals(MovieSearchOutcome(listOf(dune), unavailable = false), outcome)
        assertEquals(listOf("dune"), source.queries)
    }

    @Test
    fun `failure becomes empty and unavailable`() = runTest {
        val outcome = SearchMovieMetadataUseCase(Source(Result.failure(RuntimeException())))("dune")

        assertEquals(MovieSearchOutcome(emptyList(), unavailable = true), outcome)
    }

    @Test
    fun `short query is not searched`() = runTest {
        val source = Source(Result.success(listOf(dune)))

        assertEquals(
            MovieSearchOutcome(emptyList(), false),
            SearchMovieMetadataUseCase(source)(" d ")
        )
        assertEquals(emptyList<String>(), source.queries)
    }
}
