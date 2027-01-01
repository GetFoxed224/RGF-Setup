package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build76xRules
import com.example.sdcardautoloadforandroidsetup.data.ByHandRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Test 76x4 (owner, 7 Dec 2026): clearer To do notes, touch buttons by our handhelds list, ARMSX1 sign-in, DigiBit pictures. */
class Test76x4Test {
    private val src = listOf(File("src/main"), File("app/src/main")).first { it.isDirectory }

    @Test fun touchButtons_offOnlyOnListedHandhelds() {
        assertTrue(Build76xRules.ownControls(null, inHandheldList = true))
        assertFalse(Build76xRules.ownControls(null, inHandheldList = false)) // a phone, even with a pad connected
        assertFalse(Build76xRules.ownControls("touch", true))
        assertTrue(Build76xRules.ownControls("handheld", false))
        assertTrue(ByHandRules.shown("ownControls", "x", emptyList(), false, false, false, emptySet(), ownControls = true))
        assertFalse(ByHandRules.shown("ownControls", "x", emptyList(), false, false, false, emptySet(), ownControls = false))
    }

    @Test fun manifest_overlayLinesOnlyOnHandhelds_noOldNotes() {
        val m = src.resolve("assets/manifest.json").readText()
        assertFalse(Regex(""""when": "always",\s*"text": "Turn off on-screen controls""").containsMatchIn(m))
        assertFalse(m.contains("Download database"))
        assertFalse(m.contains("that page isn't mapped yet"))
        assertTrue(m.contains("web API key"))
    }

    @Test fun todo_dotPoints_noDoubledNames() {
        val g = Build76xRules.groupTodo(listOf(
            Triple("Azahar RF", "a", "If a 3DS game flickers: X"), Triple("Azahar RF", "a", "Azahar RF: if its games don't show, Y"),
            Triple("Gopher64", "g", "Open ROM"), Triple("Azahar RF", "a", "If a 3DS game flickers: X")))
        assertEquals(2, g.size)
        assertEquals("• If a 3DS game flickers: X\n• If its games don't show, Y", g[0].third)
        assertEquals("Open ROM", g[1].third)
    }

    @Test fun armsx1_raPageFrom07() {
        assertFalse(Build76xRules.armsx1HasRaPage("0.3.6")); assertTrue(Build76xRules.armsx1HasRaPage("0.7.0")); assertTrue(Build76xRules.armsx1HasRaPage("1.0"))
        assertTrue(src.resolve("java/com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText().contains("ARMSX2_NIGHTLY_RA, ARMSX1_RA"))
    }

    @Test fun digibitPictureNames_likeItsImport() {
        assertEquals("gb__addams_family_the.jpg", Build76xRules.digibitArtFile("gb", "Addams Family, The", "covers", png = false))
        assertEquals("gb__addams_family_the_pugsley_s_scavenger_hunt_screen.jpg",
            Build76xRules.digibitArtFile("gb", "Addams Family, The - Pugsley's Scavenger Hunt", "screenshots", png = true))
        assertEquals("gb__kid_dracula.png", Build76xRules.digibitArtFile("gb", "Kid Dracula", "covers", png = true))
        assertEquals("gb__a_mazing_tater_back.jpg", Build76xRules.digibitArtFile("gb", "A-Mazing Tater", "backcovers", png = false))
        assertEquals("psx", Build76xRules.digibitEsdeSystem("ps1")); assertEquals("megadrive", Build76xRules.digibitEsdeSystem("md"))
    }

    @Test fun edenSkipsControllerStepWithNoController() {
        val t = src.resolve("java/com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        assertTrue(t.contains(") + (if (pad.name.isBlank()) listOf("))
    }
}

class Test76x4HandheldListTest {
    private val h = com.example.sdcardautoloadforandroidsetup.data.HandheldList
    @Test fun retrocatalogList() {
        assertTrue(h.ANDROID_HANDHELDS.size >= 100)
        assertEquals("AYN Odin 3 Portal", h.match("AYN", "Odin3 Portal"))
        assertEquals("Retroid Pocket 6", h.match("Retroid", "Retroid Pocket 6"))
        assertEquals(null, h.match("motorola", "moto g57"))
        assertEquals(null, h.match("samsung", "SM-S928B"))
    }
}
