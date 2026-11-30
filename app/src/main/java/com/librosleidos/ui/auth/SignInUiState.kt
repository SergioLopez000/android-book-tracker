package com.librosleidos.ui.auth

import com.librosleidos.domain.model.AuthFailure

/** Why the last sign-in action did not go through; the screen turns it into a message. */
enum class SignInError {
    EMPTY_FIELDS,
    INVALID_EMAIL,
    INVALID_CREDENTIALS,
    EMAIL_IN_USE,
    WEAK_PASSWORD,
    NETWORK,
    UNKNOWN
}

data class SignInUiState(
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val error: SignInError? = null
)

/** Unknown email and wrong password share one error so the form never says which is wrong. */
internal fun AuthFailure.toSignInError(): SignInError = when (this) {
    AuthFailure.InvalidCredentials, AuthFailure.UserNotFound -> SignInError.INVALID_CREDENTIALS
    AuthFailure.EmailAlreadyInUse -> SignInError.EMAIL_IN_USE
    AuthFailure.WeakPassword -> SignInError.WEAK_PASSWORD
    AuthFailure.Network -> SignInError.NETWORK
    AuthFailure.Unknown -> SignInError.UNKNOWN
}
