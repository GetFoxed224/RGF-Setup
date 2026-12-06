package com.example.sdcardautoloadforandroidsetup.data

/** Test 75i (Thor 75h): which route runs shell commands. Pure, so the decision is unit-tested. */
object Build75iRules {
    /**
     * "shizuku", "adb" (Wireless debugging), "pserver" (Retroid / AYN root service) or "none". A Wireless debugging connection that
     * has switched off ([adbConnected] false, from the live check) never wins; the root service comes before a mere remembered pairing.
     */
    fun route(shizukuReady: Boolean, adbConnected: Boolean, adbSupported: Boolean, adbPaired: Boolean, rootOff: Boolean, pserver: Boolean): String = when {
        shizukuReady -> "shizuku"
        adbConnected -> "adb"
        !rootOff && pserver -> "pserver"
        adbSupported && adbPaired -> "adb"
        else -> "none"
    }
}
