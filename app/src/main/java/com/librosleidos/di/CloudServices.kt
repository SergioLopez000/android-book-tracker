package com.librosleidos.di

import com.librosleidos.domain.port.AuthGateway
import com.librosleidos.domain.port.BookRepository

/**
 * The services that talk to (or stand in for) the cloud (design D9). The app
 * class builds them through `LibrosLeidosApp.cloudServices()`, which the `e2e`
 * build type and the Robolectric smoke app override with in-memory versions.
 *
 * [bookRepository] is `null` while books still live in the on-device Room
 * database (until the Firestore adapter lands in slice 3b): the container then
 * builds its own Room repository.
 */
class CloudServices(val auth: AuthGateway, val bookRepository: BookRepository? = null)
