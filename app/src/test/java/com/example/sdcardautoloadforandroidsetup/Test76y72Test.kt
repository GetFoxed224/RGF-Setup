package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Controllers
import com.example.sdcardautoloadforandroidsetup.data.HandheldMatch
import com.example.sdcardautoloadforandroidsetup.data.HandheldMatch.Fingerprint
import com.example.sdcardautoloadforandroidsetup.data.HandheldMatch.Gpu
import org.junit.Assert.*
import org.junit.Test

/** 76y72: the four Retroid two-screen models (GitHub issue 1; goretroid.com, 21 Dec 2026). */
class Test76y72Test {
    private fun id(model: String, sdk: Int, tier: Int) = HandheldMatch.nearest(Fingerprint(model, sdk, Gpu.ADRENO, tier, 1080, false))

    @Test fun duoLiteFamily() {
        // Duo Lite 4+64 / 6+128: Adreno 610, Android 15 (the issue's one says Android 14), power 2.
        for (m in listOf("Retroid Pocket Duo Lite", "Retroid_Pocket_Duo_Lite", "Retroid Pocket Duo Lite 6+128")) {
            for (sdk in listOf(34, 35)) id(m, sdk, 2).let { assertTrue(m, it.exact); assertEquals(m, "duolite", it.profile.id) }
        }
        // Duo Lite+: the Duo's chip, Android 16, power 3, however its name is written.
        for (m in listOf("Retroid Pocket Duo Lite+", "Retroid Pocket Duo Lite Plus", "Retroid_Pocket_Duo_Lite_Plus"))
            id(m, 36, 3).let { assertTrue(m, it.exact); assertEquals(m, "duoliteplus", it.profile.id) }
        // The Duo is still the Duo, and a Classic still a Classic.
        id("Retroid Pocket Duo", 36, 3).let { assertTrue(it.exact); assertEquals("duo", it.profile.id) }
        id("Retroid Pocket Classic", 34, 2).let { assertTrue(it.exact); assertEquals("classic", it.profile.id) }
        assertFalse(HandheldMatch.sameFamily("retroidpocketduo", "retroidpocketduolite"))
        assertNull(HandheldMatch.plainLine(Fingerprint("Retroid Pocket Duo Lite", 34, Gpu.ADRENO, 2, 1080), id("Retroid Pocket Duo Lite", 34, 2)))
    }

    @Test fun duoLiteSticks() {
        for (m in listOf("Retroid Pocket Duo Lite", "Retroid Pocket Duo Lite+", "Retroid Pocket Duo Lite Plus")) assertEquals(m, false, Controllers.dpadOnlyByModel(m))
    }
}

/** 76y73: the Duo Lite family gets the Duo's Cemu stick range (owner 21 Dec); others stay at 1. */
class Test76y73StickRangeTest {
    @Test fun range() {
        val g = com.example.sdcardautoloadforandroidsetup.data.GuideDefaults
        for (m in listOf("Retroid Pocket Duo", "Retroid Pocket Duo Lite", "Retroid Pocket Duo Lite Plus", "Retroid Pocket Duo Lite+")) assertEquals(m, "1.3", g.cemuStickRange(m))
        for (m in listOf("Retroid Pocket Classic", "RG DS", "AYN Thor", "")) assertEquals(m, "1", g.cemuStickRange(m))
    }
}

/** 76y75: RetroAchievements sign-ins wait up to 2 minutes (owner 21 Dec: it works, it just takes a while). */
class Test76y75RaWaitTest {
    @Test fun raWaits() {
        val src = java.io.File("src/main/java/com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val waits = Regex("WaitGone\\(\"[^\"]*(Username|Sign in to RetroAchievements|RetroAchievements Login|Login with RetroAchievements)[^\"]*\", (\\d+)_000").findAll(src).map { it.groupValues[2].toInt() }.toList()
        assertEquals(6, waits.size)
        assertTrue(waits.toString(), waits.all { it >= 120 })
        assertTrue(src.contains("endsWith(\"RetroAchievements\")) 150_000L"))  // the no-progress guard must outlast the waits
    }
}

/** 76y79 (Fable review 1, item 2): Citra MMJ's "folder added" note is only dropped after a real reset, never because its list looks empty. */
class Test76y79CitraOnceTest {
    @Test fun citraFolderAddedOnce() {
        val src = java.io.File("src/main/java/com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        val trust = src.substringAfter("private fun citraTrustScreen(").substringBefore("private fun citraIdentity(")
        assertEquals(1, Regex("citraMarkerFile\\(pad\\)\\.delete\\(\\)").findAll(trust).count())
        assertTrue(trust.indexOf("citraStartedOver(pad)") in 0 until trust.indexOf("citraMarkerFile(pad).delete()"))
        val shown = src.substringAfter("private fun citraGamesShown(").substringBefore("private const val CITRA")
        assertFalse(shown.contains("citraMarkerFile(pad).delete()"))
        assertTrue(src.contains("\" install=\" + i + \" dir=\" + d"))
    }
}
