package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.OldCard
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 29 Dec (RP Duo): Dolphin and hakuX still held folders on SD cards that aren't in the handheld. */
class OldCardDolphinTest {
    private val there = { v: String -> v == "75D7-DC5F" || v == "primary" }
    private val old = "content://com.android.externalstorage.documents/tree/F929-FA97%3ARoms%2FGc"
    private val now = "content://com.android.externalstorage.documents/tree/75D7-DC5F%3AROMs%2FRoms%2Fgc"

    @Test fun onlyMissingCardsMeansAddThisCard() = assertTrue(OldCard.allGone(listOf(old, "/storage/191C-1A43/Roms/wii"), there))
    @Test fun aFolderThatIsThereIsLeftAlone() = assertFalse(OldCard.allGone(listOf(old, now), there))
    @Test fun noFoldersIsNotAnOldCard() = assertFalse(OldCard.allGone(emptyList(), there))
    @Test fun hakuxRunsAgainAfterACardChange() = assertTrue("com.rfandango.haku_x" in OldCard.READDS && "org.dolphinemu.dolphinemu" in OldCard.READDS)
}
