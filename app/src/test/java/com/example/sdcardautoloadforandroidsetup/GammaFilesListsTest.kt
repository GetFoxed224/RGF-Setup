package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.GammaFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * GammaOS fork (1 Dec 2026): a text edit once added X1 Box to the NetherSX2 list too, so the NetherSX2 recipe ran on X1 Box
 * (a test install; caught on the Duo Lite). Each recipe's package list holds only its own apps, and every recipe is in HANDLED.
 */
class GammaFilesListsTest {
    @Test fun netherListIsOnlyNetherSx2() {
        assertEquals(listOf("xyz.aethersx2.android", "xyz.aethersx2.tturnip", "xyz.aethersx2.cturnip"), GammaFiles.NETHERSX2)
    }

    @Test fun everyRecipeIsHandled() {
        val recipes = GammaFiles.NETHERSX2 + listOf(GammaFiles.HAKUX, GammaFiles.MELONDS, GammaFiles.WATERMELONDS, GammaFiles.X1BOX, GammaFiles.XENDROID,
            GammaFiles.CEMU, GammaFiles.DOLPHIN, GammaFiles.DUCKSTATION, GammaFiles.EDEN, GammaFiles.ARMSX1, GammaFiles.ARMSX2,
            GammaFiles.APS3E, GammaFiles.ESDE, GammaFiles.CANNOLI, GammaFiles.NEOSTATION, GammaFiles.COCOON, "org.azahar_emu.azahar", "org.citra.emu")
        for (p in recipes) assertTrue("$p missing from HANDLED", p in GammaFiles.HANDLED)
        assertEquals("no package twice", recipes.size, recipes.toSet().size)
    }

    @Test fun xendroidDataStoreBytesMatchWhatItWrote() {
        // xendroid_prefs.preferences_pb as Xendroid itself wrote it on the Duo Lite (xxd, 1 Dec).
        val hex = "0a4d0a0d67616d655f6469725f70617468123c2a3a2f73746f726167652f30303030303030302d303030302d303030302d303030302d3030303030303030303030312f526f6d732f58626f78333630"
        val want = hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val got = GammaFiles.dataStoreString("game_dir_path", "/storage/00000000-0000-0000-0000-000000000001/Roms/Xbox360")
        assertEquals(want.toList(), got.toList())
    }

    @Test fun dualStackPruneKeepsOthersAndInstalled() {
        val g = com.example.sdcardautoloadforandroidsetup.data.GammaOs
        // RG DS, 1 Dec: stale RGF entries filled the list; the owner's own entries must stay.
        val cur = "com.dsemu.drastic,io.github.rfandango.azahar,org.citra.emu,me.magnum.melondualds"
        assertEquals("com.dsemu.drastic,io.github.rfandango.azahar,me.magnum.melondualds",
            g.pruneUninstalled(cur) { it == "me.magnum.melondualds" || it == "io.github.rfandango.azahar" })
        assertEquals(cur, g.pruneUninstalled(cur) { true })
    }

    @Test fun emptyGamesSetIsNotAFolder() {
        assertTrue(!GammaFiles.hasPaths("<set name=\"GameList/RecursivePaths\" />"))
        assertTrue(GammaFiles.hasPaths("<set name=\"GameList/RecursivePaths\">\n        <string>content://x</string>\n    </set>"))
        assertTrue(GammaFiles.hasPaths("<set name=\"GameList/Paths\"><string>/a</string></set>"))
    }

    @Test fun dataStoreLongAndUtf8Values() {
        // Lengths over 127 need two varint bytes; lengths are bytes, not characters.
        val long = "/storage/emulated/0/" + "x".repeat(200)
        val b = GammaFiles.dataStoreString("k", long)
        // entry tag, then a 2-byte varint for the entry length (> 127).
        assertEquals(0x0a.toByte(), b[0]); assertTrue((b[1].toInt() and 0x80) != 0)
        val total = (b[1].toInt() and 0x7f) or (b[2].toInt() shl 7)
        assertEquals(b.size - 3, total)
        val u = GammaFiles.dataStoreString("k", "/storage/é")
        val valueBytes = "/storage/é".toByteArray().size
        assertEquals(valueBytes.toByte(), u[u.size - valueBytes - 1])
    }

    @Test fun esdeDataStoreBytesMatchWhatItWrote() {
        // ES-DE 3.5.0s own settings.preferences_pb on the Duo Lite (1 Dec), after its startupCounter entry.
        val want = java.io.File("src/test/resources/esde-settings.preferences_pb").readBytes().drop(22)
        val c = "/storage/00000000-0000-0000-0000-000000000001"
        val u = "content://com.android.externalstorage.documents/tree/00000000-0000-0000-0000-000000000001%3A"
        val got = GammaFiles.dataStoreString("appDataDirectoryUri", u + "ES-DE") + GammaFiles.dataStoreString("appDataDirectory", "$c/ES-DE") +
            GammaFiles.dataStoreString("romDirectoryUri", u + "Roms") + GammaFiles.dataStoreString("romDirectory", "$c/Roms")
        assertEquals(want, got.toList())
    }
}
