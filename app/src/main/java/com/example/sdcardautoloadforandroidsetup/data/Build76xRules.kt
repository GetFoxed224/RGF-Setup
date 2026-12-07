package com.example.sdcardautoloadforandroidsetup.data

/**
 * Test 76x (owner 7 Dec 2026, Moto G57 phone): pure rules, unit-tested in Test76x1Test.
 * - Touch buttons back ON for a phone with no controller (an earlier run, before 76w, turned them off in Eden and PPSSPP).
 * - DigiBit Play's game list written by RGF ("games" in its settings.cfg), so no Scan folder press is needed per system.
 */
object Build76xRules {

    // ---- Touch buttons on (phones with no controller) ----

    /** Eden config.ini: [Overlay] show_input_overlay=false (and its \default=false) -> true. Other text unchanged. */
    fun edenOverlayOn(text: String): String = sectionReplace(text, "[Overlay]") { line ->
        when (line.trim()) {
            "show_input_overlay=false" -> line.replace("false", "true")
            "show_input_overlay\\default=false" -> line.replace("false", "true")
            else -> line
        }
    }

    fun edenOverlayIsOn(text: String): Boolean {
        val lines = text.lines().map { it.trim() }
        val start = lines.indexOf("[Overlay]")
        if (start < 0) return true // never set: Eden's default is on
        val end = (start + 1 until lines.size).firstOrNull { lines[it].startsWith("[") } ?: lines.size
        return "show_input_overlay=false" !in lines.subList(start + 1, end)
    }

    private val PPSSPP_OFF = Regex("(?m)^ShowTouchControls = False")
    fun ppssppTouchOn(ini: String): String = ini.replace(PPSSPP_OFF, "ShowTouchControls = True")
    fun ppssppTouchIsOn(ini: String): Boolean = !PPSSPP_OFF.containsMatchIn(ini)

    private val ESDE_OFF = Regex("<bool name=\"InputTouchOverlay\" value=\"false\"\\s*/>")
    fun esdeOverlayOn(xml: String): String = xml.replace(ESDE_OFF, "<bool name=\"InputTouchOverlay\" value=\"true\" />")
    fun esdeOverlayIsOn(xml: String): Boolean = !ESDE_OFF.containsMatchIn(xml)

    private fun sectionReplace(text: String, header: String, f: (String) -> String): String {
        val nl = if (text.contains("\r\n")) "\r\n" else "\n"
        val lines = text.split(nl).toMutableList()
        val start = lines.indexOfFirst { it.trim() == header }
        if (start < 0) return text
        val end = (start + 1 until lines.size).firstOrNull { lines[it].startsWith("[") } ?: lines.size
        for (i in start + 1 until end) lines[i] = f(lines[i])
        return lines.joinToString(nl)
    }

    // ---- DigiBit Play game list ----

    /**
     * A game's title as DigiBit's own scan writes it (read from a scanned settings.cfg, Duo 5 Dec): the file name without its
     * extension and without trailing "(...)" / "[...]" tags, underscores as spaces. "7th Saga, The (USA).zip" -> "7th Saga, The".
     */
    fun digibitTitle(fileName: String): String {
        var t = fileName.substringBeforeLast('.', fileName)
        t = t.replace('_', ' ')
        val tag = Regex("\\s*[\\(\\[][^\\)\\]]*[\\)\\]]\\s*$")
        while (tag.containsMatchIn(t) && t.replace(tag, "").isNotBlank()) t = t.replace(tag, "")
        return t.trim()
    }

    /** Files that are part of another game file (a .cue's tracks, a .gdi's tracks, an .m3u's discs) are not games themselves. */
    private val PARTS = setOf("bin", "raw", "img", "sub", "ecm", "wav")

    /**
     * The games in one system folder, as DigiBit lists them: files with one of [exts] (lower case, no dot), in this folder
     * and its sub-folders ([files]: paths relative to the folder). A ".bin" next to a ".cue"/".gdi" is a track, not a game;
     * a game inside an ".m3u" playlist folder is left to the playlist. Sorted by title.
     */
    fun digibitGames(folder: String, files: List<String>, exts: Set<String>): List<Pair<String, String>> {
        val lower = files.map { it to it.substringAfterLast('.', "").lowercase() }
        val sheetDirs = lower.filter { it.second == "cue" || it.second == "gdi" || it.second == "m3u" }.map { it.first.substringBeforeLast('/', "") }.toSet()
        return lower.filter { (f, e) ->
            e in exts && !f.split('/').any { it.startsWith(".") } &&
                !(e in PARTS && f.substringBeforeLast('/', "") in sheetDirs && (exts.contains("cue") || exts.contains("gdi")))
        }.map { (f, _) -> (folder.trimEnd('/') + "/" + f) to digibitTitle(f.substringAfterLast('/')) }
            .sortedBy { it.second.lowercase() }
    }

    /** One system's list in DigiBit's settings.cfg `games` (Godot ConfigFile text, the shape its own scan writes). */
    fun digibitGameList(list: List<Pair<String, String>>): String {
        fun q(s: String) = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
        return "[" + list.joinToString(", ") { (p, t) -> "{\n\"path\": ${q(p)},\n\"title\": ${q(t)}\n}" } + "]"
    }

    // ---- 76x4 (owner 7 Dec 2026) ----

    /** ARMSX1 has its RetroAchievements page from 0.7 (0.3.6 had none). An unreadable version is tried (the script checks the page). */
    fun armsx1HasRaPage(version: String): Boolean {
        val m = Regex("(\\d+)\\.(\\d+)").find(version) ?: return true
        val major = m.groupValues[1].toInt(); val minor = m.groupValues[2].toInt()
        return major > 0 || minor >= 7
    }

    /** ES-DE's picture folders DigiBit's Import reads, and the end it gives each in its own files/covers. */
    val DIGIBIT_ART_KINDS: Map<String, String> = linkedMapOf("covers" to "", "backcovers" to "_back", "physicalmedia" to "_disc",
        "screenshots" to "_screen", "fanart" to "_fanart")

    /** ES-DE's system folder for a DigiBit platform id (the same names, but these four). */
    fun digibitEsdeSystem(pid: String): String = when (pid) {
        "sms" -> "mastersystem"; "md" -> "megadrive"; "dc" -> "dreamcast"; "ps1" -> "psx"; else -> pid
    }

    /** A title as DigiBit names its pictures: "Addams Family, The" -> "addams_family_the" (read from its Import, Moto 7 Dec). */
    fun digibitSlug(title: String): String = title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')

    /** Screenshots are always .jpg; other pictures stay .png only when they have see-through parts (as DigiBit's Import does). */
    fun digibitArtKeepsPng(kind: String, seeThrough: Boolean): Boolean = kind != "screenshots" && seeThrough

    /** The picture's file name in DigiBit's files/covers: "<platform>__<title slug><end>.<jpg|png>". */
    fun digibitArtFile(pid: String, title: String, kind: String, png: Boolean): String =
        "${pid}__${digibitSlug(title)}${DIGIBIT_ART_KINDS[kind].orEmpty()}.${if (digibitArtKeepsPng(kind, png)) "png" else "jpg"}"

    /**
     * Touch buttons (owner, 7 Dec 2026): ON on phones and tablets, OFF only on a handheld from our handhelds list (the
     * controls table by model, or a handheld maker). The user's own answer to "How will you play?" wins.
     */
    fun ownControls(playMode: String?, inHandheldList: Boolean): Boolean = when (playMode) {
        "touch", "pad" -> false
        "handheld" -> true
        else -> inHandheldList
    }

    /**
     * The To do list, one line per app (owner: "dot points"): an app's lines are joined as dot points, and a line that starts
     * with the app's own name doesn't repeat it ("Azahar RF: Azahar RF: if its games..." -> "if its games...").
     */
    fun groupTodo(items: List<Triple<String, String, String>>): List<Triple<String, String, String>> {
        fun clean(app: String, text: String): String {
            var t = text.trim()
            while (app.isNotBlank() && t.startsWith("$app:", ignoreCase = true)) t = t.substring(app.length + 1).trim()
            return t.replaceFirstChar { it.uppercase() }
        }
        val order = LinkedHashMap<Pair<String, String>, MutableList<String>>()
        for ((app, pkg, text) in items) {
            val list = order.getOrPut(app to pkg) { mutableListOf() }
            val t = clean(app, text)
            if (t !in list) list += t
        }
        return order.map { (k, lines) -> Triple(k.first, k.second, if (lines.size == 1) lines[0] else lines.joinToString("\n") { "• $it" }) }
    }

    /**
     * 76x6: chips where RetroArch's "gl" driver draws a black game picture, so Set Up picks "vulkan". Snapdragon 8 Elite family:
     * CQ8725S / board "sun" (AYN Odin 3 Portal, MEASURED n=1 7 Dec 2026) and SM8750 (same GPU, Adreno 830; Galaxy S25 Ultra
     * report on the libretro forum, READ). 76x7: widened to the owner rule in [DeviceInfo.vulkanStandard] (Snapdragon 865
     * and stronger: Vulkan; every other chip: OpenGL).
     */
    fun vulkanChip(chipCodes: List<String>): Boolean = DeviceInfo.vulkanStandard(chipCodes)
    fun retroArchNeedsVulkan(chipCodes: List<String>): Boolean = vulkanChip(chipCodes)

    /** Front-end one-at-a-time line: only for a front end that itself failed in a run with more than one front end. */
    fun frontEndFailedTodo(failedFrontEnd: String): String =
        "$failedFrontEnd didn't finish while other front ends were set up in the same run: tick just $failedFrontEnd and run Set Up again"

    /**
     * File extensions per DigiBit platform id, taken from ES-DE 3.5.0's es_systems.xml for the matching ES-DE system (the same
     * games ES-DE lists), lower case. Compressed formats are in every list.
     */
    val DIGIBIT_EXTS: Map<String, Set<String>> = mapOf(
        "nes" to setOf("3dsen", "fds", "nes", "unf", "unif", "7z", "zip"),
        "snes" to setOf("bin", "bml", "bs", "bsx", "dx2", "fig", "gd3", "gd7", "mgd", "sfc", "smc", "st", "swc", "7z", "zip"),
        "n64" to setOf("app", "bin", "d64", "n64", "ndd", "u1", "v64", "z64", "7z", "zip"),
        "gb" to setOf("bs", "cgb", "dmg", "gb", "gbc", "gbx", "sgb", "sfc", "smc", "7z", "zip"),
        "gbc" to setOf("bs", "cgb", "dmg", "gb", "gbc", "gbx", "sgb", "sfc", "smc", "7z", "zip"),
        "gba" to setOf("agb", "bin", "cgb", "dmg", "gb", "gba", "gbc", "gbx", "sgb", "7z", "zip"),
        "nds" to setOf("app", "bin", "dsi", "ids", "nds", "7z", "zip"),
        "n3ds" to setOf("3ds", "3dsx", "app", "axf", "cci", "cxi", "elf", "z3dsx", "zcci", "zcxi", "7z", "zip"),
        "gc" to setOf("ciso", "dff", "dol", "elf", "gcm", "gcz", "iso", "json", "m3u", "rvz", "tgc", "wad", "wbfs", "wia", "7z", "zip"),
        "wii" to setOf("ciso", "dff", "dol", "elf", "gcm", "gcz", "iso", "json", "m3u", "rvz", "tgc", "wad", "wbfs", "wia", "7z", "zip"),
        "switch" to setOf("nca", "nro", "nso", "nsp", "xci"),
        "sms" to setOf("68k", "bin", "bms", "chd", "col", "cue", "gen", "gg", "iso", "m3u", "md", "mdx", "rom", "sg", "sgd", "smd", "sms", "7z", "zip"),
        "md" to setOf("32x", "68k", "bin", "bms", "chd", "cue", "gen", "gg", "iso", "m3u", "md", "mdx", "sg", "sgd", "smd", "sms", "7z", "zip"),
        "dc" to setOf("cdi", "chd", "cue", "dat", "elf", "gdi", "iso", "lst", "m3u", "7z", "zip"),
        "ps1" to setOf("bin", "cbn", "ccd", "chd", "cue", "ecm", "exe", "img", "iso", "m3u", "mdf", "mds", "minipsf", "pbp", "psexe", "psf", "toc", "z", "znx", "7z", "zip"),
        "ps2" to setOf("bin", "chd", "ciso", "cso", "dump", "elf", "gz", "m3u", "mdf", "img", "iso", "isz", "ngr", "nrg"),
        "psp" to setOf("chd", "cso", "elf", "iso", "pbp", "prx", "7z", "zip"),
        "atari2600" to setOf("a26", "bin", "7z", "zip"),
        "xbox360" to setOf("iso", "xex", "zar")
    )
}
