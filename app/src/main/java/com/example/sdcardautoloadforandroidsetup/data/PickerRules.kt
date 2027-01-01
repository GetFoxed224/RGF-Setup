package com.example.sdcardautoloadforandroidsetup.data

/**
 * Pure rules for the Choose apps list (no Android classes, so they are unit-tested on the PC).
 * From the build 69 runs (GoldenCardBuild/RUN69_ANALYSIS.md, fixes 7 and 8).
 */
object PickerRules {
    /** One row of the list: its id, whether it can be ticked here, and whether it is on the card's own list. */
    data class Row(val id: String, val supported: Boolean, val golden: Boolean, val neverAuto: Boolean = false)

    /** Build 72c (RP6 72b): install-only and PC-emulation apps My list never ticks by itself (the user ticks them one by one). */
    val NEVER_AUTO_TICK = setOf("emu.x360mobile.com", "app.gamenative", "com.droiddeck.launcher", "gamehub.lite", "org.force9.starboard",
        "games.portallauncher.app", "com.kei.pulse", "app.bones360.emu") // 1.0.1 (owner, 1 Dec): offered, never ticked for you

    /**
     * Fix 7: what All / None / My list tick. Rows for which [keep] is true (the front ends, chosen on their own page)
     * stay exactly as they were in [current]; only the other rows change.
     */
    fun preset(which: String, rows: List<Row>, current: Set<String>, keep: (String) -> Boolean): Set<String> {
        // Build 72k (Rotate 72j: "1 of 75 ticked" right after None): None means nothing ticked, front ends too.
        if (which == "none") return emptySet()
        val pick = when (which) {
            "all" -> rows.filter { it.supported }.map { it.id }.toSet()
            "none" -> emptySet()
            else -> rows.filter { it.golden && it.supported && !it.neverAuto }.map { it.id }.toSet()
        }
        return pick.filterNot(keep).toSet() + current.filter(keep)
    }

    /**
     * Fix 8: the ticks kept when the list closes. Whatever the list could show ([listed]: every row id) is saved exactly as
     * it is ticked now ([selected]); a remembered tick the list didn't show is dropped, not kept in hiding (run 69: X360
     * Mobile came back on the Konkr and Classic). Remembered ids that aren't rows of this list at all are kept.
     */
    fun saved(remembered: Set<String>, listed: Set<String>, selected: Set<String>): Set<String> = (remembered - listed) + selected
}
