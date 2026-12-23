package com.librosleidos.domain.model

import java.net.URI
import java.net.URISyntaxException

private object Poster {
    const val HOST = "image.tmdb.org"
    const val MAX_LENGTH = 300

    /** The exact pattern of `validMovie()` in firebase/firestore.rules (D16). */
    val RULES_PATTERN = Regex("^https://image\\.tmdb\\.org/t/p/[A-Za-z0-9/_.-]+$")
}

/**
 * Metadata-proxy D16: a poster URL may be shown or kept only when, parsed with
 * a real URI parser, it is `https`, its host is exactly `image.tmdb.org`, it has
 * no userinfo and no explicit port, AND it matches the Firestore rules pattern
 * (`/t/p/...`, no query or fragment, at most 300 characters), so a kept poster can
 * never make the movie write fail. Never a string-prefix check alone: that would
 * accept `https://image.tmdb.org@evil.example/` and `https://image.tmdb.org.evil.example/`.
 */
fun isAllowedPosterUrl(url: String?): Boolean {
    val uri = url?.takeIf { it.isNotBlank() }?.let { runCatching { URI(it) }.getOrNull() }
    return uri != null &&
        uri.scheme == "https" &&
        uri.host == Poster.HOST &&
        uri.rawUserInfo == null &&
        uri.port == -1 &&
        url.length <= Poster.MAX_LENGTH &&
        Poster.RULES_PATTERN.matches(url)
}
