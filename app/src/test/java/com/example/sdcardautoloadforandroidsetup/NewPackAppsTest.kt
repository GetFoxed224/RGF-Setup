package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.*
import org.junit.Assert.*
import org.junit.Test

/** 29 Dec 2026 (owner): DolphinCS, Dolphin MMJR2, ARMSX2 Nightly, Eden Nightly and SeedlessDS are set up; Gameplay and the tools are installed only. */
class NewPackAppsTest {
    private val all = listOf(PackExtras.DOLPHIN_CS, PackExtras.DOLPHIN_MMJR2, PackExtras.ARMSX2_NIGHTLY, PackExtras.EDEN_NIGHTLY, PackExtras.SEEDLESS)
    private val manifest by lazy { AppManifest.parse(java.io.File("src/main/assets/manifest.json").readText()) }

    @Test fun edenNightlyIsKnownByThePackageItInstallsAs() {
        val a = AppDownloader().parseApps("""{"apps":[{"id":"dev.eden.eden_nightly","url":"https://nightly.eden-emu.dev/latest/release.json"},{"id":"com.armsx2","url":"https://github.com/ARMSX2/ARMSX2"}]}""")
        assertEquals(listOf(PackExtras.EDEN_NIGHTLY, "com.armsx2"), a.map { it.id })
        assertEquals(PackExtras.EDEN_NIGHTLY, a[0].raw.getString("id"))
    }

    @Test fun eachIsSetUpAndHasItsGamesFolder() {
        for (p in all) {
            assertTrue(p, manifest.apps.any { it.packageName == p && !it.installOnly })
            assertFalse(p, RomFolders.PACKAGE_SYSTEMS[p].isNullOrEmpty())
            assertTrue(p, AppSystems.plays(p).orEmpty().isNotEmpty())
        }
        val scripts = TapScripts.SETUP.map { it.packageName }
        for (p in all - PackExtras.DOLPHIN_MMJR2) assertEquals(p, 1, scripts.count { it == p }) // MMJR2 is set up by its files
    }

    @Test fun theUsualVersionsKeepTheirOwnSteps() {
        for (p in listOf("com.armsx2", "org.dolphinemu.dolphinemu", "dev.eden.eden_emulator")) assertEquals(p, 1, TapScripts.SETUP.count { it.packageName == p })
    }

    @Test fun gameplayAndToolsAreInstalledOnly() {
        for (p in listOf("app.gameplay", "com.ubercharged.driverdriver", "app.o2ptweaks", "com.androosio.thortune")) assertTrue(p, manifest.apps.none { it.packageName == p })
    }

    /** Thor, 29 Dec: its settings folder was still there, so the old order skipped the permission and it showed no games. */
    @Test fun mmjr2GetsStorageAccessEvenWithAnOldSettingsFolder() {
        val f = java.io.File("src/main/java/com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText().substringAfter("private fun writeDolphinHandheld(")
        assertTrue(f.indexOf("_EXTERNAL_STORAGE\")\n".trim()) in 0 until f.indexOf("if (!isThere(ini)) {"))
        assertTrue(f.substringBefore("if (!isThere(ini)) {").contains("checkPermission(Manifest.permission.READ_EXTERNAL_STORAGE, pkg)"))
    }

    /** Odin 3 Portal, 29 Dec: newer keys one folder further down were missed and 18.0.1 keys were suggested. */
    @Test fun newestKeysAreFoundInNestedKeyFolders() {
        val root = kotlin.io.path.createTempDirectory("fw").toFile()
        try {
            fun keys(path: String, level: String) = java.io.File(root, path).apply { parentFile!!.mkdirs(); writeText("master_key_$level = " + "0".repeat(32) + "\n") }
            val base = "ROMs/Secret console/Firmware package"
            keys("$base/Switch firmware 18.0.1/prod.keys", "11")
            val duo = keys("$base/19.0.1/ProdKeys.net-v19.0.1 (1)/ProdKeys.net-v19.0.1/prod.keys", "12")
            val newest = keys("$base/20.3.0/ProdKeys.net-v20.3.0/prod.keys", "13")
            keys("ROMs/Roms/switch/prod.keys", "15"); keys("a/b/c/d/e/f/prod.keys", "15") // the games folder and other deep folders stay out
            val found = FirmwareFinder.all(root)["prod.keys"].orEmpty().map { it.path }
            assertEquals(newest.path, found.first()); assertTrue(duo.path in found); assertEquals(3, found.size)
        } finally { root.deleteRecursively() }
    }

    /** Odin 3 Portal, 29 Dec: the folder was in, only its files (Switch 2 games, a DLC) weren't listed, and it was reported as failed. */
    @Test fun edenDoesntAddAFolderItAlreadyHas() {
        val t = java.io.File("src/main/java/com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText().substringAfter("private fun edenFamily(")
        val part = t.substringAfter("Step.IfShown(\"No files were found\", (if (roms == null").substringBefore("                addFolder,")
        assertTrue(part.contains("Step.IfNoGrant(\"switch\", listOf("))
        val dir = kotlin.io.path.createTempDirectory("sw").toFile()
        try {
            java.io.File(dir, "Game [0400C3F00006E000].nup").writeText("x"); java.io.File(dir, "Game [DLC][0400A3A01EE4D001].nsp").writeText("x")
            assertEquals(0, Build72cRules.switchGameCount(dir))
            java.io.File(dir, "Game [0100000000010000].nsp").writeText("x")
            assertEquals(1, Build72cRules.switchGameCount(dir))
        } finally { dir.deleteRecursively() }
    }
}
