package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.CoreRules
import com.example.sdcardautoloadforandroidsetup.data.EsdeAltRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Test 76w8 (RP Nova core test, 7 Dec 2026): RetroArch games from ES-DE failed (black screen, "init_libretro_symbols") when
 * ES-DE asked for a core RGF didn't install: mame (mamearcade), gameandwatch, n3ds, nds, nes, psp. Replays ES-DE 3.5.0's
 * own es_systems.xml and the buildbot listing (both in app/src/test/resources).
 */
class Test76w8Test {
    private fun res(name: String): File = listOf(File("src/test/resources/$name"), File("app/src/test/resources/$name")).first { it.isFile }
    private val xml by lazy { res("esde-3.5.0-es_systems.xml").readText() }
    private val listed by lazy { CoreRules.parseListing(res("buildbot-arm64-listing.html").readText()) }

    @Test fun esdeCore_firstCommandUnlessAnAltIsSet() {
        assertEquals("mamearcade", CoreRules.esdeCore(xml, "mame", null))
        assertEquals("mame2003_plus", CoreRules.esdeCore(xml, "mame", "MAME 2003-Plus"))
        assertEquals("mesen", CoreRules.esdeCore(xml, "nes", null))
        assertEquals("quicknes", CoreRules.esdeCore(xml, "nes", "QuickNES"))
        assertEquals("melondsds", CoreRules.esdeCore(xml, "nds", null))
        assertEquals("gw", CoreRules.esdeCore(xml, "gameandwatch", "Handheld Electronic (GW)"))
        // A standalone app is not a core; an unknown alt falls back to the first command; no such system: null.
        assertNull(CoreRules.esdeCore(xml, "gc", "Dolphin (Standalone)"))
        assertEquals("ppsspp", CoreRules.esdeCore(xml, "psp", "No Such Emulator"))
        assertNull(CoreRules.esdeCore(xml, "nosuchsystem", null))
    }

    @Test fun esdeSystems_nameAndFolder() {
        val s = CoreRules.esdeSystems(xml).toMap()
        assertEquals("mame", s["mame"]); assertEquals("gc", s["gc"]); assertEquals("nes", s["nes"])
        assertTrue(s.size > 100)
    }

    @Test fun sizeRule_mameCurrentAllowedOtherBigOnesNot() {
        assertTrue(CoreRules.mayAutoAdd("mamearcade", listed))   // 61 MB, owner said yes 7 Dec 2026
        assertFalse(CoreRules.mayAutoAdd("mamemess", listed))    // 62 MB
        assertTrue(CoreRules.mayAutoAdd("melondsds", listed))
        assertTrue(CoreRules.mayAutoAdd("ppsspp", listed))
        assertTrue(CoreRules.mayAutoAdd("gw", listed))
        assertFalse(CoreRules.mayAutoAdd("ppsspp", null))         // no listing: only the owner-approved ones
        assertTrue(CoreRules.mayAutoAdd("mamearcade", null))
    }

    @Test fun mameAndGameAndWatchCores_whenTheyHaveGames() {
        val c = CoreRules.coresFor(setOf("mame", "gameandwatch"))
        assertTrue("mamearcade" in c); assertTrue("gw" in c)
        assertFalse("mamearcade" in CoreRules.coresFor(emptySet()))
    }

    @Test fun newAltChoices_existInEsde350_andAreFillOnly() {
        for (s in listOf("gc", "wii", "psx", "ps2", "gameandwatch")) {
            val (labels, _) = EsdeAltRules.WANTED.getValue(s)
            assertTrue("$s: ${labels.first()}", EsdeAltRules.choose(EsdeAltRules.labelsFor(xml, s), labels) != null)
            assertTrue(s in EsdeAltRules.FILL_ONLY)
        }
        for (s in listOf("cps1", "cps2", "cps3", "switch", "xbox", "xbox360")) assertFalse(s in EsdeAltRules.FILL_ONLY)
    }
}
