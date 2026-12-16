package com.librosleidos.data.remote

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Spec "Fallback to Google Books — No provider key in the app": neither the app sources nor the
 * Gradle build files may reference the retired client-side Google Books key or Volumes endpoint.
 */
class NoClientBooksKeyContractTest {

    @Test
    fun `no app source or Gradle file references the client Google Books key or endpoint`() {
        val repoRoot = locateRepoRoot()
        val forbiddenMarkers = listOf(
            listOf("GOOGLE_BOOKS", "_API_KEY").joinToString(""),
            listOf("googleapis.com", "/books").joinToString("")
        )
        val selfPath = repoRoot
            .resolve(
                "app/src/test/java/com/librosleidos/data/remote/NoClientBooksKeyContractTest.kt"
            )
            .canonicalPath
        val sourceExtensions = setOf("kt", "kts", "java", "xml", "toml", "properties")

        val hits = listOf(
            repoRoot.resolve("app/src"),
            repoRoot.resolve("app/build.gradle.kts"),
            repoRoot.resolve("build.gradle.kts"),
            repoRoot.resolve("gradle")
        )
            .filter(File::exists)
            .flatMap { it.walkTopDown().toList() }
            .filter {
                it.isFile && it.canonicalPath != selfPath && it.extension in sourceExtensions
            }
            .flatMap { file -> findMarkersInFile(file, repoRoot, forbiddenMarkers) }

        assertTrue("Unexpected client Google Books references: $hits", hits.isEmpty())
    }

    private fun findMarkersInFile(file: File, repoRoot: File, markers: List<String>): List<String> {
        val text = file.readText()
        return markers
            .filter { text.contains(it) }
            .map { "${file.relativeTo(repoRoot)} ($it)" }
    }

    private fun locateRepoRoot(): File {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").canonicalFile
        while (dir != null) {
            if (dir.resolve("settings.gradle.kts").isFile) return dir
            dir = dir.parentFile
        }
        error("Could not locate repository root from user.dir")
    }
}
