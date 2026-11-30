package com.librosleidos.domain.model

/** Why an authentication request failed (spec user-auth). No Firebase types leak past the adapter. */
enum class AuthFailure {
    InvalidCredentials,
    UserNotFound,
    EmailAlreadyInUse,
    WeakPassword,
    Network,
    Unknown
}

/**
 * Outcome of an authentication request. [Cancelled] means the user dismissed
 * the Google account chooser: it is not an error (spec user-auth: Google
 * sign-in cancelled).
 */
sealed interface AuthResult {
    data object Success : AuthResult
    data object Cancelled : AuthResult
    data class Failure(val reason: AuthFailure) : AuthResult
}
