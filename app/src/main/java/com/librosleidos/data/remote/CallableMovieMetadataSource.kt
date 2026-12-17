package com.librosleidos.data.remote

import com.librosleidos.domain.model.AuthState
import com.librosleidos.domain.model.MovieMetadata
import com.librosleidos.domain.model.isAllowedPosterUrl
import com.librosleidos.domain.port.AuthGateway
import com.librosleidos.domain.port.MovieMetadataSource
import java.time.Year
import kotlinx.coroutines.flow.first

/**
 * [MovieMetadataSource] backed by the authenticated `searchMovieMetadata` callable (design D13).
 * Signed out: [Result.failure] (the screen shows "unavailable"), zero calls. Failures become [Result.failure]; cancellation is rethrown.
 * Provider data is untrusted, so it is parsed strictly.
 */
class CallableMovieMetadataSource(
    private val callable: MetadataCallable,
    private val auth: AuthGateway
) : MovieMetadataSource {

    override suspend fun search(query: String): Result<List<MovieMetadata>> = runCallableCatching {
        val trimmed = query.trim()
        when {
            trimmed.length !in MIN_QUERY..MAX_QUERY -> emptyList()

            auth.authState.first() is AuthState.SignedIn ->
                parseMovieMetadataItems(callable.call(trimmed))

            else -> error("Signed out")
        }
    }

    private companion object {
        const val MIN_QUERY = 2
        const val MAX_QUERY = 200
    }
}

internal fun parseMovieMetadataItems(payload: Any?): List<MovieMetadata> {
    val root = payload as? Map<*, *>
        ?: throw IllegalArgumentException("Malformed metadata response: expected object")
    val items = root["items"] as? List<*>
        ?: throw IllegalArgumentException("Malformed metadata response: expected items list")

    return items.mapNotNull { rawItem ->
        val entry = rawItem as? Map<*, *> ?: return@mapNotNull null
        val title = (entry["title"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            ?.take(MovieLimits.MAX_TITLE) ?: return@mapNotNull null
        val year = (entry["year"] as? Int)?.takeIf { it in MovieLimits.MIN_YEAR..Year.now().value }
        val poster = (entry["posterUrl"] as? String)?.takeIf {
            it.length <=
                MovieLimits.MAX_POSTER_URL &&
                isAllowedPosterUrl(it)
        }
        MovieMetadata(title = title, year = year, posterUrl = poster)
    }
}

private object MovieLimits {
    const val MAX_TITLE = 300
    const val MIN_YEAR = 1888
    const val MAX_POSTER_URL = 300
}
