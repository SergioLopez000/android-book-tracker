package com.librosleidos.domain.model

/**
 * Who is using the app right now (spec user-auth: Observable Auth State).
 * A plain domain type: no Firebase user object leaks past the adapter.
 */
sealed interface AuthState {
    data object SignedOut : AuthState
    data class SignedIn(val uid: String) : AuthState
}
