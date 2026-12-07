package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.TapScripts
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 76v (Konkr Pocket Block): DuckStation uses the Digital Controller on D-pad-only handhelds, the DualShock with sticks. */
class Test76vTest {
    @Test fun dpadOnlyGetsDigital() {
        val t = Regex(TapScripts.duckPadType(true))
        assertTrue(t.containsMatchIn("Digital Controller"))
        assertFalse(t.containsMatchIn("Analog Controller (DualShock)"))
    }

    @Test fun sticksKeepDualShock() {
        val t = Regex(TapScripts.duckPadType(false))
        assertTrue(t.containsMatchIn("Analog Controller (DualShock)"))
        assertFalse(t.containsMatchIn("Digital Controller"))
    }
}
