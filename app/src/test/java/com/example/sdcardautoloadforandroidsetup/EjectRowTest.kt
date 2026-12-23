package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.PickRules.Box
import com.example.sdcardautoloadforandroidsetup.data.PickerRead
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 23 Dec (owner, Odin 3 Portal aPS3e file picker): the card is the drawer row with an eject button, whatever its name. */
class EjectRowTest {
    private fun row(t: String, top: Int) = Box(t, "android:id/title", 147, top, 400, top + 50)
    private val eject = Box("Eject", "com.android.documentsui:id/action_icon", 540, 775, 595, 830, true)
    private fun drawer(card: String) = listOf(
        Box("Open from", "", 36, 85, 300, 140), row("Audio", 195), row("Documents", 323), row("Downloads", 451),
        row("Odin3 Portal", 637), row(card, 775), eject, row("aPS3e", 963), Box("777 GB free", "android:id/summary", 147, 1013, 300, 1040))

    @Test fun anyCardNameIsFound() {
        for (n in listOf("Samsung SD card", "SanDisk", "Disk", "SD card", "Card", "USB drive")) assertEquals(n, PickerRead.ejectRow(drawer(n))?.text)
    }

    @Test fun noEjectButtonMeansNoGuess() {
        assertNull(PickerRead.ejectRow(drawer("Samsung SD card").filter { it !== eject }))
    }

    @Test fun anAppRowIsNeverTheCard() {
        val appEject = Box("Eject", "com.android.documentsui:id/action_icon", 540, 963, 595, 1013, true)
        assertNull(PickerRead.ejectRow(listOf(Box("Open from", "", 36, 85, 300, 140), row("Downloads", 451), row("Xenia Edge", 963), appEject)))
    }
}
