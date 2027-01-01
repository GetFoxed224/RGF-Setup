package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build72cRules
import com.example.sdcardautoloadforandroidsetup.data.Build75tRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Test75tTest {
    private fun src(p: String) = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        .resolve("com/example/sdcardautoloadforandroidsetup/$p").readText()

    // 1. ARMSX3 1.7.6: a browser path with a space in a folder name
    @Test fun browserPathLineWithSpacesIsAPath() {
        assertTrue(Build72cRules.armsxBrowserPath("/storage/F929-FA97/Emulator APKs"))
        assertTrue(Build72cRules.armsxBrowserPath("/storage/emulated/0/Download"))
        assertTrue(Build72cRules.armsxBrowserPath("/storage"))
        for (t in listOf("Install PS3 firmware", "Cancel", "/storagefoo", "storage", "Internal", "/storage x", "PS3UPDAT.PUP")) assertFalse(t, Build72cRules.armsxBrowserPath(t))
    }

    // 2. Obtainium 1.7.5: the boxes are answered before "Apps" is waited for
    @Test fun obtainiumAnswersBoxesBeforeWaitingForApps() {
        val s = src("data/TapScripts.kt")
        val at = s.indexOf("val OBTAINIUM_SETUP")
        val clear = s.indexOf("Step.Do { obtainiumClearBoxes() }", at)
        val apps = s.indexOf("Step.WaitFor(\"^Apps$\", 15_000)", at)
        assertTrue(clear in 1 until apps)
        assertTrue(s.contains("""TapHelper.sees("^(Welcome|Note)$", OBTAINIUM)"""))
    }

    // 3. stale card ids
    private val mounted = setOf("F929-FA97")
    private val list = """[{"iso_uri":"content:\/\/com.android.externalstorage.documents\/tree\/9C33-6BBD%3ARoms%2FRoms%2Fps3\/document\/9C33-6BBD%3ARoms%2FRoms%2Fps3%2FGame.iso","name":"x"}]"""

    @Test fun findsAndRepointsOnlyMissingIds() {
        assertEquals(setOf("9C33-6BBD"), Build75tRules.staleIds(list, mounted))
        val fixed = Build75tRules.repoint(list, mounted, "F929-FA97")
        assertTrue(fixed.contains("""tree\/F929-FA97%3ARoms""") && fixed.contains("""document\/F929-FA97%3A"""))
        assertTrue(Build75tRules.staleIds(fixed, mounted).isEmpty())
        assertEquals(list.replace("9C33-6BBD", "F929-FA97"), fixed) // nothing else changed
    }
    @Test fun plainStoragePathsAndMountedIdsAreHandled() {
        val t = "hdd_path = '/storage/9C33-6BBD/Roms/xbox/hdd.img'\nother = '/storage/F929-FA97/x'\nint = '/storage/emulated/0/a'"
        assertEquals(setOf("9C33-6BBD", "F929-FA97"), Build75tRules.idsIn(t))
        assertEquals("hdd_path = '/storage/F929-FA97/Roms/xbox/hdd.img'\nother = '/storage/F929-FA97/x'\nint = '/storage/emulated/0/a'", Build75tRules.repoint(t, mounted, "F929-FA97"))
        assertEquals("a 9C33-6BBD b", Build75tRules.repoint("a 9C33-6BBD b", mounted, "F929-FA97")) // no /storage/ or tree/ context: untouched
    }
    @Test fun cardIdAndConfigListNeverTouchGameData() {
        assertEquals("F929-FA97", Build75tRules.cardId("/storage/f929-fa97"))
        assertNull(Build75tRules.cardId("/storage/emulated/0"))
        val all = Build75tRules.CONFIG_FILES.values.flatten()
        assertTrue(all.none { Regex("""(?i)\.(img|iso|bin|obj|gz|vp|fp|pup)$""").containsMatchIn(it) })
        assertEquals(setOf("aenu.aps3e", "com.rfandango.haku_x", "dev.eden.eden_emulator", "dev.eden.eden_emulator.nightly", "dev.igawa6.edenduo", "dev.lemon.lemon_emulator", "org.vita3k.emulator"), Build75tRules.CONFIG_FILES.keys)
    }
    @Test fun repointIsWiredInWithBackupAndReadBack() {
        val m = src("ui/MainViewModel.kt")
        assertTrue(m.contains("biosFiles += repointStaleCards(sdRoot)"))
        val fn = m.substringAfter("private fun repointStaleCards")
        assertTrue(fn.indexOf("backupOnce(f)") in 1 until fn.indexOf("access.writeBytes"))
        assertTrue(fn.contains("didn't read back"))
    }
}
