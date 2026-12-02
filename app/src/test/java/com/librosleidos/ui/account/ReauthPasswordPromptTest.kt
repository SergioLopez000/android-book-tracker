package com.librosleidos.ui.account

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReauthPasswordPromptTest {

    private val prompt = ReauthPasswordPrompt()

    @Test
    fun `a request is published and answered by the submitted password`() = runTest {
        val answer = async(start = CoroutineStart.UNDISPATCHED) { prompt.requestPassword("a@b.c") }

        assertEquals(PasswordRequest("a@b.c"), prompt.request.value)
        prompt.submit("secret")

        assertEquals("secret", answer.await())
        assertNull(prompt.request.value)
    }

    @Test
    fun `cancelling answers null`() = runTest {
        val answer = async(start = CoroutineStart.UNDISPATCHED) { prompt.requestPassword("a@b.c") }

        prompt.cancel()

        assertNull(answer.await())
        assertNull(prompt.request.value)
    }

    @Test
    fun `abandoning the request withdraws it`() = runTest {
        val answer = async(start = CoroutineStart.UNDISPATCHED) { prompt.requestPassword("a@b.c") }

        answer.cancel()
        answer.join()

        assertNull(prompt.request.value)
    }
}
