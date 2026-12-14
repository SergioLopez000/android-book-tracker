package com.librosleidos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.librosleidos.di.AppContainer
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.ListKind
import com.librosleidos.domain.model.Movie
import com.librosleidos.ui.account.DeleteAccountRoute
import com.librosleidos.ui.account.DeleteAccountTags
import com.librosleidos.ui.account.ReauthPasswordPrompt
import com.librosleidos.ui.account.SignOutRoute
import com.librosleidos.ui.auth.AuthGate
import com.librosleidos.ui.auth.PasswordResetRoute
import com.librosleidos.ui.auth.SignInRoute
import com.librosleidos.ui.components.SearchTopBar
import com.librosleidos.ui.components.TopBarSearchHost
import com.librosleidos.ui.e2eRoot
import com.librosleidos.ui.edit.BookEditRoute
import com.librosleidos.ui.edit.BookEditViewModel
import com.librosleidos.ui.list.BookListRoute
import com.librosleidos.ui.list.BookListViewModel
import com.librosleidos.ui.lists.InviteRoute
import com.librosleidos.ui.lists.JoinRoute
import com.librosleidos.ui.lists.ListDetailDestination
import com.librosleidos.ui.lists.ListDetailRoute
import com.librosleidos.ui.lists.ListDetailViewModel
import com.librosleidos.ui.lists.ListsRoute
import com.librosleidos.ui.lists.ListsTags
import com.librosleidos.ui.lists.MovieListDetailRoute
import com.librosleidos.ui.movieedit.MovieEditRoute
import com.librosleidos.ui.movieedit.MovieEditViewModel
import com.librosleidos.ui.theme.RinconDeLecturaTheme

/**
 * Task 7.2 (design: "Wiring & Integration"). Launcher activity — sets the
 * Compose theme, the app title (top bar), and hosts the NavHost
 * (list <-> add <-> edit) backed by the [AppContainer] instance owned by
 * [LibrosLeidosApp]. The NavHost is gated on the auth state: signed out
 * shows only the sign-in destination (spec user-auth: Sign-In Required). Pure wiring glue (route strings, ViewModel
 * lookups, navigation callback forwarding) with no branching logic —
 * TDD-exempt scaffold, same rule as Phase 1; covered end to end by the
 * runtime-harness smoke test (task 7.3, [MainActivitySmokeTest]).
 *
 * List search D5: one [TopBarSearchHost] is passed to the routes that offer
 * search; the bar shows the resumed destination's search, or only the title.
 * Movies D12: the title is the resumed destination's registered title, else
 * the app name (no destination registers one yet).
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as LibrosLeidosApp
        app.activityHolder.attach(this)
        val appContainer = app.container
        setContent {
            RinconDeLecturaTheme {
                val searchHost = remember { TopBarSearchHost() }
                Scaffold(
                    modifier = Modifier.e2eRoot(),
                    topBar = {
                        SearchTopBar(
                            title = searchHost.title ?: stringResource(R.string.app_name),
                            spec = searchHost.current
                        )
                    }
                ) { contentPadding ->
                    Surface(modifier = Modifier.padding(contentPadding)) {
                        AuthGate(
                            authState = appContainer.authGateway.authState,
                            signedOut = { SignedOutNavHost(appContainer = appContainer) },
                            signedIn = { uid ->
                                LibrosLeidosNavHost(
                                    appContainer,
                                    uid,
                                    app.reauthPrompt,
                                    searchHost
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        (application as LibrosLeidosApp).activityHolder.release(this)
        super.onDestroy()
    }
}

// Route names of the signed-out graph (an object: top-level constants clash with detekt naming).
private object SignedOutRoutes {
    const val SIGN_IN = "sign_in"
    const val PASSWORD_RESET = "password_reset"
}

// Route name of the account deletion screen.
private object AccountRoutes {
    const val DELETE_ACCOUNT = "delete-account"
}

// Route names of the shared lists graph (an object, like SignedOutRoutes, to avoid new baseline entries).
private object ListRoutes {
    const val LISTS = "lists"
    const val ARG_LIST_ID = "listId"
    const val JOIN = "join-list"
    const val INVITE = "invite"
    const val MOVIES = "movies"
    const val ARG_MOVIE_ID = "movieId"
}

private const val ROUTE_LIST = "list"
private const val ROUTE_EDIT = "edit"
private const val ARG_BOOK_ID = "bookId"

// A null bookId means add mode (design D11: nullable StringType argument).
private fun editRoute(bookId: String?): String =
    if (bookId == null) ROUTE_EDIT else "$ROUTE_EDIT?$ARG_BOOK_ID=$bookId"

// Edit inside a list: lists/{listId}/edit with the same optional bookId argument.
private fun listEditRoute(listId: String, bookId: String?): String =
    "${ListRoutes.LISTS}/$listId/$ROUTE_EDIT" + if (bookId == null) "" else "?$ARG_BOOK_ID=$bookId"

// Edit inside a movie list: lists/{listId}/movies/edit with an optional movieId (movies-section design D15).
private fun listMovieEditRoute(listId: String, movieId: String?): String =
    "${ListRoutes.LISTS}/$listId/${ListRoutes.MOVIES}/$ROUTE_EDIT" +
        if (movieId == null) "" else "?${ListRoutes.ARG_MOVIE_ID}=$movieId"

@Composable
private fun LibrosLeidosNavHost(
    appContainer: AppContainer,
    uid: String,
    reauthPrompt: ReauthPasswordPrompt,
    searchHost: TopBarSearchHost
) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = ROUTE_LIST) {
        composable(ROUTE_LIST) {
            val viewModel: BookListViewModel =
                viewModel(factory = appContainer.bookListViewModelFactory())
            Column {
                SignOutRoute(factory = appContainer.signOutViewModelFactory())
                TextButton(
                    onClick = { navController.navigate(AccountRoutes.DELETE_ACCOUNT) },
                    modifier = Modifier.testTag(DeleteAccountTags.ENTRY_BUTTON)
                ) {
                    Text("Delete account")
                }
                TextButton(
                    onClick = { navController.navigate(ListRoutes.LISTS) },
                    modifier = Modifier.testTag(ListsTags.OPEN_BUTTON)
                ) {
                    Text("Shared lists")
                }
                BookListRoute(
                    viewModel = viewModel,
                    searchHost = searchHost,
                    onAddRequested = { navController.navigate(editRoute(null)) },
                    onBookClicked = { id -> navController.navigate(editRoute(id)) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        composable(AccountRoutes.DELETE_ACCOUNT) {
            DeleteAccountRoute(
                viewModel = viewModel(factory = appContainer.deleteAccountViewModelFactory(uid)),
                prompt = reauthPrompt,
                onCancel = { navController.popBackStack() }
            )
        }
        composable(ListRoutes.LISTS) {
            ListsRoute(
                viewModel = viewModel(factory = appContainer.listsViewModelFactory()),
                onOpen = { id -> navController.navigate("${ListRoutes.LISTS}/$id") },
                onJoinRequested = { navController.navigate(ListRoutes.JOIN) }
            )
        }
        composable(ListRoutes.JOIN) {
            JoinRoute(
                viewModel = viewModel(factory = appContainer.joinViewModelFactory()),
                onJoined = { id ->
                    navController.navigate("${ListRoutes.LISTS}/$id") {
                        popUpTo(ListRoutes.JOIN) { inclusive = true }
                    }
                }
            )
        }
        composable(
            route = "${ListRoutes.LISTS}/{${ListRoutes.ARG_LIST_ID}}/${ListRoutes.INVITE}",
            arguments = listOf(navArgument(ListRoutes.ARG_LIST_ID) { type = NavType.StringType })
        ) { backStackEntry ->
            val listId = requireNotNull(backStackEntry.arguments?.getString(ListRoutes.ARG_LIST_ID))
            InviteRoute(
                viewModel = viewModel(factory = appContainer.inviteViewModelFactory(listId))
            )
        }
        composable(
            route = "${ListRoutes.LISTS}/{${ListRoutes.ARG_LIST_ID}}",
            arguments = listOf(navArgument(ListRoutes.ARG_LIST_ID) { type = NavType.StringType })
        ) { backStackEntry ->
            val listId = requireNotNull(backStackEntry.arguments?.getString(ListRoutes.ARG_LIST_ID))
            val onInvite: () -> Unit = {
                navController.navigate("${ListRoutes.LISTS}/$listId/${ListRoutes.INVITE}")
            }
            val onLeft: () -> Unit = {
                navController.popBackStack(ListRoutes.LISTS, inclusive = false)
            }
            ListDetailDestination(
                kindViewModel = viewModel(factory = appContainer.listKindViewModelFactory(listId)),
                bookDetail = {
                    ListDetailRoute(
                        viewModel = viewModel<ListDetailViewModel<Book>>(
                            key = "list_${listId}_books",
                            factory = appContainer.listDetailViewModelFactory(
                                listId,
                                ListKind.BOOKS
                            )
                        ),
                        onAddBook = { navController.navigate(listEditRoute(listId, null)) },
                        onBookClicked = { id -> navController.navigate(listEditRoute(listId, id)) },
                        onLeft = onLeft,
                        searchHost = searchHost,
                        onInviteRequested = onInvite
                    )
                },
                movieDetail = {
                    MovieListDetailRoute(
                        viewModel = viewModel<ListDetailViewModel<Movie>>(
                            key = "list_${listId}_movies",
                            factory = appContainer.listDetailViewModelFactory(
                                listId,
                                ListKind.MOVIES
                            )
                        ),
                        onAddMovie = { navController.navigate(listMovieEditRoute(listId, null)) },
                        onMovieClicked = { id ->
                            navController.navigate(listMovieEditRoute(listId, id))
                        },
                        onLeft = onLeft,
                        searchHost = searchHost,
                        onInviteRequested = onInvite
                    )
                }
            )
        }
        composable(
            route =
                "${ListRoutes.LISTS}/{${ListRoutes.ARG_LIST_ID}}/${ListRoutes.MOVIES}/$ROUTE_EDIT" +
                    "?${ListRoutes.ARG_MOVIE_ID}={${ListRoutes.ARG_MOVIE_ID}}",
            arguments = listOf(
                navArgument(ListRoutes.ARG_LIST_ID) { type = NavType.StringType },
                navArgument(ListRoutes.ARG_MOVIE_ID) {
                    type = NavType.StringType
                    nullable = true
                }
            )
        ) { backStackEntry ->
            val listId = requireNotNull(backStackEntry.arguments?.getString(ListRoutes.ARG_LIST_ID))
            val movieId = backStackEntry.arguments?.getString(ListRoutes.ARG_MOVIE_ID)
            MovieEditRoute(
                viewModel = viewModel<MovieEditViewModel>(
                    factory = appContainer.movieEditViewModelFactory(movieId, listId)
                ),
                onSaveCompleted = { navController.popBackStack() },
                onCancelRequested = { navController.popBackStack() }
            )
        }
        composable(
            route = "${ListRoutes.LISTS}/{${ListRoutes.ARG_LIST_ID}}/$ROUTE_EDIT" +
                "?$ARG_BOOK_ID={$ARG_BOOK_ID}",
            arguments = listOf(
                navArgument(ListRoutes.ARG_LIST_ID) { type = NavType.StringType },
                navArgument(ARG_BOOK_ID) {
                    type = NavType.StringType
                    nullable = true
                }
            )
        ) { backStackEntry ->
            val listId = requireNotNull(backStackEntry.arguments?.getString(ListRoutes.ARG_LIST_ID))
            val bookId = backStackEntry.arguments?.getString(ARG_BOOK_ID)
            BookEditRoute(
                viewModel = viewModel<BookEditViewModel>(
                    factory = appContainer.bookEditViewModelFactory(bookId, listId)
                ),
                onSaveCompleted = { navController.popBackStack() },
                onCancelRequested = { navController.popBackStack() }
            )
        }
        composable(
            route = "$ROUTE_EDIT?$ARG_BOOK_ID={$ARG_BOOK_ID}",
            arguments = listOf(
                navArgument(ARG_BOOK_ID) {
                    type = NavType.StringType
                    nullable = true
                }
            )
        ) { backStackEntry ->
            val bookId = backStackEntry.arguments?.getString(ARG_BOOK_ID)
            val viewModel: BookEditViewModel = viewModel(
                factory = appContainer.bookEditViewModelFactory(bookId)
            )
            BookEditRoute(
                viewModel = viewModel,
                onSaveCompleted = { navController.popBackStack() },
                onCancelRequested = { navController.popBackStack() }
            )
        }
    }
}

@Composable
private fun SignedOutNavHost(appContainer: AppContainer) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = SignedOutRoutes.SIGN_IN) {
        composable(SignedOutRoutes.SIGN_IN) {
            SignInRoute(
                factory = appContainer.signInViewModelFactory(),
                onForgotPasswordRequested = {
                    navController.navigate(SignedOutRoutes.PASSWORD_RESET)
                }
            )
        }
        composable(SignedOutRoutes.PASSWORD_RESET) {
            PasswordResetRoute(
                factory = appContainer.passwordResetViewModelFactory(initialEmail = ""),
                onBackRequested = { navController.popBackStack() }
            )
        }
    }
}
