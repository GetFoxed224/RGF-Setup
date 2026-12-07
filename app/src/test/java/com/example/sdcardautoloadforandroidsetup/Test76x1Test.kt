package com.example.sdcardautoloadforandroidsetup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Test 76x1 (fast mode step A, owner 7 Dec 2026; FAST_MODE_PLAN.md): RetroHrai's library scan is left running in the
 * background instead of holding the run (A1), and a second app downloads ahead (A3).
 */
class Test76x1Test {
    private val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        .resolve("com/example/sdcardautoloadforandroidsetup")

    @Test fun retroHraiScanIsParked() {
        val taps = src.resolve("data/TapScripts.kt").readText()
        val parked = taps.substringAfter("private val RETROHRAI_SCAN_PARKED = listOf(").substringBefore("\n    )")
        assertTrue(parked.indexOf("Step.WaitFor(\"Building your library|^All Games\$\", 20_000, optional = true)") >= 0)
        assertTrue(parked.indexOf("Step.Park(\"^All Games\$\", \"library scan\")") > parked.indexOf("Step.WaitFor(\"Building"))
        assertTrue(parked.indexOf("Step.WaitFor(\"^All Games\$\", 60_000") > parked.indexOf("Step.Park("))
        // The first set-up parks; a wizard resumed on its Step 4 still waits it out (unchanged).
        assertTrue(taps.contains(") + RETROHRAI_SCAN_PARKED + listOf(Step.Pause(2_000)))))"))
        assertTrue(taps.contains("Step.IfShown(\"^Step 4 of 4|Building your library\", RETROHRAI_SCAN +"))
    }

    private val r = com.example.sdcardautoloadforandroidsetup.data.Build76xRules

    @Test fun digibitTitles_likeItsOwnScan() {
        assertEquals("7th Saga, The", r.digibitTitle("7th Saga, The (USA).zip"))
        assertEquals("90 Minutes - European Prime Goal", r.digibitTitle("90 Minutes - European Prime Goal (Europe).zip"))
        assertEquals("azahar log", r.digibitTitle("azahar_log.txt"))
        assertEquals("Mario & Luigi - Dream Team", r.digibitTitle("Mario & Luigi - Dream Team (USA) (En,Fr,Es).cci"))
        assertEquals("Game", r.digibitTitle("Game (USA) [!].zip"))
        assertEquals("(Untitled)", r.digibitTitle("(Untitled).zip")) // never emptied
    }

    @Test fun digibitGames_tracksAndOtherFilesLeftOut() {
        val ps1 = r.digibitGames("/s/Psx", listOf("Castlevania.PBP", "FF7/FF7 (Disc 1).cue", "FF7/FF7 (Disc 1).bin", "readme.txt", ".hidden/x.iso"),
            r.DIGIBIT_EXTS.getValue("ps1"))
        assertEquals(listOf("/s/Psx/Castlevania.PBP" to "Castlevania", "/s/Psx/FF7/FF7 (Disc 1).cue" to "FF7"), ps1)
        val dc = r.digibitGames("/s/Dreamcast", listOf("Crazy Taxi (USA).cue", "Crazy Taxi (USA) (Track 1).bin", "Crazy Taxi (USA) (Track 2).bin"),
            r.DIGIBIT_EXTS.getValue("dc"))
        assertEquals(listOf("/s/Dreamcast/Crazy Taxi (USA).cue" to "Crazy Taxi"), dc)
    }

    @Test fun digibitMerge_writesGames_keepsAUsersOwnScan() {
        val cfg = com.example.sdcardautoloadforandroidsetup.data.DigiBitCfg
        val old = "[library]\n\ngames={\n\"snes\": [{\n\"path\": \"/a/x.zip\",\n\"title\": \"Mine\"\n}],\n\"gb\": []\n}\n"
        val ours = mapOf("snes" to r.digibitGameList(listOf("/a/y.zip" to "Y")), "gb" to r.digibitGameList(listOf("/b/z.zip" to "Z")))
        val out = cfg.merge(old, mapOf("snes" to listOf("/a")), emptyMap(), emptyMap(), null, ours)
        assertTrue(out.contains("\"title\": \"Mine\"")); assertFalse(out.contains("\"title\": \"Y\""))
        assertTrue(out.contains("\"path\": \"/b/z.zip\""))
        // No games given: games left exactly as they were.
        assertTrue(cfg.merge(old, mapOf("snes" to listOf("/a")), emptyMap(), emptyMap(), null).contains("\"gb\": []"))
    }

    @Test fun touchButtonsBackOn() {
        val eden = "[Controls]\na=1\n[Overlay]\nshow_input_overlay\\default=false\nshow_input_overlay=false\n[UI]\nb=2\n"
        val on = r.edenOverlayOn(eden)
        assertTrue(r.edenOverlayIsOn(on)); assertFalse(r.edenOverlayIsOn(eden))
        assertTrue(on.contains("show_input_overlay=true") && on.contains("[UI]\nb=2"))
        assertTrue(r.ppssppTouchIsOn(r.ppssppTouchOn("[Control]\nShowTouchControls = False\n")))
        val es = "<config>\n<bool name=\"InputTouchOverlay\" value=\"false\" />\n</config>"
        assertTrue(r.esdeOverlayIsOn(r.esdeOverlayOn(es))); assertFalse(r.esdeOverlayIsOn(es))
    }

    @Test fun twoAppsDownloadAhead() {
        val vm = src.resolve("ui/MainViewModel.kt").readText()
        assertTrue(vm.contains("queue.getOrNull(i + 1)?.let { fetchAhead(it) }"))
        assertTrue(vm.contains("if (dir.usableSpace > 3L * 1024 * 1024 * 1024) queue.getOrNull(i + 2)?.let { fetchAhead(it) }"))
    }
}
