package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.Build75rRules
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class Build75rTest {
    @Test fun retroArchIsNotClosedMidRunAndTheLineSaysSo() {
        val keep = setOf("x.y") + Build75rRules.KEEP_UNTIL_END
        assertEquals(null, com.example.sdcardautoloadforandroidsetup.data.Build72bRules.toClose("com.retroarch.aarch64", "org.es_de.frontend", keep))
        assertEquals(listOf("org.ppsspp.ppsspp"), com.example.sdcardautoloadforandroidsetup.data.Build72cRules.toFreeBefore(listOf("com.retroarch.aarch64", "org.ppsspp.ppsspp"), "org.dolphinemu.dolphinemu", keep))
        assertEquals("RetroArch left open for the front ends' test launches; closed at the end", Build75rRules.RETROARCH_LINE)
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }.resolve("com/example/sdcardautoloadforandroidsetup/data/TapScripts.kt").readText()
        assertEquals(2, src.split("keepOpen + keepRunning + Build75rRules.KEEP_UNTIL_END").size - 1)
    }
}
