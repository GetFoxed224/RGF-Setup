package com.example.sdcardautoloadforandroidsetup.data

/**
 * Build 72b items 3c/3d (owner): ES-DE's per-system "alternative emulator", written the way ES-DE writes it itself: an
 * `<alternativeEmulator><label>…</label></alternativeEmulator>` block at the top of ES-DE/gamelists/<system>/gamelist.xml,
 * the rest of the file untouched. Pure rules, unit-tested against ES-DE 3.5.0's own es_systems.xml (bundled in
 * GoldenCardBuild/devicefiles/ES-DE_3.5.0-65.apk, assets/systems/android/es_systems.xml; a copy is in the test resources).
 *
 * Labels in ES-DE 3.5.0 (read from that file, 28 Nov 2026):
 * - cps1/cps2/cps3: "FinalBurn Neo" (RetroArch fbneo core).
 * - switch: "Eden (Standalone)" = es_find_rules EDEN, whose first package is dev.eden.eden_emulator (the Obtainium-list
 *   build). Never "Eden Nightly (Standalone)" and never the owner's own builds (dev.eden.nx2*: not in any ES-DE rule).
 * - xbox: "hakuX (Standalone)".
 * - xbox360: X360 Mobile has NO entry in ES-DE 3.5.0 (only aX360e, XenDroid, Xenra): logged, nothing written.
 */
object EsdeAltRules {

    /** System -> (labels to look for, in order; the app or core it needs, "" = none). */
    val WANTED: Map<String, Pair<List<String>, String>> = linkedMapOf(
        "cps1" to (listOf("FinalBurn Neo", "FB Neo") to "fbneo"),
        "cps2" to (listOf("FinalBurn Neo", "FB Neo") to "fbneo"),
        "cps3" to (listOf("FinalBurn Neo", "FB Neo") to "fbneo"),
        "switch" to (listOf("Eden (Standalone)") to "dev.eden.eden_emulator"),
        "xbox" to (listOf("hakuX (Standalone)") to "com.rfandango.haku_x"),
        "xbox360" to (listOf("X360 Mobile (Standalone)", "X360 Mobile") to "emu.x360mobile.com"),
        // Test 76w8 (RP Nova core test, 7 Dec 2026): ES-DE 3.5.0 starts these with a RetroArch core RGF doesn't install
        // (dolphin, mednafen_psx, pcee2, mamemess). The standalone apps RGF sets up are used instead; on the Nova, where ES-DE
        // already had these choices, each one opened its own app and ran (MEASURED n=1 each). Only filled in: see [FILL_ONLY].
        "gc" to (listOf("Dolphin (Standalone)") to "org.dolphinemu.dolphinemu"),
        "wii" to (listOf("Dolphin (Standalone)") to "org.dolphinemu.dolphinemu"),
        "psx" to (listOf("DuckStation (Standalone)") to "com.github.stenzek.duckstation"),
        "ps2" to (listOf("AetherSX2 (Standalone)") to "xyz.aethersx2.android"),
        "gameandwatch" to (listOf("Handheld Electronic (GW)") to "gw")
    )

    /** Test 76w8: systems set only when ES-DE has no alternative emulator yet; a choice already made is kept. */
    val FILL_ONLY: Set<String> = setOf("gc", "wii", "psx", "ps2", "gameandwatch")

    /** The command labels ES-DE offers for [system] in an es_systems.xml text (empty = no such system there). */
    fun labelsFor(esSystems: String, system: String): List<String> {
        val block = Regex("(?s)<system>(.*?)</system>").findAll(esSystems).map { it.groupValues[1] }
            .firstOrNull { Regex("<name>\\s*" + Regex.escape(system) + "\\s*</name>").containsMatchIn(it) } ?: return emptyList()
        return Regex("<command\\s+label=\"([^\"]*)\"").findAll(block).map { unescape(it.groupValues[1]) }.toList()
    }

    /** The first of [wants] that ES-DE offers (exact name, case ignored), as ES-DE spells it; null = none of them. */
    fun choose(offered: List<String>, wants: List<String>): String? =
        wants.firstNotNullOfOrNull { w -> offered.firstOrNull { it.equals(w, ignoreCase = true) } }

    private val ALT = Regex("(?s)<alternativeEmulator>.*?</alternativeEmulator>\\s*")

    /**
     * [gamelist] (null = no file yet) with its alternative emulator set to [label]: an existing block is replaced, else one
     * is put right after the XML declaration (or at the top). Everything else stays as it was.
     */
    fun withAlt(gamelist: String?, label: String): String {
        val block = "<alternativeEmulator>\n\t<label>${escape(label)}</label>\n</alternativeEmulator>\n"
        if (gamelist.isNullOrBlank()) return "<?xml version=\"1.0\"?>\n$block<gameList>\n</gameList>\n"
        if (ALT.containsMatchIn(gamelist)) return ALT.replaceFirst(gamelist, Regex.escapeReplacement(block))
        val decl = Regex("^\\s*<\\?xml[^>]*\\?>\\s*").find(gamelist)
        return if (decl != null) gamelist.substring(0, decl.range.last + 1).trimEnd() + "\n" + block + gamelist.substring(decl.range.last + 1)
        else block + gamelist
    }

    /** The alternative emulator a gamelist.xml names, or null. */
    fun altOf(gamelist: String?): String? = gamelist?.let { t ->
        ALT.find(t)?.value?.let { Regex("<label>([^<]*)</label>").find(it)?.groupValues?.get(1)?.let(::unescape) }
    }

    /** True when [after] is [before] with only the alternative emulator block added or changed (the user's content kept). */
    fun keptRest(before: String?, after: String): Boolean {
        fun rest(t: String) = ALT.replace(t, "").replace(Regex("\\s+"), " ").trim()
        return before.isNullOrBlank() || rest(before) == rest(after)
    }

    private fun escape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    private fun unescape(s: String) = s.replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
}
