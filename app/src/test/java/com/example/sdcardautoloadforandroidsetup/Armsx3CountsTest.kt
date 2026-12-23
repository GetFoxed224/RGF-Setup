package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build75pRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 23 Dec (Odin 3 Portal, ARMSX3 1.9.8): full counts under the "newer Turnip driver" box mean the compile is finished. */
class Armsx3CountsTest {
    @Test fun fullCountsAreDone() = assertTrue(Build75pRules.armsx3CountsFull("log file 76 of 76, module 97 of 97"))
    @Test fun partCountsAreNot() {
        assertFalse(Build75pRules.armsx3CountsFull("log file 40 of 76, module 97 of 97"))
        assertFalse(Build75pRules.armsx3CountsFull("log file 76 of 76, module 12 of 97"))
        assertFalse(Build75pRules.armsx3CountsFull("Compiling"))
    }
}
