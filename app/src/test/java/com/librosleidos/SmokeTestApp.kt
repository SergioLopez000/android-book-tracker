package com.librosleidos

import com.librosleidos.di.CloudServices
import com.librosleidos.domain.model.AuthState
import com.librosleidos.e2e.InMemoryAuthGateway

/**
 * Application for Robolectric tests that launch [MainActivity] (design D9),
 * selected with `@Config(application = SmokeTestApp::class)`. Auth is a
 * controllable in-memory gateway that starts signed in; the book store stays
 * the real Room database so the smoke test still proves that graph assembles.
 */
class SmokeTestApp : LibrosLeidosApp() {

    val authGateway = InMemoryAuthGateway(initial = AuthState.SignedIn("smoke-user"))

    override fun cloudServices(): CloudServices = CloudServices(auth = authGateway)
}
