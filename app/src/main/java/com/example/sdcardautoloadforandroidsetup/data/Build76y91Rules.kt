package com.example.sdcardautoloadforandroidsetup.data

/** 76y91 (owner, RG DDS 22 Dec 2026): pure rules, unit-tested on the PC. */
object Build76y91Rules {
    /**
     * Joey64's RetroAchievements tab, signed in: its Account section shows the account name, points and "Sign out".
     * Checked only when "Sign out" shows and one text is exactly the name RGF signed in with (case ignored).
     */
    fun signedInShown(texts: List<String>, user: String?): Boolean {
        if (user.isNullOrBlank()) return false
        val t = texts.map { it.trim() }
        return t.any { it.equals("Sign out", true) } && t.any { it.equals(user.trim(), true) }
    }

    /** Emulators that use the second screen (two-screen layouts, a second-screen menu, or a dual-screen build). */
    val DUAL_SCREEN_EMULATORS: List<String> = (GammaOs.DUAL_SCREEN_APPS + DualScreenApps.SECTION_PACKAGES + "info.cemu.cemu").distinct()

    /** Front ends with a two-screen mode (iiSU "iiSU DS"; Cocoon's own second-screen window). Daijisho, Pegasus, Argosy: one screen. */
    val DUAL_SCREEN_FRONT_ENDS: List<String> = listOf(Build75lRules.IISU_PKG, GammaFiles.COCOON)

    val DUAL_SCREEN_PICK: Set<String> = (DUAL_SCREEN_EMULATORS + DUAL_SCREEN_FRONT_ENDS).toSet()

    /**
     * The "Dual screen" pick (owner, 22 Dec: "needs to also set up all the regular emulators ... but it makes sure people are also
     * adding the dual screen emulators"): the usual list (My list: on the golden list, not install-only) plus every supported row
     * whose app uses the second screen, added to what is already ticked. Every tick can still be changed. [pkgOf]: row id -> package.
     */
    fun dualPick(rows: List<PickerRules.Row>, current: Set<String>, pkgOf: (String) -> String?): Set<String> =
        current + rows.filter { it.supported && ((it.golden && !it.neverAuto) || pkgOf(it.id) in DUAL_SCREEN_PICK) }.map { it.id }
}
