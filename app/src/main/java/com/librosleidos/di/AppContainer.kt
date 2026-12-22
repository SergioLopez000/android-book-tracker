package com.librosleidos.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import com.librosleidos.data.remote.ChainedMetadataSource
import com.librosleidos.data.remote.HttpUrlConnectionClient
import com.librosleidos.data.remote.OpenLibraryMetadataSource
import com.librosleidos.domain.model.AuthState
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.ListKind
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.port.AuthGateway
import com.librosleidos.domain.port.BookRepository
import com.librosleidos.domain.port.CrockfordInviteCodeGenerator
import com.librosleidos.domain.port.MovieRepository
import com.librosleidos.domain.usecase.CreateInviteUseCase
import com.librosleidos.domain.usecase.CreateListUseCase
import com.librosleidos.domain.usecase.DeleteAccountUseCase
import com.librosleidos.domain.usecase.DeleteBookUseCase
import com.librosleidos.domain.usecase.DeleteEntryUseCase
import com.librosleidos.domain.usecase.GetBookByIdUseCase
import com.librosleidos.domain.usecase.GetBooksUseCase
import com.librosleidos.domain.usecase.GetEntriesUseCase
import com.librosleidos.domain.usecase.GetEntryByIdUseCase
import com.librosleidos.domain.usecase.GetEntryStatsUseCase
import com.librosleidos.domain.usecase.JoinListUseCase
import com.librosleidos.domain.usecase.LeaveOrRemoveMemberUseCase
import com.librosleidos.domain.usecase.SaveBookUseCase
import com.librosleidos.domain.usecase.SaveMovieUseCase
import com.librosleidos.domain.usecase.SearchBookMetadataUseCase
import com.librosleidos.domain.usecase.SearchMovieMetadataUseCase
import com.librosleidos.domain.usecase.SignOutUseCase
import com.librosleidos.ui.account.DeleteAccountViewModel
import com.librosleidos.ui.account.SignOutViewModel
import com.librosleidos.ui.auth.PasswordResetViewModel
import com.librosleidos.ui.auth.SignInViewModel
import com.librosleidos.ui.edit.BookEditViewModel
import com.librosleidos.ui.list.BookListViewModel
import com.librosleidos.ui.lists.InviteViewModel
import com.librosleidos.ui.lists.JoinViewModel
import com.librosleidos.ui.lists.ListDetailViewModel
import com.librosleidos.ui.lists.ListKindViewModel
import com.librosleidos.ui.lists.ListsViewModel
import com.librosleidos.ui.movieedit.MovieEditViewModel
import com.librosleidos.ui.movies.MovieListViewModel
import com.librosleidos.ui.stats.StatsViewModel
import java.time.Clock
import kotlinx.coroutines.flow.first

/**
 * Manual `AppContainer` on `Application` + `viewModelFactory`; metadata lookup chains
 * [OpenLibraryMetadataSource] (direct) with [CloudServices.metadataFallback] (the authenticated
 * metadata-proxy callable in production, offline fake in e2e/smoke).
 */
@Suppress("TooManyFunctions")
class AppContainer(
    cloudServices: CloudServices,
    private val clock: Clock = Clock.systemDefaultZone()
) {

    /** Observable auth state that gates the navigation (design D5, D9). */
    val authGateway: AuthGateway = cloudServices.auth

    /** The book store of the cloud services (Firestore, or in memory for tests). */
    val bookRepository: BookRepository = cloudServices.bookRepository

    /** The personal movie store, apart from the books (movies-section design D6). */
    val movieRepository: MovieRepository = cloudServices.movieRepository

    /** Personal movie use cases (movies-section design D4, D13); the screens arrive in later slices. */
    val getMoviesUseCase = GetEntriesUseCase(movieRepository)
    val getMovieByIdUseCase = GetEntryByIdUseCase(movieRepository)
    val deleteMovieUseCase = DeleteEntryUseCase(movieRepository)
    val saveMovieUseCase = SaveMovieUseCase(movieRepository, clock = clock)

    private val sharedLists = cloudServices.sharedLists
    private val listBooks = cloudServices.listBooks
    private val listMovies = cloudServices.listMovies
    private val invites = cloudServices.invites
    private val accountDeletion = cloudServices.accountDeletion
    private val localCache = cloudServices.localCache

    private val httpClient = HttpUrlConnectionClient()
    private val openLibrarySource = OpenLibraryMetadataSource(httpClient)
    internal val metadataSource = ChainedMetadataSource(
        primary = openLibrarySource,
        fallback = cloudServices.metadataFallback
    )

    private val getBooksUseCase = GetBooksUseCase(bookRepository)
    private val deleteBookUseCase = DeleteBookUseCase(bookRepository)
    private val searchBookMetadataUseCase = SearchBookMetadataUseCase(metadataSource)

    /** Movie lookup over the proxy callable; the screen arrives in a later slice. */
    val searchMovieMetadataUseCase = SearchMovieMetadataUseCase(cloudServices.movieMetadata)
    private val signOutUseCase = SignOutUseCase(authGateway, localCache)

    fun signInViewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
        SignInViewModel(authGateway)
    }

    fun passwordResetViewModelFactory(initialEmail: String): ViewModelProvider.Factory =
        viewModelFactory { PasswordResetViewModel(authGateway, initialEmail) }

    fun signOutViewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
        SignOutViewModel(signOutUseCase::invoke)
    }

    /** Deletes the account of [uid], the user the signed-in content was built for. */
    fun deleteAccountViewModelFactory(uid: String): ViewModelProvider.Factory = viewModelFactory {
        val deleteAccount = DeleteAccountUseCase(accountDeletion(uid), localCache)
        DeleteAccountViewModel(deleteAccount::invoke)
    }

    fun bookListViewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
        BookListViewModel(getBooksUseCase, deleteBookUseCase)
    }

    /**
     * A null [listId] edits the personal library; otherwise the books of that list (design D12).
     * Only the personal form offers the status choice (want-to-read D12, D15): [wishlist] starts a new
     * book as want to read and [finish] opens a loaded want-to-read book as read with today from the
     * container [clock]. A list form ignores both and saves read books only.
     */
    fun bookEditViewModelFactory(
        bookId: String?,
        listId: String? = null,
        wishlist: Boolean = false,
        finish: Boolean = false
    ): ViewModelProvider.Factory = viewModelFactory {
        val personal = listId == null
        val books = if (listId == null) bookRepository else listBooks(listId)
        BookEditViewModel(
            saveBookUseCaseFor(listId, books),
            searchBookMetadataUseCase,
            GetBookByIdUseCase(books),
            bookId,
            statusEditable = personal,
            initialStatus = initialStatus(personal && wishlist),
            markFinished = personal && finish,
            clock = clock
        )
    }

    private fun initialStatus(wishlist: Boolean): EntryStatus =
        if (wishlist) EntryStatus.WISHLIST else EntryStatus.FINISHED

    /**
     * The save use case of the book form: the personal one for a null [listId]; otherwise that
     * list's, which saves read books only (want-to-read design D15, S10). [books] is the store of
     * [listId], passed by a caller that already resolved it; the use case judges a future date by the
     * container [clock], like the movie one.
     */
    internal fun saveBookUseCaseFor(
        listId: String?,
        books: BookRepository = if (listId == null) bookRepository else listBooks(listId)
    ): SaveBookUseCase = SaveBookUseCase(books, clock = clock, allowWishlist = listId == null)

    /**
     * The save use case of the movie form: the personal one for a null [listId]; otherwise that
     * list's, which saves watched movies only (want-to-read design D15, S10).
     */
    internal fun saveMovieUseCaseFor(listId: String?): SaveMovieUseCase = if (listId == null) {
        saveMovieUseCase
    } else {
        SaveMovieUseCase(listMovies(listId), clock = clock, allowWishlist = false)
    }

    /** Statistics of the personal books (reading-stats D7); no filter applies. */
    fun bookStatsViewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
        StatsViewModel(GetEntryStatsUseCase(bookRepository))
    }

    /** Statistics of the personal movies, apart from the books. */
    fun movieStatsViewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
        StatsViewModel(GetEntryStatsUseCase(movieRepository))
    }

    fun movieListViewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
        MovieListViewModel(getMoviesUseCase, deleteMovieUseCase)
    }

    /**
     * A null [movieId] adds a movie; the view model and the save use case share one [clock]. A non-null
     * [listId] edits the movies of that list (design D6, D15) instead of the personal ones. Only the
     * personal form offers the status choice: [wishlist] starts a new movie as want to watch and
     * [finish] opens a loaded want-to-watch movie as watched (want-to-read D12); a list form ignores both.
     */
    fun movieEditViewModelFactory(
        movieId: String?,
        listId: String? = null,
        wishlist: Boolean = false,
        finish: Boolean = false
    ): ViewModelProvider.Factory = viewModelFactory {
        if (listId == null) {
            MovieEditViewModel(
                saveMovieUseCase,
                getMovieByIdUseCase,
                clock,
                movieId,
                searchMovieMetadataUseCase,
                statusEditable = true,
                initialStatus = initialStatus(wishlist),
                markFinished = finish
            )
        } else {
            val movies = listMovies(listId)
            MovieEditViewModel(
                saveMovieUseCaseFor(listId),
                GetEntryByIdUseCase(movies),
                clock,
                movieId,
                searchMovieMetadataUseCase
            )
        }
    }

    fun listsViewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
        ListsViewModel(sharedLists, CreateListUseCase(sharedLists), ::currentMember)
    }

    /** The list's [kind] (resolved by [listKindViewModelFactory]) picks the book or movie stores. */
    fun listDetailViewModelFactory(
        listId: String,
        kind: ListKind = ListKind.BOOKS
    ): ViewModelProvider.Factory = viewModelFactory {
        when (kind) {
            ListKind.BOOKS -> ListDetailViewModel(
                listId = listId,
                repository = sharedLists,
                listEntries = listBooks(listId),
                personalEntries = bookRepository,
                leaveOrRemove = LeaveOrRemoveMemberUseCase(sharedLists),
                currentMember = ::currentMember
            )

            ListKind.MOVIES -> ListDetailViewModel(
                listId = listId,
                repository = sharedLists,
                listEntries = listMovies(listId),
                personalEntries = movieRepository,
                leaveOrRemove = LeaveOrRemoveMemberUseCase(sharedLists),
                currentMember = ::currentMember
            )
        }
    }

    fun listKindViewModelFactory(listId: String): ViewModelProvider.Factory = viewModelFactory {
        ListKindViewModel(listId, sharedLists)
    }

    fun inviteViewModelFactory(listId: String): ViewModelProvider.Factory = viewModelFactory {
        InviteViewModel(listId, CreateInviteUseCase(invites, CrockfordInviteCodeGenerator()))
    }

    fun joinViewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
        JoinViewModel(JoinListUseCase(invites), ::currentMember)
    }

    // Auth exposes only the uid, so members get a short generic name (profile names are a follow-up).
    private suspend fun currentMember(): Member {
        val uid = (authGateway.authState.first() as? AuthState.SignedIn)?.uid
            ?: error("No signed-in user")
        return Member(uid, "Reader ${uid.take(MEMBER_NAME_UID_CHARS)}")
    }

    private companion object {
        const val MEMBER_NAME_UID_CHARS = 4
    }
}

/**
 * Small manual factory helper (design D1: manual DI, no reflection-based
 * `ViewModelProvider.NewInstanceFactory`).
 */
private fun <VM : ViewModel> viewModelFactory(create: () -> VM): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T =
            create() as T
    }
