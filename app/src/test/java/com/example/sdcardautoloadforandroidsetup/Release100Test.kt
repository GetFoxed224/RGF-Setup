package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build72cRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 1.0.0 fixes (owner, 1 Dec): the user's ticked PPSSPP, and the version shown. */
class Release100Test {
    private val r = Build72cRules

    @Test fun ppsspp_hasADataCheck() = assertEquals("PSP/SYSTEM", r.blindDataSub("org.ppsspp.ppsspp"))
    @Test fun otherApps_noDataCheck() = assertNull(r.blindDataSub("org.dolphinemu.dolphinemu"))

    @Test fun command_looksEverywhereAndEnds() {
        val c = r.blindDataFindCommand("org.ppsspp.ppsspp", "PSP/SYSTEM")
        assertTrue(c.contains("/storage/emulated/0") && c.contains("/storage/*-*"))
        assertTrue(c.contains("Android/data/org.ppsspp.ppsspp/files/PSP/SYSTEM"))
        assertTrue(c.trimEnd().endsWith("echo " + r.BLIND_END))
    }

    @Test fun found_cardFolder() = assertEquals("/storage/9C33-6BBD/PSP/SYSTEM", r.blindDataFound("/storage/9C33-6BBD/PSP/SYSTEM\nRGF-END\n"))
    @Test fun found_noneIsNull() = assertNull(r.blindDataFound("RGF-END\n"))
    @Test fun ran_needsTheEndLine() {
        assertTrue(r.blindDataRan("RGF-END\n"))
        assertFalse(r.blindDataRan(""))
        assertFalse(r.blindDataRan("/storage/emulated/0/PSP/SYSTEM\n"))
    }

    /** Owner, 1 Dec: no email address anywhere in the app. 23 Dec: still none; reports go to GitHub or Discord. */
    @Test fun noEmailInApp() {
        val all = File("src/main").walkTopDown().filter { it.isFile && it.extension in setOf("kt", "xml", "json", "md", "txt") }
            .map { it.readText() }.joinToString("\n")
        assertFalse(all.contains("hotmail", ignoreCase = true))
        assertFalse(all.contains("support_email"))
    }

    /** The release's version is set on its output; BuildConfig.VERSION_NAME would say the test name, so it isn't used. */
    @Test fun noBuildConfigVersionInSource() {
        val src = File("src/main/java").walkTopDown().filter { it.extension == "kt" }.map { it.readText() }.joinToString("\n")
        assertFalse(src.contains("BuildConfig.VERSION_NAME"))
        assertTrue(File("src/main/java/com/example/sdcardautoloadforandroidsetup/ui/TabsScreen.kt").readText().contains("stringResource(R.string.ui_rgf_setup_version_x, viewModel.appVersion)"))
        // 22 Dec 2026 (translations): the English words are in strings.xml.
        assertTrue(listOf(File("src/main/res/values/strings.xml"), File("app/src/main/res/values/strings.xml")).first { it.exists() }.readText().contains(">RGF Setup version %1\$s<"))
    }
}

/** 1.0.0 (owner, 1 Dec): the Log page's past runs, and the Apps page's several ticks. */
class Release100HistoryTest {
    private val h = com.example.sdcardautoloadforandroidsetup.data.RunHistoryRules
    private fun r(app: String, pkg: String, s: com.example.sdcardautoloadforandroidsetup.model.RunStatus, part: String = "setup") =
        com.example.sdcardautoloadforandroidsetup.model.RunResult(app, pkg, part, s, "")

    @Test fun keepsFive() = assertEquals(5, h.KEEP)

    @Test fun failedAndApps() {
        val rows = listOf(r("PPSSPP", "org.ppsspp.ppsspp", com.example.sdcardautoloadforandroidsetup.model.RunStatus.DONE, "install"), r("PPSSPP", "org.ppsspp.ppsspp", com.example.sdcardautoloadforandroidsetup.model.RunStatus.CHECKED),
            r("Dolphin", "org.dolphinemu.dolphinemu", com.example.sdcardautoloadforandroidsetup.model.RunStatus.FAILED), r("Cemu", "info.cemu.cemu", com.example.sdcardautoloadforandroidsetup.model.RunStatus.LEFT_ALONE))
        assertEquals(listOf("Dolphin"), h.failed(rows).map { it.app })
        assertEquals(listOf("PPSSPP"), h.apps(rows).map { it.app }) // one row per app; left alone isn't "set up"
        assertEquals("1 app set up · 1 didn't work · 2 to do by hand · 5 min", h.summary(rows, 2, 300, ""))
        assertTrue(h.summary(rows, 0, 40, "killed").endsWith("40 s · stopped part-way"))
    }

    @Test fun historySavedOnlyAtTheEnd() {
        val vm = File("src/main/java/com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        assertTrue(vm.contains("if (!live) addToHistory(o)"))
        val log = File("src/main/java/com/example/sdcardautoloadforandroidsetup/ui/ResultsScreen.kt").readText()
        assertTrue(log.contains("Text(stringResource(R.string.ui_past_runs)") && log.contains("PastRuns(past,")) // 22 Dec: words in strings.xml
        assertTrue(listOf(File("src/main/res/values/strings.xml"), File("app/src/main/res/values/strings.xml")).first { it.exists() }.readText().contains(">Past runs<"))
        val apps = File("src/main/java/com/example/sdcardautoloadforandroidsetup/ui/TabsScreen.kt").readText()
        assertTrue(apps.contains("Text(stringResource(R.string.ui_install_and_set_up))") && apps.contains("viewModel.installApps(ticked)")) // 22 Dec: words in strings.xml
        assertTrue(listOf(File("src/main/res/values/strings.xml"), File("app/src/main/res/values/strings.xml")).first { it.exists() }.readText().contains(">Install and set up<"))
    }
}
