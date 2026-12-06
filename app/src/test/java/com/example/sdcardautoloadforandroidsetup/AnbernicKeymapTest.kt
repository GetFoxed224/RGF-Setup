package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.AnbernicKeymap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 76q: a key-mapper "current game" is cleared only when it is a removed app (RG 55G1 dead controller, 5 Dec). */
class AnbernicKeymapTest {
    @Test fun storedGame() {
        assertNull(AnbernicKeymap.storedGame("null\n"))
        assertNull(AnbernicKeymap.storedGame(""))
        assertEquals("com.example.removedapp", AnbernicKeymap.storedGame("com.example.removedapp\n"))
    }

    @Test fun onlyARemovedAppIsStale() {
        assertTrue(AnbernicKeymap.isStale("com.example.removedapp", ""))
        assertFalse(AnbernicKeymap.isStale("com.retroarch.aarch64", "package:/data/app/x/base.apk"))
        assertFalse(AnbernicKeymap.isStale(null, ""))
        assertFalse(AnbernicKeymap.isStale("Some Game", "")) // not a package name: left alone
    }
}
