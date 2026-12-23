package com.librosleidos.domain.model

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The client query bounds must equal the server bounds of the metadata callables
 * (openspec metadata-proxy "Input Validation"; functions/src/config.js), so a change on
 * one side that is not made on the other fails here.
 */
class MetadataQueryBoundsContractTest {
    private val serverConfig: String by lazy {
        val file = listOf("../functions/src/config.js", "functions/src/config.js")
            .map(::File)
            .firstOrNull(File::isFile)
        assertTrue("functions/src/config.js not found from ${File(".").absolutePath}", file != null)
        file!!.readText()
    }

    private fun serverValue(name: String): Int {
        val match = Regex("""\b$name\s*:\s*(\d+)""").find(serverConfig)
        assertTrue("$name not found in functions/src/config.js", match != null)
        return match!!.groupValues[1].toInt()
    }

    @Test
    fun `client minimum query length equals the server QUERY_MIN_LENGTH`() {
        assertEquals(serverValue("QUERY_MIN_LENGTH"), MetadataQueryBounds.MIN_LENGTH)
    }

    @Test
    fun `client maximum query length equals the server QUERY_MAX_LENGTH`() {
        assertEquals(serverValue("QUERY_MAX_LENGTH"), MetadataQueryBounds.MAX_LENGTH)
    }
}
