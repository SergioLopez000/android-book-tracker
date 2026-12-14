package com.librosleidos.data.firebase

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.FirebaseApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Slice 0 build spike (design D10): proves the google-services plugin turns the
 * committed placeholder `app/google-services.json` into resources that
 * [FirebaseApp] reads under Robolectric, so CI builds and tests with no secret.
 *
 * A maintainer machine may keep a real, git-ignored `app/src/debug/google-services.json`
 * that overrides the placeholder for the debug variant (#160). Outside CI these checks are
 * skipped when that happens; on CI (`CI=true`) they always run, so a real config reaching
 * the CI build still fails here.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class FirebaseSpikeTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun app(): FirebaseApp = FirebaseApp.initializeApp(context) ?: FirebaseApp.getInstance()

    private fun placeholderApp(): FirebaseApp {
        val app = app()
        if (System.getenv("CI") != "true") {
            assumeTrue(
                "a local google-services.json overrides the placeholder; checked on CI",
                app.options.projectId == PLACEHOLDER_PROJECT_ID
            )
        }
        return app
    }

    @Test
    fun initializeApp_readsThePlaceholderProjectId() {
        assertEquals(PLACEHOLDER_PROJECT_ID, placeholderApp().options.projectId)
    }

    @Test
    fun placeholderConfig_carriesNoRealLookingApiKey() {
        val options = placeholderApp().options

        assertTrue(options.apiKey.isNotBlank())
        assertFalse(options.apiKey.startsWith("AIza"))
        assertEquals("com.sergiolopez.rincondelectura", context.packageName)
    }

    private companion object {
        const val PLACEHOLDER_PROJECT_ID = "demo-libros"
    }
}
