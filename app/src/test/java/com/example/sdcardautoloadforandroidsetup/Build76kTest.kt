package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build75tRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Test 76k (Retroid Pocket Duo 76g): dead card ids in Eden's and Vita3K's config files, and WatermelonDS's folder-access dialog. */
class Build76kTest {
    private val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }.resolve("com/example/sdcardautoloadforandroidsetup")
    private val mounted = setOf("F929-FA97")
    private val onCard = setOf("Roms/switch", "Vita3K", "Roms/n3ds", "Roms/ps3")

    @Test fun edenGameDirTreeUriIsRepointedWhenTheFolderIsOnTheCard() {
        val line = "Paths\\gamedirs\\1\\path=\"content://com.android.externalstorage.documents/tree/191C-1A43%3ARoms%2Fswitch\""
        val fixed = Build75tRules.repointExisting(line, mounted, "F929-FA97") { it in onCard }
        assertEquals("Paths\\gamedirs\\1\\path=\"content://com.android.externalstorage.documents/tree/F929-FA97%3ARoms%2Fswitch\"", fixed)
        assertTrue(Build75tRules.hasContentTree(fixed))
        assertTrue(Build75tRules.staleIds(fixed, mounted).isEmpty())
    }

    @Test fun vita3kPrefPathIsRepointed() {
        val fixed = Build75tRules.repointExisting("pref-path: /storage/191C-1A43/Vita3K/\nother: 1", mounted, "F929-FA97") { it in onCard }
        assertEquals("pref-path: /storage/F929-FA97/Vita3K/\nother: 1", fixed)
    }

    @Test fun aStaleIdIsLeftWhenItsFolderIsNotOnTheCard() {
        val text = "path=/storage/191C-1A43/Roms/saturn and /storage/191C-1A43/Vita3K/"
        val fixed = Build75tRules.repointExisting(text, mounted, "F929-FA97") { it in onCard }
        assertEquals("path=/storage/191C-1A43/Roms/saturn and /storage/F929-FA97/Vita3K/", fixed)
    }

    @Test fun aMountedIdAndOtherTextAreNeverTouched() {
        val text = "a=/storage/F929-FA97/Roms/ps3\nb=/storage/emulated/0/ROMs/n3ds\nc=1234-ABCD"
        assertEquals(text, Build75tRules.repointExisting(text, mounted, "F929-FA97") { true })
    }

    @Test fun theRepairCoversEdenVita3kAndKeepsTheOldFiles() {
        assertEquals(listOf("config/config.ini"), Build75tRules.CONFIG_FILES["dev.eden.eden_emulator"])
        assertEquals(listOf("config.yml"), Build75tRules.CONFIG_FILES["org.vita3k.emulator"])
        assertTrue(Build75tRules.CONFIG_FILES.containsKey("aenu.aps3e") && Build75tRules.CONFIG_FILES.containsKey("com.rfandango.haku_x"))
        val vm = src.resolve("ui/MainViewModel.kt").readText()
        assertTrue(vm.contains("rules.repointExisting(text, mounted, current)"))
        assertTrue(vm.contains("rules.grantTodo(name,"))     // a re-pointed content:// grant says the folder must be added again
    }

    @Test fun theGrantTodoNamesTheAppAndTheFolder() {
        val t = Build75tRules.grantTodo("Eden", "Roms/switch")
        assertTrue(t.contains("Eden") && t.contains("Roms/switch") && t.contains("add"))
    }

    @Test fun watermelonDsFolderAccessDialogIsAnsweredBeforeAnythingElse() {
        val dialog = Build75tRules.RESTORED_DIALOG_TEXT
        assertEquals("Android restored the ROM list without restoring folder access. Re-add your ROM folder in Settings to authorize it again.", dialog)
        assertTrue(Regex(Build75tRules.RESTORED_DIALOG).containsMatchIn(dialog))
        val t = src.resolve("data/TapScripts.kt").readText()
        val fn = t.substring(t.indexOf("private fun melonds("), t.indexOf("val MELONDS_SETUP"))
        val dlg = fn.indexOf("Step.IfShown(Build75tRules.RESTORED_DIALOG")
        assertTrue(dlg > 0)
        assertTrue(dlg < fn.indexOf("Step.IfShown(\"(?i)^SET ROM DIRECTORY$\""))
        assertTrue(fn.indexOf("pickIn(nds)", dlg) in dlg until fn.indexOf("Step.IfShown(\"(?i)^SET ROM DIRECTORY$\""))
        assertTrue(fn.contains("android:id/button1"))
        assertFalse(fn.substring(dlg, dlg + 600).contains("android:id/button2"))
    }

    @Test fun duckStationMenuWaitsThenPressesBackOnceThenGivesUp() {
        val a = Build75tRules.MenuAction.values().associateBy { it.name }
        assertEquals(a["DONE"], Build75tRules.menuAction(true, false, 0, false))
        assertEquals(a["PRESS_NAVIGATE_UP"], Build75tRules.menuAction(false, true, 500, false))
        assertEquals(a["WAIT"], Build75tRules.menuAction(false, false, 9_999, false))      // up to ~10 s of fresh reads
        assertEquals(a["PRESS_BACK"], Build75tRules.menuAction(false, false, 10_000, false))
        assertEquals(a["WAIT"], Build75tRules.menuAction(false, false, 12_000, true))      // Back pressed once, look again
        assertEquals(a["PRESS_NAVIGATE_UP"], Build75tRules.menuAction(false, true, 12_000, true))
        assertEquals(a["GIVE_UP"], Build75tRules.menuAction(false, false, 20_000, true))
        val t = src.resolve("data/TapScripts.kt").readText()
        val ra = t.substring(t.indexOf("private fun stenzekRaLogin"), t.indexOf("val openAchievements") + 700)
        assertTrue(ra.contains("Step.Do { duckOpenMenu() }"))
    }

    @Test fun edenAddsTheCardsSwitchFolderFromItsMainScreenWhenTheLibraryIsEmpty() {
        val t = src.resolve("data/TapScripts.kt").readText()
        val fn = t.substring(t.indexOf("private fun edenFamily("), t.indexOf("private fun edenBoxTicked(")) // 76y56: one script for Eden, Eden Duo and Lemon
        val i = fn.indexOf("Step.IfShown(\"No files were found\", (if (roms == null")
        assertTrue(i > 0)
        assertTrue(fn.contains("pressId(\":id/add_directory\"")); assertTrue(fn.indexOf("addFolder", i) > i)
        assertTrue(fn.contains("No files were found"))
        assertTrue(fn.indexOf("pickIn(sw)", i) > fn.indexOf("addFolder", i))
        assertTrue(fn.indexOf("edenBoxTicked(pkg, app)", i) > fn.indexOf("pickIn(sw)", i))
        assertTrue(fn.indexOf("Step.WaitGone(\"No files were found\"", i) > fn.indexOf("edenBoxTicked(pkg, app)", i))
        assertTrue(fn.indexOf("Step.Do { edenSettings(pkg, app) }") > i)           // before the controls steps
        assertTrue(fn.contains("noSwitchGames(sw)"))      // only when the Switch folder holds games
    }

    @Test fun watermelonDsAddsTheCardFolderOnItsManageRomDirectoriesPage() {
        val t = src.resolve("data/TapScripts.kt").readText()
        val fn = t.substring(t.indexOf("private fun melonds("), t.indexOf("val MELONDS_SETUP"))
        val dlg = fn.indexOf("Step.IfShown(Build75tRules.RESTORED_DIALOG")
        val add = fn.indexOf("Step.IfShown(\"(?i)^ADD DIRECTORY$\"", dlg)
        assertTrue(add > dlg)
        assertTrue(fn.indexOf("Step.Press(\"(?i)^ADD DIRECTORY$\"", add) > add)
        assertTrue(fn.indexOf("pickIn(nds)", add) > fn.indexOf("^ADD DIRECTORY$", add))
        assertTrue(fn.contains("Manage ROM directories"))
        assertFalse(fn.substring(add, add + 700).contains("CANCEL"))           // never presses Cancel
    }

    /** 28 Dec, Flip 2: the games moved to the card, and the same page came up when its folder was set again. */
    @Test fun watermelonDsAddsTheCardFolderWhenItsFolderIsSetAgain() {
        val t = src.resolve("data/TapScripts.kt").readText()
        val fn = t.substring(t.indexOf("private fun melonds("), t.indexOf("val MELONDS_SETUP"))
        val again = fn.substring(fn.indexOf("Step.IfNoGrant(\"nds\""), fn.indexOf("if (bios == null) emptyList()"))
        val add = again.indexOf("Step.Press(\"(?i)^ADD DIRECTORY$\"")
        assertTrue(add > again.indexOf("Step.Press(\"^Search directory$\")"))
        assertTrue(again.indexOf("pickIn(nds)") > add)
        assertTrue(again.lastIndexOf("Step.IfShown(\"^Search directory$\"") > again.indexOf("pickIn(nds)")) // left-open page closed
    }

    @Test fun aRetroidLauncherNeverOpenedIsAToDoNotAFailure() {
        val t = src.resolve("data/TapScripts.kt").readText()
        val s = t.substring(t.indexOf("val RETROID_LAUNCHER_SETUP"), t.indexOf("val RG_HOME_SETUP"))
        assertTrue(s.contains("RetroidLauncherDb.NOT_OPENED"))
    }
}
