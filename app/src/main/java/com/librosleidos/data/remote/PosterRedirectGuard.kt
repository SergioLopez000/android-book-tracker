package com.librosleidos.data.remote

import java.io.IOException
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response

/**
 * Metadata-proxy hardening (slice 11): used with a client that has `followRedirects(false)`.
 * A request to [pinnedHost] only follows redirects that stay on that exact host over https (a
 * cross-host, http or looping redirect fails with [IOException]); a request to any other host
 * (book covers) is followed as usual, up to [MAX_REDIRECTS] hops.
 */
internal class PosterRedirectGuard(private val pinnedHost: String) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        var request = chain.request()
        val pinned = request.url.host == pinnedHost
        var response = chain.proceed(request)
        var hops = 0
        while (response.isRedirect) {
            val next = response.header("Location")?.let { request.url.resolve(it) }
            if (next == null || ++hops > MAX_REDIRECTS || !allows(next, pinned)) {
                response.close()
                throw IOException("Redirect not followed")
            }
            response.close()
            request = request.newBuilder().url(next).build()
            response = chain.proceed(request)
        }
        return response
    }

    private fun allows(next: HttpUrl, pinned: Boolean) =
        !pinned || (next.isHttps && next.host == pinnedHost && next.port == HTTPS_PORT)

    private companion object {
        const val MAX_REDIRECTS = 5
        const val HTTPS_PORT = 443
    }
}

/** The shared Coil HTTP client: no automatic redirects, [PosterRedirectGuard] pins TMDB posters. */
internal fun imageHttpClient(pinnedHost: String): OkHttpClient = OkHttpClient.Builder()
    .followRedirects(false)
    .followSslRedirects(false)
    .addInterceptor(PosterRedirectGuard(pinnedHost))
    .build()
