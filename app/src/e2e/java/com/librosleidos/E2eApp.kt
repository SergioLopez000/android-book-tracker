package com.librosleidos

import com.librosleidos.di.CloudServices
import com.librosleidos.e2e.InMemoryAuthGateway
import com.librosleidos.e2e.InMemoryBookRepository

/**
 * Application of the `e2e` build type only (design D9), selected through
 * `android:name="${appClass}"`. Swaps the cloud graph for in-memory services so
 * the Appium suite runs offline, signed in as a synthetic user, with no
 * Firebase traffic.
 */
class E2eApp : LibrosLeidosApp() {

    override fun cloudServices(): CloudServices = CloudServices(
        auth = InMemoryAuthGateway(),
        bookRepository = InMemoryBookRepository()
    )
}
