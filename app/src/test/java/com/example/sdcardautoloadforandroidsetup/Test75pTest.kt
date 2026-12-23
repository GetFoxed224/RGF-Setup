package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build75pRules
import org.junit.Assert.*
import org.junit.Test

class Test75pTest {
    private val going = """
        ·W 0:00:02.151903 ANDROID: ProgressMessageDialog::SetMsg(Compiling PPU Modules...)
        ·W 0:00:02.155354 ANDROID: ProgressMessageDialog::ProgressBarSetMsg(0, Progress: file 0 of 76)
        ·W 0:03:18.511205 {TID: 30089} ANDROID: ProgressMessageDialog::ProgressBarSetMsg(0, Progress: file 75 of 76, module 96 of 97 (6s remaining))
    """.trimIndent()

    @Test fun progressIsTheLastCount() {
        assertEquals("file 75 of 76, module 96 of 97", Build75pRules.armsx3Progress(going))
        assertEquals("", Build75pRules.armsx3Progress("nothing here"))
        assertEquals("file 0 of 76", Build75pRules.armsx3Progress(going.lines().take(2).joinToString("\n")))
    }

    @Test fun notDoneWhileCompiling() = assertFalse(Build75pRules.armsx3CompileDone(going))

    @Test fun doneWhenFinalizationFollowsTheLastWork() {
        val done = going + "\n·E 0:03:25.558315 {TID: 30032} ANDROID: Finalization"
        assertTrue(Build75pRules.armsx3CompileDone(done))
    }

    @Test fun finalizationBeforeAnotherCompileDoesNotCount() {
        val log = "·E ANDROID: Finalization\n" + going
        assertFalse(Build75pRules.armsx3CompileDone(log))
    }

    @Test fun finalizationWithNoCompileDoesNotCount() =
        assertFalse(Build75pRules.armsx3CompileDone("·E 0:00:25.5 ANDROID: Finalization"))

    // Azahar 2123.x under its old Lime3DS package id is the Azahar setup (older version, not a new app).
    private val lime = "io.github.lime3ds.android"

    @Test fun limeIdMapsToTheAzaharScript() {
        val az = com.example.sdcardautoloadforandroidsetup.data.TapScripts.AZAHAR_CONTROLS
        val old = com.example.sdcardautoloadforandroidsetup.data.TapScripts.AZAHAR_LIME_CONTROLS
        assertEquals(lime, old.packageName)
        assertEquals(az.grantLabel, old.grantLabel)
        assertEquals(az.cardFolders, old.cardFolders)
        assertEquals(az.blind, old.blind)
    }

    @Test fun limeIdSharesAzaharFoldersAndSystem() {
        assertEquals("3DS", com.example.sdcardautoloadforandroidsetup.data.AppSystems.plays(lime))
        assertEquals(com.example.sdcardautoloadforandroidsetup.data.AppSystems.plays("org.azahar_emu.azahar"), com.example.sdcardautoloadforandroidsetup.data.AppSystems.plays(lime))
        val a = org.json.JSONObject(java.io.File("src/main/assets/manifest.json").readText()).getJSONArray("apps")
        val e = (0 until a.length()).map { a.getJSONObject(it) }.first { it.getString("package") == lime }
        val az = (0 until a.length()).map { a.getJSONObject(it) }.first { it.getString("package") == "org.azahar_emu.azahar" }
        assertEquals(az.getBoolean("grantAllFiles"), e.getBoolean("grantAllFiles"))
        assertTrue(e.getJSONArray("configs").getString(0) == az.getJSONArray("configs").getString(0))
    }

    @Test fun azaharPlusBuildIsToldFromItsVersionName() {
        val t = com.example.sdcardautoloadforandroidsetup.data.TapScripts
        assertTrue(t.azaharPlusVersion("cf9068844-vanilla"))
        org.junit.Assert.assertFalse(t.azaharPlusVersion("2127.1.1-vanilla"))
        org.junit.Assert.assertFalse(t.azaharPlusVersion("2127.0.1-googleplay"))
        org.junit.Assert.assertFalse(t.azaharPlusVersion(null))
    }
}
