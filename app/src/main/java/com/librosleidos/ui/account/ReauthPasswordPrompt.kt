package com.librosleidos.ui.account

import com.librosleidos.data.firebase.PasswordPrompt
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The password dialog the user is being asked to fill for [email]. */
data class PasswordRequest(val email: String)

/**
 * The [PasswordPrompt] backed by a dialog: [requestPassword] publishes a [PasswordRequest] on [request] and
 * suspends until the dialog calls [submit] or [cancel]. Abandoning the caller withdraws the request.
 */
class ReauthPasswordPrompt : PasswordPrompt {
    private val _request = MutableStateFlow<PasswordRequest?>(null)
    val request: StateFlow<PasswordRequest?> = _request.asStateFlow()

    private var answer: CompletableDeferred<String?>? = null

    override suspend fun requestPassword(email: String): String? {
        val pending = CompletableDeferred<String?>()
        answer = pending
        _request.value = PasswordRequest(email)
        return try {
            pending.await()
        } finally {
            _request.value = null
            answer = null
        }
    }

    fun submit(password: String) {
        answer?.complete(password)
    }

    fun cancel() {
        answer?.complete(null)
    }
}
