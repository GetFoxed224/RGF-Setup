package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build72cRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Test 72w (gate 72v: Thor Daijishō keep-records box, Flip 2 Cocoon already linked). */
class Build72wTest {
    private val r = Build72cRules

    /** The Thor's dump at 15:33:42 (logs/thor-gate72v-logcat.txt). */
    private val keepBox = listOf("Do you want to keep records?",
        "If you choose to keep records, your items will persist. And will relink if items available again.", "REMOVE", "KEEP RECORDS")

    @Test fun daijisho_keepRecordsBoxSeen() = assertTrue(r.daijishoKeepRecordsBox(keepBox))
    @Test fun daijisho_keepRecordsCaseAndSpaces() = assertTrue(r.daijishoKeepRecordsBox(listOf(" Do you want to keep records? ", "Keep records")))
    @Test fun daijisho_pathsBoxIsNotIt() =
        assertFalse(r.daijishoKeepRecordsBox(listOf("Synchronization paths (Click to remove)", "/tree/primary:ROMs/Xbox360", "OK", "ADD")))
    @Test fun daijisho_titleAloneIsNotIt() = assertFalse(r.daijishoKeepRecordsBox(listOf("Do you want to keep records?", "REMOVE")))

    /** crawl-3.11-rotate-f2 44: heading, row title, then its value. */
    @Test fun cocoon_rowValueIsTheFolder() =
        assertTrue(r.cocoonShowsFolder(listOf("ES-DE Integration", "Link your ES-DE folder…", "ES-DE Folder", "ES-DE Folder", "RGF Artwork", "Media Type Mappings"), "RGF Artwork"))
    @Test fun cocoon_folderSelectedLine() = assertTrue(r.cocoonShowsFolder(listOf("Save & Resync", "Folder selected: RGF Artwork"), "RGF Artwork"))
    @Test fun cocoon_otherFolder() =
        assertFalse(r.cocoonShowsFolder(listOf("ES-DE Folder", "ES-DE Folder", "ES-DE", "Folder selected: ES-DE"), "RGF Artwork"))
    @Test fun cocoon_firstLinkNotSet() = assertFalse(r.cocoonShowsFolder(listOf("ES-DE folder", "ES-DE folder", "Not set"), "RGF Artwork"))
    @Test fun cocoon_rowLastNoValue() = assertFalse(r.cocoonShowsFolder(listOf("ES-DE folder"), "RGF Artwork"))
    @Test fun cocoon_blankFolderNever() = assertFalse(r.cocoonShowsFolder(listOf("ES-DE folder", ""), " "))

    @Test fun cocoon_errorWords() {
        assertTrue(r.cocoonErrorShown(listOf("Sync failed: permission denied")))
        assertTrue(r.cocoonErrorShown(listOf("Couldn't read the folder")))
        assertFalse(r.cocoonErrorShown(listOf("ES-DE Integration", "Save & Resync", "Save settings and refresh all linked ES-DE media and metadata")))
    }

    @Test fun cocoon_alreadyLinkedOkAfter60s() = assertTrue(r.cocoonAlreadyLinkedOk(true, 0, 60_000L, false))
    @Test fun cocoon_alreadyLinkedTooSoon() = assertFalse(r.cocoonAlreadyLinkedOk(true, 0, 59_999L, false))
    @Test fun cocoon_firstLinkNeverPassesThisWay() = assertFalse(r.cocoonAlreadyLinkedOk(false, 0, 180_000L, false))
    @Test fun cocoon_errorBlocks() = assertFalse(r.cocoonAlreadyLinkedOk(true, 0, 120_000L, true))
    @Test fun cocoon_batchesGoTheNormalWay() = assertFalse(r.cocoonAlreadyLinkedOk(true, 2, 120_000L, false))
}
