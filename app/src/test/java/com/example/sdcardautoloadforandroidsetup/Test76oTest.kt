package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.DigiBitCfg
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Test 76o: DigiBit Play's settings.cfg merge (pure) keeps [achievements] and every other key, and is repeatable. */
class Test76oTest {
    private val ach = "[achievements]\n\nenabled=true\nusername=\"someone\"\napi_key=\"fake-key-123\"\nhardcore=false\nsystems={}\ngames={}\n"
    private val old = "[controls]\n\nhaptics_enabled=true\nbindings={}\n\n" + ach + "\n" +
        "[platforms]\n\nhidden=[]\nsetup_done=false\nfavourites={}\n\n" +
        "[library]\n\nmanual_layouts={}\n" +
        "games={\n\"gba\": [{\n\"path\": \"/storage/DEAD-0000/Roms/gba/a.gba\",\n\"title\": \"A\"\n}]\n}\n" +
        "esde_media_path=\"\"\n" +
        "paths={\n\"gb\": [\"/storage/DEAD-0000/Roms/roms\"]\n}\n" +
        "trees={\n\"/storage/DEAD-0000/Roms/roms\": \"content://x/tree/DEAD-0000%3ARoms\"\n}\n" +
        "emulators={\n\"steam\": {\n\"mode\": \"component\",\n\"package\": \"com.droiddeck.launcher\"\n},\n\"gba\": {\n\"mode\": \"view\",\n\"package\": \"old.gba\"\n}\n}\n" +
        "game_emulators={}\n"

    private val paths = mapOf("gba" to listOf("/storage/F929-FA97/Roms/gba"), "psx" to listOf("/storage/F929-FA97/Roms/psx"))
    private val trees = mapOf("/storage/F929-FA97/Roms" to DigiBitCfg.treeUri("F929-FA97", listOf("Roms")))
    private val emus = mapOf("gba" to DigiBitCfg.SYSTEMS.first { it.id == "gba" }.players.first().json())

    private fun section(text: String, name: String): String {
        val lines = text.split("\n")
        val s = lines.indexOf("[$name]")
        val e = (s + 1 until lines.size).firstOrNull { lines[it].startsWith("[") } ?: lines.size
        return lines.subList(s, e).joinToString("\n")
    }

    private fun merged() = DigiBitCfg.merge(old, paths, trees, emus, "/storage/F929-FA97/ES-DE")

    @Test fun achievementsAndOtherSectionsSurviveUnchanged() {
        val n = merged()
        assertEquals(section(old, "achievements"), section(n, "achievements"))
        assertEquals(section(old, "controls"), section(n, "controls"))
        assertTrue(n.contains("api_key=\"fake-key-123\""))
    }

    @Test fun libraryKeysAreSetAndGamesAreKept() {
        val lib = section(merged(), "library")
        assertTrue(lib.contains("\"gba\": [\"/storage/F929-FA97/Roms/gba\"]"))
        assertTrue(lib.contains("\"psx\": [\"/storage/F929-FA97/Roms/psx\"]"))
        assertFalse(lib.contains("DEAD-0000/Roms/roms")) // stale paths and trees are replaced
        assertTrue(lib.contains("\"/storage/F929-FA97/Roms\": \"content://com.android.externalstorage.documents/tree/F929-FA97%3ARoms\""))
        assertTrue(lib.contains("esde_media_path=\"/storage/F929-FA97/ES-DE\""))
        // games, manual_layouts and game_emulators are as they were
        assertTrue(lib.contains("games={\n\"gba\": [{\n\"path\": \"/storage/DEAD-0000/Roms/gba/a.gba\",\n\"title\": \"A\"\n}]\n}\n"))
        assertTrue(lib.contains("manual_layouts={}\n") && lib.contains("game_emulators={}"))
    }

    @Test fun emulatorsAreMergedOursWinOthersStay() {
        val lib = section(merged(), "library")
        assertTrue(lib.contains("\"steam\": {\n\"mode\": \"component\",\n\"package\": \"com.droiddeck.launcher\"\n}"))
        assertFalse(lib.contains("old.gba"))
        assertTrue(lib.contains("\"gba\": {\"action\"") || lib.contains("\"gba\": {\"core\": \"/data/data/com.retroarch.aarch64/cores/mgba_libretro_android.so\""))
        assertTrue(lib.contains("mgba_libretro_android.so"))
    }

    @Test fun artAndPlatformsAreSet() {
        val n = merged()
        assertTrue(section(n, "art").contains("scrape_source=4"))
        val p = section(n, "platforms")
        assertTrue(p.contains("setup_done=true") && !p.contains("setup_done=false"))
        assertTrue(p.contains("hidden=[]") && p.contains("favourites={}"))
    }

    @Test fun mergingTwiceChangesNothing() {
        val once = merged()
        assertEquals(once, DigiBitCfg.merge(once, paths, trees, emus, "/storage/F929-FA97/ES-DE"))
    }

    @Test fun noOldFileGivesAFreshOneAndNoEsdeLeavesTheKeyAlone() {
        val fresh = DigiBitCfg.merge(null, paths, trees, emus, null)
        val lib = section(fresh, "library")
        assertTrue(lib.contains("paths={") && lib.contains("trees={") && lib.contains("emulators={"))
        assertFalse(lib.contains("esde_media_path"))
        assertTrue(fresh.contains("[art]") && fresh.contains("scrape_source=4") && fresh.contains("setup_done=true"))
        assertFalse(fresh.contains("[achievements]"))
        assertEquals(fresh, DigiBitCfg.merge(fresh, paths, trees, emus, null))
    }

    @Test fun treeUriMatchesAndroidsPicker() {
        assertEquals("content://com.android.externalstorage.documents/tree/primary%3ARoms%2Froms", DigiBitCfg.treeUri("primary", listOf("Roms", "roms")))
    }

    @Test fun setupIsWiredIn() {
        val base = "java/com/example/sdcardautoloadforandroidsetup"
        fun src(p: String) = listOf(File("src/main/$p"), File("app/src/main/$p")).first { it.isFile }.readText()
        assertTrue(src("$base/data/TapScripts.kt").contains("val DIGIBIT_SETUP = Script(\"DigiBit Play setup\", DIGIBIT"))
        assertTrue(src("$base/data/TapScripts.kt").contains("listOf(DIGIBIT_SETUP, RETROID_LAUNCHER_SETUP"))
        val m = src("assets/manifest.json")
        assertTrue(m.contains("\"package\": \"com.chrisproduction.digibitplay\"") && m.contains("\"package\": \"com.dsemu.drastic\""))
    }
}
