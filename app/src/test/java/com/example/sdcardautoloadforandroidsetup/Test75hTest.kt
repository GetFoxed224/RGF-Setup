package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build75hRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Test 75h (Thor 75e full run): iiSU's indexing wait is bounded; ARMSX3 and Xendroid's own crashes are said plainly. */
class Test75hTest {
    private val min = 60_000L

    @Test fun iisuWaitsWhileTextMoves() {
        assertEquals("wait", Build75hRules.iisuAssetsVerdict(10_000, 9 * min, true, false))
        assertEquals("wait", Build75hRules.iisuAssetsVerdict(90_000, 14 * min, true, false))
    }

    @Test fun iisuStillForTwoMinutesIsSaidOnce() {
        assertEquals("report", Build75hRules.iisuAssetsVerdict(2 * min, 3 * min, true, false))
        assertEquals("wait", Build75hRules.iisuAssetsVerdict(3 * min, 4 * min, true, true))
    }

    @Test fun iisuStillForFourMinutesIsSentToTheBackground() {
        assertEquals("background", Build75hRules.iisuAssetsVerdict(4 * min, 5 * min, true, true))
        assertEquals("background", Build75hRules.iisuAssetsVerdict(4 * min, 5 * min, true, false))
    }

    @Test fun iisuOverallCapEndsAMovingWait() {
        assertEquals("background", Build75hRules.iisuAssetsVerdict(5_000, 15 * min, true, false))
    }

    @Test fun iisuProcessGoneEndsTheWaitAtOnce() {
        assertEquals("gone", Build75hRules.iisuAssetsVerdict(0, 10_000, false, false))
        assertEquals("gone", Build75hRules.iisuAssetsVerdict(5 * min, 20 * min, false, true))
    }

    @Test fun armsx3CrashAfterTheCompileIsRecognised() {
        val tail = "PPU: LLVM: Compiled module x.obj\nANDROID: Finalization\nVFS: Unmounting 'dev_flash' = '/x/'\nMedia: audio_decoder: Clear data...\n"
        assertTrue(Build75hRules.armsx3CrashAfterCompile(tail))
        assertFalse(Build75hRules.armsx3CrashAfterCompile("PPU: LLVM: Compiled module x.obj\nPERF: CPU Usage\n")) // crashed mid-compile
        assertFalse(Build75hRules.armsx3CrashAfterCompile(""))
    }

    @Test fun xendroidCrashNamesItsGameFile() {
        val iso = "Xbox Live Arcade Game Pack.iso"
        val hex = "/storage/75D7-DC5F/Roms/roms/xbox360/Xbox Live Arcade Game Pack/$iso".toByteArray().joinToString("") { "%02X".format(it) }
        val log = "12-03 18:39:07.536 I crash_dump64: type=1400 audit(0.0:21039): avc: denied { open } for path=$hex dev=\"fuse\" ino=1 permissive=1 app=xendroid.compose\n" +
            "F DEBUG   : Cause: stack pointer is not in a rw map; likely due to stack overflow.\n"
        assertEquals(iso, Build75hRules.xendroidCrashFile(log))
        assertTrue(Build75hRules.xendroidCrashTodo(iso).contains(iso))
        assertTrue(Build75hRules.xendroidCrashLine(iso).contains("stack overflow"))
        assertNull(Build75hRules.xendroidCrashFile("nothing here"))
        assertEquals(com.example.sdcardautoloadforandroidsetup.data.Build72cRules.XENDROID_CRASH_LINE, Build75hRules.xendroidCrashTodo(null))
    }

    @Test fun iisuWaitIsWiredToTheRules() {
        val src = listOf(File("src/main/java/com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt"), File("app/src/main/java/com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt")).first { it.isFile }.readText()
        val body = src.substringAfter("private fun iisuAssets()").substringBefore("/** Page 10")
        assertTrue(body.contains("Build75hRules.iisuAssetsVerdict"))
        assertTrue(body.contains("while (true)") && !body.contains("20 * 60_000L")) // no unbounded 20-minute loop; the verdict caps it
    }

    @Test fun ownCrashesAreWiredIntoSetUp() {
        val vm = listOf(File("src/main/java/com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt"), File("app/src/main/java/com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt")).first { it.isFile }.readText()
        assertTrue(vm.contains("knownOwnCrash(pkg, it)") && vm.contains("drainScriptTodos()"))
        assertTrue(vm.contains("if (ownErr != null) RunStatus.SKIPPED else RunStatus.FAILED")) // Xendroid crashing at every open is not a RGF failure
    }
}
