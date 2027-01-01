package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.*
import org.junit.Assert.*
import org.junit.Test

/** 1 Jan 2027 (owner, RG 47G1): plain folder names in the folder box, and the folder list skipped through instead of read page by page. */
class FolderWordsTest {
    @Test fun aFolderIsSaidPlainly() {
        assertEquals("SD card \u203A ROMs \u203A Xbox 360", FolderWords.trail("SD card", "/storage/75D7-DC5F/ROMs/Xbox 360"))
        assertEquals("Internal storage \u203A Roms", FolderWords.trail("Internal storage", "/storage/emulated/0/Roms"))
        assertEquals("Internal storage \u203A Downloads \u203A Lossless.dll", FolderWords.trail("Internal storage", "/storage/emulated/0/Download/Lossless.dll"))
        assertEquals("games folder: SD card \u203A ROMs \u203A PC (DOS); v1.2", FolderWords.inText("games folder: /storage/75D7-DC5F/ROMs/PC (DOS); v1.2", "Internal storage", "SD card"))
        assertEquals("games folder: SD card \u203A ROMs \u203A nds", FolderWords.inText("games folder: 75D7-DC5F:ROMs/nds", "Internal storage", "SD card"))
        assertEquals("games folder: Internal storage \u203A Roms", FolderWords.inText("games folder: primary:Roms", "Internal storage", "SD card"))
        assertEquals("12:30 v1.2, 2/3 done", FolderWords.inText("12:30 v1.2, 2/3 done", "Internal storage", "SD card"))
        assertEquals("SD card", FolderWords.trail("SD card", "/storage/75D7-DC5F"))
    }
    /** The walk of pressFolderRow on a list of [all], [per] rows a page; the pages read until [name] is found, or null. */
    private fun walk(all: List<String>, name: String, per: Int): Int? {
        val end = maxOf(0, all.size - per); var at = 0; var read = 0; var skip = true; var jumped = 0; var last = ""
        for (page in 0 until Build72cRules.PICKER_MAX_PAGES) {
            val r = all.subList(at, minOf(all.size, at + per)); read++
            if (Build72cRules.folderRowIndex(r, name, true) != null) return read
            if (jumped > 0 && Build75xRules.skippedPast(r, name)) { at = maxOf(0, at - (jumped + 2) * per); skip = false; jumped = 0; last = ""; continue }
            val sig = r.joinToString("|"); if (sig == last || at == end) return null
            last = sig; val n = if (skip) Build75xRules.pagesOn(r, name) else 1
            jumped = if (n > 1) n else 0; at = minOf(end, at + n * per)
        }
        return null
    }
    @Test fun everyFolderOfABigCardIsStillFoundAndFarOnesSooner() {
        val all = ('a'..'z').flatMap { c -> (0..8).map { "$c${'a' + it}sys" } } + listOf("3do", "3ds", "n3ds", "Xbox360", "xbox", "xboxone")
        val list = all.sortedBy { it.lowercase() }
        for (per in listOf(3, 4, 6, 9)) for (n in list) { val r = walk(list, n, per); if (list.size / per < 55) assertNotNull("$n, $per a page", r) }
        assertTrue("Xbox360 in far fewer looks than its 78 pages", walk(list, "Xbox360", 3)!! < 30)
    }
    @Test fun anOddListIsReadPageByPage() {
        assertEquals("not in A-Z order", 1, Build75xRules.pagesOn(listOf("snes", "gba", "nes"), "xbox"))
        assertEquals("other writing", 1, Build75xRules.pagesOn(listOf("アーケード", "gba"), "xbox"))
        assertEquals("its letter is next", 1, Build75xRules.pagesOn(listOf("wii", "x1"), "xbox"))
        assertEquals(Build75xRules.SKIP_PAGES, Build75xRules.pagesOn(listOf("3ds", "gba"), "xbox"))
    }
    @Test fun theBoxAsksAPlainQuestionInEveryLanguage() {
        for (l in listOf("", "-es", "-pt-rBR", "-fr", "-de", "-it", "-zh-rCN", "-ja", "-fil", "-in")) {
            val t = java.io.File("src/main/res/values$l/strings.xml").readText()
            for (k in listOf("right_folders", "where_games", "all_games", "games_found", "x_games", "no_games_yet", "bios", "bios_none", "other_folder", "choose_folder", "hint", "yes")) assertTrue("$l $k", "\"ui_ask_$k\"" in t)
        }
        val box = java.io.File("src/main/java/com/example/sdcardautoloadforandroidsetup/ui/WizardScreen.kt").readText().substringAfter("fun FolderAskDialog(").substringBefore("fun LookingAtGamesDialog")
        assertFalse("no raw path lines on screen", "tr(l)" in box || "ask.appLines" in box)
    }
}
