package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.FirmwareFinder
import com.example.sdcardautoloadforandroidsetup.data.ParkRules
import com.example.sdcardautoloadforandroidsetup.data.PickRules
import com.example.sdcardautoloadforandroidsetup.data.PickRules.Box
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Fixes from the review of test 68 (GoldenCardBuild/REVIEW_TEST68.md), as pure rules. */
class Review68Test {
    @get:Rule val tmp = TemporaryFolder()

    // Finding 5: the stall clock only counts while the parked app is looked at often.
    @Test fun parkedLookAfterALongGapIsNotAStall() {
        val min = 60_000L
        val parked = 0L
        // Parked, then another app took 15 minutes: same text, first look must keep waiting.
        val first = ParkRules.look(15 * min, "Importing", "Importing", moved = parked, lastLook = parked, parkedAt = parked, stallMs = 4 * min)
        assertNull(first.verdict)
        assertEquals(15 * min, first.moved)
        // Then looks every 20 s with no change: given up after 4 minutes.
        var moved = first.moved; var last = 15 * min; var t = last
        var verdict: String? = null
        while (verdict == null && t < 30 * min) {
            t += 20_000
            val l = ParkRules.look(t, "Importing", "Importing", moved, last, parked, 4 * min)
            moved = l.moved; last = t; verdict = l.verdict
        }
        assertEquals("stalled", verdict)
        assertTrue(t - 15 * min in (4 * min)..(4 * min + 20_000))
    }

    @Test fun parkedJobHasAThreeHourCap() {
        val h = 3_600_000L
        val l = ParkRules.look(3 * h + 1, "10 of 76", "9 of 76", moved = 3 * h, lastLook = 3 * h, parkedAt = 0, stallMs = 240_000)
        assertEquals("overdue", l.verdict)
    }

    // Finding 10: only the roots list's own rows count.
    private fun title(t: String, top: Int, left: Int = 0, right: Int = 600) = Box(t, "android:id/title", left, top, right, top + 44)

    @Test fun belowDownloadsIgnoresTheToolbarTitleAndFiles() {
        val screen = listOf(
            Box("Downloads", "", 150, 80, 600, 140),                       // toolbar title
            Box("PS3UPDAT.PUP", "com.android.documentsui:id/item_title", 150, 300, 900, 350))
        assertNull(PickRules.belowDownloads(screen))
        assertFalse(PickRules.rootsShown(screen))
    }

    @Test fun belowDownloadsTakesTheRootUnderDownloads() {
        val roots = listOf(title("Recent", 200), title("Downloads", 300), title("RG557", 400),
            Box("54 GB free", "android:id/summary", 0, 445, 600, 470), title("SD card", 500))
        assertEquals("RG557", PickRules.belowDownloads(roots)?.text)
        assertTrue(PickRules.rootsShown(roots))
        // Internal storage wanted with a real card in: the card's row is refused.
        val cardFirst = listOf(title("Downloads", 300), title("SD card", 400), title("RG557", 500))
        assertNull(PickRules.belowDownloads(cardFirst, refuse = "SD card"))
    }

    @Test fun firstCrumbIsThePathBarStart() {
        val s = listOf(Box("0", "com.android.documentsui:id/breadcrumb_text", 236, 171, 312, 285),
            Box("RG557", "com.android.documentsui:id/breadcrumb_text", 0, 171, 179, 285))
        assertEquals("RG557", PickRules.firstCrumb(s))
        assertNull(PickRules.firstCrumb(emptyList()))
    }

    // Finding 11: Citra's ⋮ menu.
    @Test fun citraMenuOnTheRg557HasNoFolderEntry() {
        assertNull(PickRules.citraFolderEntry(listOf("Input Binding", "Combo Key Settings", "Install CIA", "Multiplayer", "Refresh Library", "About")))
        assertNull(PickRules.citraFolderEntry(listOf("Import from Chrome", "Games from file")))
        assertEquals("Add Game Folder", PickRules.citraFolderEntry(listOf("Settings", "Add Game Folder", "About")))
    }

    // Finding 24: top-bar buttons in dp.
    @Test fun topBarButtonsInDp() {
        // The same 48 dp button 10 dp from the top: Konkr (density 1.75) and Duo (density 3).
        fun btn(d: Float) = Box("", "", 0, (10 * d).toInt(), (48 * d).toInt(), ((10 + 48) * d).toInt(), clickable = true)
        assertEquals(1, PickRules.topBarButtons(listOf(btn(1.75f)), 1.75f).size)
        assertEquals(1, PickRules.topBarButtons(listOf(btn(3f)), 3f).size)
        // A list row 300 dp down is not a top-bar button.
        assertEquals(0, PickRules.topBarButtons(listOf(Box("", "", 0, 900, 144, 1044, clickable = true)), 3f).size)
    }

    // Finding 7: the press before a picker step.
    @Test fun pickerLookAhead() {
        assertTrue(PickRules.pickerNext(listOf("", "picker"), 0))
        assertTrue(PickRules.pickerNext(listOf("", "pause", "picker"), 0))
        assertFalse(PickRules.pickerNext(listOf("", "", "picker"), 0))
        assertFalse(PickRules.pickerNext(listOf(""), 0))
    }

    // Finding 26: never close what may be the owner's own Eden build's crash box.
    @Test fun crashDialogRule() {
        assertFalse(PickRules.mayCloseCrash("dev.eden.nx2", "Eden has stopped", null, true))
        assertFalse(PickRules.mayCloseCrash("android", "Eden keeps stopping", null, true))
        assertFalse(PickRules.mayCloseCrash("android", "Eden keeps stopping", "org.citra.emu", true))
        assertTrue(PickRules.mayCloseCrash("android", "Eden keeps stopping", "dev.eden.eden_emulator", true))
        assertTrue(PickRules.mayCloseCrash("android", "Eden keeps stopping", null, false))
        assertTrue(PickRules.mayCloseCrash("android", "Citra keeps stopping", null, true))
    }

    // Finding 17: a user's "<name>.part" survives the copy to the card.
    @Test fun usersPartFileSurvivesToCard() {
        val card = tmp.newFolder("card"); val bios = File(card, "bios").apply { mkdirs() }
        val users = File(bios, "PS3UPDAT.PUP.part").apply { writeText("mine") }
        val src = File(tmp.newFolder("internal"), "PS3UPDAT.PUP").apply { writeText("firmware") }
        val t = FirmwareFinder.toCard(src, card)
        assertEquals(File(bios, "PS3UPDAT.PUP"), t)
        assertTrue(users.isFile); assertEquals("mine", users.readText())
    }

    // Finding 18: firmware in Roms/bios is found.
    @Test fun firmwareInRomsBiosIsFound() {
        val f = File(tmp.root, "Roms/bios/Ps3/PS3UPDAT.PUP").apply { parentFile!!.mkdirs(); writeText("x") }
        assertEquals(f, FirmwareFinder.scan(tmp.root)["PS3UPDAT.PUP"])
    }
}
