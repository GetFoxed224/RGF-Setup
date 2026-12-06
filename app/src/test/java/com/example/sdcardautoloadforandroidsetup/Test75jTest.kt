package com.example.sdcardautoloadforandroidsetup

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Test 75j: Beacon Game Launcher's setup (ported from the gammaos branch, dbf1543) is in the run, checked and on the manifest. */
class Test75jTest {
    private fun src(p: String) = listOf(File("src/main/$p"), File("app/src/main/$p")).first { it.isFile }.readText()
    private val base = "java/com/example/sdcardautoloadforandroidsetup"

    @Test fun beaconSetupIsInTheRun() {
        val t = src("$base/data/TapScripts.kt")
        assertTrue(t.contains("val BEACON_SETUP = Script(\"Beacon setup\", BEACON"))
        assertTrue(t.contains("DAIJISHO_SETUP, BEACON_SETUP, COCOON_SETUP"))
        assertTrue(t.contains("fun beaconPlatforms(") && t.contains("fun beaconKey("))
    }

    @Test fun beaconIsCheckedAndOnTheManifest() {
        assertTrue(src("$base/data/PostChecks.kt").contains("\"com.radikal.gamelauncher\" -> beacon()"))
        val m = src("assets/manifest.json")
        assertTrue(m.contains("\"package\": \"com.radikal.gamelauncher\"") && m.contains("\"1.8.15\""))
        assertTrue(src("$base/ui/MainViewModel.kt").contains("beacon_\${taps.beaconKey(card)}_"))
    }
}
