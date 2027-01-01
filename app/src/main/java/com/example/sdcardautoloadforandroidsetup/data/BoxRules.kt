package com.example.sdcardautoloadforandroidsetup.data

/**
 * Slice 1 of the 1.1 plan (PLAN_1.1_INTELLIGENT_SETUP.md section 3; RG DDS 17 Dec: "This DuckStation update includes:" stopped two
 * scripts). What a box in an app's way is, and which button closes it: by what is read, never by app, position or button slot.
 * Asked only at the moment a step would fail anyway ([TapScripts] boxCheck). It never presses Back, never says Yes to an update
 * (owner's answer: No), and leaves anything it doesn't know alone. Pure: unit-tested on every saved screen (BoxCorpusTest).
 */
object BoxRules {
    enum class Mode { OFF, WATCH, ON }
    /** WATCH = say what it would press and press nothing. */
    @Volatile var mode: Mode = Mode.ON

    /** One node as read, in tree order; [parent] = its index in the same list, -1 = the window's top. */
    data class Raw(val text: String, val viewId: String, val cls: String, val clickable: Boolean, val editable: Boolean,
                   val checkable: Boolean, val enabled: Boolean, val l: Int, val t: Int, val r: Int, val b: Int, val parent: Int)

    data class El(val text: String, val viewId: String, val cls: String, val pressable: Boolean, val editable: Boolean,
                  val checkable: Boolean, val enabled: Boolean, val l: Int, val t: Int, val r: Int, val b: Int)

    const val APP = 1
    const val SYSTEM = 3
    /** [type]: 1 app, 2 keyboard, 3 system, 4 overlay (Android's own numbers). */
    data class Win(val pkg: String, val type: Int, val layer: Int, val l: Int, val t: Int, val r: Int, val b: Int, val els: List<El>)

    enum class Kind(val words: String) { NOT_A_BOX(""), UNKNOWN(""), NOTICE("what's new"), UPDATE("update offer (said No)"), RATE("rate-us"), DONATE("donation"), DRIVER("GPU driver") }

    data class Verdict(val kind: Kind, val press: El?, val reason: String, val title: String = "", val body: String = "",
                       val buttons: List<String> = emptyList(), val print: String = "")

    /** A controller picture drawn inside a button ("Button B" beside "Later" in Console Launcher) is not its label. */
    private val GLYPH = Regex("^(?:(?:controller |gamepad )?button )?(?:[ABXY]|L[123]?|R[123]?|start|select)$", RegexOption.IGNORE_CASE)

    /**
     * The elements of one window. A press area with no words of its own takes the one label inside it (a drawn button: Compose,
     * cards); with none or several it stays an unlabelled press area, so a row or a page is never read as a button.
     */
    fun elements(raw: List<Raw>): List<El> {
        fun area(i: Int): Int { var p = raw[i].parent; while (p >= 0 && !raw[p].clickable) p = raw[p].parent; return p }
        val inside = HashMap<Int, MutableList<Int>>()
        raw.indices.forEach { i -> if (raw[i].text.isNotBlank()) area(i).let { if (it >= 0) inside.getOrPut(it) { mutableListOf() } += i } }
        val labelOf = HashMap<Int, Int>() // label -> its press area
        val named = HashSet<Int>()
        for ((a, labels) in inside) {
            if (raw[a].text.isNotBlank()) continue
            val words = labels.filter { !GLYPH.matches(raw[it].text.trim()) || raw[it].clickable }
            if (words.size == 1 && !raw[words[0]].clickable) { labelOf[words[0]] = a; named += a }
        }
        return raw.mapIndexedNotNull { i, n ->
            if (i in named || n.r <= n.l || n.b <= n.t) return@mapIndexedNotNull null
            val a = labelOf[i]?.let { raw[it] }
            if (n.text.isBlank() && !n.clickable && !n.editable && !n.checkable && !isBar(n.cls)) return@mapIndexedNotNull null
            if (a == null && !n.clickable && GLYPH.matches(n.text.trim())) return@mapIndexedNotNull null
            val at = a ?: n
            El(n.text.trim(), n.viewId, n.cls, n.clickable || a != null, n.editable, n.checkable || a?.checkable == true, n.enabled && at.enabled, at.l, at.t, at.r, at.b)
        }
    }

    private fun isBar(cls: String) = cls.endsWith("ProgressBar") || cls.endsWith("SeekBar")
    private fun re(s: String) = Regex(s, RegexOption.IGNORE_CASE)

    private val CLOSE = listOf("close", "ok", "okay", "got it", "dismiss", "done", "continue", "understood", "i understand", "thanks")
    /** On a box with no "what's new" words only these count: a page of a wizard can hold nothing but "Continue". */
    private val PLAIN_CLOSE = CLOSE - setOf("continue", "done")
    /** Buttons that only show more to read; never pressed, but a box may have one beside its Close (Eden Duo: "Encryption keys are missing"). */
    private val INFO_LINK = re("learn more|more info(rmation)?|read more|details|view (the )?change ?log|help|faq")
    /** In the order they are preferred. */
    private val NEG = listOf("later", "not now", "remind me later", "maybe later", "no thanks", "no", "cancel", "close", "dismiss", "skip", "skip this version", "ignore")

    private val UPDATE = re("\\bupdate available\\b|\\bnew(er)? (version|build|release)\\b|\\bupdate\\b.{0,60}\\b(is ready|available|found)\\b|is ready to install|latest version:")
    private val RATE = re("\\brate (us|this|the app)\\b|(leave|write) a review|\\benjoying\\b|\\b5 stars?\\b")
    private val DONATE = re("donat|patreon|ko-?fi|buy me a coffee|\\bsponsor|support (the|this|our) (dev|developer|project|app|work)")
    private val NOTICE = re("what.?s new|change ?log|release notes|\\bupdate includes\\b|new in (this )?version|tip of the day|did you know|welcome back|thanks for (updating|installing)")
    // 76y81 (Fable review 2): "NEW: x" / "new feature" count only in a window smaller than the screen or in its title,
    // so a full-screen page that mentions a new feature is never closed.
    private val NEW_FEATURE = re("\\bnew: \\w|\\bnew feature")  // 76y78: PokeDaisy 1.7.1 "NEW: EXPAND" [Not now] [Turn on]
    private val BUSY = re("\\b\\d{1,3} ?%|\\b(downloading|installing|extracting|importing|copying|verifying|compiling|scanning|loading|preparing|please wait)\\b")
    /** 76y57 (Lemon: "... games can stay stuck while loading or close a few seconds in ..."): a long sentence that only mentions such a word is no progress line. */
    private fun busy(t: String): Boolean = BUSY.find(t)?.let { m -> t.length <= 70 || m.range.first == 0 || m.value.contains("%") || m.value.equals("please wait", true) } == true
    private const val DANGER_WORDS = "delet|eras|wipe|\\bformat|\\breset|uninstall|\\bremov|\\bbuy\\b(?! me a coffee)|purchas|\\bpay|subscri|[$€£¥]\\s?\\d|password|sign.?in|log.?in|register|" +
        "permission|\\ballow\\b|\\bgrant|\\bpair|factory|overwrit|save data|memory card|migrat|\\bterms\\b|privacy policy|\\bagree|\\baccept|default (home|launcher)|\\brestart|\\brestore|can(no|.)t be undone|\\bclear(?!ed|ly|er)|discard|\\bsign(ed)?[ -]?out\\b|\\blog(ged)?[ -]?out\\b"
    private val DANGER = re(DANGER_WORDS)
    /** Said about now, not about what a new version changed: these count even inside a change list. */
    private val DANGER_NOW = re("\\b(will|is going to|are going to|about to|must|needs? to|have to|want to|do you|please)\\b[^.\\n]{0,80}(?:$DANGER_WORDS)|cannot be undone|can.t be undone|\\bbuy\\b(?! me a coffee)|purchas|subscri|[$€£¥]\\s?\\d|\\bi agree|\\bterms (of|and)\\b|privacy policy")
    private val NEVER_BUTTON = re("$DANGER_WORDS|update|upgrade|install|download|\\byes\\b|enable|\\bsend|share|upload|\\bopen|\\bget (?!it)|\\bstart|\\bnext\\b|\\bsave|apply|confirm")

    /** The buttons an update offer may hold beside its "No". */
    private val UPDATE_BUTTON = re("(yes,? ?)?(update|install|download|download (and|&) install|upgrade|get it|get update|yes)( now| update)?")
    /** 30 Dec (RG 47G1): "Azahar RF 097eb754f is available" [Later] [Download and install]: a title naming a version, with a download button. */
    private val VERSION_OUT = re("\\b(?=[0-9a-f.v-]*\\d)[0-9a-f.v-]{3,} is (now )?available\\s*[.!]?\\s*$")

    /**
     * 76y64 (Joey64 0.2.17, RG DDS 17 Dec): its box "Update available" [Update] [Later] was left alone, because the change list in it
     * spoke of "removing" and "restoring". A box whose TITLE offers an update and that has a plain "No" can always be told No:
     * nothing its text says can make that press harmful. Words are only weighed when it isn't that clear.
     */
    private fun updateOffer(title: String, b: List<El>): El? {
        val first = title.lineSequence().first()
        if (!UPDATE.containsMatchIn(first) && !(VERSION_OUT.containsMatchIn(first) && b.any { label(it) !in NEG && UPDATE_BUTTON.matches(label(it)) })) return null
        if (!b.all { label(it) in NEG || UPDATE_BUTTON.matches(label(it)) || INFO_LINK.matches(label(it)) }) return null
        return b.filter { it.enabled && label(it) in NEG }.minByOrNull { NEG.indexOf(label(it)) }
    }

    /** 28 Dec (ARMSX2 3.1, Flip 2): "ARMSX2's GPU driver ... You can skip this" [Not now] [Download and install] lay over its library. */
    private val DRIVER = re("\\b(gpu|graphics) driver\\b")
    private val DRIVER_BUTTON = re("(download|install|download (and|&) install|update)( now| driver)?")
    /** The offer's No: only when its title is about the GPU driver and every button is a plain No or a download. */
    private fun driverOffer(title: String, b: List<El>): El? {
        if (!DRIVER.containsMatchIn(title.lineSequence().first()) || b.none { DRIVER_BUTTON.matches(label(it)) }) return null
        if (!b.all { label(it) in NEG || DRIVER_BUTTON.matches(label(it)) || INFO_LINK.matches(label(it)) }) return null
        return b.filter { it.enabled && label(it) in NEG }.minByOrNull { NEG.indexOf(label(it)) }
    }

    private val COUNTER = re("\\b\\d{1,3} ?%|\\b\\d+ ?(/|of) ?\\d+\\b")
    /**
     * The moving numbers of a page that is working ("37%", "19/51"), or null. 76y64 (NetherSX2, RG DDS): its "Scanning ..." page lay over
     * the button a step wanted. Only short lines: a long text that names a number is no counter.
     */
    fun progressOf(w: Win?): String? = w?.els?.map { it.text }?.filter { it.length <= 70 && COUNTER.containsMatchIn(it) }?.takeIf { it.isNotEmpty() }?.joinToString("|")

    private fun label(e: El) = e.text.trim().trimEnd('.', '!', ':', ' ').lowercase()
    /** The label is one that must never be pressed ("Skip this version" is a No, not an update). */
    fun never(label: String): Boolean = NEVER_BUTTON.containsMatchIn(label)

    private fun printOf(w: Win) = w.pkg + "|" + w.els.joinToString("|") { (it.text + "#" + it.viewId).replace(Regex("\\d"), "0") }

    /** The window a box would be in: the app's own, on top. */
    fun top(wins: List<Win>): Win? = wins.filter { it.type == APP }.maxByOrNull { it.layer }

    /** What [app]'s top window is, and the one button that closes it (null = press nothing). */
    fun classify(wins: List<Win>, app: String, screenW: Int, screenH: Int): Verdict {
        fun no(why: String) = Verdict(Kind.NOT_A_BOX, null, why)
        val w = top(wins) ?: return no("nothing readable")
        val over = wins.filter { it.type == SYSTEM && it.layer > w.layer }
        if (over.any { (it.r - it.l).toLong() * (it.b - it.t) * 2 > screenW.toLong() * screenH }) return no("a system window is on top")
        if (w.pkg != app) return no("another app is in front")
        val e = w.els.filter { val x = (it.l + it.r) / 2; val y = (it.t + it.b) / 2; it.r > it.l && it.b > it.t && x in w.l..w.r && y in w.t..w.b }
        if (e.any { it.editable }) return no("has a text box")
        if (e.count { it.checkable } > 1) return no("a settings page")
        val all0 = e.filter { it.pressable && !it.checkable }
        val b = all0.filter { it.text.length in 1..28 }
        // The dimmed page behind a box and the box's own card can be press areas too (Compose, ARMSX2 3.1): a wordless area around every button is no button.
        val press = all0.filterNot { a -> a.text.isEmpty() && b.isNotEmpty() && b.all { it.l >= a.l && it.t >= a.t && it.r <= a.r && it.b <= a.b } }
        if (b.isEmpty() || b.size > 5 || press.count { it.text.isEmpty() } > 1 || press.size > 6) return no("not box-shaped")
        val words = e.filter { it.text.isNotEmpty() && it !in b }
        val title = words.firstOrNull()?.text.orEmpty()
        val driverNo = driverOffer(title, b)
        val sayNo = driverNo ?: updateOffer(title, b)
        if (sayNo == null && (e.any { isBar(it.cls) } || e.any { busy(it.text) })) return no("something is in progress")
        val body = words.joinToString("\n") { it.text }
        val names = b.map { it.text }
        fun v(k: Kind, p: El?, why: String) = Verdict(k, p, why, title.lineSequence().first().take(60), body, names, printOf(w))
        // Something drawn over the app covers that button: a touch there would land on it.
        fun covered(p: El): Boolean { val x = (p.l + p.r) / 2; val y = (p.t + p.b) / 2; return wins.any { it.layer > w.layer && x in it.l..it.r && y in it.t..it.b } }
        if (sayNo != null) return if (covered(sayNo)) v(Kind.UNKNOWN, null, "its button is covered") else v(if (driverNo != null) Kind.DRIVER else Kind.UPDATE, sayNo, "ok")
        val all = body + "\n" + names.joinToString("\n")
        // A change list ("Removed ...", "Fixed sign-in") whose every button only closes it: only words about NOW count in it.
        val changeList = NOTICE.containsMatchIn(title) && b.all { label(it) in CLOSE }
        (if (changeList) DANGER_NOW else DANGER).find(all)?.let { return v(Kind.UNKNOWN, null, "never-word: ${it.value.trim().takeLast(24)}") }
        val small = (w.r - w.l).toLong() * (w.b - w.t) * 100 < screenW.toLong() * screenH * 85
        val kind = when {
            changeList -> Kind.NOTICE
            UPDATE.containsMatchIn(all) -> Kind.UPDATE
            RATE.containsMatchIn(all) -> Kind.RATE
            DONATE.containsMatchIn(all) -> Kind.DONATE
            // No "what's new" words: only a window smaller than the screen. A welcome page with one "OK" fills it (Cocoon's
            // "Data folder" page, maps/rip.moth.cocoonshell/crawl-3.11-rg557/13-p6.xml) and is the script's own business.
            NOTICE.containsMatchIn(all) || (NEW_FEATURE.containsMatchIn(all) && (small || NEW_FEATURE.containsMatchIn(title))) || (small && b.count { label(it) in PLAIN_CLOSE } == 1 && b.all { label(it) in PLAIN_CLOSE || INFO_LINK.matches(label(it)) } && words.isNotEmpty()) -> Kind.NOTICE
            else -> return v(Kind.UNKNOWN, null, "no known kind")
        }
        // 76y74 (Fable review): a notice that also has a No/Later/Cancel is answered with that, never its OK ("What's new in 2.1 ... Install now?" [OK] [Cancel]).
        val safe = if (kind == Kind.NOTICE && b.none { label(it) in NEG && label(it) !in CLOSE }) (CLOSE + NEG).distinct() else NEG
        if (kind == Kind.NOTICE && b.size > 2 && b.any { label(it) !in safe }) return v(Kind.UNKNOWN, null, "too many choices")
        val pick = b.filter { it.enabled && label(it) in safe }.minByOrNull { safe.indexOf(label(it)) } ?: return v(Kind.UNKNOWN, null, "no safe button")
        if (never(pick.text)) return v(Kind.UNKNOWN, null, "never-button")
        if (covered(pick)) return v(Kind.UNKNOWN, null, "its button is covered")
        return v(kind, pick, "ok")
    }

    /** One of the script's next steps names something in this box: the script answers it itself. Returns that pattern. */
    fun scriptKnows(texts: List<String>, aheadRegexes: List<String>): String? = aheadRegexes.firstOrNull { p ->
        val r = try { re(p) } catch (_: Exception) { return@firstOrNull false }
        texts.any { r.containsMatchIn(it) }
    }
}
