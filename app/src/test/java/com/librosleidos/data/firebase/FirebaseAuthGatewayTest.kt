package com.librosleidos.data.firebase

import app.cash.turbine.test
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

    private class FakeAuthRemote(initialUid: String?) : AuthRemote {
        private var uid: String? = initialUid
        private val listeners = mutableListOf<(String?) -> Unit>()

        val listenerCount: Int get() = listeners.size

        override fun addAuthStateListener(listener: (String?) -> Unit): AutoCloseable {
            listeners += listener
            listener(uid)
            return AutoCloseable { listeners -= listener }
        }

        override suspend fun signOut() = change(null)

        fun change(newUid: String?) {
            uid = newUid
            listeners.toList().forEach { it(newUid) }
        }
    }

    @Test
    fun authState_emitsSignedOutThenSignedIn() = runTest {
        val remote = FakeAuthRemote(initialUid = null)
        val gateway = FirebaseAuthGateway(remote)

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
        val gateway = FirebaseAuthGateway(remote)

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
        val gateway = FirebaseAuthGateway(remote)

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
        val gateway = FirebaseAuthGateway(remote)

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
        val gateway = FirebaseAuthGateway(remote)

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
        val gateway = FirebaseAuthGateway(remote)

        gateway.authState.test {
            awaitItem()
            assertEquals(1, remote.listenerCount)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, remote.listenerCount)
    }
}
