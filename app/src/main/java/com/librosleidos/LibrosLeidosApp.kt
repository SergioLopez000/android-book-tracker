package com.librosleidos

import android.app.Application
import com.librosleidos.data.firebase.FirebaseAuthGateway
import com.librosleidos.data.firebase.FirebaseAuthRemote
import com.librosleidos.di.AppContainer
import com.librosleidos.di.CloudServices

/**
 * Application entry point (task 7.1/7.2). Owns the single [AppContainer]
 * instance for the process lifetime; `MainActivity` reads it from here
 * rather than constructing its own, so the dependency graph (Room database
 * included) is assembled exactly once.
 *
 * The class is `open` and the cloud wiring goes through [cloudServices]
 * (design D9): the `e2e` build type selects a subclass through the manifest
 * (`android:name="${appClass}"`) and the Robolectric smoke tests through
 * `@Config(application = ...)`, both returning in-memory services.
 */
open class LibrosLeidosApp : Application() {

    val container: AppContainer by lazy { AppContainer(this, cloudServices()) }

    /** The real Firebase-backed services; overridden by test applications. */
    open fun cloudServices(): CloudServices =
        CloudServices(auth = FirebaseAuthGateway(FirebaseAuthRemote()))
}
