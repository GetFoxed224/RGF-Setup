package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.AppDownloader
import com.example.sdcardautoloadforandroidsetup.data.AppSystems
import com.example.sdcardautoloadforandroidsetup.data.DualScreenApps
import com.example.sdcardautoloadforandroidsetup.data.RomFolders
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Test 76y (owner, 7 Dec 2026): GBA DS, GBA Duo, Retro DS and Cemu Plus, listed on two-screen handhelds only (crawled on the AYN Thor). */
class Test76yTest {
    private fun asset(name: String): String = listOf(File("src/main/assets/$name"), File("app/src/main/assets/$name")).first { it.isFile }.readText()
    private fun src(name: String): String = listOf(File("src/main/java/com/example/sdcardautoloadforandroidsetup/$name"),
        File("app/src/main/java/com/example/sdcardautoloadforandroidsetup/$name")).first { it.isFile }.readText()

    @Test fun offeredOnlyWithTwoScreens() {
        assertTrue(DualScreenApps.offered("AYN Thor", 1))
        assertTrue(DualScreenApps.offered("Retroid Pocket Duo", 1))
        assertTrue(DualScreenApps.offered("RG DS", 1))
        assertTrue(DualScreenApps.offered("Some phone", 2))
        assertFalse(DualScreenApps.offered("Retroid Pocket 5", 1))
        assertFalse(DualScreenApps.offered("Odin3 Portal", 1))
        assertFalse(DualScreenApps.offered(null, 1))
    }

    @Test fun listEntriesParseWithTheirGitHubSources() {
        val apps = AppDownloader().parseApps(DualScreenApps.LIST_ENTRY)
        assertEquals(DualScreenApps.PACKAGES, apps.map { it.id })
        assertEquals(listOf("https://github.com/kyannon/gba-ds", "https://github.com/khumam/gba-duo",
            "https://github.com/iosue-iulianus/retro-ds", "https://github.com/danielcamilo1/cemu-plus", "https://github.com/SapphireRhodonite/SeedlessDS"), apps.map { it.url })
        assertTrue(apps.all { it.settings.optString("about").startsWith("Two screens:") })
        // Only .apk assets (GBA DS's release also has .zip, .3dsx and .cia files).
        assertTrue(apps.all { Regex(it.settings.getString("apkFilterRegEx")).containsMatchIn("gba-ds-v1.8-android.apk") })
        assertFalse(Regex(apps[0].settings.getString("apkFilterRegEx")).containsMatchIn("gba-ds-v1.8-linux-aarch64.zip"))
    }

    @Test fun neverOnTheGoldenListSoNeverTickedByItself() {
        val golden = AppDownloader().parseApps(asset("golden-card-obtainium.json")).map { it.id }
        assertTrue(DualScreenApps.PACKAGES.none { it in golden })
        // Cemu Plus has its own package: it never replaces Cemu.
        assertTrue("info.cemu.cemu" != DualScreenApps.CEMU_PLUS)
    }

    @Test fun manifestHasAllFour() {
        val apps = JSONObject(asset("manifest.json")).getJSONArray("apps")
        val byPkg = (0 until apps.length()).map { apps.getJSONObject(it) }.associateBy { it.getString("package") }
        for (p in DualScreenApps.PACKAGES) {
            val a = byPkg[p] ?: error("$p missing from manifest.json")
            assertFalse("$p must be set up, not install-only", a.optBoolean("installOnly"))
            assertTrue(a.getJSONArray("byHandLines").length() > 0)
            assertTrue(a.getJSONArray("provenVersions").length() > 0)
        }
        // Retro DS's PS1 core needs the BIOS in RetroDS/bios.
        assertEquals("RetroDS/bios", byPkg[DualScreenApps.RETRO_DS]!!.getJSONArray("biosDirs").getString(0))
        assertEquals("ps1", byPkg[DualScreenApps.RETRO_DS]!!.getJSONArray("biosSets").getString(0))
    }

    @Test fun keyValueFiles() {
        val t = "# comment rom_dir = /x\nscale = 4:3\nrom_dir = /old\n"
        assertEquals("/old", DualScreenApps.getKey(t, "rom_dir"))
        assertNull(DualScreenApps.getKey(t, "rom_dir_psx"))
        val s = DualScreenApps.setKey(t, "rom_dir", "/new")
        assertEquals("# comment rom_dir = /x\nscale = 4:3\nrom_dir = /new\n", s)
        assertEquals("a = 1\nb = 2\n", DualScreenApps.setKey("a = 1", "b", "2"))
        assertEquals("b = 2\n", DualScreenApps.setKey(null, "b", "2"))
        // rom_dir_psx is not rom_dir
        assertEquals("rom_dir_psx = /p\nrom_dir = /s\n", DualScreenApps.setKey("rom_dir_psx = /p\n", "rom_dir", "/s"))
    }

    @Test fun gbaDsConfig() {
        val card = "/storage/75D7-DC5F/Roms/roms/gba"
        val fresh = DualScreenApps.gbaDsCfg(null, card) { false }
        assertEquals(card, DualScreenApps.getKey(fresh.text, "rom_dir"))
        assertTrue(fresh.text!!.startsWith("# RGF Setup"))
        // Already this folder: nothing to do.
        assertNull(DualScreenApps.gbaDsCfg("rom_dir = $card\n", card) { true }.text)
        // The user's own folder that is there: kept.
        assertNull(DualScreenApps.gbaDsCfg("rom_dir = /storage/emulated/0/MyGames\n", card) { it == "/storage/emulated/0/MyGames" }.text)
        // A folder that is gone: replaced, other lines kept.
        val gone = DualScreenApps.gbaDsCfg("scale = integer\nrom_dir = /gone\n", card) { false }
        assertEquals("scale = integer\nrom_dir = $card\n", gone.text)
    }

    @Test fun gbaDsLanguagePageSkippedOnce() {
        assertEquals("language_asked = 1\n", DualScreenApps.gbaDsPrefs(null).text)
        assertEquals("swap = 1\nlanguage_asked = 1\n", DualScreenApps.gbaDsPrefs("swap = 1\n").text)
        assertNull(DualScreenApps.gbaDsPrefs("language_asked = 1\nswap = 1\n").text)
    }

    @Test fun retroDsConfig() {
        val snes = "/storage/75D7-DC5F/Roms/roms/snes"; val psx = "/storage/75D7-DC5F/Roms/roms/psx"
        val c = DualScreenApps.retroDsCfg(null, snes, psx) { false }
        assertEquals(snes, DualScreenApps.getKey(c.text, "rom_dir"))
        assertEquals(psx, DualScreenApps.getKey(c.text, "rom_dir_psx"))
        assertNull(DualScreenApps.retroDsCfg(c.text, snes, psx) { true }.text)
        // Only PS1 on the card: SNES line not written.
        val p = DualScreenApps.retroDsCfg(null, null, psx) { false }
        assertNull(DualScreenApps.getKey(p.text, "rom_dir"))
        assertEquals(psx, DualScreenApps.getKey(p.text, "rom_dir_psx"))
        assertNull(DualScreenApps.retroDsCfg(null, null, null) { false }.text)
        // The user's SNES folder kept, PS1 added.
        val k = DualScreenApps.retroDsCfg("rom_dir = /mine\n", snes, psx) { it == "/mine" }
        assertEquals("/mine", DualScreenApps.getKey(k.text, "rom_dir"))
        assertEquals(psx, DualScreenApps.getKey(k.text, "rom_dir_psx"))
    }

    @Test fun foldersAndNames() {
        assertEquals(listOf("gba"), RomFolders.PACKAGE_SYSTEMS[DualScreenApps.GBA_DS])
        assertEquals(listOf("gba"), RomFolders.PACKAGE_SYSTEMS[DualScreenApps.GBA_DUO])
        assertEquals(listOf("snes", "psx"), RomFolders.PACKAGE_SYSTEMS[DualScreenApps.RETRO_DS])
        assertEquals(listOf("wiiu"), RomFolders.PACKAGE_SYSTEMS[DualScreenApps.CEMU_PLUS])
        assertTrue(DualScreenApps.PACKAGES.all { AppSystems.plays(it).isNotEmpty() })
    }

    @Test fun scriptsAndRunStepAreWiredIn() {
        val taps = src("data/TapScripts.kt")
        assertTrue(taps.contains("CEMU_PLUS_SETUP, GBA_DUO_SETUP"))
        // Crawled wording (maps/<package>/crawl-thor-7dec).
        for (w in listOf("^Insert cartridge$", "^No folders yet$", "^Choose your games folder$", "^Map all buttons automatically$", "^Start playing$"))
            assertTrue(w, taps.contains(w))
        val vm = src("ui/MainViewModel.kt")
        assertTrue(vm.contains("dualScreenFiles(sdRoot) //"))
        // 76y17 (owner, 7 Dec): always listed, on every handheld.
        assertTrue(DualScreenApps.ALWAYS_LISTED)
        assertTrue(vm.contains("if (!dual.ALWAYS_LISTED) emptyList()"))
        assertFalse(vm.contains("dual.offered(Build.MODEL, builtInScreens())"))
        // 76y run 1 (Thor): GBA Duo was "not checked"; each of the four now has a read-back after the run.
        val checks = src("data/PostChecks.kt")
        for (k in listOf("DualScreenApps.GBA_DUO ->", "DualScreenApps.CEMU_PLUS ->", "DualScreenApps.GBA_DS ->", "DualScreenApps.RETRO_DS ->"))
            assertTrue(k, checks.contains(k))
        // Cemu Plus doesn't ask for All files access (RGF's log, run 1), so it isn't given it.
        val cemuPlus = JSONObject(asset("manifest.json")).getJSONArray("apps").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
            .first { it.getString("package") == DualScreenApps.CEMU_PLUS }
        assertFalse(cemuPlus.optBoolean("grantAllFiles"))
    }
}
