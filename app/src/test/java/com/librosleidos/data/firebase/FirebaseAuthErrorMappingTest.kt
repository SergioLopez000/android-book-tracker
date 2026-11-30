package com.librosleidos.data.firebase

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.librosleidos.domain.model.AuthFailure
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * SDK exception to [AuthFailure] mapping used by [FirebaseAuthRemote]. Runs under
 * Robolectric because the SDK exceptions call `TextUtils`.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class FirebaseAuthErrorMappingTest {

    @Test
    fun networkError_mapsToNetwork() {
        assertEquals(AuthFailure.Network, FirebaseNetworkException("offline").toAuthFailure())
    }

    @Test
    fun weakPassword_mapsToWeakPassword_notToInvalidCredentials() {
        val error = FirebaseAuthWeakPasswordException("ERROR_WEAK_PASSWORD", "weak", "too short")

        assertEquals(AuthFailure.WeakPassword, error.toAuthFailure())
    }

    @Test
    fun invalidCredentials_mapsToInvalidCredentials() {
        val error = FirebaseAuthInvalidCredentialsException("ERROR_INVALID_CREDENTIAL", "bad")

        assertEquals(AuthFailure.InvalidCredentials, error.toAuthFailure())
    }

    @Test
    fun existingAccount_mapsToEmailAlreadyInUse() {
        val error = FirebaseAuthUserCollisionException("ERROR_EMAIL_ALREADY_IN_USE", "taken")

        assertEquals(AuthFailure.EmailAlreadyInUse, error.toAuthFailure())
    }

    @Test
    fun unknownUser_mapsToUserNotFound() {
        val error = FirebaseAuthInvalidUserException("ERROR_USER_NOT_FOUND", "no user")

        assertEquals(AuthFailure.UserNotFound, error.toAuthFailure())
    }

    @Test
    fun anythingElse_mapsToUnknown() {
        assertEquals(AuthFailure.Unknown, IllegalStateException("boom").toAuthFailure())
    }
}
