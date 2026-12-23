package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build72cRules
import com.example.sdcardautoloadforandroidsetup.data.Build72cRules.SwitchKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Test 74o (FLIP2_DAIJISHO_EDEN_DIAG.md, Retroid Pocket Flip 2, 2 Dec 2026). D1: Daijishō's SYNC is never pressed while it
 * lists a folder it holds no permission for. E2: a Switch update or DLC file is not a game. The strings are the Flip 2's own.
 */
class Test74oTest {
    private val r = Build72cRules
    private fun src(name: String): String = listOf(File("src/main/java/com/example/sdcardautoloadforandroidsetup/$name"),
        File("app/src/main/java/com/example/sdcardautoloadforandroidsetup/$name")).first { it.isFile }.readText()

    // ---- D1 ----

    @Test fun d1_deadPathsAreTheOnesWithNoGrant() {
        // The Flip 2 after the 13:08 run: four grants from RGF's picks, the restored library's paths from card 9C33-6BBD.
        val grants = listOf("primary:ROMs/n3ds", "primary:ROMs/dreamcast", "primary:ROMs/gb", "primary:ROMs/gba")
        assertEquals(listOf("/tree/9C33-6BBD:Roms/gba"), r.deadPaths(listOf("/tree/9C33-6BBD:Roms/gba", "/tree/primary:ROMs/gba"), grants))
        assertEquals(emptyList<String>(), r.deadPaths(listOf("/tree/primary:ROMs/gba"), grants))
        // Before the pick: nothing granted for this platform yet.
        assertEquals(listOf("/tree/9C33-6BBD:Roms/gc"), r.deadPaths(listOf(" /tree/9C33-6BBD:Roms/gc "), grants))
        // No grants at all (a restored library): every listed path is dead, each named once.
        assertEquals(listOf("/tree/9C33-6BBD:Roms/gb", "/tree/primary:ROMs/gb"),
            r.deadPaths(listOf("/tree/9C33-6BBD:Roms/gb", "/tree/primary:ROMs/gb", "/tree/9C33-6BBD:Roms/gb"), emptyList()))
        // A grant on a folder above, or on the whole storage, opens it; a neighbour with the same start does not.
        assertEquals(emptyList<String>(), r.deadPaths(listOf("/tree/75D7-DC5F:Roms/roms/ps2"), listOf("75D7-DC5F:Roms/roms")))
        assertEquals(emptyList<String>(), r.deadPaths(listOf("/tree/75D7-DC5F:Roms/ps2"), listOf("75D7-DC5F:")))
        assertEquals(listOf("/tree/primary:ROMs/gbc"), r.deadPaths(listOf("/tree/primary:ROMs/gbc"), listOf("primary:ROMs/gb")))
        // The same folder name on another card is not a grant for this one.
        assertEquals(listOf("/tree/9C33-6BBD:Roms/gba"), r.deadPaths(listOf("/tree/9C33-6BBD:Roms/gba"), listOf("75D7-DC5F:Roms/gba")))
        // Rows that are not paths (the box title) are never judged; nothing listed = nothing dead.
        assertEquals(emptyList<String>(), r.deadPaths(listOf("Synchronization paths (Click to remove)"), emptyList()))
        assertEquals(emptyList<String>(), r.deadPaths(emptyList(), grants))
    }

    @Test fun d1_stopLineSaysWhatIsWrongAndWhatToDo() {
        val line = r.daijishoDeadLine("GBA", listOf("/tree/9C33-6BBD:Roms/gba"))
        assertTrue(line.startsWith("GBA lists a folder Daijishō can't open (/tree/9C33-6BBD:Roms/gba)"))
        assertTrue(line.contains("Clear Daijishō's data in Android Settings") && line.endsWith("then run Set Up again"))
        assertTrue(r.saysWhatToDo(line)); assertFalse(r.saysWhatToDo("its Nintendo - GameCube page didn't open"))
        val many = r.daijishoDeadLine("GB", listOf("/tree/a:1", "/tree/a:2", "/tree/a:3"))
        assertTrue(many.contains("lists folders") && many.contains("(/tree/a:1, /tree/a:2 and 1 more)"))
        assertFalse(line.contains("\n"))
    }

    @Test fun d1_scriptChecksBeforeThePickAndBeforeSync() {
        val taps = src("data/TapScripts.kt")
        val dj = taps.substringAfter("val DAIJISHO_SETUP = Script(").substringBefore("private const val DJ_PKG")
        val first = dj.indexOf("daijishoDeadStop(short)"); val last = dj.lastIndexOf("daijishoDeadStop(short)")
        val pick = dj.indexOf("PressId(\"android:id/button3\")"); val sync = dj.indexOf("Step.PressId(\"android:id/button1\")")
        assertTrue(first in 0 until pick) // before ADD MORE
        assertTrue(last in (pick + 1) until sync) // again after the picks, before SYNC
        val stop = taps.substringAfter("private fun daijishoDeadStop(short: String): String? {").substringBefore("\n    }\n")
        assertTrue(stop.contains("PostChecks.invalidate()") && stop.contains("PostChecks.treeGrantsOf(DJ_PKG) ?: return null"))
        assertTrue(stop.contains("Step.PressId(\"android:id/button2\")")) // FINISH
        assertFalse(stop.contains("button1")) // never SYNC
        // 74r (owner 2 Dec): Daijishō's own data only, after FINISH
        assertTrue(stop.indexOf("button2") in 0 until stop.indexOf("pm clear \$DJ_PKG"))
        // The stop line doesn't end "set it by hand" when it already says what to do.
        assertTrue(src("ui/MainViewModel.kt").contains("Build72cRules.saysWhatToDo(reason)) \"\${s.name}: stopped (\$reason)\" else"))
    }

    // ---- E2 ----

    @Test fun e2_switchKindFromTheName() {
        assertEquals(SwitchKind.UPDATE, r.switchKind("Hollow Knight Silksong [010013C00E930800] [v327680].nsp")) // the Flip 2's file
        assertEquals(SwitchKind.GAME, r.switchKind("Hollow Knight Silksong [010013C00E930000] [v0].nsp"))
        assertEquals(SwitchKind.DLC, r.switchKind("Some Game [0100ABCD12341001][v0].nsp"))
        assertEquals(SwitchKind.UPDATE, r.switchKind("game (010013c00e930800).nsz")) // lower case, round brackets
        assertEquals(SwitchKind.GAME, r.switchKind("Game [0100ABCD12340000].xci"))
        assertEquals(SwitchKind.UPDATE, r.switchKind("Game [0100ABCD12340800].xci")) // the ID wins over the extension
        // No title ID in the name.
        assertEquals(SwitchKind.GAME, r.switchKind("Zelda.xci")); assertEquals(SwitchKind.GAME, r.switchKind("Zelda.XCZ"))
        assertEquals(SwitchKind.UPDATE, r.switchKind("Zelda [UPD].nsp")); assertEquals(SwitchKind.UPDATE, r.switchKind("Zelda (Update).nsp"))
        assertEquals(SwitchKind.DLC, r.switchKind("Zelda [DLC].nsp"))
        assertEquals(SwitchKind.GAME, r.switchKind("Zelda.nsp")); assertEquals(SwitchKind.GAME, r.switchKind("Game [0100].nsp"))
        assertEquals(SwitchKind.GAME, r.switchKind("homebrew.nro")); assertEquals(SwitchKind.GAME, r.switchKind("0123456789abcdef0123456789abcdef.nca"))
        assertEquals(SwitchKind.GAME, r.switchKindOfId("010013C00E930000")); assertEquals(SwitchKind.UPDATE, r.switchKindOfId("010013C00E930800"))
    }

    /** A cut-down .nsp file table: "PFS0", then names; the ticket is named by its rights ID (title ID + 16 more digits). */
    private fun pfs0(vararg names: String): ByteArray =
        "PFS0".toByteArray() + ByteArray(12) + names.joinToString("\u0000").toByteArray(Charsets.ISO_8859_1) + ByteArray(8)

    @Test fun e2_switchKindFromTheFileTableWhenTheNameHasNoId() {
        // The Flip 2's update: Eden wrote the rights ID 010013C00E9308000000000000000012 for it.
        val update = pfs0("320b54f4f7c265bce22a56e231efa775.cnmt.xml", "010013c00e9308000000000000000012.tik", "010013c00e9308000000000000000012.cert")
        assertEquals(SwitchKind.UPDATE, r.switchKind("Silksong.nsp", update))
        assertEquals(SwitchKind.GAME, r.switchKind("Silksong.nsp", pfs0("010013c00e9300000000000000000012.tik")))
        assertEquals(SwitchKind.DLC, r.switchKind("Silksong.nsp", pfs0("010013c00e9310010000000000000012.tik")))
        assertEquals(SwitchKind.GAME, r.switchKind("Silksong.nsp", pfs0("320b54f4f7c265bce22a56e231efa775.nca"))) // no ticket: a game, as before
        assertEquals(SwitchKind.GAME, r.switchKind("Silksong.nsp", "x".toByteArray())) // not a file table
        assertEquals(SwitchKind.GAME, r.switchKind("Silksong.nsp", null))
        assertEquals(SwitchKind.GAME, r.switchKind("Silksong [010013C00E930000].nsp", update)) // the name is read first
    }

    @Test fun e2_onlyBaseGamesCount() {
        val root = java.nio.file.Files.createTempDirectory("t74o").toFile()
        try {
            val sw = File(root, "ROMs/switch").apply { mkdirs() }
            File(sw, "systeminfo.txt").writeText("x")
            File(sw, "Hollow Knight Silksong [010013C00E930800] [v327680].nsp").writeText("x")
            assertEquals(0, r.switchGameCount(sw)) // the Flip 2 at 13:22: an update alone is no game
            var files = r.switchFiles(sw)
            assertEquals(listOf(SwitchKind.UPDATE), files.map { it.second })
            val where = "/storage/emulated/0/ROMs/switch"
            assertEquals("Eden: only an update file in $where (Hollow Knight Silksong [010013C00E930800] [v327680]); add the base game there too and Eden will list it",
                r.edenAddOnsOnly(where, files.map { it.first.name to it.second }))
            File(sw, "untagged-update.nsp").writeBytes(pfs0("010013c00e9308000000000000000012.tik"))
            File(sw, "dlc").mkdirs(); File(sw, "dlc/Pack [010013C00E931001].nsp").writeText("x")
            assertEquals(0, r.switchGameCount(sw))
            files = r.switchFiles(sw)
            assertTrue(r.edenAddOnsOnly(where, files.map { it.first.name to it.second }).startsWith("Eden: only update/DLC files in $where ("))
            assertTrue(r.edenAddOnsOnly(where, files.map { it.first.name to it.second }).contains(" and 1 more)"))
            // The base game beside its update (the Flip 2 now): one game.
            File(sw, "Hollow Knight Silksong [010013C00E930000] [v0].nsp").writeText("x")
            assertEquals(1, r.switchGameCount(sw))
            File(sw, "Plain.xci").writeText("x"); File(sw, "NoTag.nsp").writeText("x")
            assertEquals(3, r.switchGameCount(sw)) // untagged files still count as games
        } finally { root.deleteRecursively() }
        assertEquals("Eden: only a DLC file in X (a)", r.edenAddOnsOnly("X", listOf("a.nsp" to SwitchKind.DLC)).substringBefore(";"))
        assertEquals("Eden: only DLC files in X (a, b)", r.edenAddOnsOnly("X", listOf("a.nsp" to SwitchKind.DLC, "b.nsp" to SwitchKind.DLC)).substringBefore(";"))
        assertEquals("Eden: only update files in X (a, b)", r.edenAddOnsOnly("X", listOf("a.nsp" to SwitchKind.UPDATE, "b.nsp" to SwitchKind.UPDATE)).substringBefore(";"))
    }

    @Test fun e2_edenSaysSoPlainlyNotInRed() {
        val eden = src("data/TapScripts.kt").substringAfter("if (TapHelper.sees(\"No files were found\", pkg)) {").substringBefore("else if (deepScan)")
        assertTrue(eden.contains("if (n == 0 && files.isNotEmpty()) note(Build72cRules.edenAddOnsOnly(where, files.map { it.first.name to it.second }).replaceFirst(\"Eden\", app), problem = false)"))
        assertTrue(eden.contains("else note(\"\$app: its main screen still says")) // the red line stays for a real game Eden doesn't list
    }
}
