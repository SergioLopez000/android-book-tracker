package com.librosleidos.di

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.FirebaseApp
import com.librosleidos.E2eApp
import com.librosleidos.LibrosLeidosApp
import com.librosleidos.data.firebase.FirestoreLocalCache
import com.librosleidos.data.firebase.UidScopedBookRepository
import com.librosleidos.e2e.InMemoryBookRepository
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Specs cloud-book-sync "Storage Behind a Port" and e2e-testing "Test-Only
 * In-Memory Wiring"; design D9: the production application wires the Firestore
 * repository, while the e2e application keeps the in-memory one.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = LibrosLeidosApp::class)
class AppContainerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun initFirebase() {
        // On a device FirebaseInitProvider does this before Application.onCreate.
        FirebaseApp.initializeApp(context)
    }

    @Test
    fun `the default container stores books in Firestore, scoped to the signed in user`() {
        val app = context as LibrosLeidosApp

        val container = AppContainer(context, app.cloudServices())

        assertTrue(container.bookRepository is UidScopedBookRepository)
    }

    @Test
    fun `the default services clear the Firestore cache on sign-out`() {
        val app = context as LibrosLeidosApp

        assertTrue(app.cloudServices().localCache is FirestoreLocalCache)
    }

    @Test
    fun `the e2e services still wire the in-memory repository`() {
        val container = AppContainer(context, E2eApp().cloudServices())

        assertTrue(container.bookRepository is InMemoryBookRepository)
    }
}
