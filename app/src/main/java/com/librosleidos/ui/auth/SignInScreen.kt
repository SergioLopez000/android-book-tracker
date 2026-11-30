package com.librosleidos.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

/**
 * Sign-in destination (spec user-auth: Sign-In Required, Email and Password
 * Sign-In, Google Sign-In). Stateless: [SignInRoute] binds the ViewModel. It is
 * the only screen an unauthenticated user can reach besides password reset.
 */
@Composable
fun SignInScreen(
    state: SignInUiState,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onSignInRequested: () -> Unit,
    onRegisterRequested: () -> Unit,
    onGoogleSignInRequested: () -> Unit,
    onForgotPasswordRequested: () -> Unit,
    modifier: Modifier = Modifier
) {
    val idle = !state.isLoading
    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag(SignInTags.SCREEN)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Sign in to continue", style = MaterialTheme.typography.headlineSmall)
        OutlinedButton(
            onClick = onGoogleSignInRequested,
            enabled = idle,
            modifier = Modifier.fillMaxWidth().testTag(SignInTags.GOOGLE_BUTTON)
        ) { Text("Continue with Google") }

        OutlinedTextField(
            value = state.email,
            onValueChange = onEmailChanged,
            modifier = Modifier.fillMaxWidth().testTag(SignInTags.EMAIL_FIELD),
            label = { Text("Email") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
        )
        OutlinedTextField(
            value = state.password,
            onValueChange = onPasswordChanged,
            modifier = Modifier.fillMaxWidth().testTag(SignInTags.PASSWORD_FIELD),
            label = { Text("Password") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
        )
        state.error?.let {
            Text(
                text = it.message(),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag(SignInTags.ERROR)
            )
        }
        if (state.isLoading) {
            CircularProgressIndicator(modifier = Modifier.testTag(SignInTags.LOADING))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onSignInRequested,
                enabled = idle,
                modifier = Modifier.testTag(SignInTags.SIGN_IN_BUTTON)
            ) { Text("Sign in") }
            OutlinedButton(
                onClick = onRegisterRequested,
                enabled = idle,
                modifier = Modifier.testTag(SignInTags.REGISTER_BUTTON)
            ) { Text("Create account") }
        }
        TextButton(
            onClick = onForgotPasswordRequested,
            modifier = Modifier.testTag(SignInTags.FORGOT_PASSWORD_LINK)
        ) { Text("Forgot your password?") }
    }
}

/** User-facing text for a failed sign-in; invalid credentials never say which field is wrong. */
private fun SignInError.message(): String = when (this) {
    SignInError.EMPTY_FIELDS -> "Enter your email and password."
    SignInError.INVALID_EMAIL -> "Enter a valid email address."
    SignInError.INVALID_CREDENTIALS -> "Incorrect email or password."
    SignInError.EMAIL_IN_USE -> "An account with this email already exists."
    SignInError.WEAK_PASSWORD -> "Choose a stronger password."
    SignInError.NETWORK -> "No connection. Check your network and try again."
    SignInError.UNKNOWN -> "Something went wrong. Try again."
}
