package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.TapScripts
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 29 Dec: ARMSX2 3.1's setup has a "Second screen" page on two-screen handhelds, between "GPU driver" and "Apply & Finish". */
class Armsx2SecondScreenTest {
    private val page = Regex("^" + TapScripts.ARMSX_OPTIONAL + "$", RegexOption.IGNORE_CASE)

    @Test fun everyOptionalPageIsKnown() = listOf("Performance", "GPU driver", "Second screen").forEach { assertTrue(it, page.matches(it)) }

    @Test fun otherPagesAreNotSkipped() = listOf("Select your BIOS", "Select ROMs folder", "Apply & Finish", "Library", "Second screen panel").forEach { assertFalse(it, page.matches(it)) }
}
