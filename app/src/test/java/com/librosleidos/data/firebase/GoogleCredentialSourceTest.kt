package com.librosleidos.data.firebase

import com.librosleidos.domain.model.AuthFailure
import com.librosleidos.domain.model.AuthResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [GoogleCredentialSource] with a fake credential provider (spec user-auth:
 * Google Sign-In succeeds / cancelled / fails): the Google ID token is handed
 * to Firebase, a dismissed chooser is not an error, a provider error is.
 */
class GoogleCredentialSourceTest {

    private val remote = FakeAuthRemote()

    private fun sourceWith(
        outcome: GoogleTokenResult
    ): Pair<GoogleCredentialSource, FakeGoogleProvider> {
        val provider = FakeGoogleProvider(outcome)
        return GoogleCredentialSource(provider, remote) to provider
    }

    @Test
    fun token_isPassedToFirebaseAndSucceeds() = runTest {
        val (source, _) = sourceWith(GoogleTokenResult.Token("id-token-1"))

        assertEquals(AuthResult.Success, source.signIn())
        assertEquals(listOf("google:id-token-1"), remote.calls)
    }

    @Test
    fun differentToken_isPassedThrough_andFirebaseFailureIsReturned() = runTest {
        remote.result = AuthResult.Failure(AuthFailure.Network)
        val (source, _) = sourceWith(GoogleTokenResult.Token("id-token-2"))

        assertEquals(AuthResult.Failure(AuthFailure.Network), source.signIn())
        assertEquals(listOf("google:id-token-2"), remote.calls)
    }

    @Test
    fun userCancel_isNotAnErrorAndFirebaseIsNotCalled() = runTest {
        val (source, _) = sourceWith(GoogleTokenResult.Cancelled)

        assertEquals(AuthResult.Cancelled, source.signIn())
        assertTrue(remote.calls.isEmpty())
    }

    @Test
    fun repeatedCancel_staysACancelWithNoFirebaseCall() = runTest {
        val (source, provider) = sourceWith(GoogleTokenResult.Cancelled)

        repeat(3) { assertEquals(AuthResult.Cancelled, source.signIn()) }
        assertEquals(3, provider.requests)
        assertTrue(remote.calls.isEmpty())
    }

    @Test
    fun providerFailure_isAnErrorAndFirebaseIsNotCalled() = runTest {
        val (source, _) = sourceWith(GoogleTokenResult.Failed)

        assertEquals(AuthResult.Failure(AuthFailure.Unknown), source.signIn())
        assertTrue(remote.calls.isEmpty())
    }
}
