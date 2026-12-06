package com.example.sdcardautoloadforandroidsetup.data

/**
 * Dolphin's GameCube Controller 1 mapping page compared with RGF's template (assets/controls/dolphin_gcpad*.ini), for a
 * handheld's own copy whose settings files are private (Anbernic's built-in Dolphin 2609b on the RG557, item 8).
 * Pure logic, no Android: unit tested in DolphinMappingTest.
 *
 * The page (maps/dumps/dolphin-rg557, 27 Nov) lists headers (Buttons, Control Stick, C Stick, Triggers, D-Pad, Triforce,
 * Microphone, Rumble, Options) and rows (name + the binding as Dolphin shows it, e.g. "`Button A`", "Start", "`Axis 1-`").
 */
object DolphinMapping {
    /** The page's headers -> the ini's group names. Only these groups are compared. */
    val SECTIONS = mapOf("Buttons" to "Buttons", "Control Stick" to "Main Stick", "C Stick" to "C-Stick", "Triggers" to "Triggers", "D-Pad" to "D-Pad")

    /** The rows compared, from the template's [section]: Device, Rumble and stick modifiers are left as the handheld has them. */
    fun template(ini: String, section: String = "GCPad1"): LinkedHashMap<String, String> {
        val out = LinkedHashMap<String, String>()
        val body = ini.substringAfter("[$section]", "").substringBefore("\n[")
        for (line in body.lines()) {
            val k = line.substringBefore('=', "").trim()
            val v = line.substringAfter('=', "").trim()
            if (k.isEmpty() || v.isEmpty() || k.substringBefore('/') !in SECTIONS.values) continue
            out[k] = v
        }
        return out
    }

    /** The inputs in one binding expression, without backticks, lower case ("`Button L2` | `Axis 23+`" -> button l2, axis 23+). */
    fun inputs(expr: String): Set<String> =
        expr.split('|').map { it.trim().trim('`').trim().lowercase() }.filter { it.isNotEmpty() }.toSet()

    /**
     * A row is already right when what it shows has at least one of the template's inputs (the RG557 shows "`Axis 16-`" where
     * the template has "`Up` | `Axis 16-`"). An analog trigger also accepts its digital button (the RG557's L2/R2 are buttons).
     */
    fun matches(key: String, shown: String, want: Map<String, String>): Boolean {
        val wanted = inputs(want[key].orEmpty()).toMutableSet()
        if (key.endsWith("-Analog")) wanted += inputs(want[key.removeSuffix("-Analog")].orEmpty())
        return inputs(shown).any { it in wanted }
    }

    /** The ini key of a row on the page ("Control Stick" + "Up" -> "Main Stick/Up"); rows above the first header get "/<name>". */
    fun key(header: String, row: String): String? {
        if (header.isEmpty()) return "/$row"
        val group = SECTIONS[header] ?: return null
        return "$group/" + if (row.equals("START", true)) "Start" else row
    }

    /** The template rows that the page doesn't show right (not read at all counts as different). */
    fun differences(shown: Map<String, String>, want: Map<String, String>): List<String> =
        want.keys.filter { k -> shown[k]?.let { !matches(k, it, want) } ?: true }

    /**
     * Rows on one screen, top to bottom: [items] = (view id, text, top). [carry] = the header the top of the screen is under.
     * Returns (key, binding, index into [items] of the row's name). A row with no binding under it gets "".
     */
    fun rows(items: List<Triple<String, String, Int>>, carry: String): List<Triple<String, String, Int>> {
        val order = items.indices.sortedBy { items[it].third }
        val out = mutableListOf<Triple<String, String, Int>>()
        var header = carry
        var pending = -1
        fun flush(desc: String) {
            if (pending < 0) return
            key(header, items[pending].second.trim())?.let { out += Triple(it, desc, pending) }
            pending = -1
        }
        for (i in order) {
            val (id, text, _) = items[i]
            when {
                id.endsWith("text_header_name") -> { flush(""); header = text.trim() }
                id.endsWith("text_setting_name") -> { flush(""); pending = i }
                id.endsWith("text_setting_description") -> flush(text.trim())
            }
        }
        // The last name on screen may have its binding cut off below: it is read on the next screen.
        return out
    }
}

/** When a long in-app job is left running in the background (Step.Park; owner, 27 Nov). Pure logic: ParkRulesTest. */
object ParkRules {
    /**
     * The job's "done" sign is up: an item matching [done] that can be pressed. A "Finish" drawn greyed out while the job
     * runs doesn't count (Cocoon's Platform database page: it never parked on the Duo, test 58).
     * [screen] = (text, enabled).
     */
    fun doneShown(screen: List<Pair<String, Boolean>>, done: String): Boolean {
        val re = Regex(done, RegexOption.IGNORE_CASE)
        return screen.any { (text, enabled) -> enabled && re.containsMatchIn(text) }
    }

    /** Park now: parking is on and the job isn't done after the short look. */
    fun parkNow(doneShown: Boolean, parkingOn: Boolean = true): Boolean = parkingOn && !doneShown

    /** ARMSX3's firmware compile: parked once it is counting ("19 of 76"), so the other apps are set up meanwhile. */
    fun parkCompile(pkg: String, compiling: Boolean, count: String, parkingOn: Boolean): Boolean =
        parkingOn && pkg == "com.armsx3" && compiling && count.isNotEmpty()

    /**
     * Test 74p (Thor 72x, 2 Dec: RGF jumped back 3 times during an ARMSX3-only run; the compile slowed to about a third while
     * ARMSX3 was off screen): at the end of the run, with one app left waiting, it stays in front until its job is done
     * instead of swapping with RGF Setup every 20 s. With two or more waiting, they still take turns.
     */
    fun stayInFront(finalWait: Boolean, waiting: Int): Boolean = finalWait && waiting == 1

    /** Looks further apart than this don't count towards "stopped moving" (another app was being set up meanwhile). */
    const val LOOK_GAP_MS = 90_000L
    /** Overall limit for one parked job (the old in-front limit for ARMSX3's compile). */
    const val PARK_CAP_MS = 3 * 60 * 60_000L

    /** One look at a parked job: keep waiting ([verdict] null), or "stalled" / "overdue". [moved] = new "last moved" time. */
    data class Look(val moved: Long, val verdict: String?)

    /**
     * Review of test 68, finding 5: the 4-minute "stopped moving" rule only counts time while the job is looked at every
     * 20 s or so. A look more than [LOOK_GAP_MS] after the last one (another app took long) starts the count again.
     */
    fun look(now: Long, text: String, lastText: String, moved: Long, lastLook: Long, parkedAt: Long, stallMs: Long): Look {
        var m = moved
        if (now - lastLook > LOOK_GAP_MS) m = now
        if (text != lastText) m = now
        return Look(m, when {
            now - parkedAt > PARK_CAP_MS -> "overdue"
            now - m > stallMs -> "stalled"
            else -> null
        })
    }
}
