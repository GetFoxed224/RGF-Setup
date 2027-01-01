package com.example.sdcardautoloadforandroidsetup

import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** 1 Jan 2027 (owner, RG 47G1): "not really buttons, just highlighted words". Small buttons are drawn as buttons, and no title uses their orange. */
class ButtonsTest {
    private val ui = File("src/main/java/com/example/sdcardautoloadforandroidsetup/ui")
    private val screens = ui.listFiles()!!.filter { it.extension == "kt" }
    @Test fun smallButtonsAreDrawnAsButtons() {
        val focus = File(ui, "theme/Focus.kt").readText()
        assertTrue(Regex("fun GoldTextButton\\([\\s\\S]*?\\) = GoldTonalButton\\(").containsMatchIn(focus))
        for (f in screens) assertFalse("${f.name}: a bare word button", Regex("(?<![A-Za-z])TextButton\\(").containsMatchIn(f.readText()))
    }
    @Test fun noTitleIsOrange() {
        for (f in screens) f.readLines().filter { "Text(" in it && Regex("typography\\.title\\w+, color = MaterialTheme\\.colorScheme\\.primary\\b").containsMatchIn(it) }
            .forEach { assertTrue("${f.name}: $it", "ui_rgf_setup" in it || "\"RGF\"" in it || "✓" in it) }
    }
    @Test fun theMainPagesShowNoRawStoragePath() {
        val w = File(ui, "WizardScreen.kt").readText()
        assertFalse("v.path.absolutePath}" in w)
        assertTrue("plainFolder(" in File(ui, "ArtworkScreen.kt").readText())
    }
    /** The storage names the app makes itself ("SD Card (75D7-DC5F)") have a phrase of their own in every language. */
    @Test fun theCardsNameIsTranslated() {
        val res = File("src/main/res").listFiles()!!.filter { it.name.startsWith("values") && File(it, "strings.xml").exists() }.associate { it.name to File(it, "strings.xml").readText() }
        assertEquals(10, res.size)
        assertTrue(">SD Card (%1\$s)<" in res.getValue("values"))
        for ((n, t) in res) assertTrue(n, "\"rt_sd_card_named\"" in t)
        assertTrue("R.string.rt_sd_card_named," in File(ui, "Phrases.kt").readText())
        // Only the name itself: it must not swallow "SD Card (75D7-DC5F): systems: 7, games: 280 (...)", which left "games:" in English.
        val names = File(ui, "Phrases.kt").readText().substringAfter("NAMES = ").substringBefore("\n\n")
        assertTrue("rt_sd_card_named" in names)
        val slot = Regex("SD Card \\(([A-Z0-9][^.:;]{1,40})\\)")
        assertTrue(slot.matches("SD Card (75D7-DC5F)"))
        assertFalse(slot.matches("SD Card (75D7-DC5F): systems: 7, games: 280 (PSP 55, ...)"))
    }
    /** The questions before a run come up over the page its button was on; Set up opens when the run starts (not before). */
    @Test fun questionsStayOnTheAppsPage() {
        val vm = File(ui, "MainViewModel.kt").readText().replace("\r\n", "\n")
        for (f in listOf("fun installApps(", "fun installApp(", "fun updateHandheld("))
            assertFalse(f, "AppTab.SETUP" in vm.substringAfter(f).substringBefore("\n    }\n"))
        assertTrue("wizardPage = WIZARD_RUN_PAGE, tab = AppTab.SETUP" in vm.substringAfter("private fun confirmPickerNow()").substringBefore("\n    }\n"))
        assertTrue("viewModel.installApps(ticked)" in File(ui, "TabsScreen.kt").readText()) // Cancel keeps the ticks
    }
    @Test fun losslessAloneHasItsOwnWords() {
        val box = File(ui, "WizardScreen.kt").readText().substringAfter("fun KeysDialog(").substringBefore("fun CannoliDialog(")
        assertTrue("if (losslessOnly) R.string.ui_lossless_title else R.string.ui_keys_and_firmware" in box && "ui_lossless_which" in box)
        assertTrue("plainFolder(path)" in box && "ui_found_here" in box) // a place, not "Download/Lossless.dll"
    }
    /** Owner, RG 47G1, 1 Jan 2027: 360 Bones alone, and the end screen listed 30 apps that weren't picked and 360 Bones twice. */
    @Test fun theEndScreenIsAboutTheAppsThatWerePicked() {
        val s = com.example.sdcardautoloadforandroidsetup.model.RunStatus.entries.associateBy { it.name }
        fun r(app: String, pkg: String, part: String, st: String, note: String = "") = com.example.sdcardautoloadforandroidsetup.model.RunResult(app, pkg, part, s.getValue(st), note)
        val g = com.example.sdcardautoloadforandroidsetup.ui.DoneGroups(com.example.sdcardautoloadforandroidsetup.ui.DashboardUiState(results = listOf(
            r("360 Bones", "b", "install", "DONE", "v1.2"), r("360 Bones", "b", "first run", "DONE"), r("360 Bones", "b", "setup", "CHECKED"),
            r("RetroArch", "ra", "app", "LEFT_ALONE", "not ticked for this run"), r("PPSSPP", "p", "app", "LEFT_ALONE", "you already had it"))))
        assertEquals(listOf("360 Bones"), g.checked.map { it.app })
        assertTrue(g.unchecked.isEmpty())
        assertEquals(listOf("PPSSPP"), g.leftAlone.map { it.app })
        assertFalse("\"not ticked for this run\" })" in File(ui, "MainViewModel.kt").readText())
    }
}
