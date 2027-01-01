package com.example.sdcardautoloadforandroidsetup.data

/**
 * Test 75m (owner, 3 Dec): the face-button layout. Nearly every handheld has the Nintendo Switch layout (A on the right, B at
 * the bottom); the AYN Odin 2 Portal and Odin 3 Portal have the Xbox layout (A at the bottom, B on the right). Android's key
 * codes follow the position: BUTTON_A (96) is the bottom button, BUTTON_B (97) the right one, BUTTON_X (99) the left one and
 * BUTTON_Y (100) the top one. The button PRINTED "A" is therefore 97 on a Nintendo layout and 96 on an Xbox layout. Every
 * emulator RGF Setup maps for gets the key of the printed label for that system's A, B, X, Y (so the button labelled A does the
 * system's A / confirm action). Pure logic, unit-tested (Test75mTest); BUTTON_LAYOUT.md says what each emulator gets.
 */
enum class ButtonLayout(val id: String, val label: String) {
    NINTENDO("nintendo", "Nintendo (A on the right)"),
    XBOX("xbox", "Xbox (A on the bottom)");

    companion object {
        fun byId(id: String?): ButtonLayout? = entries.firstOrNull { it.id == id }
    }
}

object ButtonLayoutRules {
    const val KEY_A = 96   // Android BUTTON_A: the bottom button
    const val KEY_B = 97   // BUTTON_B: the right button
    const val KEY_X = 99   // BUTTON_X: the left button
    const val KEY_Y = 100  // BUTTON_Y: the top button
    const val PREF = "button_layout"
    /** Written into a RetroArch controller profile RGF Setup has turned, so it is never turned twice. */
    const val PROFILE_MARKER = "rgf_button_layout"

    /** Xbox for the AYN Odin 2 Portal and Odin 3 Portal (Controllers.MODELS has both), Nintendo for every other handheld. */
    fun defaultFor(model: String): ButtonLayout {
        val k = Controllers.modelKey(model)
        return if (k.contains("odin2portal") || k.contains("odin3portal")) ButtonLayout.XBOX else ButtonLayout.NINTENDO
    }

    /** The user's saved choice if there is one, else the default for the model. */
    fun resolve(saved: String?, model: String): ButtonLayout = ButtonLayout.byId(saved) ?: defaultFor(model)

    /** The Android key code of the button printed [label] (A, B, X or Y) on a handheld with [layout]. */
    fun keyFor(layout: ButtonLayout, label: Char): Int = when (layout) {
        ButtonLayout.NINTENDO -> when (label.uppercaseChar()) { 'A' -> KEY_B; 'B' -> KEY_A; 'X' -> KEY_Y; 'Y' -> KEY_X; else -> error("no face button $label") }
        ButtonLayout.XBOX -> when (label.uppercaseChar()) { 'A' -> KEY_A; 'B' -> KEY_B; 'X' -> KEY_X; 'Y' -> KEY_Y; else -> error("no face button $label") }
    }

    /**
     * 31 Dec 2026: pads that send the key of the PRINTED letter, not of the position (A = 96 with A on the right). Retroid's "Controller
     * style: Retro" does (MEASURED on a Pocket Flip, n=1: printed A = 96, B = 97; RetroArch's own Retroid Pocket 5 profile for this pad name
     * says the same, a = 96, x = 99). In its Xbox style the pad has another name and the keys follow the position, as everywhere else.
     */
    val LABEL_PADS = setOf("Retroid Pocket Controller")

    /** The layout whose keys to write for the pad [padName], when the user's buttons are laid out as [layout]. */
    fun keyLayout(layout: ButtonLayout, padName: String?): ButtonLayout =
        if (LABEL_PADS.none { it.equals(padName?.trim(), true) }) layout
        else if (layout == ButtonLayout.NINTENDO) ButtonLayout.XBOX else ButtonLayout.NINTENDO

    /** The four face keys as A, B, X, Y. */
    fun faceKeys(layout: ButtonLayout): List<Int> = "ABXY".map { keyFor(layout, it) }

    /** Dolphin's name for a key ("Button A" ...), as its mapping files spell it. */
    fun dolphinName(key: Int): String = when (key) { KEY_A -> "Button A"; KEY_B -> "Button B"; KEY_X -> "Button X"; KEY_Y -> "Button Y"; else -> "Button $key" }

    private fun layoutOfKeys(keys: List<Int?>, labels: String): ButtonLayout? {
        if (keys.any { it == null }) return null
        return ButtonLayout.entries.firstOrNull { l -> labels.indices.all { keys[it] == keyFor(l, labels[it]) } }
    }

    // ---------------- RetroArch autoconfig profile ----------------

    private val FACE = listOf("a", "b", "x", "y")
    // The *_label lines name the RetroPad role (not the key), so they stay where they are.
    private val SUFFIXES = listOf("_btn", "_axis", "_mbtn")

    private fun cfgMap(text: String): Map<String, String> = text.lines().mapNotNull { line ->
        val i = line.indexOf('=')
        if (i <= 0 || line.trimStart().startsWith("#")) null else line.substring(0, i).trim() to line.substring(i + 1).trim().trim('"')
    }.toMap()

    /** The layout a profile is in: its marker, else the positional baseline of RetroArch's own profiles (Nintendo positions). */
    fun profileLayout(profile: Map<String, String>): ButtonLayout = ButtonLayout.byId(profile[PROFILE_MARKER]) ?: ButtonLayout.NINTENDO

    /**
     * A RetroArch profile in [layout]. RetroPad is laid out like a SNES pad (B bottom, A right, Y left, X top); in the Xbox layout
     * the printed A is at the bottom, so A and B swap places, and X and Y. Only the face buttons change; hotkeys, which are read
     * from the profile afterwards, follow the printed labels too.
     */
    fun retroProfile(profile: Map<String, String>, layout: ButtonLayout): Map<String, String> {
        if (profileLayout(profile) == layout) return profile
        val out = LinkedHashMap(profile)
        for ((p, q) in listOf("a" to "b", "x" to "y")) for (s in SUFFIXES) {
            val vp = profile["input_$p$s"]; val vq = profile["input_$q$s"]
            if (vq != null) out["input_$p$s"] = vq else out.remove("input_$p$s")
            if (vp != null) out["input_$q$s"] = vp else out.remove("input_$q$s")
        }
        out[PROFILE_MARKER] = layout.id
        return out
    }

    /** A profile's text in [layout]: only the face-button lines (and the marker) change, everything else stays. */
    fun retroProfileText(text: String, layout: ButtonLayout): String {
        val before = cfgMap(text)
        val after = retroProfile(before, layout)
        if (after == before) return text
        val changed = after.filter { (k, v) -> before[k] != v }
        val removed = before.keys.filter { it !in after }
        val seen = HashSet<String>()
        val lines = text.lines().toMutableList()
        val re = Regex("""^(\s*)([A-Za-z0-9_]+)(\s*=\s*)("?)(.*?)("?)\s*$""")
        for (i in lines.indices) {
            val m = re.find(lines[i]) ?: continue
            val key = m.groupValues[2]
            if (lines[i].trimStart().startsWith("#")) continue
            if (key in changed) { lines[i] = m.groupValues[1] + key + m.groupValues[3] + "\"" + changed.getValue(key) + "\""; seen += key }
            else if (key in removed) lines[i] = ""
        }
        val trimmed = lines
        while (trimmed.isNotEmpty() && trimmed.last().isBlank()) trimmed.removeAt(trimmed.size - 1)
        for ((k, v) in changed) if (k !in seen) trimmed += "$k = \"$v\""
        return trimmed.joinToString("\n", postfix = "\n")
    }

    /** RetroArch's menu: the printed A confirms in both layouts (RetroPad A follows the printed A), so it is never swapped. */
    const val MENU_SWAP_KEY = "menu_swap_ok_cancel_buttons"
    const val MENU_SWAP_VALUE = "false"

    // ---------------- Dolphin (GameCube pad 1, Wii Remote 1) ----------------

    private val DOLPHIN_LABEL = mapOf("Buttons/A" to 'A', "Buttons/B" to 'B', "Buttons/X" to 'X', "Buttons/Y" to 'Y',
        "Buttons/1" to 'X', "Buttons/2" to 'Y', "Shake/X" to 'B', "Shake/Y" to 'B', "Shake/Z" to 'B')
    private val DOLPHIN_LINE = Regex("""^(Buttons/[ABXY12]|Shake/[XYZ])(\s*=\s*)`Button [ABXY]`\s*$""")

    /**
     * Dolphin's template with its face buttons (A, B, X, Y, the Wii Remote's 1 and 2, the shake) on the keys of the printed
     * labels. Rows that are not a plain face button (Wii B = R2, Z = R1, triggers) are left alone.
     */
    fun dolphinIni(text: String, layout: ButtonLayout): String = text.lines().joinToString("\n") { line ->
        val m = DOLPHIN_LINE.find(line)
        if (m == null) line else m.groupValues[1] + m.groupValues[2] + "`" + dolphinName(keyFor(layout, DOLPHIN_LABEL.getValue(m.groupValues[1]))) + "`"
    }

    /**
     * Which layout RGF Setup's own Dolphin mapping in this [section] text is in: null when a face button is missing or has any
     * other binding (the user's own mapping, kept as it is).
     */
    fun dolphinSectionLayout(section: String): ButtonLayout? {
        val rows = cfgMap(section)
        fun key(k: String): Int? = Regex("^`Button ([ABXY])`$").find(rows[k].orEmpty())?.let { when (it.groupValues[1]) { "A" -> KEY_A; "B" -> KEY_B; "X" -> KEY_X; else -> KEY_Y } }
        val gc = listOf("Buttons/A", "Buttons/B", "Buttons/X", "Buttons/Y")
        if (gc.all { it in rows }) return layoutOfKeys(gc.map(::key), "ABXY")
        val wii = listOf("Buttons/A", "Buttons/1", "Buttons/2")
        if (wii.all { it in rows }) return layoutOfKeys(wii.map(::key), "AXY")
        return null
    }

    /** Dolphin for Handheld's Dolphin.ini [Android] values (A, B, X, Y: "Device '..'-Button 96"): the layout they are in, else null. */
    fun dolphinHandheldLayout(inputs: List<String?>): ButtonLayout? =
        layoutOfKeys(inputs.map { v -> v?.let { Regex("-Button (\\d+)$").find(it.trim())?.groupValues?.get(1)?.toIntOrNull() } }, "ABXY")

    // ---------------- Cemu (controller0.xml) ----------------

    private val CEMU_ENTRY = Regex("""(<mapping>)([1-4])(</mapping>\s*<button>)(\d+)(</button>)""")

    /** Cemu's Wii U A (mapping 1), B (2), X (3), Y (4) on the keys of the printed labels. */
    fun cemuXml(xml: String, layout: ButtonLayout): String = CEMU_ENTRY.replace(xml) { m ->
        m.groupValues[1] + m.groupValues[2] + m.groupValues[3] + keyFor(layout, "ABXY"[m.groupValues[2].toInt() - 1]) + m.groupValues[5]
    }

    /** The layout RGF Setup's Cemu profile is in (all four face keys one layout's), else null. */
    fun cemuLayout(xml: String): ButtonLayout? {
        val keys = CEMU_ENTRY.findAll(xml).associate { it.groupValues[2].toInt() to it.groupValues[4].toInt() }
        return layoutOfKeys((1..4).map { keys[it] }, "ABXY")
    }

    // ---------------- What each emulator can follow (BUTTON_LAYOUT.md, the To do list) ----------------

    /** Emulators RGF Setup maps itself, by package: they follow the choice. */
    val FOLLOWS = setOf("com.retroarch.aarch64", "com.retroarch", "org.dolphinemu.dolphinemu", "org.dolphinemu.handheld", PackExtras.DOLPHIN_CS, PackExtras.DOLPHIN_MMJR2, "info.cemu.cemu", DualScreenApps.WATERMELONU,
        "org.azahar_emu.azahar", "io.github.rfandango.azahar", "io.github.lime3ds.android", "io.github.azaharplus.android")

    /** Emulators with Nintendo-style A/B whose buttons are mapped by the app itself (RGF Setup writes nothing for them). */
    val OWN_MAPPING = mapOf(
        "dev.eden.eden_emulator" to "Eden", "dev.igawa6.edenduo" to "Eden Duo", "dev.lemon.lemon_emulator" to "Lemon", PackExtras.EDEN_NIGHTLY to "Eden Nightly", PackExtras.SEEDLESS to "SeedlessDS",
        "org.citra.emu" to "Citra",
        "me.magnum.melonds" to "MelonDS",
        "me.magnum.melondualds" to "WatermelonDS",
        "com.flycast.emulator" to "Flycast",
        "org.mupen64plusae.v3.fzurita.pro" to "Mupen64Plus FZ Pro"
    )

    fun todoFor(name: String, layout: ButtonLayout): String =
        "$name: its buttons are mapped by the app itself, so RGF Setup can't follow your button layout choice (${layout.label}). " +
            "If A and B feel swapped, change them in the app's own controller settings"

    /** The To do lines for the installed apps in this run that map their own buttons: (package, text). */
    fun todos(inRun: Collection<String>, layout: ButtonLayout): List<Pair<String, String>> =
        OWN_MAPPING.filterKeys { it in inRun }.map { (pkg, name) -> pkg to todoFor(name, layout) }
}
