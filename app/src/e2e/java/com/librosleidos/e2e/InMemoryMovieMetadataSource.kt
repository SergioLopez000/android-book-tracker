package com.librosleidos.e2e

import com.librosleidos.domain.model.MovieMetadata
import com.librosleidos.domain.port.MovieMetadataSource
import java.io.IOException

/**
 * Offline [MovieMetadataSource] for e2e and smoke builds: never touches the network.
 * Deterministic so the Appium suite can drive the title lookup (mirrored in
 * `e2e/src/data/movieLookup.ts`): a query containing [LOOKUP_QUERY] returns [RESULTS],
 * a query containing [FAILING_QUERY] fails like an unreachable proxy, any other query
 * finds nothing. The poster URLs are synthetic paths on the allowlisted TMDB image host.
 */
class InMemoryMovieMetadataSource : MovieMetadataSource {
    override suspend fun search(query: String): Result<List<MovieMetadata>> {
        val normalized = query.trim().lowercase()
        return when {
            FAILING_QUERY in normalized -> Result.failure(IOException("e2e: forced lookup failure"))
            LOOKUP_QUERY in normalized -> Result.success(RESULTS)
            else -> Result.success(emptyList())
        }
    }

    private companion object {
        const val LOOKUP_QUERY = "alien"
        const val FAILING_QUERY = "unavailable"

        val RESULTS = listOf(
            MovieMetadata(
                "The Alien Lantern",
                2020,
                "https://image.tmdb.org/t/p/w185/e2e-alien-lantern.jpg"
            ),
            MovieMetadata(
                "Alien Sample Signal",
                2018,
                "https://image.tmdb.org/t/p/w185/e2e-alien-sample-signal.jpg"
            )
        )
    }
}
