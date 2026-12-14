package com.librosleidos.ui.movieedit

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.usecase.FakeMovieRepository
import com.librosleidos.domain.usecase.GetEntryByIdUseCase
import com.librosleidos.domain.usecase.SaveMovieUseCase
import com.librosleidos.ui.components.SearchTopBar
import com.librosleidos.ui.components.TopBarSearchHost
import java.time.Clock
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Task 9.1: movie-entry top-bar titles "Add movie" / "Edit movie" through the top-bar host. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h2000dp")
class MovieEditRouteTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private fun show(movieId: String?) {
        val repository = FakeMovieRepository(seed = emptyList<Movie>())
        val clock = Clock.systemDefaultZone()
        val viewModel = MovieEditViewModel(
            SaveMovieUseCase(repository, clock = clock),
            GetEntryByIdUseCase(repository),
            clock,
            movieId
        )
        composeTestRule.setContent {
            val host = remember { TopBarSearchHost() }
            Column {
                SearchTopBar(title = host.title ?: "App", spec = host.current)
                MovieEditRoute(
                    viewModel = viewModel,
                    onSaveCompleted = {},
                    onCancelRequested = {},
                    searchHost = host,
                    isEdit = movieId != null
                )
            }
        }
    }

    @Test
    fun addModeShowsTheAddMovieTitle() {
        show(null)
        composeTestRule.onNodeWithText("Add movie").assertExists()
    }

    @Test
    fun editModeShowsTheEditMovieTitle() {
        show("m1")
        composeTestRule.onNodeWithText("Edit movie").assertExists()
    }
}
