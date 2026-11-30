package com.librosleidos.data.firebase

import app.cash.turbine.test
import com.librosleidos.domain.model.AuthFailure
import com.librosleidos.domain.model.AuthResult
import com.librosleidos.domain.model.AuthState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * [FirebaseAuthGateway] over a fake [AuthRemote] (design D1, D5; spec
 * user-auth: Observable Auth State, Session Persistence). The fake mimics the
 * Firebase listener contract: the registered listener is invoked at once with
 * the current user, then on every change.
 */
class FirebaseAuthGatewayTest {

    private fun gatewayOver(
        remote: AuthRemote,
        google: GoogleCredentialProvider = FakeGoogleProvider()
    ) = FirebaseAuthGateway(remote, GoogleCredentialSource(google, remote))

    @Test
    fun authState_emitsSignedOutThenSignedIn() = runTest {
        val remote = FakeAuthRemote(initialUid = null)
        val gateway = gatewayOver(remote)

        gateway.authState.test {
            assertEquals(AuthState.SignedOut, awaitItem())
            remote.change("uid-1")
            assertEquals(AuthState.SignedIn("uid-1"), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun authState_replaysTheCurrentStateToANewCollector() = runTest {
        val remote = FakeAuthRemote(initialUid = "uid-persisted")
        val gateway = gatewayOver(remote)

        gateway.authState.test {
            assertEquals(AuthState.SignedIn("uid-persisted"), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        remote.change("uid-2")
        gateway.authState.test {
            assertEquals(AuthState.SignedIn("uid-2"), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun authState_reactsToSignOut() = runTest {
        val remote = FakeAuthRemote(initialUid = "uid-1")
        val gateway = gatewayOver(remote)

        gateway.authState.test {
            assertEquals(AuthState.SignedIn("uid-1"), awaitItem())
            gateway.signOut()
            assertEquals(AuthState.SignedOut, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun authState_switchesUserWithoutPassingThroughASignedOutStateOfItsOwn() = runTest {
        val remote = FakeAuthRemote(initialUid = "uid-a")
        val gateway = gatewayOver(remote)

        gateway.authState.test {
            assertEquals(AuthState.SignedIn("uid-a"), awaitItem())
            remote.change("uid-b")
            assertEquals(AuthState.SignedIn("uid-b"), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun authState_dropsConsecutiveDuplicates() = runTest {
        val remote = FakeAuthRemote(initialUid = "uid-1")
        val gateway = gatewayOver(remote)

        gateway.authState.test {
            assertEquals(AuthState.SignedIn("uid-1"), awaitItem())
            remote.change("uid-1")
            remote.change("uid-2")
            assertEquals(AuthState.SignedIn("uid-2"), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun authState_unregistersTheListenerWhenTheCollectorIsCancelled() = runTest {
        val remote = FakeAuthRemote(initialUid = null)
        val gateway = gatewayOver(remote)

        gateway.authState.test {
            awaitItem()
            assertEquals(1, remote.listenerCount)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, remote.listenerCount)
    }

    @Test
    fun emailFlows_delegateToTheRemoteAndReturnItsResult() = runTest {
        val remote = FakeAuthRemote()
        val gateway = gatewayOver(remote)

        assertEquals(AuthResult.Success, gateway.signInWithEmail("a@b.co", "pw"))
        remote.result = AuthResult.Failure(AuthFailure.EmailAlreadyInUse)
        assertEquals(remote.result, gateway.register("c@d.co", "pw2"))
        assertEquals(remote.result, gateway.sendPasswordReset("e@f.co"))
        assertEquals(
            listOf("signIn:a@b.co:pw", "register:c@d.co:pw2", "reset:e@f.co"),
            remote.calls
        )
    }

    @Test
    fun signInWithGoogle_runsTheCredentialSourceAgainstTheRemote() = runTest {
        val remote = FakeAuthRemote()
        val gateway = gatewayOver(remote, FakeGoogleProvider(GoogleTokenResult.Token("tok")))

        assertEquals(AuthResult.Success, gateway.signInWithGoogle())
        assertEquals(listOf("google:tok"), remote.calls)
    }
}
