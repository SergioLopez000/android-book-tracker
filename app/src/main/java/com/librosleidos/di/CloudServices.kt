package com.librosleidos.di

import com.librosleidos.domain.port.AccountDeletion
import com.librosleidos.domain.port.AuthGateway
import com.librosleidos.domain.port.BookMetadataSource
import com.librosleidos.domain.port.BookRepository
import com.librosleidos.domain.port.InviteRepository
import com.librosleidos.domain.port.LocalCache
import com.librosleidos.domain.port.MovieMetadataSource
import com.librosleidos.domain.port.MovieRepository
import com.librosleidos.domain.port.SharedListRepository

/**
 * The services that talk to (or stand in for) the cloud (design D9). The app
 * class builds them through `LibrosLeidosApp.cloudServices()`, which the `e2e`
 * build type and the Robolectric smoke app override with in-memory versions.
 *
 * [bookRepository] is the book store (Firestore, or in memory for tests),
 * [movieRepository] the personal movie store, apart from the books (movies-section design D6),
 * [sharedLists] the shared-list store, [listBooks] the book store of one list
 * (design D12), [listMovies] the movie store of one list (movies-section design D6), [invites] the invite codes (design D13), [accountDeletion] the deletion steps for a user id
 * (design D1) and [localCache] is what sign-out clears (design D6).
 */
@Suppress("LongParameterList")
class CloudServices(
    val auth: AuthGateway,
    val bookRepository: BookRepository,
    val movieRepository: MovieRepository,
    val sharedLists: SharedListRepository,
    val listBooks: (listId: String) -> BookRepository,
    val listMovies: (listId: String) -> MovieRepository,
    val invites: InviteRepository,
    val accountDeletion: (uid: String) -> AccountDeletion,
    val localCache: LocalCache,
    val metadataFallback: BookMetadataSource,
    val movieMetadata: MovieMetadataSource
)
