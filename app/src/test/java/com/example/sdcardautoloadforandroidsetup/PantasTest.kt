package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** 31 Dec 2026 (owner): Pantas as a front end. Values read on the moto g57 and the RG 47G1. */
class PantasTest {
    private val P = PantasRules
    @After fun none() { CoreRules.frontEndCores = emptyList() }

    /** The cores the moto had after a full Set Up; MAME, PS1 and others were black screens from Pantas. */
    private val moto = ("fbneo mame2003_plus puae dosbox_pure mednafen_pce gambatte mgba mednafen_vb melonds nestopia snes9x parallel_n64 mupen64plus_next_gles3 scummvm " +
        "genesis_plus_gx picodrive mednafen_saturn yabasanshiro flycast mednafen_psx_hw swanstation mamearcade melondsds mesen ppsspp").split(" ").toSet()

    @Test fun theMissingCoresAreAdded() {
        assertEquals(setOf("gearsystem", "mednafen_pce_fast", "mame2003", "pcsx_rearmed", "yabause", "fbalpha2012", "mednafen_ngp", "mednafen_wswan"), P.CORES.toSet() - moto)
        val before = CoreRules.coresFor(listOf("mame"))
        assertFalse("mame2003" in before)
        CoreRules.frontEndCores = P.CORES
        val after = CoreRules.coresFor(listOf("mame"))
        assertTrue(after.containsAll(P.CORES)); assertTrue(after.containsAll(before)); assertEquals(after.size, after.distinct().size)
        assertEquals("the default cores still come first", before, after.take(before.size))
    }
    @Test fun everyCoreIsOnTheServer() {
        val f = File("src/test/resources/buildbot-arm64-listing.html").let { if (it.exists()) it else File("app/src/test/resources/buildbot-arm64-listing.html") }
        val listed = CoreRules.parseListing(f.readText())
        for (c in P.CORES) assertTrue(c, CoreRules.zipName(c) in listed)
    }

    private val ra = "system_directory = \"/storage/75D7-DC5F/ROMs/bios\"\nsavefile_directory = \"/storage/75D7-DC5F/RetroArch/saves\"\nsavestate_directory = \"/storage/75D7-DC5F/RetroArch/states\"\n" +
        "sort_savefiles_enable = \"true\"\ncheevos_username = \"someone\"\ncheevos_token = \"secret\"\n"
    private val pantas = "cheevos_enable = \"false\"\nmenu_driver = \"glui\"\nsavefile_directory = \"/storage/emulated/0/RetroArch/saves\"\nsavestate_directory = \"/storage/emulated/0/RetroArch/states\"\n" +
        "sort_savefiles_enable = \"true\"\nsystem_directory = \"/storage/emulated/0/RetroArch/system\"\nvideo_driver = \"gl\"\n"

    @Test fun foldersAreLinkedAndNothingElse() {
        assertFalse(P.linked(pantas, ra))
        val out = P.link(pantas, ra)
        assertEquals("/storage/75D7-DC5F/ROMs/bios", P.value(out, "system_directory"))
        assertEquals("/storage/75D7-DC5F/RetroArch/saves", P.value(out, "savefile_directory"))
        assertEquals("/storage/75D7-DC5F/RetroArch/states", P.value(out, "savestate_directory"))
        assertEquals("glui", P.value(out, "menu_driver")); assertEquals("gl", P.value(out, "video_driver"))
        assertFalse("the sign-in is never copied", "someone" in out || "secret" in out)
        assertEquals(pantas.lines().size, out.lines().size)
        assertTrue(P.linked(out, ra)); assertEquals(out, P.link(out, ra))
    }
    @Test fun aMissingLineIsAddedAndADefaultIsNotCopied() {
        assertEquals("/a/b", P.value(P.link("x = \"1\"\n", "system_directory = \"/a/b\"\n"), "system_directory"))
        assertEquals(pantas, P.link(pantas, "system_directory = \"default\"\n"))
        assertEquals("a \$ in a folder name", "/a/\$1", P.value(P.link(pantas, "system_directory = \"/a/\$1\"\n"), "system_directory"))
        assertEquals("Windows line ends are kept", "system_directory = \"/a\"\r\nb = \"1\"\r\n", P.link("system_directory = \"/x\"\r\nb = \"1\"\r\n", "system_directory = \"/a\"\r\n"))
    }
    @Test fun onlyItsRetroArchFiles() {
        for (n in listOf("RetroArch64_default.cfg", "RetroArch64_host4.cfg", "RetroArch64_psx_host4.cfg", "RetroArch_default.cfg")) assertTrue(n, P.isConfig(n))
        for (n in listOf("notes.txt", "RetroArch64_default.cfg.bak", "gba.cfg")) assertFalse(n, P.isConfig(n))
    }
    @Test fun itIsAFreePlayStoreFrontEnd() {
        assertTrue(P.PACKAGE in OwnApps.PLAY_FREE); assertFalse(P.PACKAGE in OwnApps.PLAY_PAID)
        assertTrue(DeviceInfo.FRONT_ENDS.any { it.first == P.PACKAGE })
        assertTrue(TapScripts.SETUP.any { it.packageName == P.PACKAGE })
        assertTrue(RomFolders.isAppFolder("Pantas"))
    }
}
