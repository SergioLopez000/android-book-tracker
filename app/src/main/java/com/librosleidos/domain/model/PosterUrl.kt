package com.librosleidos.domain.model

import java.net.URI
import java.net.URISyntaxException

private object Poster {
    const val HOST = "image.tmdb.org"
    const val HTTPS_PORT = 443
}

/**
 * Metadata-proxy D16: a poster URL may be shown or kept only when, parsed with
 * a real URI parser, it is `https`, its host is exactly `image.tmdb.org`, it has
 * no userinfo and no port other than 443. Never a string-prefix check: that
 * would accept `https://image.tmdb.org@evil.example/` and
 * `https://image.tmdb.org.evil.example/`.
 */
fun isAllowedPosterUrl(url: String?): Boolean {
    val uri = url?.takeIf { it.isNotBlank() }?.let { runCatching { URI(it) }.getOrNull() }
    return uri != null &&
        uri.scheme == "https" &&
        uri.host == Poster.HOST &&
        uri.rawUserInfo == null &&
        (uri.port == -1 || uri.port == Poster.HTTPS_PORT)
}
