package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.EsdeTheme
import com.example.sdcardautoloadforandroidsetup.data.GamesFolder
import com.example.sdcardautoloadforandroidsetup.data.ScanTiming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Final build 69: Google's scan timing (owner-approved design) and the ES-DE theme's pure parts. */
class ScanTimingTest {
    private val h2 = ScanTiming.SAFETY_MS

    @Test fun pausesOnlyWhenChosenConnectedAndNotYetOff() {
        assertTrue(ScanTiming.pauseBeforeInstall(skipScan = true, connected = true, alreadyPaused = false))
        assertFalse(ScanTiming.pauseBeforeInstall(skipScan = false, connected = true, alreadyPaused = false))
        assertFalse(ScanTiming.pauseBeforeInstall(skipScan = true, connected = false, alreadyPaused = false))
        assertFalse(ScanTiming.pauseBeforeInstall(skipScan = true, connected = true, alreadyPaused = true))
    }

    @Test fun insideTheInstallPhaseNothingIsRestoredBetweenInstalls() {
        assertFalse(ScanTiming.restoreAfterInstall(inInstallPhase = true, pausedForThisInstall = true))
        assertFalse(ScanTiming.restoreAfterInstall(inInstallPhase = true, pausedForThisInstall = false))
    }

    @Test fun aLaterInstallIsRestoredStraightAfterOnlyIfItPausedIt() {
        assertTrue(ScanTiming.restoreAfterInstall(inInstallPhase = false, pausedForThisInstall = true))
        assertFalse(ScanTiming.restoreAfterInstall(inInstallPhase = false, pausedForThisInstall = false))
    }

    @Test fun phaseEndRestoresWhenStillOff() {
        assertTrue(ScanTiming.restoreAtPhaseEnd(true))
        assertFalse(ScanTiming.restoreAtPhaseEnd(false))
    }

    @Test fun safetyAlarmIsTwoHoursAfterThePause() {
        val now = 1_000_000_000L
        assertEquals(now + h2, ScanTiming.alarmAt(now, now))
        assertEquals(now - 30 * 60_000L + h2, ScanTiming.alarmAt(now - 30 * 60_000L, now))
        // A pause long ago (or no record): never in the past.
        assertEquals(now + ScanTiming.MIN_AHEAD_MS, ScanTiming.alarmAt(now - 3 * h2, now))
        assertEquals(now + h2, ScanTiming.alarmAt(0L, now))
        // Clock moved back (pause "in the future"): counted from now.
        assertEquals(now + h2, ScanTiming.alarmAt(now + 10 * 60_000L, now))
        assertEquals(now + ScanTiming.RETRY_MS, ScanTiming.alarmAt(now, now, retry = true))
    }

    @Test fun timerRestoresOnlyWhenDueOrAtBoot() {
        val now = 1_000_000_000L
        assertFalse(ScanTiming.timerShouldRestore(stillPaused = false, pausedAt = now - h2, now = now, boot = true))
        assertTrue(ScanTiming.timerShouldRestore(true, now - h2, now, boot = false))
        assertTrue(ScanTiming.timerShouldRestore(true, now - h2 + 30_000L, now, boot = false)) // within the minute's slack
        assertFalse(ScanTiming.timerShouldRestore(true, now - 60 * 60_000L, now, boot = false)) // an older alarm: set again
        assertTrue(ScanTiming.timerShouldRestore(true, now - 60_000L, now, boot = true))
        assertTrue(ScanTiming.timerShouldRestore(true, 0L, now, boot = false))
        assertTrue(ScanTiming.timerShouldRestore(true, now + 60_000L, now, boot = false))
    }

    // ---- Empty games folder versus a real error ----

    @Test fun emptyFolderIsDoneNotAnError() {
        val s = GamesFolder.state(exists = true, reachable = true, set = true, games = 0)
        assertEquals(GamesFolder.State.EMPTY, s)
        assertFalse(GamesFolder.isError(s))
        assertEquals("Games folder empty: add PS2 games to /storage/X/Roms/ps2", GamesFolder.emptyLine(GamesFolder.label("ps2"), "/storage/X/Roms/ps2"))
        assertTrue(GamesFolder.isEmptyLine("NetherSX2: " + GamesFolder.emptyLine("PS2", "/x")))
        assertEquals(GamesFolder.State.HAS_GAMES, GamesFolder.state(true, true, true, 3))
        assertFalse(GamesFolder.isError(GamesFolder.State.HAS_GAMES))
    }

    @Test fun missingUnreachableOrUnsetAreErrorsEvenWhenEmpty() {
        assertEquals(GamesFolder.State.MISSING, GamesFolder.state(exists = false, reachable = true, set = true, games = 0))
        assertEquals(GamesFolder.State.NO_ACCESS, GamesFolder.state(exists = true, reachable = false, set = true, games = 0))
        assertEquals(GamesFolder.State.NOT_SET, GamesFolder.state(exists = true, reachable = true, set = false, games = 0))
        // The cause comes first: a missing folder is never called "not set" or "empty".
        assertEquals(GamesFolder.State.MISSING, GamesFolder.state(false, false, false, 5))
        for (s in listOf(GamesFolder.State.MISSING, GamesFolder.State.NO_ACCESS, GamesFolder.State.NOT_SET)) assertTrue(GamesFolder.isError(s))
    }

    @Test fun lowSpaceSaidPlainly() {
        assertEquals("Not enough space on the card: 120 MB free, 500 MB needed", GamesFolder.noSpace("the card", 120_000_000L, 500_000_000L))
        assertEquals("Not enough space on internal storage: 0 MB free, 1 MB needed", GamesFolder.noSpace("internal storage", -5L, 1L))
    }

    // ---- ES-DE theme ----

    @Test fun themeZipEntriesStayInsideTheFolder() {
        assertEquals("theme.xml", EsdeTheme.entryPath("art-book-next-es-de-main/theme.xml"))
        assertEquals("_inc/sys/nes.xml", EsdeTheme.entryPath("art-book-next-es-de-main/_inc/sys/nes.xml"))
        assertNull(EsdeTheme.entryPath("art-book-next-es-de-main/"))
        assertNull(EsdeTheme.entryPath("art-book-next-es-de-main/../../evil.sh"))
        assertNull(EsdeTheme.entryPath("/etc/passwd"))
        assertNull(EsdeTheme.entryPath("x/C:/evil"))
        assertEquals("a/b.png", EsdeTheme.entryPath("top\\a\\b.png"))
    }

    @Test fun themeUrlsMainFirstThenRelease() {
        val u = EsdeTheme.urls("v1.2")
        assertEquals("https://github.com/anthonycaccese/art-book-next-es-de/archive/refs/heads/main.zip", u[0])
        assertTrue(u[1].startsWith("https://codeload.github.com/"))
        assertTrue(u[2].endsWith("/archive/refs/tags/v1.2.zip"))
        assertEquals(2, EsdeTheme.urls(null).size)
    }

    @Test fun usersOwnThemeIsNeverReplaced() {
        val own = "<?xml version=\"1.0\"?>\n<string name=\"Theme\" value=\"epic-noir-revisited-es-de\" />\n"
        assertFalse(EsdeTheme.themeIsDefault(own))
        assertNull(EsdeTheme.applySettings(own))
    }

    @Test fun defaultThemeGetsTheOwnersSettings() {
        val xml = "<?xml version=\"1.0\"?>\n<bool name=\"ShowHelpPrompts\" value=\"true\" />\n<string name=\"Theme\" value=\"linear-es-de\" />\n" +
            "<string name=\"ThemeVariant\" value=\"\" />\n"
        val out = EsdeTheme.applySettings(xml)!!
        for ((k, v) in EsdeTheme.SETTINGS) assertTrue("$k", out.contains("<string name=\"$k\" value=\"$v\" />"))
        assertEquals(1, Regex("name=\"Theme\"").findAll(out).count())
        assertEquals(1, Regex("name=\"ThemeVariant\"").findAll(out).count())
        assertTrue(out.contains("ShowHelpPrompts"))
        // Run twice: the same file (ours counts as not the user's choice).
        assertEquals(out, EsdeTheme.applySettings(out))
        // No Theme line at all, with a <config> wrapper: added inside it.
        val cfg = EsdeTheme.applySettings("<config>\n</config>\n")!!
        assertTrue(cfg.indexOf("ThemeLanguage") < cfg.indexOf("</config>"))
    }
}
