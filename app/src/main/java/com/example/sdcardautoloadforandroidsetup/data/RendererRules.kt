package com.example.sdcardautoloadforandroidsetup.data

/**
 * Build 72 (BUILD72_SPEC 3; owner rule: RGF Setup sets Vulkan, always and never asked, for DuckStation, AetherSX2 /
 * NetherSX2 and both NetherSX2-Turnip builds). Pure rules, unit-tested by replaying the crawl dumps:
 * - DuckStation: maps/com.github.stenzek.duckstation/crawl-0.1-8974-g1efe969f7-flip2/90-vk-before, 91-vk-dialog, 92-vk-after
 *   (DUCKSTATION_CRAWL_0.1-8974_flip2.md): row "GPU Renderer", dialog Automatic / Hardware (OpenGL) / Hardware (Vulkan) / Software.
 * - NetherSX2: maps/xyz.aethersx2.android/crawl-v2.2n-4248-flip2/90..92 (NETHERSX2_CRAWL_v2.2n-4248_flip2.md); Turnip 4248:
 *   maps/xyz.aethersx2.tturnip/crawl-v2.2n-4248-flip2/90..92; Classic 3668: maps/xyz.aethersx2.cturnip/crawl-v2.2n-3668-flip2/90..92.
 *   Dialog OpenGL / Software / Vulkan / CANCEL.
 * None of the four has a readable settings file, so the row's value line read back on screen is the only proof.
 */
object RendererRules {
    const val ROW = "GPU Renderer"
    const val DUCKSTATION = "com.github.stenzek.duckstation"
    val NETHER = setOf("xyz.aethersx2.android", "xyz.aethersx2.tturnip", "xyz.aethersx2.cturnip")

    /** The two NetherSX2-Turnip builds: their Turnip driver only works with Vulkan, so they stay Vulkan on every chip. */
    val TURNIP = setOf("xyz.aethersx2.tturnip", "xyz.aethersx2.cturnip")

    /** 76x7 (owner rule, 7 Dec 2026): Vulkan on Snapdragon 865 and stronger ([vulkan] true), OpenGL on every other chip. */
    fun wantsVulkan(pkg: String, vulkan: Boolean): Boolean = vulkan || pkg in TURNIP

    /**
     * The dialog entry (and the row's value afterwards) for [pkg]'s standard renderer, or null if [pkg] isn't one of the four.
     * The OpenGL entries are from the same crawl dialogs: "Hardware (OpenGL)" (DuckStation) and "OpenGL" (NetherSX2).
     */
    fun target(pkg: String, vulkan: Boolean = true): String? = when (pkg) {
        DUCKSTATION -> if (vulkan) "Hardware (Vulkan)" else "Hardware (OpenGL)"
        in NETHER -> if (wantsVulkan(pkg, vulkan)) "Vulkan" else "OpenGL"
        else -> null
    }

    /**
     * The "GPU Renderer" row's value on the Graphics tab: the summary line ([viewId] ending ":id/summary") after the row's
     * title (":id/title"), from [rows] in screen order (text to view id). Null when the row isn't on screen (the dialog's
     * own title is ":id/alertTitle", so an open dialog reads null).
     */
    fun value(rows: List<Pair<String, String>>): String? {
        val i = rows.indexOfFirst { it.first.trim().equals(ROW, true) && it.second.endsWith(":id/title") }
        if (i < 0) return null
        val next = rows.drop(i + 1).firstOrNull { it.first.isNotBlank() } ?: return null
        return if (next.second.endsWith(":id/summary")) next.first.trim() else null
    }

    /** The renderer dialog is open: its title "GPU Renderer" (":id/alertTitle") and a Cancel button. */
    fun dialogOpen(rows: List<Pair<String, String>>): Boolean =
        rows.any { it.first.trim().equals(ROW, true) && it.second.endsWith(":id/alertTitle") } &&
            rows.any { it.first.trim().equals("Cancel", true) }

    /** The dialog entry to press for [pkg]: exactly the target text (never "Automatic" or "Software"). */
    fun entry(rows: List<Pair<String, String>>, pkg: String, vulkan: Boolean = true): String? {
        val t = target(pkg, vulkan) ?: return null
        return rows.firstOrNull { it.first.trim() == t && it.second.endsWith(":id/text1") }?.first?.trim()
    }
}
