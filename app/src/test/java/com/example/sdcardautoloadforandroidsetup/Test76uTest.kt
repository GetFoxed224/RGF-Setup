package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build72bRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 76u (Retroid Pocket 2+, Android 9): skip lines name Android 9 plainly. */
class Test76uTest {
    @Test fun android9Named() {
        assertEquals("needs Android 10 or newer (this handheld has Android 9)", Build72bRules.tooOld(29, 28))
        assertEquals("needs Android 13 or newer (this handheld has Android 9)", Build72bRules.tooOld(33, 28))
    }

    @Test fun oldAppsInstallOnAndroid9() {
        assertNull(Build72bRules.tooOld(24, 28))
        assertNull(Build72bRules.tooOld(28, 28))
    }
}
