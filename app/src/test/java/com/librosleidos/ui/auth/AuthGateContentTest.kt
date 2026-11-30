package com.librosleidos.ui.auth

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.AuthState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * [AuthGate] driven directly with a plain flow (spec user-auth: Cold start
 * unauthenticated, State change drives navigation; design D9).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AuthGateContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun setGate(authState: kotlinx.coroutines.flow.Flow<AuthState>) {
        composeRule.setContent {
            AuthGate(
                authState = authState,
                signedOut = { Text("SIGN IN") },
                signedIn = { uid -> Text("LIBRARY of $uid") }
            )
        }
    }

    @Test
    fun signedOutAtColdStart_showsOnlyTheSignInScreen() {
        setGate(MutableStateFlow<AuthState>(AuthState.SignedOut))

        composeRule.onNodeWithText("SIGN IN").assertExists()
        composeRule.onNodeWithText("LIBRARY of", substring = true).assertDoesNotExist()
    }

    @Test
    fun signedIn_showsOnlyTheContentForThatUser() {
        setGate(MutableStateFlow<AuthState>(AuthState.SignedIn("user-a")))

        composeRule.onNodeWithText("LIBRARY of user-a").assertExists()
        composeRule.onNodeWithText("SIGN IN").assertDoesNotExist()
    }

    @Test
    fun beforeTheFirstEmission_showsNeitherScreen() {
        setGate(MutableSharedFlow<AuthState>())

        composeRule.onNodeWithText("SIGN IN").assertDoesNotExist()
        composeRule.onNodeWithText("LIBRARY of", substring = true).assertDoesNotExist()
    }

    @Test
    fun userSwitchWithoutRestart_showsTheContentOfTheNewUser() {
        val authState = MutableStateFlow<AuthState>(AuthState.SignedIn("user-a"))
        setGate(authState)
        composeRule.onNodeWithText("LIBRARY of user-a").assertExists()

        authState.value = AuthState.SignedIn("user-b")

        composeRule.onNodeWithText("LIBRARY of user-b").assertExists()
        composeRule.onNodeWithText("LIBRARY of user-a").assertDoesNotExist()
    }

    @Test
    fun signedInThenSignedOut_returnsToTheSignInScreen() {
        val authState = MutableStateFlow<AuthState>(AuthState.SignedIn("user-a"))
        setGate(authState)

        authState.value = AuthState.SignedOut

        composeRule.onNodeWithText("SIGN IN").assertExists()
        composeRule.onNodeWithText("LIBRARY of", substring = true).assertDoesNotExist()
    }
}
