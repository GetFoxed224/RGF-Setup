package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.ScreenText
import com.example.sdcardautoloadforandroidsetup.data.ScreenText.Line
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 23 Dec (OCR): the matching the PPSSPP and slot. steps rely on, read off the saved screens (maps/...). */
class ScreenTextTest {
    // PPSSPP 2.0 Welcome page (crawl-2.0-thor 01-first): the OK button's folder icon may be read as a letter.
    private val welcome = listOf(Line("Welcome to PPSSPP!", 240, 50), Line("Choose where to keep PSP data (Memory Stick)", 410, 158),
        Line("D OK", 1520, 182), Line("Create or Choose a PSP folder", 350, 270), Line("What's this?", 1600, 316))

    @Test fun okIsFoundWhateverTheIconReadsAs() {
        assertEquals(1520, ScreenText.find(welcome, "(^|\\W)OK$")!!.x)
        assertEquals(1520, ScreenText.find(listOf(Line("OK", 1520, 182)), "(^|\\W)OK$")!!.x)
        assertEquals(1520, ScreenText.find(listOf(Line("V OK", 1520, 214)), "(^|\\W)OK$")!!.x) // 2.0's tick
    }

    @Test fun wordsInsideOtherWordsDontCount() {
        assertNull(ScreenText.find(listOf(Line("Took a while", 10, 10), Line("BOOK", 10, 20)), "(^|\\W)OK$"))
    }

    @Test fun topMostWinsAndCaseIsIgnored() {
        val slot = listOf(Line("SLOT. FOLDER", 300, 243), Line("CHOOSE ROM FOLDER", 450, 360), Line("MENU", 150, 66), Line("LIBRARY", 240, 122))
        assertEquals(360, ScreenText.find(slot, "choose rom folder")!!.y)
        assertEquals(122, ScreenText.find(slot, "^LIBRARY$|CART STUDIO")!!.y)
    }

    @Test fun screenshotsAreNeverWrittenToTheDevice() {
        val src = File("src/main/java/com/example/sdcardautoloadforandroidsetup/data/ScreenText.kt").readText()
        assertTrue(src.contains("MainScreen.screenshot()") && src.contains("bmp.recycle()"))
        assertTrue(!src.contains("screenshotTo(") && !src.contains("writeBytes") && !src.contains("FileOutputStream"))
    }
}

/** Fable 23 Dec (4): a line holding two buttons never takes the tap from the word itself. */
class ScreenTextRowTest {
    @Test fun theWordBeatsTheLineOnTheSameRow() {
        val read = listOf(Line("Back OK", 500, 300), Line("Back", 300, 301), Line("OK", 700, 299))
        assertEquals(700, ScreenText.find(read, "(^|\\W)OK$")!!.x)
    }
    @Test fun aLowerRowNeverWins() {
        val read = listOf(Line("OK", 700, 900), Line("D OK", 1520, 182))
        assertEquals(1520, ScreenText.find(read, "(^|\\W)OK$")!!.x)
    }
}

/** 23 Dec (Odin 3 Portal, PPSSPP 2.0.2): what the reader really read on its Memory Stick folder page. */
class PpssppOkTest {
    private val ok = com.example.sdcardautoloadforandroidsetup.data.TapScripts.PPSSPP_OK
    @Test fun theTickReadAsVStillCounts() {
        val read = listOf(Line("< Memory Stick folder", 300, 66), Line("Already contains PSP data", 300, 209), Line("VOK", 1500, 214))
        assertEquals(1500, ScreenText.find(read, ok)!!.x)
    }
    @Test fun plainAndIconOkCount() {
        assertEquals(1520, ScreenText.find(listOf(Line("D OK", 1520, 182)), ok)!!.x)
        assertEquals(80, ScreenText.find(listOf(Line("OK", 80, 228), Line("Back", 98, 332)), ok)!!.x)
    }
    @Test fun wordsEndingInOkDont() {
        assertNull(ScreenText.find(listOf(Line("BOOK", 10, 10), Line("Took", 10, 20), Line("LOOK", 10, 30)), ok))
    }
}
