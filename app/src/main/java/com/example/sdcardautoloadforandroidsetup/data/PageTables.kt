package com.example.sdcardautoloadforandroidsetup.data

/**
 * Build 71 (MASTER_PLAN 6.3/6.4, first two apps): the pages a script names, as data. Each id -> the regex that identifies the
 * page (any text on the app's own window matching it). Written from the crawl dumps only; the gate test
 * (PageGateTest) replays those dumps: every page named here is recognised from its dump, and no dump is two pages.
 */
object PageTables {

    /** X1 Box 1.3.3, maps/com.izzy2lost.x1box/crawl-1.3.3-rp6 (the wizard always shows "Welcome to X1 BOX"). */
    val X1BOX: Map<String, String> = linkedMapOf(
        "mcpx" to "^MCPX ROM: ",            // page 1 (no Back)
        "flash" to "^Flash ROM: ",          // page 2
        "hdd" to "^Hard Disk: ",            // page 3 (optional: Skip)
        "games" to "^Games Folder: ",       // page 4, where it opens
        "library" to "^Game Library$|^Snapshots$|^Dashboard$" // second start, and after Finish
    )

    /** iiSU 0.1.6.1, maps/com.iisulauncher (Konkr Pocket Advance: 10 pages; AYN Thor: 11, with "02 iiSU DS"). */
    val IISU: Map<String, String> = linkedMapOf(
        "welcome" to "^Welcome to iiSU$|^0?1 Welcome$",
        "ds" to "^Keep single-screen$|^Enable iiSU DS$",
        "wiisu" to "^2\\.1 WiiSU mode$|WiiSU-style single-screen",
        "theme" to "^Choose how iiSU looks$|^0?3 Theme$",
        "style" to "^Exploration Style$",
        "storage" to "^Asset Storage$",
        "games" to "^Games Folder$|^Choose the folder that holds your ROMs$",
        "consoles" to "^Detected Consoles$",
        "assets" to "^Preparing Assets$|^0?8 Asset Prep$",
        "optional" to "^Optional Setup$",
        "allset" to "(^|\\s)All Set$"
    )

    /**
     * Build 72 (BUILD72_SPEC 3): the two pages of the Vulkan steps, the same in DuckStation and the three NetherSX2 builds.
     * From maps/com.github.stenzek.duckstation/crawl-0.1-8974-g1efe969f7-flip2, maps/xyz.aethersx2.android/crawl-v2.2n-4248-flip2,
     * maps/xyz.aethersx2.tturnip/crawl-v2.2n-4248-flip2, maps/xyz.aethersx2.cturnip/crawl-v2.2n-3668-flip2 (90-vk-before,
     * 91-vk-dialog, 92-vk-after). The Graphics tab's "Rendering" heading is not in the dialog dump; the dialog's Cancel is
     * not on the tab.
     */
    val VULKAN: Map<String, String> = linkedMapOf(
        "graphics" to "^Rendering$",
        "dialog" to "^Cancel$"
    )

    /** The ids of [table] whose regex matches any of [texts] (case ignored). */
    fun pagesOf(table: Map<String, String>, texts: List<String>): List<String> =
        table.filter { (_, re) -> Regex(re, RegexOption.IGNORE_CASE).let { r -> texts.any { r.containsMatchIn(it) } } }.keys.toList()
}
