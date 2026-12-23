package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.HandheldMatch
import org.junit.Assert.*
import org.junit.Test

/** 76y71: Joey64 0.2.17 on the virtual handheld (19 Dec 2026): one game reads "Found 1 N64 game". */
class Test76y71Test {
    private val src = listOf(java.io.File("src/main/java"), java.io.File("app/src/main/java")).first { it.isDirectory }
        .resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()

    @Test fun joeyFoundOneOrMany() {
        val found = Regex("^Found \\d+ N64 games?$")
        assertTrue(found.matches("Found 1 N64 game")); assertTrue(found.matches("Found 239 N64 games"))
        assertFalse(src.contains("\"^Found \\\\d+ N64 games$\""))
        assertEquals(2, Regex(Regex.escape("^Found \\\\d+ N64 games?$")).findAll(src).count())
    }
}

