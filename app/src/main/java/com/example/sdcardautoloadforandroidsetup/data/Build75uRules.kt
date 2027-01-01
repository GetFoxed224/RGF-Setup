package com.example.sdcardautoloadforandroidsetup.data

/**
 * Test 75u (Retroid Pocket Classic 75t): pure rules, unit-tested in Build75uTest.
 */
object Build75uRules {

    /**
     * Dolphin's games folders still to add, compared as WHOLE folders (a tree URI and its plain path are the same folder), never
     * by their last name. 75t: Dolphin listed the handheld's primary ROMs/Gc and ROMs/wii, and the card's Roms/Gc was skipped
     * as "already listed" because both end in "Gc".
     * [listedLines] are the Dolphin.ini lines ("ISOPath0 = ..."), [wanted] the folders' absolute paths.
     */
    fun dolphinMissing(listedLines: List<String>, wanted: List<String>): List<String> {
        val listed = listedLines.map { it.substringAfter('=').trim() }.filter { it.contains("/") }
        return wanted.distinct().filter { w -> listed.none { Build72cRules.sameFolder(it, w) } }
    }

    /** MelonDS (not WatermelonDS, not Nightly) works without a BIOS (built-in FreeBIOS), so its check never asks for the bios folder. */
    fun melonChecksBios(pkg: String): Boolean = !(pkg == "me.magnum.melonds" && Build75sRules.MELON_SKIP_BIOS)

    /**
     * 29 Dec 2026 (Vita3K on the Thor, RP Duo and Odin 3 Portal): its releases are numbered builds ("4806") whose apps all say 0.2.1 with the
     * same version code, so an older build read as "up to date". For such a release the APK itself is compared, as for a nightly.
     */
    fun numberedBuild(tag: String, installedName: String): Boolean = Regex("\\d{3,}").matches(tag.trim()) && !installedName.contains(tag.trim())
}
