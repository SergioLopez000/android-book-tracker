package com.librosleidos.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

/** Metadata-proxy D16, movie-library "Poster from another host ignored": the poster allowlist. */
class PosterUrlTest {

    @Test
    fun allowsOnlyHttpsOnTheExactTmdbImageHost() {
        listOf(
            "https://image.tmdb.org/t/p/w185/abc.jpg",
            "https://image.tmdb.org/t/p/original/a_b-c.png"
        ).forEach { assertEquals(it, true, isAllowedPosterUrl(it)) }
    }

    @Test
    fun rejectsEverythingElse() {
        listOf(
            null,
            "",
            "   ",
            "http://image.tmdb.org/x.jpg",
            "https://evil.example/x.jpg",
            "https://image.tmdb.org.evil.example/x.jpg",
            "https://image.tmdb.org@evil.example/x.jpg",
            "https://user:pw@image.tmdb.org/x.jpg",
            "https://evil.example/https://image.tmdb.org/x.jpg",
            "https://image.tmdb.org:8443/x.jpg",
            "https://IMAGE.tmdb.org/x.jpg",
            "javascript:alert(1)",
            "https://image.tmdb.org\\@evil.example/x.jpg",
            "https://",
            "not a url",
            "//image.tmdb.org/x.jpg",
            // Accepted by a URI parser but rejected by the Firestore rules regex (verify A1):
            // keeping one would make the whole movie write fail.
            "https://image.tmdb.org:443/t/p/w185/b.jpg",
            "https://image.tmdb.org/b.jpg",
            "https://image.tmdb.org/t/p/w185/b.jpg?x=1",
            "https://image.tmdb.org/t/p/w185/b.jpg#f",
            "https://image.tmdb.org/t/p/w185/b%20c.jpg",
            "https://image.tmdb.org/t/p/w185/b~c.jpg",
            "https://image.tmdb.org",
            "https://image.tmdb.org/t/p/",
            "https://image.tmdb.org/t/p/" + "a".repeat(300) + ".jpg"
        ).forEach { assertEquals(it, false, isAllowedPosterUrl(it)) }
    }
}
