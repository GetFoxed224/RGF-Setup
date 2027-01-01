package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.AppDownloader
import com.example.sdcardautoloadforandroidsetup.data.AppSystems
import com.example.sdcardautoloadforandroidsetup.data.DualScreenApps
import com.example.sdcardautoloadforandroidsetup.data.GuideDefaults
import com.example.sdcardautoloadforandroidsetup.data.OwnApps
import com.example.sdcardautoloadforandroidsetup.data.PlayUpdates
import com.example.sdcardautoloadforandroidsetup.data.RomFolders
import com.example.sdcardautoloadforandroidsetup.data.TapScripts
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 76y99zu (28 Dec 2026): DuckStation only on the Play Store, Cemu split into Cemu and WatermelonU, Play! gone from the pack. */
class AppUpdates28DecTest {
    private val main = listOf(File("src/main"), File("app/src/main")).first { it.isDirectory }
    private val duck = "com.github.stenzek.duckstation"
    private val bundled = JSONObject(main.resolve("assets/golden-card-obtainium.json").readText()).getJSONArray("apps")
        .let { a -> (0 until a.length()).map { a.getJSONObject(it) } }

    @Test fun duckStationIsNeverDownloaded() {
        assertTrue(duck in OwnApps.FROM_PLAY)
        assertFalse("free, so never called a paid app", duck in OwnApps.PLAY_PAID)
        assertFalse(main.resolve("assets/golden-card-obtainium.json").readText().contains("duckstation-mirror"))
        // An older list on a card still has the dead mirror: the entry never leads to a download.
        val old = """{"apps":[{"id":"$duck","name":"DuckStation","url":"https://duckstation-mirror.rmacias.workers.dev","overrideSource":"HTML","additionalSettings":"{}"}]}"""
        val a = AppDownloader().parseApps(old).single()
        assertEquals("LOCAL", a.source)
        assertEquals(PlayUpdates.webLink(duck), a.url)
        assertEquals(OwnApps.PLAY_FREE_ABOUT, a.settings.getString("about"))
    }

    @Test fun missingPlayAppsAreAskedOnlyWhenTheyCanBeInstalled() {
        val play = PlayUpdates.PLAY_STORE
        val asked = PlayUpdates.missing(setOf(duck, "x"), { it == play }, { "DuckStation" })
        assertEquals(listOf(duck), asked.map { it.pkg }); assertTrue(asked.single().notInstalled)
        assertTrue("already there", PlayUpdates.missing(setOf(duck), { true }, { it }).isEmpty())
        assertTrue("no Play Store", PlayUpdates.missing(setOf(duck), { false }, { it }).isEmpty())
        assertTrue("not ticked", PlayUpdates.missing(setOf("x"), { it == play }, { it }).isEmpty())
        assertTrue(PlayUpdates.missing(null, { it == play }, { it }).isEmpty())
    }

    @Test fun cemuAndWatermelonUAreTwoApps() {
        val cemu = bundled.single { it.getString("id") == "info.cemu.cemu" }
        assertEquals("https://github.com/SSimco/Cemu", cemu.getString("url"))
        assertEquals("Cemu", cemu.getString("name"))
        val w = DualScreenApps.WATERMELONU
        assertTrue(w in DualScreenApps.SECTION_PACKAGES)
        assertTrue(AppSystems.plays(w).startsWith("Wii U"))
        assertEquals(listOf("wiiu"), RomFolders.PACKAGE_SYSTEMS[w])
        assertEquals(listOf("info.cemu.cemu", w), GuideDefaults.CEMU_FAMILY.map { it.first })
        assertEquals(setOf("info.cemu.cemu", w), listOf(TapScripts.CEMU_SETUP, TapScripts.WATERMELONU_SETUP).map { it.packageName }.toSet())
        assertTrue(TapScripts.SETUP.contains(TapScripts.WATERMELONU_SETUP))
    }

    @Test fun retroDsOpensOnItsGameList() {
        assertEquals("a = 2\nsetup_done = 1\n", DualScreenApps.retroDsPrefs("a = 2\n").text)
        assertEquals("setup_done = 1\n", DualScreenApps.retroDsPrefs("setup_done = 0\n").text)
        assertEquals(null, DualScreenApps.retroDsPrefs("setup_done = 1\n").text)
    }

    @Test fun playIsListedWhereItIsInstalled() {
        assertTrue(OwnApps.OWN_APK_APPS.any { it.first == "com.virtualapplications.play" })
    }
}
