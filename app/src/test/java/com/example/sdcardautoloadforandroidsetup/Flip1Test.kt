package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build72cRules
import com.example.sdcardautoloadforandroidsetup.data.Build75xRules
import com.example.sdcardautoloadforandroidsetup.data.PickRules
import com.example.sdcardautoloadforandroidsetup.data.PickerRead
import com.example.sdcardautoloadforandroidsetup.data.WindowRules
import org.junit.Assert.*
import org.junit.Test

/** 30 Dec 2026: what stopped the Retroid Pocket Flip and Anbernic RG 47G1 runs. */
class Flip1Test {
    private fun row(text: String, id: String, top: Int) = PickRules.Box(text, id, 107, top, 452, top + 32, false)

    @Test fun theRecentPageIsNotTheOpenMenu() {
        val page = listOf(row("Recent", "", 71), row("Show roots", "", 71), row("RECENT FILES", "com.android.documentsui:id/header_title", 146), row("template.xml", "android:id/title", 241))
        assertFalse(PickRules.rootsShown(page))
        assertTrue(PickRules.rootsShown(page + listOf(row("Open from", "", 53), row("Downloads", "android:id/title", 256))))
    }

    @Test fun anOpenedFolderIsKnownByItsTitle() {
        val root = listOf(row("Samsung SD card", "", 71), row("Samsung SD card", "com.android.documentsui:id/breadcrumb_text", 150), row("bios", "android:id/title", 160))
        assertFalse(PickerRead.titled(root, "bios", 180)) // only its row, even right under the title bar
        assertTrue(PickerRead.titled(listOf(row("bios", "", 71)), "bios", 180))
        assertTrue(PickerRead.titled(listOf(row("FILES IN BIOS", "com.android.documentsui:id/header_title", 230)), "bios", 180))
        assertFalse(PickerRead.titled(listOf(row("bios", "com.android.documentsui:id/breadcrumb_text", 71)), "bios", 180))
    }

    /** The Flip's menu over its Recent page: MADE-UP positions (not a dump), for the case of a file behind standing higher than the first row. */
    @Test fun theMenusRowsAreNotTheFilesBehindIt() {
        fun r(t: String, id: String, l: Int, top: Int) = PickRules.Box(t, id, l, top, l + 340, top + 32, false)
        val s = listOf(r("template.xml", "android:id/title", 122, 160), r("template.xml", "android:id/title", 439, 160), r("Open from", "", 26, 53), r("Recent", "android:id/title", 107, 163),
            r("Downloads", "android:id/title", 107, 256), r("Retroid Pocket 3.5 Flip", "android:id/title", 107, 391), r("Samsung SD card", "android:id/title", 107, 491), r("aPS3e", "android:id/title", 107, 628))
        assertEquals("Samsung SD card", PickerRead.drawerRow(s, "Samsung SD card")?.text)
        assertEquals(listOf("Recent", "Downloads", "Retroid Pocket 3.5 Flip", "Samsung SD card", "aPS3e"), PickerRead.drawerRows(s).map { it.text })
    }

    @Test fun aLongFolderIsSearchedNotPagedForever() {
        assertFalse(Build75xRules.searchNow(1, 60_000)) // a slow list gets a second look
        assertFalse(Build75xRules.searchNow(5, 30_000))
        assertTrue(Build75xRules.searchNow(2, 75_000))
    }

    @Test fun aFolderNameEndingInASpaceIsFound() {
        assertEquals(1, Build72cRules.folderRowIndex(listOf("Winlator", "Xbox "), "Xbox ", exactOnly = true))
        assertTrue(Build72cRules.pathBarIs(listOf("Card", "ROMs", "Winlator", "Xbox"), listOf("ROMs", "Winlator", "Xbox ")))
    }

    @Test fun aBuiltInRetroArchIsOpenedOnce() {
        assertTrue(Build75xRules.retroArchNeverOpened("com.retroarch.aarch64", filesFolder = true, cfg = false))
        assertFalse(Build75xRules.retroArchNeverOpened("com.retroarch.aarch64", filesFolder = true, cfg = true))
        assertFalse(Build75xRules.retroArchNeverOpened("com.flycast.emulator", filesFolder = true, cfg = false))
    }

    @Test fun android11sFullScreenHintIsClosed() {
        val a = WindowRules.decide(listOf(WindowRules.Seen("Viewing full screen", "android"), WindowRules.Seen("Got it", "android")), "com.flycast.emulator")!!
        assertEquals("Got it", a.button); assertEquals("android", a.inPkg)
    }

    @Test fun ppssppsCutOffWordsAreKnown() {
        val r = Regex("Choose where to keep PS|Create or Choose a PS", RegexOption.IGNORE_CASE)
        for (t in listOf("Choose where to keep PSP d", "OCreate or Choose a PSF", "Create or Choose a PSP folder")) assertTrue(t, r.containsMatchIn(t))
    }
}
