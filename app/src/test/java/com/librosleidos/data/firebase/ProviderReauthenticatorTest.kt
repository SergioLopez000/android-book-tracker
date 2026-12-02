package com.librosleidos.data.firebase

import com.librosleidos.domain.model.AuthFailure
import com.librosleidos.domain.model.AuthResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Spec account-deletion "Recent Authentication Before Any Deletion": reauthenticate with the user's provider. */
class ProviderReauthenticatorTest {

    private class FakeReauthRemote(
        var method: ReauthMethod,
        var result: AuthResult = AuthResult.Success
    ) : ReauthRemote {
        val calls = mutableListOf<String>()

        override fun method(): ReauthMethod = method

        override suspend fun withPassword(email: String, password: String): AuthResult {
            calls += "password:$email:$password"
            return result
        }

        override suspend fun withGoogleIdToken(idToken: String): AuthResult {
            calls += "google:$idToken"
            return result
        }
    }

    private var typed: String? = "secret"
    private val asked = mutableListOf<String>()
    private var token: GoogleTokenResult = GoogleTokenResult.Token("tok")

    private fun reauthenticator(remote: ReauthRemote) = ProviderReauthenticator(
        remote = remote,
        google = { token },
        password = { email ->
            asked += email
            typed
        }
    )

    @Test
    fun `a password account asks for the password and reauthenticates with it`() = runTest {
        val remote = FakeReauthRemote(ReauthMethod.Password("a@b.c"))

        val result = reauthenticator(remote).reauthenticate()

        assertEquals(AuthResult.Success, result)
        assertEquals(listOf("a@b.c"), asked)
        assertEquals(listOf("password:a@b.c:secret"), remote.calls)
    }

    @Test
    fun `dismissing the password prompt is a decline and nothing is sent`() = runTest {
        typed = null
        val remote = FakeReauthRemote(ReauthMethod.Password("a@b.c"))

        val result = reauthenticator(remote).reauthenticate()

        assertEquals(AuthResult.Cancelled, result)
        assertEquals(emptyList<String>(), remote.calls)
    }

    @Test
    fun `a wrong password is reported as a failure`() = runTest {
        val remote = FakeReauthRemote(
            ReauthMethod.Password("a@b.c"),
            AuthResult.Failure(AuthFailure.InvalidCredentials)
        )

        assertEquals(
            AuthResult.Failure(AuthFailure.InvalidCredentials),
            reauthenticator(remote).reauthenticate()
        )
    }

    @Test
    fun `a Google account reauthenticates with a fresh Google token`() = runTest {
        val remote = FakeReauthRemote(ReauthMethod.Google)

        val result = reauthenticator(remote).reauthenticate()

        assertEquals(AuthResult.Success, result)
        assertEquals(listOf("google:tok"), remote.calls)
        assertEquals(emptyList<String>(), asked)
    }

    @Test
    fun `dismissing the Google chooser is a decline`() = runTest {
        token = GoogleTokenResult.Cancelled
        val remote = FakeReauthRemote(ReauthMethod.Google)

        assertEquals(AuthResult.Cancelled, reauthenticator(remote).reauthenticate())
        assertEquals(emptyList<String>(), remote.calls)
    }

    @Test
    fun `a Google chooser error is a failure`() = runTest {
        token = GoogleTokenResult.Failed

        assertEquals(
            AuthResult.Failure(AuthFailure.Unknown),
            reauthenticator(FakeReauthRemote(ReauthMethod.Google)).reauthenticate()
        )
    }

    @Test
    fun `an unsupported provider is a failure and nothing is sent`() = runTest {
        val remote = FakeReauthRemote(ReauthMethod.Unsupported)

        assertEquals(
            AuthResult.Failure(AuthFailure.Unknown),
            reauthenticator(remote).reauthenticate()
        )
        assertEquals(emptyList<String>(), remote.calls)
    }
}
