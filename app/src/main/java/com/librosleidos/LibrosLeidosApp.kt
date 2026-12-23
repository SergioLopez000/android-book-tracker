package com.librosleidos

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.google.firebase.appcheck.FirebaseAppCheck
import com.librosleidos.data.firebase.CredentialManagerGoogleProvider
import com.librosleidos.data.firebase.FirebaseAccountDeletion
import com.librosleidos.data.firebase.FirebaseAuthGateway
import com.librosleidos.data.firebase.FirebaseAuthRemote
import com.librosleidos.data.firebase.FirebaseMetadataCallable
import com.librosleidos.data.firebase.FirebaseReauthRemote
import com.librosleidos.data.firebase.FirestoreAccountRemote
import com.librosleidos.data.firebase.FirestoreBookRepository
import com.librosleidos.data.firebase.FirestoreBooksRemote
import com.librosleidos.data.firebase.FirestoreInvites
import com.librosleidos.data.firebase.FirestoreInvitesRemote
import com.librosleidos.data.firebase.FirestoreListsRemote
import com.librosleidos.data.firebase.FirestoreLocalCache
import com.librosleidos.data.firebase.FirestoreMovieRepository
import com.librosleidos.data.firebase.FirestoreMoviesRemote
import com.librosleidos.data.firebase.FirestoreSharedListRepository
import com.librosleidos.data.firebase.GoogleCredentialSource
import com.librosleidos.data.firebase.PersistentFirestore
import com.librosleidos.data.firebase.ProviderReauthenticator
import com.librosleidos.data.firebase.UidScopedBookRepository
import com.librosleidos.data.firebase.UidScopedEntryRepository
import com.librosleidos.data.firebase.UidScopedInviteRepository
import com.librosleidos.data.firebase.UidScopedSharedListRepository
import com.librosleidos.data.firebase.appCheckProviderFactory
import com.librosleidos.data.remote.CallableMetadataSource
import com.librosleidos.data.remote.CallableMovieMetadataSource
import com.librosleidos.data.remote.imageHttpClient
import com.librosleidos.di.ActivityHolder
import com.librosleidos.di.AppContainer
import com.librosleidos.di.CloudServices
import com.librosleidos.ui.account.ReauthPasswordPrompt
import java.time.Clock

/**
 * Application entry point (task 7.1/7.2). Owns the single [AppContainer]
 * instance for the process lifetime; `MainActivity` reads it from here
 * rather than constructing its own, so the dependency graph is assembled
 * exactly once.
 *
 * The class is `open` and the cloud wiring goes through [cloudServices]
 * (design D9): the `e2e` build type selects a subclass through the manifest
 * (`android:name="${appClass}"`) and the Robolectric smoke tests through
 * `@Config(application = ...)`, both returning in-memory services.
 */
open class LibrosLeidosApp :
    Application(),
    SingletonImageLoader.Factory {

    /** Coil's process-wide loader: no cross-host redirect for TMDB posters ([imageHttpClient]). */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(
                    OkHttpNetworkFetcherFactory(callFactory = {
                        imageHttpClient("image.tmdb.org")
                    })
                )
            }
            .build()

    /** The foreground activity, needed by the Google account chooser. */
    val activityHolder = ActivityHolder()

    /** The password dialog that reauthentication shows before an email account is deleted. */
    val reauthPrompt = ReauthPasswordPrompt()

    val container: AppContainer by lazy { AppContainer(cloudServices(), clock()) }

    /** The clock that dates saves and prefills today; overridden by test applications. */
    open fun clock(): Clock = Clock.systemDefaultZone()

    /** The real Firebase-backed services; overridden by test applications. */
    open fun cloudServices(): CloudServices {
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(appCheckProviderFactory())
        val remote = FirebaseAuthRemote()
        val googleProvider = CredentialManagerGoogleProvider(
            serverClientId = getString(R.string.default_web_client_id),
            activityContext = { activityHolder.current }
        )
        val auth = FirebaseAuthGateway(remote, GoogleCredentialSource(googleProvider, remote))
        val firestore = PersistentFirestore()
        val booksRemote = FirestoreBooksRemote(firestore)
        val moviesRemote = FirestoreMoviesRemote(firestore)
        val listsRemote = FirestoreListsRemote(firestore)
        val listsFor = { uid: String ->
            FirestoreSharedListRepository(listsRemote, booksRemote, uid, moviesRemote)
        }
        val invitesRemote = FirestoreInvitesRemote(firestore)
        val accountRemote = FirestoreAccountRemote(firestore)
        val reauthenticator =
            ProviderReauthenticator(FirebaseReauthRemote(), googleProvider, reauthPrompt)
        return CloudServices(
            auth = auth,
            localCache = FirestoreLocalCache(firestore),
            bookRepository = UidScopedBookRepository(auth.authState) { uid ->
                FirestoreBookRepository(booksRemote, "users/$uid/books")
            },
            movieRepository = UidScopedEntryRepository(auth.authState) { uid ->
                FirestoreMovieRepository(moviesRemote, "users/$uid/movies")
            },
            sharedLists = UidScopedSharedListRepository(auth.authState, listsFor),
            invites = UidScopedInviteRepository(auth.authState) { uid ->
                FirestoreInvites(invitesRemote, uid)
            },
            accountDeletion = { uid ->
                FirebaseAccountDeletion(accountRemote, listsRemote, uid, reauthenticator)
            },
            listBooks = { listId ->
                UidScopedBookRepository(auth.authState) { uid ->
                    listsFor(uid).bookRepositoryFor(listId)
                }
            },
            listMovies = { listId ->
                UidScopedEntryRepository(auth.authState) { uid ->
                    listsFor(uid).movieRepositoryFor(listId)
                }
            },
            metadataFallback = CallableMetadataSource(
                FirebaseMetadataCallable(FirebaseMetadataCallable.BOOK_CALLABLE),
                auth
            ),
            movieMetadata = CallableMovieMetadataSource(
                FirebaseMetadataCallable(FirebaseMetadataCallable.MOVIE_CALLABLE),
                auth
            )
        )
    }
}
