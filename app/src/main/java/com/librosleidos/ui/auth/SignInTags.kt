package com.librosleidos.ui.auth

/**
 * Stable test tags for the sign-in destination (`<screen>_<element>`,
 * snake_case), shared by the screen and its tests.
 */
object SignInTags {
    const val SCREEN = "sign_in_screen"
    const val GOOGLE_BUTTON = "sign_in_google_button"
    const val EMAIL_FIELD = "sign_in_email_field"
    const val PASSWORD_FIELD = "sign_in_password_field"
    const val SIGN_IN_BUTTON = "sign_in_submit_button"
    const val REGISTER_BUTTON = "sign_in_register_button"
    const val FORGOT_PASSWORD_LINK = "sign_in_forgot_password_link"
    const val ERROR = "sign_in_error"
    const val LOADING = "sign_in_loading"
}

/** Stable test tags for the password reset destination. */
object PasswordResetTags {
    const val SCREEN = "password_reset_screen"
    const val EMAIL_FIELD = "password_reset_email_field"
    const val SEND_BUTTON = "password_reset_send_button"
    const val BACK_BUTTON = "password_reset_back_button"
    const val CONFIRMATION = "password_reset_confirmation"
    const val ERROR = "password_reset_error"
    const val LOADING = "password_reset_loading"
}
