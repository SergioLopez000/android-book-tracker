package com.librosleidos.ui.auth

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

/**
 * Sign-in destination shell (spec user-auth: Sign-In Required). It is the only
 * screen an unauthenticated user can reach; the Google and email/password
 * actions arrive in slice 2b.
 */
@Composable
fun SignInScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize().testTag(SignInTags.SCREEN),
        contentAlignment = Alignment.Center
    ) {
        Text("Sign in to continue")
    }
}
