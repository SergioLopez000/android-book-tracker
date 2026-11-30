package com.librosleidos.ui.auth

private val EMAIL_PATTERN = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

/** Cheap format check before any request (spec user-auth: Malformed email); the server stays the authority. */
internal fun isWellFormedEmail(email: String): Boolean = EMAIL_PATTERN.matches(email)
