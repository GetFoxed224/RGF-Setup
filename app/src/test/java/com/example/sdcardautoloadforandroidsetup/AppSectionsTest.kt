package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.AppSections as S
import org.junit.Assert.*
import org.junit.Test

class AppSectionsTest {
    private fun of(c: String, dual: Boolean = false, fe: Boolean = false, tool: Boolean = false) = S.of(c, dual, fe, tool)

    @Test fun sections() {
        assertEquals(S.EMULATORS, of("Emulator"))
        assertEquals(S.EMULATORS, of(""))
        assertEquals(S.PC, of("PC Emulation"))
        assertEquals(S.PC, of("Streaming"))
        assertEquals(S.TOOLS, of("Utilities"))
        assertEquals(S.FRONT_ENDS, of("Frontend"))
        // Jarngreipr: the pack says Utilities, RGF's own list says front end.
        assertEquals(S.FRONT_ENDS, of("Utilities", fe = true))
        assertEquals(S.DUAL_SCREEN, of("Emulator", dual = true))
        assertEquals(5, S.ORDER.size)
    }

    @Test fun driverFilesAreNoApps() {
        assertTrue(S.hidden("Track Only", "446453900")) // malisx2, a driver file
        assertFalse(S.hidden("Track Only", S.ESDE_CUSTOM)); assertEquals(S.TOOLS, of("Track Only"))
        assertFalse(S.hidden("Emulator", "a.b")); assertFalse(S.hidden("", "a.b"))
    }
}
