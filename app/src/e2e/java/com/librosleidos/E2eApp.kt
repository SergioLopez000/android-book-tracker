package com.librosleidos

import com.librosleidos.di.CloudServices
import com.librosleidos.e2e.InMemoryAccountDeletion
import com.librosleidos.e2e.InMemoryAuthGateway
import com.librosleidos.e2e.InMemoryBookRepository
import com.librosleidos.e2e.InMemoryInviteRepository
import com.librosleidos.e2e.InMemoryLocalCache
import com.librosleidos.e2e.InMemorySharedListRepository

/**
 * Application of the `e2e` build type only (design D9), selected through
 * `android:name="${appClass}"`. Swaps the cloud graph for in-memory services so
 * the Appium suite runs offline, signed in as a synthetic user, with no
 * Firebase traffic.
 */
class E2eApp : LibrosLeidosApp() {

    override fun cloudServices(): CloudServices {
        val books = InMemoryBookRepository()
        val lists = InMemorySharedListRepository()
        val auth = InMemoryAuthGateway()
        return CloudServices(
            auth = auth,
            bookRepository = books,
            sharedLists = lists,
            listBooks = lists::booksOf,
            invites = InMemoryInviteRepository(lists),
            accountDeletion = { InMemoryAccountDeletion(auth) },
            localCache = InMemoryLocalCache(books)
        )
    }
}
