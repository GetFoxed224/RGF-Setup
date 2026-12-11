package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build72cRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** GammaOS fork (RG DS, 2 Dec): "in front" counts on GammaOS's main screen (display 2 there), not only display 0. */
class GammaFrontTest {
    private fun dump(onZero: String, onTwo: String, keysTo: Int) = """
WINDOW MANAGER WINDOWS (dumpsys window windows)
  Display: mDisplayId=0 rootTasks=1
    mCurrentFocus=Window{a u0 $onZero/x.Main}
  Display: mDisplayId=2 rootTasks=1
    mCurrentFocus=Window{b u0 $onTwo/x.Main}
  mTopFocusedDisplayId=$keysTo
""".trimIndent()

    @Test fun mainScreenTwoCounts() {
        val rgf = "com.retrogodfox.rgfsetup"
        // Before the fix: RGF on the bottom screen (0), ES-DE on the top one (2) taking the keys: not in front.
        assertFalse(Build72cRules.frontIs(dump(rgf, "org.es_de.frontend", 2), rgf, false))
        assertFalse(Build72cRules.frontIs(dump(rgf, "org.es_de.frontend", 2), rgf, false, "2"))
        // After moving RGF to GammaOS's main screen (2): in front.
        assertTrue(Build72cRules.frontIs(dump("org.es_de.frontend", rgf, 2), rgf, false, "2"))
        // Other handhelds unchanged: display 0 with the keys.
        assertTrue(Build72cRules.frontIs(dump(rgf, "org.es_de.frontend", 0), rgf, false))
    }
}
