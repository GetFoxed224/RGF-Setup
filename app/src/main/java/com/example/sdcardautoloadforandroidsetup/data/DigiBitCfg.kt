package com.example.sdcardautoloadforandroidsetup.data

/**
 * 76o (owner, 5 Dec): DigiBit Play (com.chrisproduction.digibitplay, Godot 4, debuggable) keeps everything in one Godot ConfigFile,
 * files/settings.cfg. It has no accessibility tree, so RGF Setup edits that file through `run-as` instead of pressing its buttons.
 * This file is the pure part: the system and player tables, and [merge] (old cfg text + inputs -> new cfg text). The shell part
 * (force-stop, read, write, check) is TapScripts.DIGIBIT_SETUP. Facts: GoldenCardBuild/logs/digibitplay/CRAWL_NOTES.md.
 */
object DigiBitCfg {
    const val PACKAGE = "com.chrisproduction.digibitplay"
    const val RETROARCH = "com.retroarch.aarch64"
    private const val EM_DASH = "—"

    /** One emulator entry of `[library] emulators` (the shapes read from DigiBit's own example config and its emulator table). */
    data class Emu(
        val pkg: String, val name: String, val mode: String,
        val core: String? = null, val activity: String? = null, val action: String? = null,
        val romExtra: String? = null, val noMime: Boolean = false, val extrasBool: Map<String, Boolean> = emptyMap()
    ) {
        fun json(): String = buildString {
            append('{')
            val parts = mutableListOf<String>()
            action?.let { parts += "\"action\": ${q(it)}" }
            activity?.let { parts += "\"activity\": ${q(it)}" }
            core?.let { parts += "\"core\": ${q(it)}" }
            if (extrasBool.isNotEmpty()) parts += "\"extras_bool\": {" + extrasBool.entries.joinToString(", ") { "${q(it.key)}: ${it.value}" } + "}"
            parts += "\"mode\": ${q(mode)}"
            parts += "\"name\": ${q(name)}"
            if (noMime) parts += "\"no_mime\": true"
            parts += "\"package\": ${q(pkg)}"
            romExtra?.let { parts += "\"rom_extra\": ${q(it)}" }
            append(parts.joinToString(", "))
            append('}')
        }
    }

    /** DigiBit's platform [id], the games folder key of RGF's [RomFolders.ALIASES], and the players: first installed wins. */
    data class Sys(val id: String, val folderKey: String, val players: List<Emu>)

    private fun ra(core: String, shown: String) = Emu(RETROARCH, "RetroArch (64 bit) $EM_DASH $shown", "retroarch",
        core = "/data/data/$RETROARCH/cores/${core}_libretro_android.so")
    private fun dolphin(pkg: String) = Emu(pkg, "Dolphin", "component", activity = "org.dolphinemu.dolphinemu.ui.main.MainActivity", romExtra = "AutoStartFile")
    private fun viewOnly(pkg: String, name: String) = Emu(pkg, name, "view")
    private val EDEN = Emu("dev.eden.eden_emulator", "Eden", "view", action = "android.nfc.action.TECH_DISCOVERED",
        activity = "org.yuzu.yuzu_emu.activities.EmulationActivity", noMime = true)
    private val DRASTIC = Emu("com.dsemu.drastic", "DraStic", "component", action = "android.intent.action.MAIN",
        activity = "com.dsemu.drastic.DraSticActivity", romExtra = "GAMEPATH")
    private val DUCK = Emu("com.github.stenzek.duckstation", "DuckStation", "component",
        activity = "com.github.stenzek.duckstation.EmulationActivity", romExtra = "bootPath", extrasBool = mapOf("resumeState" to false))
    // 76x5 (Moto G57, 7 Dec 2026, MEASURED n=1 each): DigiBit's tap opened the game in both. ARMSX2 needs its Main screen named:
    // a plain open-with brings up Android's chooser (two of its screens take games).
    private val GOPHER64 = viewOnly("io.github.gopher64.gopher64", "Gopher64")
    private val ARMSX2 = Emu("com.armsx2", "ARMSX2", "view", activity = "com.armsx2.Main")
    private fun aether(pkg: String, name: String) = Emu(pkg, name, "component", activity = "xyz.aethersx2.android.EmulationActivity", romExtra = "bootPath")

    /**
     * Every DigiBit platform RGF Setup fills. A system with no player RGF knows the launch shape of still gets its games folder
     * (so DigiBit lists the games); only its emulator is left for the user to choose in DigiBit.
     */
    val SYSTEMS: List<Sys> = listOf(
        Sys("nes", "nes", listOf(ra("nestopia", "Nestopia"))),
        Sys("snes", "snes", listOf(ra("snes9x", "Snes9x"))),
        Sys("n64", "n64", listOf(viewOnly("org.mupen64plusae.v3.fzurita.pro", "Mupen64Plus FZ Pro"), viewOnly("org.mupen64plusae.v3.fzurita", "Mupen64Plus FZ"),
            GOPHER64, ra("mupen64plus_next_gles3", "Mupen64Plus-Next"))),
        Sys("gb", "gb", listOf(ra("gambatte", "Gambatte"))),
        Sys("gbc", "gbc", listOf(ra("gambatte", "Gambatte"))),
        Sys("gba", "gba", listOf(ra("mgba", "mGBA"))),
        Sys("nds", "nds", listOf(DRASTIC, ra("melonds", "melonDS"))),
        Sys("n3ds", "n3ds", listOf(viewOnly("org.azahar_emu.azahar", "Azahar"), viewOnly("io.github.rfandango.azahar", "Azahar"), viewOnly("io.github.azaharplus.android", "AzaharPlus"),
            viewOnly("io.github.lime3ds.android", "Lime3DS"), viewOnly("org.citra.emu", "Citra MMJ"))),
        Sys("gc", "gc", listOf(dolphin("org.dolphinemu.dolphinemu"))),
        Sys("wii", "wii", listOf(dolphin("org.dolphinemu.dolphinemu"))),
        Sys("switch", "switch", listOf(EDEN)),
        Sys("sms", "mastersystem", listOf(ra("genesis_plus_gx", "Genesis Plus GX"))),
        Sys("md", "genesis", listOf(ra("genesis_plus_gx", "Genesis Plus GX"))),
        Sys("dc", "dreamcast", listOf(viewOnly("com.flycast.emulator", "Flycast"), ra("flycast", "Flycast"))),
        Sys("ps1", "psx", listOf(DUCK)),
        Sys("ps2", "ps2", listOf(aether("xyz.aethersx2.android", "AetherSX2"), aether("xyz.aethersx2.cturnip", "NetherSX2"), ARMSX2)),
        Sys("ps3", "ps3", emptyList()),
        Sys("psp", "psp", listOf(viewOnly("org.ppsspp.ppssppgold", "PPSSPP Gold"), viewOnly("org.ppsspp.ppsspp", "PPSSPP"))),
        Sys("atari2600", "atari2600", emptyList()),
        Sys("xbox360", "xbox360", listOf(Emu("emu.x360mobile.com", "X360 Mobile", "view", action = "android.intent.action.VIEW")))
    )

    /** The tree address Android's picker gives for the folder [relFromStorage] (["Roms", "psx"]) on storage [volumeId] ("primary" or "F929-FA97"). */
    fun treeUri(volumeId: String, relFromStorage: List<String>): String =
        "content://com.android.externalstorage.documents/tree/" + volumeId + "%3A" + relFromStorage.joinToString("%2F") { enc(it) }

    private fun enc(s: String): String = java.net.URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    private fun q(s: String): String = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

    // ---------------- the merge ----------------

    private val KEY = Regex("^([A-Za-z0-9_./-]+)=")
    private val SECTION = Regex("^\\[([^\\]\\n]+)\\]\\s*$")

    /**
     * Old settings.cfg text (null = none yet) + what RGF found -> the new text. Only these are written: `[library]` paths, trees,
     * emulators (entries already there for other systems are kept) and esde_media_path (only when [esdeMedia] is not null),
     * `[art] scrape_source=4` (LaunchBox, MEASURED on the Duo 5 Dec: 3 is LibRetro Thumbnails) and `[platforms] setup_done=true`. Every other key and section, and `[library] games`, stay as
     * they were, byte for byte; `[achievements]` is never looked at.
     */
    fun merge(old: String?, paths: Map<String, List<String>>, trees: Map<String, String>, emulators: Map<String, String>, esdeMedia: String?,
              games: Map<String, String>? = null): String {
        val text = (old ?: "").replace("\r\n", "\n")
        val lines: MutableList<String> = if (text.isEmpty()) mutableListOf() else text.split("\n").toMutableList()
        setKey(lines, "library", "paths", dict(paths.toSortedMap().map { (k, v) -> q(k) to v.joinToString(", ", "[", "]") { q(it) } }))
        setKey(lines, "library", "trees", dict(trees.toSortedMap().map { (k, v) -> q(k) to q(v) }))
        setKey(lines, "library", "emulators", null) { existing ->
            val kept = existing?.let { topLevel(it) } ?: linkedMapOf()
            emulators.toSortedMap().forEach { (k, v) -> kept[q(k)] = v }
            dict(kept.entries.map { it.key to it.value })
        }
        if (esdeMedia != null) setKey(lines, "library", "esde_media_path", q(esdeMedia))
        // 76x (owner 7 Dec 2026): RGF writes the game list itself (no Scan folder press per system). A system DigiBit already
        // lists (the user scanned it) keeps its own list; only empty or missing ones get RGF's ([games]: id -> list text).
        if (!games.isNullOrEmpty()) setKey(lines, "library", "games", null) { existing ->
            val kept = existing?.let { topLevel(it) } ?: linkedMapOf()
            games.toSortedMap().forEach { (k, v) -> val have = kept[q(k)]; if (have == null || have.replace(Regex("\\s"), "") == "[]") kept[q(k)] = v }
            dict(kept.entries.map { it.key to it.value })
        }
        setKey(lines, "art", "scrape_source", "4")
        setKey(lines, "platforms", "setup_done", "true")
        return lines.joinToString("\n").let { if (it.endsWith("\n")) it else it + "\n" }
    }

    private fun dict(entries: List<Pair<String, String>>): String =
        if (entries.isEmpty()) "{}" else "{\n" + entries.joinToString(",\n") { (k, v) -> "$k: $v" } + "\n}"

    private fun sectionRange(lines: List<String>, name: String): IntRange? {
        val s = lines.indexOfFirst { SECTION.matchEntire(it)?.groupValues?.get(1) == name }
        if (s < 0) return null
        val e = (s + 1 until lines.size).firstOrNull { SECTION.matches(lines[it]) } ?: lines.size
        return s until e
    }

    /** Sets [key] in [section] ([value] text, may span lines; or [build] from the old value text), adding the key or the section when missing. */
    private fun setKey(lines: MutableList<String>, section: String, key: String, value: String?, build: ((String?) -> String)? = null) {
        val range = sectionRange(lines, section)
        if (range == null) {
            if (lines.isNotEmpty() && lines.last().isNotBlank()) lines += ""
            while (lines.size > 1 && lines.last().isBlank() && lines[lines.size - 2].isBlank()) lines.removeAt(lines.size - 1)
            lines += "[$section]"; lines += ""
            lines += (build?.invoke(null) ?: value!!).split("\n")
                .let { it.mapIndexed { i, l -> if (i == 0) "$key=$l" else l } }
            lines += ""
            return
        }
        val at = (range.first + 1 until range.last + 1).firstOrNull { KEY.find(lines[it])?.groupValues?.get(1) == key }
        if (at != null) {
            val nextKey = (at + 1..range.last).firstOrNull { it > range.last || KEY.containsMatchIn(lines[it]) } ?: (range.last + 1)
            var end = nextKey
            while (end - 1 > at && lines[end - 1].isBlank()) end--
            val oldValue = (listOf(lines[at].substringAfter('=')) + lines.subList(at + 1, end)).joinToString("\n")
            val newValue = build?.invoke(oldValue) ?: value!!
            val newLines = newValue.split("\n").mapIndexed { i, l -> if (i == 0) "$key=$l" else l }
            for (i in end - 1 downTo at) lines.removeAt(i)
            lines.addAll(at, newLines)
        } else {
            var last = range.first
            for (i in range.first + 1..range.last) if (lines[i].isNotBlank()) last = i
            val newValue = build?.invoke(null) ?: value!!
            val newLines = newValue.split("\n").mapIndexed { i, l -> if (i == 0) "$key=$l" else l }
            val insertAt = last + 1
            lines.addAll(insertAt, if (last == range.first) listOf("") + newLines else newLines)
            // keep a blank line before the next section
            val next = insertAt + newLines.size + (if (last == range.first) 1 else 0)
            if (next < lines.size && SECTION.matches(lines[next])) lines.add(next, "")
        }
    }

    /** The top-level entries of a Godot dictionary text ("{ "a": {...}, "b": 1 }"): key (as written, quoted) -> value text. Null if unreadable. */
    private fun topLevel(raw: String): LinkedHashMap<String, String>? {
        val s = raw.trim()
        if (!s.startsWith("{") || !s.endsWith("}")) return null
        val out = linkedMapOf<String, String>()
        var i = 1
        val end = s.length - 1
        fun skipWs() { while (i < end && s[i].isWhitespace()) i++ }
        fun readString(): String? {
            if (i >= end || s[i] != '"') return null
            val st = i; i++
            while (i < end && s[i] != '"') { if (s[i] == '\\') i++; i++ }
            if (i >= end) return null
            i++
            return s.substring(st, i)
        }
        while (true) {
            skipWs()
            if (i >= end) return out
            val k = readString() ?: return null
            skipWs()
            if (i >= end || s[i] != ':') return null
            i++; skipWs()
            val vs = i
            var depth = 0
            while (i < end) {
                val c = s[i]
                if (c == '"') { readString() ?: return null; continue }
                if (c == '{' || c == '[') depth++
                if (c == '}' || c == ']') depth--
                if (c == ',' && depth == 0) break
                i++
            }
            if (depth != 0) return null
            out[k] = s.substring(vs, i).trim()
            if (i < end && s[i] == ',') i++
        }
    }
}
