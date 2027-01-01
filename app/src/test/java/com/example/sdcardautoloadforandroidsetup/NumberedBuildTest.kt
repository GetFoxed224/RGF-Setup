package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build75uRules.numberedBuild
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 29 Dec: Vita3K build 4806 and build 4700 both call themselves 0.2.1. */
class NumberedBuildTest {
    @Test fun aBuildNumberIsComparedByItsFile() = assertTrue(numberedBuild("4806", "0.2.1"))
    @Test fun aVersionThatNamesItselfIsNot() = assertFalse(numberedBuild("2612", "2612"))
    @Test fun normalVersionsAreNot() = listOf("v1.4.2", "3.1", "0.7.2", "build-4806", "", "27").forEach { assertFalse(it, numberedBuild(it, "0.2.1")) }
}
