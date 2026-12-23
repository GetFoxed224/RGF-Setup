package com.example.sdcardautoloadforandroidsetup.data

import java.io.File

/**
 * 76q (owner, 5 Dec: "RGF needs to be able to find the games, no matter where people have them; we are not moving games"):
 * RG Home (com.anbernic.home, Anbernic's own launcher, 1.0.70 on the RG 55G1). It only looks in folders at a storage root
 * (/gba, /snes ...), and its settings are private (no file, intent or root API: logs/rghome/CRAWL_NOTES.md). Each system
 * has a "Games path" box (Y in Games mode) with 3 folder slots. Taps are ignored, so everything here is keys, and the screen
 * is read after every key: the focus and the folder path are checked before each A, so a wrong place stops the setup.
 *
 * Mapped on the RG 55G1 (5 Dec, MEASURED n=1): Games mode (R1), wheel Down = next system, Y = box "Add Game <SYSTEM>"
 * (platformName), slot Select (btnAdd) -> storage list (storageName rows: filesystem root, internal, each card) -> own folder
 * browser (currentPathText, folderName rows, ".." first, Down/A) -> Select (btnConfirm) -> slot shows the path ->
 * Confirm (btnFooterA) scans: box "Search" (scanResultText "Done / Imported N games") closed with B. The folder and its games
 * were still there after a force-stop.
 */
object RgHome {
    const val PACKAGE = "com.anbernic.home"
    private const val P = PACKAGE

    /** RG Home's system names (its platform jsons) -> RGF system keys; one games-folder slot each (it has 3 a system). */
    val PLATFORMS: Map<String, List<String>> = linkedMapOf(
        "3DS" to listOf("n3ds"), "ATOM" to listOf("atomiswave"), "CPS1" to listOf("cps1"), "CPS2" to listOf("cps2"),
        "CPS3" to listOf("cps3"), "DC" to listOf("dreamcast"), "GB" to listOf("gb"), "GBA" to listOf("gba"), "GBC" to listOf("gbc"),
        "MAME" to listOf("mame"), "MD" to listOf("genesis"), "MSX" to listOf("msx"), "N64" to listOf("n64"), "NAOMI" to listOf("naomi"),
        "NDS" to listOf("nds"), "NEO" to listOf("neogeo"), "NES" to listOf("nes"), "NGP" to listOf("ngp", "ngpc"),
        "PCE" to listOf("pcengine"), "PS2" to listOf("ps2"), "PSP" to listOf("psp"), "PSX" to listOf("psx"),
        "SMS" to listOf("mastersystem"), "SNES" to listOf("snes"), "SS" to listOf("saturn"), "WII" to listOf("wii", "gc"),
        "WIIU" to listOf("wiiu"), "WSC" to listOf("wonderswancolor", "wonderswan")
    )

    /** RG Home system -> the folders with games for it, wherever they are (card or internal: [RomFolders.find]). */
    fun plan(cardRoot: String): Map<String, List<File>> = PLATFORMS.mapNotNull { (name, systems) ->
        val dirs = systems.mapNotNull { s -> RomFolders.find(cardRoot, s)?.takeIf { RomFolders.gameCount(it) > 0 } }
            .distinctBy { it.absolutePath.lowercase() }.take(3)
        if (dirs.isEmpty()) null else name to dirs
    }.toMap()

    /** Same folder (RG Home shows /storage/XXXX-XXXX/...; case is ignored as the card is FAT/exFAT). */
    fun samePath(a: String, b: String) = norm(a) == norm(b)
    private fun norm(p: String) = p.trim().trimEnd('/').replace("/sdcard/", "/storage/emulated/0/").lowercase()

    private fun note(s: String, err: Boolean = false) = TapScripts.onNote?.invoke("  RG Home: $s", err)
    private fun key(code: Int, ms: Long = 450) { MainScreen.input("keyevent $code"); Thread.sleep(ms) }
    private fun items(): List<TapHelper.Item> { TapHelper.freshen(); return TapHelper.screen(P) }
    private fun byId(list: List<TapHelper.Item>, id: String) = list.filter { it.viewId.endsWith(":id/$id") }
    private fun text(id: String) = byId(items(), id).firstOrNull()?.text?.trim()
    private fun focusId() = TapHelper.focusedNode(P)?.second.orEmpty()
    private fun waitText(id: String, ms: Long = 5_000, ok: (String) -> Boolean = { true }): String? {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) { text(id)?.takeIf(ok)?.let { return it }; Thread.sleep(300) }
        return null
    }
    /** Moves the focus with [code] until [done]; false after [max] presses or when it stops moving. */
    /** To the button [id], wherever it is on this screen (76y50, [Reach]): each key is checked, a way that doesn't move the focus is not tried again from there. */
    private fun reach(id: String, max: Int): Boolean {
        fun there() = focusId().endsWith(":id/$id")
        fun box(r: android.graphics.Rect) = Reach.Box(r.left, r.top, r.right, r.bottom)
        fun where() = TapHelper.focusedNode(P)?.let { (b, i) -> "$b $i " + TapHelper.focusedText("Name", P) }
        val tried = mutableSetOf<Int>()
        repeat(max) {
            if (RunControl.stopRequested) return false
            if (there()) return true
            val target = byId(items(), id).firstOrNull()?.bounds
            val focus = TapHelper.focusedNode(P)?.first
            // Not on the screen yet (a long list still to scroll): Down, as before.
            val code = if (target == null || focus == null) 20.takeIf { it !in tried } else Reach.next(box(focus), box(target), tried)
            if (code == null) { android.util.Log.w("GoldenCardTap", "RG Home: no way from ${where()} to $id at $target"); return false }
            val before = where()
            key(code, 150)
            var now = where(); val end = System.currentTimeMillis() + 1_500
            while (now == before && System.currentTimeMillis() < end) { Thread.sleep(150); now = where() }
            if (now == before) tried += code else tried.clear()
        }
        return there()
    }

    private fun moveUntil(code: Int, max: Int, done: () -> Boolean): Boolean {
        // A scrolling list keeps the focused row in one place, so its name is part of "where the focus is".
        fun where() = TapHelper.focusedNode(P)?.let { (b, id) -> "$b $id " + TapHelper.focusedText("Name", P) }
        var still = 0
        repeat(max) {
            if (RunControl.stopRequested) return false
            if (done()) return true
            val before = where()
            key(code, 150)
            // 76q run 2: a read right after the key can still show the old row, so a row was skipped ("atomiswave"):
            // wait until the focus has really moved before looking again.
            var now = where(); val end = System.currentTimeMillis() + 1_500
            while (now == before && System.currentTimeMillis() < end) { Thread.sleep(150); now = where() }
            if (now == before) { if (++still >= 2) return done() } else still = 0
        }
        return done()
    }

    /** The whole setup, run with RG Home in front. Null = done; otherwise what went wrong. */
    fun setUp(cardRoot: String): String? {
        val plan = plan(cardRoot)
        if (plan.isEmpty()) return null
        firstLaunch()?.let { return it }
        key(103, 1_500) // R1: Games mode
        // 76q run 1: this check failed although "Games ... Full Scan" was on screen: wait, and say what was seen.
        val end = System.currentTimeMillis() + 6_000
        while (System.currentTimeMillis() < end && items().none { it.viewId.endsWith(":id/gameModeText") || it.text.trim() == "Full Scan" }) Thread.sleep(400)
        if (items().none { it.viewId.endsWith(":id/gameModeText") || it.text.trim() == "Full Scan" }) {
            TapHelper.freshen()
            val all = TapHelper.screen(null)
            return "its Games screen didn't open (R1); seen: " + all.take(12).joinToString(", ") { "${it.pkg.substringAfterLast('.')}/${it.viewId.substringAfterLast('/')}=${it.text.take(12)}" }
        }
        key(20, 600) // the focus onto the system wheel
        val done = mutableListOf<String>(); val problems = mutableListOf<String>()
        var first: String? = null; var noBox = 0
        for (step in 0 until 80) {
            if (RunControl.stopRequested) return "stopped"
            key(100, 1_200) // Y: this system's Games path box (nothing on Recent / Favorites)
            val name = waitText("platformName", 1_500)
            if (name == null) {
                if (++noBox > 6) return "its Games path box (Y) didn't open on any system"
                key(20, 600); continue
            }
            noBox = 0
            if (name == first) { key(4, 800); break } // round the wheel once
            if (first == null) first = name
            val dirs = plan[name]
            if (dirs == null) { key(4, 800); key(20, 600); continue }
            when (val r = setPlatform(name, dirs)) {
                null -> done += name
                // A box in an unknown state: back out and stop (no more keys into the unknown).
                else -> { repeat(3) { key(4, 900) }; return "$name: $r" + if (done.isEmpty()) "" else " (done before it: ${done.joinToString(" ")})" }
            }
            if (text("dialogTitle") != null) key(4, 900) // any box still open
            if (text("dialogTitle") != null) key(4, 900)
            key(20, 600)
        }
        val missed = plan.keys.filter { it !in done && problems.none { p -> p.startsWith("$it:") } }
        note("folders set for ${done.size} of ${plan.size} systems (${done.joinToString(" ")})")
        return when {
            problems.isNotEmpty() -> problems.joinToString("; ")
            missed.isNotEmpty() -> "these systems were not found on its system wheel: ${missed.joinToString(" ")}"
            else -> null
        }
    }

    /** First start: "First Launch Setup" box. Its Confirm opens RetroArch (crawl, 5 Dec), so RetroArch is closed and RG Home opened again. UNTESTED on a fresh unit. */
    private fun firstLaunch(): String? {
        if (items().none { it.text.contains("First Launch", true) }) return null
        note("its first-start box: confirmed (it opens RetroArch, which is closed again)")
        key(96, 6_000)
        ShizukuShell.run("am force-stop com.retroarch.aarch64; am force-stop com.retroarch"); MainScreen.start("-n $P/.ui.main.MainActivity")
        Thread.sleep(5_000)
        return if (items().any { it.text.contains("First Launch", true) }) "its first-start box is still showing: open RG Home once, press Confirm, then run Set Up again" else null
    }

    /** In the "Add Game [name]" box: each of [dirs] into a free slot, then Confirm (it scans). */
    private fun setPlatform(name: String, dirs: List<File>): String? {
        var changed = false
        for (dir in dirs) {
            val path = dir.absolutePath
            val slots = byId(items(), "pathText").sortedBy { it.bounds.top }
            if (slots.any { samePath(it.text, path) }) { note("$name already has ${dir.path}"); continue }
            val free = slots.indexOfFirst { !it.text.trim().startsWith("/") }
            if (free < 0) { note("$name: its 3 games folders are all used, ${dir.path} not added", true); continue }
            val slot = slots[free].bounds
            // The slot's Select button: the focused btnAdd on the slot's row.
            fun onSlot(): Boolean = TapHelper.focusedNode(P)?.let { (b, id) -> id.endsWith(":id/btnAdd") && b.centerY() in slot.top..slot.bottom } ?: false
            if (!moveUntil(19, 8, ::onSlot) && !moveUntil(20, 8, ::onSlot)) return "couldn't reach games folder slot ${free + 1}"
            key(96, 1_200)
            pickFolder(dir)?.let { r -> return r }
            // 76y53 (RG DDS: WII, slot 2): the box is redrawn after the folder list closes; looked for up to 5 s, in any slot.
            var now = emptyList<String>(); val end = System.currentTimeMillis() + 5_000
            while (now.none { samePath(it, path) } && System.currentTimeMillis() < end) { now = byId(items(), "pathText").map { it.text }; Thread.sleep(300) }
            if (now.none { samePath(it, path) }) { android.util.Log.w("GoldenCardTap", "RG Home: wanted $path, slots show $now"); return "the folder didn't show in slot ${free + 1}" }
            changed = true
        }
        if (!changed) return null
        if (!reach("btnFooterA", 12)) return "couldn't reach Confirm"
        key(96, 1_000)
        val res = waitText("scanResultText", 90_000) { it.contains("Done", true) || it.contains("Imported", true) }
        note("$name: ${dirs.joinToString { it.path }}" + (res?.let { " (${it.replace('\n', ' ')})" } ?: ""))
        if (res != null) key(4, 900)
        return null
    }

    /** Slot Select pressed: storage list -> the folder's storage -> down its folders -> Select. */
    private fun pickFolder(dir: File): String? {
        val root = RomFolders.rootOf(dir)
        val rel = RomFolders.relPath(dir)
        if (waitText("storageName", 3_000) == null) return "its storage list didn't open"
        val rows = byId(items(), "storageName").size
        // Row 0 is the system root; internal storage is usually row 1, cards after it. Each is opened and its path checked.
        val order = (1 until rows).sortedBy { if (RomFolders.isInternal(root) == (it == 1)) 0 else 1 }
        var opened = false
        for (r in order) {
            // The list opens on row 0 (MEASURED); Up first in case it doesn't, then Down to row r, checked by its name.
            repeat(rows) { key(19, 250) }
            repeat(r) { key(20, 350) }
            val want = byId(items(), "storageName").sortedBy { it.bounds.top }.getOrNull(r)?.text?.trim()
            if (want == null || TapHelper.focusedText("storageName", P) != want) return "couldn't move to row ${r + 1} of its storage list"
            key(96, 1_500)
            val at = waitText("currentPathText", 3_000)
            if (at != null && samePath(at, root)) { opened = true; break }
            key(4, 1_000) // back to the slot box
            if (at != null) { key(96, 1_200); if (waitText("storageName", 3_000) == null) return "its storage list didn't open again" }
        }
        if (!opened) return "none of its storages is $root"
        var here = root
        for (seg in rel) {
            fun onSeg() = TapHelper.focusedText("folderName", P).equals(seg, true)
            moveUntil(20, 600) { onSeg() || focusId().endsWith(":id/btnConfirm") }
            if (!onSeg()) moveUntil(19, 600) { onSeg() } // missed on the way down: look again going up
            if (!onSeg()) return "folder \"$seg\" not found in $here"
            key(96, 1_200)
            here = "$here/$seg"
            if (waitText("currentPathText", 3_000) { samePath(it, here) } == null) return "it didn't open $here"
        }
        if (!reach("btnConfirm", 600)) return "couldn't reach its Select button"
        key(96, 1_500)
        return if (waitText("dialogTitle", 3_000) == null) "its Add Game box didn't come back" else null
    }
}
