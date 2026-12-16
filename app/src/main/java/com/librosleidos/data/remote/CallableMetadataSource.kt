package com.librosleidos.data.remote

import com.librosleidos.domain.model.AuthState
import com.librosleidos.domain.model.BookMetadata
import com.librosleidos.domain.port.AuthGateway
import com.librosleidos.domain.port.BookMetadataSource
import java.net.URI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.first

/**
 * Seam over the Firebase Functions callable SDK (design D7).
 */
interface MetadataCallable {
    suspend fun call(query: String): Any?
}

/**
 * Fallback [BookMetadataSource] backed by the authenticated `searchBookMetadata` callable
 * (design D7, spec "Fallback to Google Books" and "Graceful Degradation").
 *
 * When signed out it returns an empty list without invoking [callable]. Any callable, transport,
 * timeout or shape failure becomes [Result.failure], while structured-concurrency cancellation is
 * rethrown.
 */
class CallableMetadataSource(
    private val callable: MetadataCallable,
    private val auth: AuthGateway
) : BookMetadataSource {

    override suspend fun search(query: String): Result<List<BookMetadata>> = runCallableCatching {
        when (auth.authState.first()) {
            AuthState.SignedOut -> emptyList()
            is AuthState.SignedIn -> parseBookMetadataItems(callable.call(query))
        }
    }
}

internal inline fun <T> runCallableCatching(block: () -> T): Result<T> =
    runCatching(block).onFailure { error ->
        if (error is CancellationException && error !is TimeoutCancellationException) {
            throw error
        }
    }

internal fun parseBookMetadataItems(payload: Any?): List<BookMetadata> {
    val root = payload as? Map<*, *>
        ?: throw IllegalArgumentException("Malformed metadata response: expected object")
    val items = root["items"] as? List<*>
        ?: throw IllegalArgumentException("Malformed metadata response: expected items list")

    return items.mapNotNull { rawItem ->
        val entry = rawItem as? Map<*, *> ?: return@mapNotNull null
        val title = (entry["title"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            ?: return@mapNotNull null
        val author = (entry["author"] as? String)?.trim().orEmpty()
        val coverUrl = (entry["coverUrl"] as? String)?.trim()?.takeIf { isHttpsCoverUrl(it) }
        BookMetadata(title = title, author = author, coverUrl = coverUrl)
    }
}

private fun isHttpsCoverUrl(url: String): Boolean {
    val uri = runCatching { URI(url) }.getOrNull() ?: return false
    return uri.scheme?.lowercase() == "https" && !uri.host.isNullOrBlank()
}
