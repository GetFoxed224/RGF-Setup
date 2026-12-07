package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build75sRules
import com.example.sdcardautoloadforandroidsetup.model.RunResult
import com.example.sdcardautoloadforandroidsetup.model.RunStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Test75sTest {
    private fun src(p: String) = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        .resolve("com/example/sdcardautoloadforandroidsetup/$p").readText()

    // 1. MelonDS: no BIOS step, optional To do line
    @Test fun melonDsSkipsTheBiosStepAndSaysSo() {
        assertTrue(Build75sRules.MELON_SKIP_BIOS)
        assertTrue(src("data/TapScripts.kt").contains("""melonds("me.magnum.melonds", "MelonDS", skipBios = Build75sRules.MELON_SKIP_BIOS)"""))
        assertTrue(src("data/TapScripts.kt").contains("val bios = if (skipBios) null else BiosFolders.dir(root)"))
        assertEquals("MelonDS works without BIOS; add bios7.bin/bios9.bin/firmware.bin to its BIOS folder only if a game needs them",
            Build75sRules.MELON_BIOS_TODO.replace("%s", "MelonDS"))
    }

    // 3. Eden keys
    @Test fun missingKeysAreAWarnAndATodoNotAnError() {
        val s = src("data/SwitchInstaller.kt")
        assertTrue(s.contains("""log(Build75sRules.KEYS_WARN.replace("%s", appName), false)"""))
        assertTrue(s.contains("""log(Build75sRules.FIRMWARE_WARN.replace("%s", appName), false)"""))
        assertTrue(Build75sRules.KEYS_WARN.startsWith("WARN "))
        assertTrue(Build75sRules.KEYS_TODO.startsWith("Add your own prod.keys and firmware"))
        assertTrue(Build75sRules.keysTodoNeeded(emptyMap()))
        assertTrue(Build75sRules.keysTodoNeeded(mapOf("prod.keys" to File("p"))))
        assertFalse(Build75sRules.keysTodoNeeded(mapOf("prod.keys" to File("p"), "switch_firmware" to File("f"))))
    }

    // 4. front ends one at a time
    private val fe = setOf("a.es", "b.dj", "c.iisu")
    private fun r(pkg: String, st: RunStatus) = RunResult(pkg, pkg, "setup", st)
    @Test fun failedRunWithTwoFrontEndsGetsTheLine() {
        assertTrue(Build75sRules.oneAtATimeNeeded(listOf(r("a.es", RunStatus.DONE), r("b.dj", RunStatus.FAILED)), fe))
        assertTrue(Build75sRules.oneAtATimeNeeded(listOf(r("a.es", RunStatus.DONE), r("b.dj", RunStatus.DONE)), fe, cutOff = true))
    }
    @Test fun otherRunsGetNoLine() {
        assertFalse(Build75sRules.oneAtATimeNeeded(listOf(r("a.es", RunStatus.DONE), r("b.dj", RunStatus.DONE)), fe)) // no failure
        assertFalse(Build75sRules.oneAtATimeNeeded(listOf(r("a.es", RunStatus.FAILED), r("x.emu", RunStatus.DONE)), fe)) // one front end
        assertFalse(Build75sRules.oneAtATimeNeeded(listOf(r("a.es", RunStatus.FAILED), r("b.dj", RunStatus.LEFT_ALONE)), fe))
    }
    @Test fun tipAndTodoWiredIn() {
        assertEquals("Tip: set up front ends one at a time", Build75sRules.ONE_AT_A_TIME_TIP)
        assertEquals("Run the front ends one at a time: tick just one front end and run Set Up again", Build75sRules.ONE_AT_A_TIME_TODO)
        assertTrue(src("ui/AppPickerScreen.kt").contains("ONE_AT_A_TIME_TIP"))
        assertTrue(src("ui/MainViewModel.kt").let { it.contains("Build75sRules.oneAtATimeNeeded") || it.contains("Build76xRules.frontEndFailedTodo") }) // 76x4: only a failed front end
    }

    @Test fun testNumberParses() {
        assertEquals("75s", Build75sRules.testNumber("test 75s"))
        assertNull(Build75sRules.testNumber("1.0.0"))
    }
}
