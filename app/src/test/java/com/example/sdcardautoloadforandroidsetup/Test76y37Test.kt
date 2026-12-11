package com.example.sdcardautoloadforandroidsetup

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Test 76y37 (owner, 12 Dec 2026): Joey64 signs in to RetroAchievements; numbered boxes are filled without focus (no keyboard). */
class Test76y37Test {
    private val data = File("src/main/java/com/example/sdcardautoloadforandroidsetup/data")

    @Test fun joey64SignInIsInTheRun() {
        val s = File(data, "TapScripts.kt").readText()
        assertTrue(Regex("val RA_LOGINS = listOf[(][^)]*JOEY64_RA").containsMatchIn(s))
    }

    @Test fun numberedPasswordBoxIsReachedByFocus() {
        val t = File(data, "TapHelperService.kt").readText()
        assertTrue(t.contains("val numbered = fromId.startsWith(\"box#\") && toId.startsWith(\"box#\")"))
        assertTrue(t.contains("f != from"))
    }

    @Test fun joey64HasNoByHandSignInLine() {
        val m = File("src/main/assets/manifest.json").readText()
        assertFalse(m.contains("open Joey64 > Settings > RetroAchievements"))
    }
}
