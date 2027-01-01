package com.example.sdcardautoloadforandroidsetup.data

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * The "tap-script helper": an accessibility service the user switches on once. It lets Set Up
 * press buttons in other apps by their label (emulators' setup and auto-map screens, Android's
 * folder-access "Allow") without root.
 *
 * Safety:
 *  - it only acts while armed ([TapHelper.arm], set by Set Up while it runs);
 *  - presses are limited to the app a script names ([TapHelper.press] `pkg`);
 *  - the folder-access "Allow" is only pressed for an app a script named ([TapHelper.allowFolderGrantFor]).
 */
class TapHelperService : AccessibilityService() {

    private var testReceiver: android.content.BroadcastReceiver? = null

    override fun onServiceConnected() {
        // Developer builds only: test the way testers use it (no Accessibility) without changing the handheld's settings.
        if (com.example.sdcardautoloadforandroidsetup.BuildConfig.TEST_HOOKS && java.io.File(filesDir, "noservice").exists()) { Log.i(TAG, "Tap helper left out (test)"); return }
        TapHelper.service = this
        Log.i(TAG, "Tap helper connected")
        // Developer builds only: tap test commands from a PC over adb, without opening this app
        // (so nothing covers the emulator). Only the shell can send them (DUMP permission).
        val debuggable = (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (debuggable && com.example.sdcardautoloadforandroidsetup.BuildConfig.TEST_HOOKS && testReceiver == null) {
            testReceiver = object : android.content.BroadcastReceiver() {
                override fun onReceive(c: android.content.Context, i: android.content.Intent) {
                    val cmd = i.getStringExtra("cmd") ?: return
                    Thread { try { TapScripts.devCommand(cmd) } catch (e: Exception) { Log.w(TAG, "dev command failed: $e") } }.start()
                }
            }
            val f = android.content.IntentFilter("com.example.goldencard.TAP")
            androidx.core.content.ContextCompat.registerReceiver(this, testReceiver, f, android.Manifest.permission.DUMP, null,
                androidx.core.content.ContextCompat.RECEIVER_EXPORTED)
        }
    }

    override fun onDestroy() {
        testReceiver?.let { try { unregisterReceiver(it) } catch (_: Exception) {} }
        testReceiver = null
        if (TapHelper.service === this) { TapHelper.service = null; CoverScreen.hide() }
        super.onDestroy()
    }

    override fun onInterrupt() {}

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || TapHelper.service == null || !TapHelper.isArmed) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg.contains("documentsui")) TapHelper.autoAllowFolderAccess()
    }

    companion object { const val TAG = "GoldenCardTap" }
}

/** What Set Up and tap scripts use to read and press things on screen. */
object TapHelper {
    @Volatile var service: TapHelperService? = null

    /**
     * Presses a storage location in the folder picker's side menu (its roots list) whose name matches
     * [regex], never a folder of the same name in the file list behind it (a card can have a folder
     * called RetroArch as well as RetroArch's own storage entry).
     */
    fun pressRoot(regex: String, pkg: String): Boolean {
        remote?.let { return if (isArmed) it.bool("pressRoot", regex, pkg) else false }
        if (!isArmed) return false
        val re = Regex(regex, RegexOption.IGNORE_CASE)
        val lists = roots().flatMap { r ->
            listOf("com.android.documentsui:id/roots_list", "$pkg:id/roots_list").flatMap { id -> r.findAccessibilityNodeInfosByViewId(id) }
        }
        var hit: AccessibilityNodeInfo? = null
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null || hit != null) return
            if (n.isVisibleToUser && re.containsMatchIn(SystemWords.en(n.text?.toString(), n.packageName?.toString()))) { hit = n; return }
            for (i in 0 until n.childCount) walk(kid(n, i))
        }
        for (l in lists) {
            fresh(l) // 30 Dec (Flip, Android 11): the list as it was before its rows had loaded stayed in the cache: no rows, so no card
            walk(l)
            if (hit == null) repeat(4) {
                if (hit == null && l.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) {
                    Thread.sleep(400); fresh(l); walk(l)
                    // 30 Dec (Flip, Unisoc T618, Android 11): its rows can be listed later than they are drawn; looked at once more before scrolling on.
                    if (hit == null && refreshEveryRead) { Thread.sleep(600); fresh(l); walk(l) }
                }
            }
            if (hit != null) break
            // 30 Dec (Flip, aPS3e: screenshot shows the menu open at its very end, the card far above): a miss at the first look left the
            // menu scrolled down, and every later look started from there. It goes back to its top for the next look.
            for (i in 1..12) { if (!l.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)) break; Thread.sleep(150) }
        }
        var c = hit ?: return false
        while (!c.isClickable && c.parent != null) c = c.parent
        Log.i(TapHelperService.TAG, "Pressed root \"${hit?.text}\"")
        return c.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    /** True while Android says the on-screen keyboard is showing. */
    private fun keyboardShown(): Boolean = try { ShizukuShell.run("dumpsys input_method | grep -m1 -o 'mInputShown=true'").text.contains("true") } catch (_: Exception) { false }

    /**
     * Closes the on-screen keyboard if it is showing: its own down arrow (the Back button, drawn as an arrow
     * while a keyboard is open, left or right), else the Back key. Never pressed when no keyboard is up,
     * because Back would then leave the page.
     */
    fun closeKeyboard() {
        if (!isArmed || !keyboardShown()) return
        val ime = try { ShizukuShell.run("settings get secure default_input_method").text.trim().substringBefore('/') } catch (_: Exception) { "" }
        if (ime.isNotEmpty() && press("Back|Hide keyboard|Close keyboard|Dismiss keyboard", exact = true, pkg = ime, scroll = false)) Thread.sleep(500)
        if (keyboardShown()) { MainScreen.input("keyevent KEYCODE_BACK"); Thread.sleep(500) }
        Log.i(TapHelperService.TAG, "keyboard closed: ${!keyboardShown()}")
    }

    /** Keeps the on-screen keyboard hidden (true) or back to normal (false): it covers fields on small screens. */
    fun hideKeyboard(hide: Boolean) {
        if (service == null) { if (hide) closeKeyboard(); return }
        try {
            service?.softKeyboardController?.showMode =
                if (hide) android.accessibilityservice.AccessibilityService.SHOW_MODE_HIDDEN else android.accessibilityservice.AccessibilityService.SHOW_MODE_AUTO
        } catch (_: Exception) {}
    }

    /**
     * Scrolls forward the scrollable parts of the window that shows [text] (a dialog), not the
     * screen behind it. A clipped login box on a small screen (Konkr) hides its password box and
     * buttons below the edge. True if anything scrolled.
     */
    fun scrollWindowContaining(text: String): Boolean {
        remote?.let { return if (isArmed) it.bool("scrollWindowContaining", text) else false }
        val re = Regex(text, RegexOption.IGNORE_CASE)
        val win = roots().firstOrNull { r ->
            var hit = false
            fun walk(n: AccessibilityNodeInfo?) { if (n == null || hit) return; if (re.containsMatchIn(SystemWords.en(n.text?.toString(), n.packageName?.toString()))) { hit = true; return }; for (i in 0 until n.childCount) walk(kid(n, i)) }
            walk(r); hit
        } ?: return false
        val sc = mutableListOf<AccessibilityNodeInfo>()
        fun walkS(n: AccessibilityNodeInfo?) { if (n == null) return; if (n.isScrollable) sc += n; for (i in 0 until n.childCount) walkS(kid(n, i)) }
        walkS(win)
        var any = false
        for (n in sc) if (n.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) any = true
        Log.i(TapHelperService.TAG, "scroll window with \"$text\": ${sc.size} scrollable, moved=$any")
        return any
    }

    /**
     * For a field cut off below a small screen: moves input focus on from the field whose id ends
     * with [fromId] (its IME "next", then a Tab key as a fallback) and sets [text] on the newly
     * focused field, but only if its id ends with [toId]. Logs ids and sizes, never the text.
     */
    /**
     * 76y38 (owner 12 Dec, Joey64 0.2.15: "if you push down on the dpad it moves to the next box"): fills the typeable box that has the
     * input focus now, unless it already holds [notText] (the box just filled). False if no other box has the focus.
     */
    /**
     * 76y51 (Joey64 0.2.16 on the RG DDS, maps/rgdds/joey-form.xml): a login row that only becomes a text box once pressed. The
     * pressable row that holds the label [regex], else the nearest one under it; null when there is none (or no such label).
     */
    fun rowOf(regex: String, pkg: String?): Rect? {
        remote?.let { r ->
            if (!isArmed) return null
            val a = r.call("rowOf", regex, pkg) as? org.json.JSONArray ?: return null
            return Rect(a.getInt(0), a.getInt(1), a.getInt(2), a.getInt(3))
        }
        if (!isArmed) return null
        val re = Regex(regex, RegexOption.IGNORE_CASE)
        val rows = mutableListOf<Rect>(); var label: Rect? = null
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null) return
            if (pkg == null || n.packageName?.toString() == pkg) {
                val b = Rect(); n.getBoundsInScreen(b)
                val words = n.text?.toString() ?: n.contentDescription?.toString() ?: ""
                if (label == null && re.containsMatchIn(words.trim())) label = b
                if ((n.isClickable || n.isEditable) && n.isFocusable && b.width() > 0 && b.height() > 0) rows += b
            }
            for (i in 0 until n.childCount) walk(kid(n, i))
        }
        roots().forEach { walk(it) }
        val l = label ?: return null
        val i = Reach.rowFor(Reach.Box(l.left, l.top, l.right, l.bottom), rows.map { Reach.Box(it.left, it.top, it.right, it.bottom) }) ?: return null
        return rows[i]
    }

    fun setFocusedText(text: String, notText: String, pkg: String?): Boolean {
        remote?.let { return if (isArmed) it.bool("setFocusedText", text, notText, pkg) else false }
        if (!isArmed) return false
        // 76y45 (Konkr): its system's floating SD-card button holds a focus of its own; only the app's own window counts.
        val f = roots().filter { pkg == null || it.packageName?.toString() == pkg }.firstNotNullOfOrNull { it.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) }
        val r = Rect(); f?.getBoundsInScreen(r)
        Log.i(TapHelperService.TAG, "focused box: editable=${f?.isEditable} pkg=${f?.packageName} ${r.toShortString()} sameAsUser=${f?.text?.toString() == notText}")
        if (f == null || (pkg != null && f.packageName?.toString() != pkg)) return false
        // Thor 76y39: the focus lands on the box's frame (not typeable); the typeable box is inside it or overlaps it.
        val box: AccessibilityNodeInfo = if (f.isEditable) f else {
            val hits = mutableListOf<AccessibilityNodeInfo>()
            fun collect(n: AccessibilityNodeInfo?) { if (n == null) return
                if ((pkg == null || n.packageName?.toString() == pkg) && n.isEditable) { val b = Rect(); n.getBoundsInScreen(b); if (Rect.intersects(b, r)) hits += n }
                for (i in 0 until n.childCount) collect(kid(n, i)) }
            collect(f); if (hits.isEmpty()) roots().forEach { collect(it) }
            Log.i(TapHelperService.TAG, "typeable boxes in the focused row: ${hits.size}")
            hits.firstOrNull { it.text?.toString() != notText } ?: return false
        }
        if (box.text?.toString() == notText) return false
        box.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = android.os.Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text) }
        return box.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun setTextByFocus(fromId: String, toId: String, text: String, pkg: String?): Boolean {
        remote?.let { return if (isArmed) it.bool("setTextByFocus", fromId, toId, text, pkg) else false }
        if (!isArmed) return false
        fun find(id: String): AccessibilityNodeInfo? {
            var hit: AccessibilityNodeInfo? = null
            fun walk(n: AccessibilityNodeInfo?) { if (n == null || hit != null) return
                if ((pkg == null || n.packageName?.toString() == pkg) && n.viewIdResourceName.orEmpty().endsWith(id)) { hit = n; return }
                for (i in 0 until n.childCount) walk(kid(n, i)) }
            roots().forEach { walk(it) }; return hit
        }
        fun focused(): AccessibilityNodeInfo? = roots().firstNotNullOfOrNull { it.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) }
        // 76y37 (owner 12 Dec, Joey64 0.2.15, Compose): its boxes have no id. "box#N" = the Nth typeable box from the top; the target is
        // whichever other typeable box gets the focus. In landscape the full-screen keyboard leaves the next box out of the tree until
        // it is focused, so it can't be looked up first.
        val numbered = fromId.startsWith("box#") && toId.startsWith("box#")
        fun box(id: String): AccessibilityNodeInfo? {
            val nth = id.removePrefix("box#").toIntOrNull() ?: return null
            val boxes = mutableListOf<Pair<Int, AccessibilityNodeInfo>>()
            fun collect(n: AccessibilityNodeInfo?) { if (n == null) return
                if ((pkg == null || n.packageName?.toString() == pkg) && n.isEditable) { val r = Rect(); n.getBoundsInScreen(r); boxes += r.top to n }
                for (i in 0 until n.childCount) collect(kid(n, i)) }
            roots().forEach { collect(it) }
            return boxes.sortedBy { it.first }.getOrNull(nth - 1)?.second
        }
        val from = (if (numbered) box(fromId) else find(fromId)) ?: return false
        from.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        for (attempt in 0 until 2) {
            if (attempt == 0 && android.os.Build.VERSION.SDK_INT >= 30) from.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
            else try { MainScreen.input("keyevent KEYCODE_TAB") } catch (_: Exception) {}
            Thread.sleep(600)
            val f = focused()
            val r = Rect(); f?.getBoundsInScreen(r)
            Log.i(TapHelperService.TAG, "focus moved to ${f?.viewIdResourceName} (visible=${f?.isVisibleToUser}, ${r.toShortString()})")
            val target = f != null && f.isEditable && (if (numbered) f != from && (pkg == null || f.packageName?.toString() == pkg)
                else f.viewIdResourceName.orEmpty().endsWith(toId))
            if (target && f != null) {
                val args = android.os.Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text) }
                return f.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            }
        }
        return false
    }

    /** Clicks the element whose id ends with [idSuffix] even if it is off screen (ids only, no taps). */
    fun clickIdAnywhere(idSuffix: String, pkg: String?): Boolean {
        remote?.let { return if (isArmed) it.bool("clickIdAnywhere", idSuffix, pkg) else false }
        val ids = listOfNotNull(pkg?.let { "$it$idSuffix" })
        val node = roots().flatMap { r -> ids.flatMap { r.findAccessibilityNodeInfosByViewId(it) } }.firstOrNull() ?: return false
        Log.i(TapHelperService.TAG, "clicking $idSuffix (visible=${node.isVisibleToUser})")
        return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    /** True if the screen is on (and so the tap helper can see and press things). */
    fun screenOn(): Boolean = if (remote != null) ShellTap.screenOn() else try {
        (service?.getSystemService(android.content.Context.POWER_SERVICE) as? android.os.PowerManager)?.isInteractive ?: true
    } catch (_: Exception) { true }
    @Volatile var armedUntil: Long = 0L

    /** App label (as Android shows it in the folder-access dialog) allowed a folder grant; null = none. */
    @Volatile var allowFolderGrantFor: String? = null
    /** 72r: set while a picker walk opens folders; the Allow box is then not pressed by itself (the walk cancels a stray one). */
    @Volatile var holdAllow = false

    /** The helper process to ask when the accessibility service isn't on (null in that process itself). */
    private val remote: ShellTap.Client? get() = if (service == null) ShellTap.client else null

    val isOn: Boolean get() = service != null || ShellTap.inServer || ShellTap.client != null
    val isArmed: Boolean get() = isOn && System.currentTimeMillis() < armedUntil

    /** Lets the helper act for at least the next [ms] milliseconds (never shortens an existing arm). */
    fun arm(ms: Long = 10 * 60_000L) { armedUntil = maxOf(armedUntil, System.currentTimeMillis() + ms) }
    fun disarm() { armedUntil = 0L; allowFolderGrantFor = null }

    data class Item(
        val text: String, val viewId: String, val clickable: Boolean, val bounds: Rect, val pkg: String,
        val enabled: Boolean = true, val checked: Boolean? = null, val cls: String = ""
    )

    private fun roots(): List<AccessibilityNodeInfo> {
        ShellTap.automation?.let { return ShellTap.roots(it).mapNotNull(::fresh) }
        val s = service ?: return emptyList()
        // Golden Card's own cover screen is an accessibility overlay: never read or press it.
        return (try { s.windows.filter { it.type != android.view.accessibility.AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY && ShellTap.onMain(it) }.mapNotNull { it.root } } catch (_: Exception) { emptyList() })
            .ifEmpty { listOfNotNull(s.rootInActiveWindow?.takeIf { r -> r.window?.let { ShellTap.onMain(it) } != false }) }
            .mapNotNull(::fresh)
    }

    /**
     * Build 72c P4 (PROBLEM_LOG.md P4, Rotate Android 12): below Android 14 there is no clearCache, so the accessibility cache
     * kept returning ES-DE's old Welcome page after Begin setup had moved it on. Every node read is refreshed from the app
     * there (AccessibilityNodeInfo.refresh() bypasses the cache); a node that no longer exists is dropped. Android 14+ keeps
     * its clearCache route ([freshen]).
     */
    internal val refreshEveryRead: Boolean get() = android.os.Build.VERSION.SDK_INT < 34

    private fun fresh(n: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (n == null) return null
        if (!refreshEveryRead) return n
        return if (try { n.refresh() } catch (_: Exception) { true }) n else null
    }

    /** Child [i] of [n], read fresh (see [fresh]): every walk below goes through here. */
    private fun kid(n: AccessibilityNodeInfo, i: Int): AccessibilityNodeInfo? = fresh(try { n.getChild(i) } catch (_: Exception) { null })

    /**
     * Build 72: an unlabelled, not-clickable radio button (Azahar's GPU Driver Manager cards: :id/radio_button, its card is the
     * clickable part; maps/org.azahar_emu.azahar/crawl-2127.0.1-duo/gpu-route/08-after-zip-pick.xml) is read too, for its state.
     */
    private fun radio(n: AccessibilityNodeInfo): Boolean = n.isCheckable && n.viewIdResourceName.orEmpty().endsWith(":id/radio_button")

    /** Everything readable on screen now, optionally only from [pkg]. */
    fun screen(pkg: String? = null): List<Item> {
        remote?.let { return it.screen(pkg) }
        val out = mutableListOf<Item>()
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null) return
            val label = SystemWords.en((n.text ?: n.contentDescription)?.toString(), n.packageName?.toString())
            val p = n.packageName?.toString().orEmpty()
            // Only what is actually on screen: wizards keep their other pages in the tree off-screen.
            if ((label.isNotBlank() || n.isClickable || radio(n)) && (pkg == null || p == pkg) && n.isVisibleToUser) {
                val r = Rect(); n.getBoundsInScreen(r)
                out += Item(label, n.viewIdResourceName.orEmpty(), n.isClickable, r, p,
                    enabled = n.isEnabled, checked = if (n.isCheckable) n.isChecked else null,
                    cls = n.className?.toString()?.substringAfterLast('.').orEmpty())
            }
            for (i in 0 until n.childCount) walk(kid(n, i))
        }
        roots().forEach { walk(it) }
        return out
    }

    /**
     * 1.1 slice 1: the main screen window by window (which one is on top, how big it is), for [BoxRules]. Same windows as
     * [roots]; both ways of reading the screen come through here.
     */
    fun windows(): List<BoxRules.Win> {
        remote?.let { return it.windows() }
        val s = service
        val all = try { (ShellTap.automation?.windows ?: s?.windows).orEmpty() } catch (_: Exception) { emptyList() }
            .filter { it.type != android.view.accessibility.AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY && ShellTap.onMain(it) }
        fun read(root: AccessibilityNodeInfo, type: Int, layer: Int, box: Rect?): BoxRules.Win {
            val raw = mutableListOf<BoxRules.Raw>()
            fun walk(n: AccessibilityNodeInfo?, parent: Int) {
                if (n == null || raw.size > 1500) return
                var me = parent
                if (n.isVisibleToUser) {
                    val b = Rect(); n.getBoundsInScreen(b)
                    raw += BoxRules.Raw(SystemWords.en((n.text ?: n.contentDescription)?.toString(), n.packageName?.toString()), n.viewIdResourceName.orEmpty(),
                        n.className?.toString().orEmpty(), n.isClickable, n.isEditable, n.isCheckable, n.isEnabled, b.left, b.top, b.right, b.bottom, parent)
                    me = raw.lastIndex
                }
                for (i in 0 until n.childCount) walk(kid(n, i), me)
            }
            walk(root, -1)
            val r = box ?: Rect().also { root.getBoundsInScreen(it) }
            return BoxRules.Win(root.packageName?.toString().orEmpty(), type, layer, r.left, r.top, r.right, r.bottom, BoxRules.elements(raw))
        }
        val out = all.mapNotNull { w ->
            val root = fresh(try { w.root } catch (_: Exception) { null }) ?: return@mapNotNull null
            read(root, w.type, w.layer, Rect().also { w.getBoundsInScreen(it) })
        }
        // Older Androids can give no list: the window in front, on its own.
        return out.ifEmpty { roots().take(1).map { read(it, BoxRules.APP, 0, null) } }
    }

    /** True if text matching [regex] (case-insensitive) is on screen, optionally only in [pkg]. */
    fun sees(regex: String, pkg: String? = null): Boolean =
        Regex(regex, RegexOption.IGNORE_CASE).let { re -> screen(pkg).any { re.containsMatchIn(it.text) } }

    /**
     * Presses the element whose label matches [regex] (only inside [pkg] when given): the element
     * or its nearest clickable parent, else a tap at its centre. Scrolls and retries if needed.
     */
    fun press(regex: String, exact: Boolean = false, pkg: String? = null, scroll: Boolean = true): Boolean {
        remote?.let { return if (isArmed) it.bool("press", regex, exact, pkg, scroll) else false }
        if (!isArmed) { Log.w(TapHelperService.TAG, "Not armed: didn't press \"$regex\""); return false }
        if (pressVisible(regex, exact, pkg)) return true
        if (!scroll) return false
        repeat(8) {
            if (!scrollForward(pkg)) return false
            Thread.sleep(400)
            if (pressVisible(regex, exact, pkg)) return true
        }
        return false
    }

    /**
     * A list that moves sideways (tab pages, a strip of platforms, a pager): moving it changes the tab or page, so the row
     * finder and [scrollAllToStart] never move one. NetherSX2's settings pager holds a sideways RecyclerView of the tab pages
     * (RG557, 26 Nov): scrolling it back went to the General tab. A pager's child that holds lists of its own is the row of
     * pages; a plain list as a page is still vertical.
     */
    private fun sideways(n: AccessibilityNodeInfo): Boolean {
        val cls = n.className?.toString().orEmpty()
        if (pager(n) || cls.contains("Horizontal")) return true
        val ci = n.collectionInfo
        if (ci != null && ci.rowCount <= 1 && ci.columnCount > 1) return true
        // Direction actions (Compose and newer lists name them): left/right only is sideways.
        val ids = n.actionList.map { it.id }
        val side = ids.any { it == android.R.id.accessibilityActionScrollLeft || it == android.R.id.accessibilityActionScrollRight }
        val upDown = ids.any { it == android.R.id.accessibilityActionScrollUp || it == android.R.id.accessibilityActionScrollDown }
        if (side && !upDown) return true
        // A vertical list never has a child beside it, off to its left or right.
        val r = Rect(); n.getBoundsInScreen(r)
        val c = Rect()
        return (0 until minOf(n.childCount, 30)).any { i -> kid(n, i)?.let { ch -> ch.getBoundsInScreen(c); c.width() > 0 && (c.left >= r.right || c.right <= r.left) } == true }
    }

    /**
     * A page swiper: a ViewPager, or a pager's child that holds lists of its own (the row of tab pages). Moving one changes
     * the page or tab (Daijisho's Library -> Settings, NetherSX2's Achievements -> General), so nothing scrolls one.
     */
    private fun pager(n: AccessibilityNodeInfo): Boolean {
        fun scrollsBelow(x: AccessibilityNodeInfo): Boolean = (0 until x.childCount).any { i -> kid(x, i)?.let { c -> c.isScrollable || scrollsBelow(c) } == true }
        if (n.className?.toString().orEmpty().contains("ViewPager")) return true
        return n.parent?.className?.toString()?.contains("ViewPager") == true && scrollsBelow(n)
    }

    /** Every visible list of [pkg] that scrolls up and down (sideways lists left out); with [strips], sideways strips too (never pagers). */
    private fun verticalLists(pkg: String?, strips: Boolean = false): List<AccessibilityNodeInfo> {
        val out = mutableListOf<AccessibilityNodeInfo>()
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null) return
            if (n.isScrollable && n.isVisibleToUser && (pkg == null || n.packageName?.toString() == pkg) && if (strips) !pager(n) else !sideways(n)) out += n
            for (i in 0 until n.childCount) walk(kid(n, i))
        }
        roots().forEach { walk(it) }
        return out
    }

    /** The page's main list: the biggest visible list of [pkg] that scrolls up and down. */
    private fun mainList(pkg: String?): AccessibilityNodeInfo? {
        // 72q (RG557 72o DuckStation: "App Settings" just below an open drawer's edge, and the game list behind it was scrolled
        // 8 times): an open navigation drawer's list is the one to move.
        verticalLists(pkg).firstOrNull { Build72cRules.isDrawerList(it.viewIdResourceName.orEmpty()) }?.let { return it }
        var best: AccessibilityNodeInfo? = null
        var bestArea = 0L
        for (n in verticalLists(pkg)) {
            val r = Rect(); n.getBoundsInScreen(r)
            val a = r.width().toLong() * r.height()
            if (r.width() > 80 && r.height() > 120 && a > bestArea) { best = n; bestArea = a }
        }
        return best
    }

    /** [n] (read again now) still offers [actionId]: a list at its top no longer offers "scroll back", at its end no "scroll forward". */
    private fun canScroll(n: AccessibilityNodeInfo, actionId: Int): Boolean = try {
        n.refresh() && n.isVisibleToUser && n.actionList.any { it.id == actionId }
    } catch (_: Exception) { false }

    /**
     * Scrolls every list of [pkg] that scrolls up and down back to its very top (sideways lists left out), with the list's own
     * scroll action, until the list says it can't go back further; at most [times] pages each.
     */
    fun scrollAllToStart(pkg: String? = null, times: Int = 12, strips: Boolean = false) {
        remote?.let { it.call("scrollAllToStart", pkg, times, strips); return }
        val back = AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        for (n in verticalLists(pkg, strips)) {
            var k = 0
            // Only while it still offers "scroll back" (some lists answer true to the action at the top too).
            while (k < times && canScroll(n, back) && n.performAction(back)) { k++; Thread.sleep(150) }
            if (k > 0) Log.i(TapHelperService.TAG, "to the top: ${n.className?.toString()?.substringAfterLast('.')} back $k page(s)")
        }
    }

    /**
     * One page down in the page's main list with the list's own scroll action (no finger, so nothing flings on; rows cut by
     * the edge show on both pages). 1 = moved, 0 = the list says it is at its end, -1 = no list with a scroll action.
     */
    fun pageDown(pkg: String? = null): Int {
        remote?.let { return (it.call("pageDown", pkg) as? Number)?.toInt() ?: -1 }
        if (!isArmed) return -1
        val list = mainList(pkg) ?: return -1
        val fwd = AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        if (!canScroll(list, fwd)) return 0
        return if (list.performAction(fwd)) 1 else 0
    }

    /** Brings the row labelled [regex] fully into view when only part of it shows (the list moves the least it can). */
    fun showFully(regex: String, pkg: String? = null): Boolean {
        remote?.let { return it.bool("showFully", regex, pkg) }
        if (!isArmed) return false
        val re = Regex(regex, RegexOption.IGNORE_CASE)
        var found: AccessibilityNodeInfo? = null
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null || found != null) return
            val label = SystemWords.en((n.text ?: n.contentDescription)?.toString(), n.packageName?.toString())
            if ((pkg == null || n.packageName?.toString() == pkg) && n.isVisibleToUser && label.isNotBlank() && re.containsMatchIn(label)) { found = n; return }
            for (i in 0 until n.childCount) walk(kid(n, i))
        }
        roots().forEach { walk(it) }
        val node = found ?: return false
        val list = mainList(pkg) ?: return true
        val r = Rect(); node.getBoundsInScreen(r)
        val box = Rect(); list.getBoundsInScreen(box)
        if (r.top >= box.top && r.bottom <= box.bottom) return true
        var row: AccessibilityNodeInfo = node
        while (!row.isClickable) { val p = row.parent ?: break; if (p == list) break; row = p }
        Log.i(TapHelperService.TAG, "row finder: \"${node.text ?: node.contentDescription}\" was cut by the list's edge, brought into view")
        return row.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.id)
    }

    /**
     * Drops the accessibility node cache (Android 14+), so the next read is fresh: Compose lists that scroll without telling
     * (Xendroid's folder browser, RG557) kept reading as the old page.
     * Below Android 14 there is no clearCache: there every read is refreshed node by node instead ([refreshEveryRead], build 72c P4).
     */
    fun freshen() {
        remote?.let { it.call("freshen"); return }
        if (android.os.Build.VERSION.SDK_INT < 34) return
        try {
            ShellTap.automation?.let { u -> android.app.UiAutomation::class.java.getMethod("clearCache").invoke(u); return }
            service?.let { sv -> android.accessibilityservice.AccessibilityService::class.java.getMethod("clearCache").invoke(sv) }
        } catch (_: Exception) {}
    }

    /** What [pkg] shows now, as one string: the same string twice means nothing moved. */
    fun signature(pkg: String? = null): String = freshen().let { screen(pkg) }.joinToString("\n") { "${it.text}@${it.bounds.left},${it.bounds.top}" }

    /** Waits until [pkg]'s screen stops changing (two reads alike, 120 ms apart), at most [maxMs]; returns that screen's [signature]. */
    fun settle(pkg: String? = null, maxMs: Long = 1_200): String {
        val end = System.currentTimeMillis() + maxMs
        var last = signature(pkg)
        while (System.currentTimeMillis() < end) {
            Thread.sleep(120)
            val now = signature(pkg)
            if (now == last) return now
            last = now
        }
        return last
    }

    /** Scrolls the topmost scrollable list (in [pkg] when given) forward; false if nothing scrolled. */
    fun scrollForward(pkg: String? = null): Boolean {
        remote?.let { return it.bool("scrollForward", pkg) }
        val scrollables = mutableListOf<AccessibilityNodeInfo>()
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null) return
            // Never a page swiper: at the end of the list it would turn the page or tab instead.
            if (n.isScrollable && n.isVisibleToUser && (pkg == null || n.packageName?.toString() == pkg) && !pager(n)) scrollables += n
            for (i in 0 until n.childCount) walk(kid(n, i))
        }
        roots().forEach { walk(it) }
        // 72q (RG557 72o DuckStation): an open navigation drawer is scrolled first, never the list behind it.
        val (drawers, others) = scrollables.partition { Build72cRules.isDrawerList(it.viewIdResourceName.orEmpty()) }
        return (drawers + others.asReversed()).any { n ->
            n.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD).also { ok ->
                val r = Rect(); n.getBoundsInScreen(r)
                Log.i(TapHelperService.TAG, "scroll ${n.className} ${r.toShortString()} -> $ok")
            }
        }
    }

    /** Presses the last visible element labelled exactly [regex] (a button sharing its page title's text). */
    fun pressLast(regex: String, pkg: String? = null): Boolean {
        remote?.let { return if (isArmed) it.bool("pressLast", regex, pkg) else false }
        if (!isArmed) return false
        val re = Regex("^\\s*(?:" + regex + ")\\s*$", RegexOption.IGNORE_CASE)
        var last: AccessibilityNodeInfo? = null
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null) return
            val label = SystemWords.en((n.text ?: n.contentDescription)?.toString(), n.packageName?.toString())
            if ((pkg == null || n.packageName?.toString() == pkg) && n.isVisibleToUser && re.matches(label)) last = n
            for (i in 0 until n.childCount) walk(kid(n, i))
        }
        roots().forEach { walk(it) }
        val node = last ?: return false
        var c: AccessibilityNodeInfo? = node
        while (c != null && !c.isClickable) c = c.parent
        if (c != null && c.performAction(AccessibilityNodeInfo.ACTION_CLICK)) { Log.i(TapHelperService.TAG, "Pressed last \"${node.text ?: node.contentDescription}\""); return true }
        val r = Rect(); node.getBoundsInScreen(r)
        return tapAt(r.exactCenterX(), r.exactCenterY())
    }

    private fun pressVisible(regex: String, exact: Boolean, pkg: String?): Boolean {
        val re = Regex(if (exact) "^\\s*(?:$regex)\\s*$" else regex, RegexOption.IGNORE_CASE)
        var found: AccessibilityNodeInfo? = null
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null || found != null) return
            val label = SystemWords.en((n.text ?: n.contentDescription)?.toString(), n.packageName?.toString())
            val inPkg = pkg == null || n.packageName?.toString() == pkg
            if (inPkg && label.isNotBlank() && re.containsMatchIn(label) && n.isVisibleToUser) { found = n; return }
            for (i in 0 until n.childCount) walk(kid(n, i))
        }
        roots().forEach { walk(it) }
        val node = found ?: return false
        var c: AccessibilityNodeInfo? = node
        while (c != null && !c.isClickable) c = c.parent
        if (c != null && !c.isEnabled) Log.w(TapHelperService.TAG, "\"${node.text ?: node.contentDescription}\" is there but disabled")
        if (c != null && c.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            Log.i(TapHelperService.TAG, "Pressed \"${node.text ?: node.contentDescription}\"")
            return true
        }
        val r = Rect(); node.getBoundsInScreen(r)
        Log.i(TapHelperService.TAG, "Tapped \"${node.text ?: node.contentDescription}\" at its centre")
        return tapAt(r.exactCenterX(), r.exactCenterY())
    }

    /**
     * 72r (Thor-72q: a picker row under the "USE THIS FOLDER" bar was tapped, so the bar was pressed): clicks the row whose
     * view id ends with [idSuffix] and whose text is exactly [text], by accessibility on its clickable parent (an overlay
     * doesn't take it). Never a tap: false when it can't be clicked that way.
     */
    fun clickRow(text: String, idSuffix: String, pkg: String? = null): Boolean {
        remote?.let { return if (isArmed) it.bool("clickRow", text, idSuffix, pkg) else false }
        if (!isArmed) return false
        var found: AccessibilityNodeInfo? = null
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null || found != null) return
            val inPkg = pkg == null || n.packageName?.toString() == pkg
            if (inPkg && n.isVisibleToUser && n.viewIdResourceName.orEmpty().endsWith(idSuffix) && SystemWords.en(n.text?.toString(), n.packageName?.toString()).trim() == text) { found = n; return }
            for (i in 0 until n.childCount) walk(kid(n, i))
        }
        roots().forEach { walk(it) }
        var c: AccessibilityNodeInfo? = found ?: return false
        while (c != null && !c.isClickable) c = c.parent
        if (c != null && c.performAction(AccessibilityNodeInfo.ACTION_CLICK)) { Log.i(TapHelperService.TAG, "Clicked row \"$text\""); return true }
        return false
    }

    /**
     * Test 75d (RP3+ picker, 3 Dec): the text of the [idSuffix] view inside the node that has the input focus in [pkg]
     * ("" if none, null if the focus is on something without one, e.g. the "Can't use this folder" button).
     */
    fun focusedText(idSuffix: String, pkg: String? = null): String? {
        remote?.let { return if (isArmed) it.call("focusedText", idSuffix, pkg) as? String else null }
        if (!isArmed) return null
        var focus: AccessibilityNodeInfo? = null
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null || focus != null) return
            if ((pkg == null || n.packageName?.toString() == pkg) && n.isFocused) { focus = n; return }
            for (i in 0 until n.childCount) walk(kid(n, i))
        }
        roots().forEach { walk(it) }
        val f = focus ?: return ""
        var hit: String? = null
        fun inner(n: AccessibilityNodeInfo?) {
            if (n == null || hit != null) return
            if (n.viewIdResourceName.orEmpty().endsWith(idSuffix)) { hit = SystemWords.en(n.text?.toString(), n.packageName?.toString()).trim(); return }
            for (i in 0 until n.childCount) inner(kid(n, i))
        }
        inner(f)
        return hit
    }

    /** 76q (RG Home, keys only): where the node with the input focus in [pkg] is, and its view id; null if nothing has the focus. */
    fun focusedNode(pkg: String? = null): Pair<Rect, String>? {
        remote?.let { r ->
            if (!isArmed) return null
            val a = r.call("focusedNode", pkg) as? org.json.JSONArray ?: return null
            return Rect(a.getInt(0), a.getInt(1), a.getInt(2), a.getInt(3)) to a.getString(4)
        }
        if (!isArmed) return null
        var focus: AccessibilityNodeInfo? = null
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null || focus != null) return
            if ((pkg == null || n.packageName?.toString() == pkg) && n.isFocused) { focus = n; return }
            for (i in 0 until n.childCount) walk(kid(n, i))
        }
        roots().forEach { walk(it) }
        val f = focus ?: return null
        return Rect().also { f.getBoundsInScreen(it) } to f.viewIdResourceName.orEmpty()
    }

    /** Presses the element whose view id ends with [idSuffix] (for buttons with no label, e.g. a "+" button). */
    fun pressId(idSuffix: String, pkg: String? = null): Boolean {
        remote?.let { return if (isArmed) it.bool("pressId", idSuffix, pkg) else false }
        if (!isArmed) return false
        var found: AccessibilityNodeInfo? = null
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null || found != null) return
            val inPkg = pkg == null || n.packageName?.toString() == pkg
            if (inPkg && n.isVisibleToUser && n.viewIdResourceName.orEmpty().endsWith(idSuffix)) { found = n; return }
            for (i in 0 until n.childCount) walk(kid(n, i))
        }
        roots().forEach { walk(it) }
        val node = found ?: return false
        var c: AccessibilityNodeInfo? = node
        while (c != null && !c.isClickable) c = c.parent
        if (c != null && c.performAction(AccessibilityNodeInfo.ACTION_CLICK)) { Log.i(TapHelperService.TAG, "Pressed id $idSuffix"); return true }
        val r = Rect(); node.getBoundsInScreen(r)
        return tapAt(r.exactCenterX(), r.exactCenterY())
    }

    /**
     * Presses a tab whose label is exactly [label], scrolling its own tab bar (a sideways list)
     * until it shows; press() only scrolls the main list, so it can't reach tabs off the edge.
     */
    fun pressTab(label: String, pkg: String? = null): Boolean {
        remote?.let { return if (isArmed) it.bool("pressTab", label, pkg) else false }
        if (!isArmed) return false
        if (pressVisible(Regex.escape(label), true, pkg)) return true
        val re = Regex("^\\s*" + Regex.escape(label) + "\\s*$", RegexOption.IGNORE_CASE)
        var found: AccessibilityNodeInfo? = null
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null || found != null) return
            val inPkg = pkg == null || n.packageName?.toString() == pkg
            if (inPkg && re.matches(SystemWords.en((n.text ?: n.contentDescription)?.toString(), n.packageName?.toString()))) { found = n; return }
            for (i in 0 until n.childCount) walk(kid(n, i))
        }
        roots().forEach { walk(it) }
        var bar: AccessibilityNodeInfo? = found?.parent
        while (bar != null && !bar.isScrollable) bar = bar.parent
        // Build 72c (DuckStation on the Classic, 1240 px: "Game List" is two strip-swipes to the right and isn't in the tree at
        // all): the page's tab strip (a sideways scroller near the top) is scrolled instead, then swiped by finger if it won't.
        val scroller = bar ?: tabStrip(pkg) ?: return false
        repeat(6) {
            if (!scroller.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) {
                val r = Rect(); scroller.getBoundsInScreen(r)
                val y = r.exactCenterY(); val from = r.left + r.width() * 0.9f; val to = r.left + r.width() * 0.15f
                val swiped = if (service == null) MainScreen.input("swipe ${from.toInt()} ${y.toInt()} ${to.toInt()} ${y.toInt()} 400").ok
                    else service?.dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(Path().apply { moveTo(from, y); lineTo(to, y) }, 0, 400)).build(), null, null) == true
                if (!swiped) return pressVisible(Regex.escape(label), true, pkg)
            }
            Thread.sleep(600)
            if (pressVisible(Regex.escape(label), true, pkg)) return true
        }
        return false
    }

    /** The page's tab strip: a sideways scroller (HorizontalScrollView / short and wide) of [pkg] near the top of the screen. */
    private fun tabStrip(pkg: String?): AccessibilityNodeInfo? {
        val size = MainScreen.size()
        var best: AccessibilityNodeInfo? = null
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null || best != null) return
            if (n.isScrollable && (pkg == null || n.packageName?.toString() == pkg)) {
                val r = Rect(); n.getBoundsInScreen(r)
                if (Build72cRules.isTabStrip(n.className?.toString().orEmpty(), r.width(), r.height(), r.top, size.width, size.height)) { best = n; return }
            }
            for (i in 0 until n.childCount) walk(kid(n, i))
        }
        roots().forEach { walk(it) }
        return best
    }

    /**
     * Sets the on-screen switch/checkbox in the settings row titled [title] (exact) to [on].
     * True if it is now in that state; false if the row or its switch isn't there.
     */
    fun setSwitch(title: String, on: Boolean, pkg: String? = null): Boolean {
        remote?.let { return if (isArmed) it.bool("setSwitch", title, on, pkg) else false }
        if (!isArmed) return false
        val re = Regex("^\\s*" + Regex.escape(title) + "\\s*$", RegexOption.IGNORE_CASE)
        var found: AccessibilityNodeInfo? = null
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null || found != null) return
            val inPkg = pkg == null || n.packageName?.toString() == pkg
            if (inPkg && n.isVisibleToUser && re.matches(SystemWords.en(n.text?.toString(), n.packageName?.toString()))) { found = n; return }
            for (i in 0 until n.childCount) walk(kid(n, i))
        }
        roots().forEach { walk(it) }
        var row: AccessibilityNodeInfo? = found ?: return false
        while (row != null && !row.isClickable) row = row.parent
        val r = row ?: return false
        var sw: AccessibilityNodeInfo? = null
        fun walkSw(n: AccessibilityNodeInfo?) {
            if (n == null || sw != null) return
            if (n.isCheckable) { sw = n; return }
            for (i in 0 until n.childCount) walkSw(kid(n, i))
        }
        walkSw(r)
        val s = sw ?: return false
        if (s.isChecked == on) return true
        if (!r.isEnabled) return false
        r.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        Log.i(TapHelperService.TAG, "Switched \"$title\" ${if (on) "on" else "off"}")
        return true
    }

    /** The switch in the settings row titled [title]: "on", "off", or "" when the row or its switch isn't on screen. */
    fun switchState(title: String, pkg: String? = null): String {
        remote?.let { return it.call("switchState", title, pkg) as? String ?: "" }
        val re = Regex("^\\s*" + Regex.escape(title) + "\\s*$", RegexOption.IGNORE_CASE)
        var found: AccessibilityNodeInfo? = null
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null || found != null) return
            if ((pkg == null || n.packageName?.toString() == pkg) && n.isVisibleToUser && re.matches(SystemWords.en(n.text?.toString(), n.packageName?.toString()))) { found = n; return }
            for (i in 0 until n.childCount) walk(kid(n, i))
        }
        roots().forEach { walk(it) }
        var row: AccessibilityNodeInfo? = found ?: return ""
        while (row != null && !row.isClickable) row = row.parent
        val r = row ?: return ""
        var sw: AccessibilityNodeInfo? = null
        fun walkSw(n: AccessibilityNodeInfo?) {
            if (n == null || sw != null) return
            if (n.isCheckable) { sw = n; return }
            for (i in 0 until n.childCount) walkSw(kid(n, i))
        }
        walkSw(r)
        return sw?.let { if (it.isChecked) "on" else "off" } ?: ""
    }

    /** Sets the text of the visible field whose view id ends with [idSuffix] (accessibility, so nothing goes through the shell). */
    /**
     * Whether [n] is the box [idSuffix] names: a view id suffix (":id/username"), or "label:<regex>"
     * for apps without ids (Compose): the box's own text or hint, or a label inside it, matches.
     */
    private fun isBox(n: AccessibilityNodeInfo, idSuffix: String): Boolean {
        // 76y28 (Joey64 0.2.15): its boxes have no id and no hint (the words sit above them), so "box:user" is the editable box that
        // is not a password box and "box:pass" the password box.
        if (idSuffix == "box:user") return !n.isPassword
        if (idSuffix == "box:pass") return n.isPassword
        if (!idSuffix.startsWith("label:")) return n.viewIdResourceName.orEmpty().endsWith(idSuffix)
        val re = Regex(idSuffix.removePrefix("label:"), RegexOption.IGNORE_CASE)
        fun has(x: AccessibilityNodeInfo?, depth: Int): Boolean {
            if (x == null || depth > 3) return false
            if (listOf(SystemWords.en(x.text?.toString(), x.packageName?.toString()), x.hintText, SystemWords.en(x.contentDescription?.toString(), x.packageName?.toString())).any { it != null && re.containsMatchIn(it) }) return true
            return (0 until x.childCount).any { has(kid(x, it), depth + 1) }
        }
        return has(n, 0)
    }

    fun setTextById(idSuffix: String, text: String, pkg: String? = null): Boolean {
        remote?.let { return if (isArmed) it.bool("setTextById", idSuffix, text, pkg) else false }
        if (!isArmed) return false
        var found: AccessibilityNodeInfo? = null
        // 76y32 (Joey64 0.2.15, Thor dump 12 Dec): two EditTexts with no id, no hint and no password flag, the words above them.
        // "box#N" = the Nth typeable box on screen from the top (1 = first).
        Regex("^box#(\\d+)$").find(idSuffix)?.let { m ->
            val boxes = mutableListOf<Pair<Int, AccessibilityNodeInfo>>()
            fun collect(n: AccessibilityNodeInfo?) {
                if (n == null) return
                val inPkg = pkg == null || n.packageName?.toString() == pkg
                // Not isVisibleToUser: in landscape the full-screen keyboard covers the app after the first box (Thor 76y32).
                if (inPkg && n.isEditable) { val r = Rect(); n.getBoundsInScreen(r); boxes += r.top to n }
                for (i in 0 until n.childCount) collect(kid(n, i))
            }
            roots().forEach { collect(it) }
            found = boxes.sortedBy { it.first }.getOrNull(m.groupValues[1].toInt() - 1)?.second ?: return false
        }
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null || found != null) return
            val inPkg = pkg == null || n.packageName?.toString() == pkg
            if (inPkg && n.isVisibleToUser && n.isEditable && isBox(n, idSuffix)) { found = n; return }
            for (i in 0 until n.childCount) walk(kid(n, i))
        }
        roots().forEach { walk(it) }
        if (found == null) {
            // Off screen (small screens, big text): bring it into view first.
            var hidden: AccessibilityNodeInfo? = null
            fun walkAll(n: AccessibilityNodeInfo?) {
                if (n == null || hidden != null) return
                val inPkg = pkg == null || n.packageName?.toString() == pkg
                if (inPkg && n.isEditable && isBox(n, idSuffix)) { hidden = n; return }
                for (i in 0 until n.childCount) walkAll(kid(n, i))
            }
            roots().forEach { walkAll(it) }
            hidden?.let { it.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.id); Thread.sleep(500); found = it }
        }
        val node = found ?: return false
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = android.os.Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text) }
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    /**
     * The on-screen element matching [target] that sits under the heading matching [heading] and
     * above the next heading matching [headings] (cards in a list, e.g. "Main Firmware" then "Install").
     */
    fun findBelow(heading: String, target: String, headings: String, pkg: String? = null): Item? {
        val items = screen(pkg)
        val h = Regex("^\\s*(?:$heading)\\s*$", RegexOption.IGNORE_CASE)
        val t = Regex("^\\s*(?:$target)\\s*$", RegexOption.IGNORE_CASE)
        val hs = Regex("^\\s*(?:$headings)\\s*$", RegexOption.IGNORE_CASE)
        val head = items.firstOrNull { h.matches(it.text) } ?: return null
        val nextTop = items.filter { hs.matches(it.text) && it.bounds.top > head.bounds.top }.minOfOrNull { it.bounds.top } ?: Int.MAX_VALUE
        return items.filter { t.matches(it.text) && it.bounds.bottom > head.bounds.top && it.bounds.top < nextTop }
            .minByOrNull { it.bounds.top }
    }

    /** Swipes the screen up (scrolls content down) with a finger gesture, for lists without a scroll action. */
    fun swipeUp(pkg: String? = null): Boolean {
        if (!isArmed) return false
        // Inside the list being scrolled: on a wide page the middle of the screen may be beside it.
        val full = MainScreen.size().let { Rect(0, 0, it.width, it.height) }
        val area = scrollArea(pkg)?.let { Rect(it).apply { if (!intersect(full)) set(full) } } ?: full
        val x = area.exactCenterX()
        val from = area.top + area.height() * (if (area == full) 0.65f else 0.70f)
        val to = area.top + area.height() * 0.30f
        if (service == null) return MainScreen.input("swipe ${x.toInt()} ${from.toInt()} ${x.toInt()} ${to.toInt()} 700").ok.also { Thread.sleep(900) }
        val s = service ?: return false
        val path = Path().apply { moveTo(x, from); lineTo(x, to) }
        val g = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 700)).build()
        return s.dispatchGesture(g, null, null).also { Thread.sleep(1_200) }
    }

    /** Swipe the screen down once (the finger moves down: the list goes back towards its top). */
    fun swipeDown(pkg: String? = null): Boolean {
        if (!isArmed) return false
        val full = MainScreen.size().let { Rect(0, 0, it.width, it.height) }
        val area = scrollArea(pkg)?.let { Rect(it).apply { if (!intersect(full)) set(full) } } ?: full
        val x = area.exactCenterX()
        val from = area.top + area.height() * 0.30f
        val to = area.top + area.height() * (if (area == full) 0.65f else 0.70f)
        if (service == null) return MainScreen.input("swipe ${x.toInt()} ${from.toInt()} ${x.toInt()} ${to.toInt()} 500").ok.also { Thread.sleep(800) }
        val s = service ?: return false
        val path = Path().apply { moveTo(x, from); lineTo(x, to) }
        val g = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 500)).build()
        return s.dispatchGesture(g, null, null).also { Thread.sleep(1_000) }
    }

    /** Where the page's main list is (the biggest visible list of [pkg] that scrolls up and down, sideways lists left out), or null. */
    fun scrollArea(pkg: String? = null): Rect? {
        remote?.let { r -> return (r.call("scrollArea", pkg) as? org.json.JSONArray)?.let { Rect(it.getInt(0), it.getInt(1), it.getInt(2), it.getInt(3)) } }
        return mainList(pkg)?.let { n -> Rect().also { n.getBoundsInScreen(it) } }
    }
    fun tapAt(x: Float, y: Float): Boolean {
        if (!isArmed) return false
        if (service == null && isOn) {
            // Test 75e (RP3+, RP3PLUS_PICKER_FIX.md fix 2): Android 11's `input tap` sends a touch with no tool type and the
            // folder picker's rows ignore it; the helper sends one marked as a finger instead.
            if (android.os.Build.VERSION.SDK_INT < 31) ShellTap.client?.let { c -> if (c.bool("fingerTap", x.toDouble(), y.toDouble())) return true }
            // Test 75f (RP3+ live watch): a press made INSIDE the helper (a row with no click action, tapped at its centre) has no
            // client, so it sent `input tap` and the picker's file rows ignored it. The helper holds the UiAutomation itself.
            if (android.os.Build.VERSION.SDK_INT < 31 && ShellTap.inServer && ShellTap.fingerTap(x, y)) return true
            return MainScreen.input("tap ${x.toInt()} ${y.toInt()}").ok
        }
        val s = service ?: return false
        if (CoverScreen.tabContains(x, y)) { CoverScreen.clearTabFor(1_500); Thread.sleep(250) }
        val path = Path().apply { moveTo(x, y) }
        val g = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 60)).build()
        return s.dispatchGesture(g, null, null)
    }

    /** Waits up to [timeoutMs] for text matching [regex] (in [pkg] when given). */
    fun waitFor(regex: String, timeoutMs: Long = 10_000, pkg: String? = null): Boolean {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            // 72q (RG557 72o ES-DE, Android 14: a cached "Already granted" read made it tap again, on "Select directory"):
            // every look in a wait is a fresh read, on every Android version.
            freshen()
            if (sees(regex, pkg)) return true
            if (!screenOn()) TapScripts.wakeScreen() // a long wait can outlast a short screen timeout
            Thread.sleep(300)
        }
        return false
    }

    /** Waits until [pkg] has something on screen (its window is up). */
    fun waitForApp(pkg: String, timeoutMs: Long = 15_000): Boolean {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (screen(pkg).isNotEmpty()) return true
            if (!screenOn()) TapScripts.wakeScreen()
            Thread.sleep(300)
        }
        return false
    }

    /**
     * Android's "Allow <app> to access files in <folder>?" -> Allow, but only for the app a script
     * named in [allowFolderGrantFor]. Presses the dialog's positive button by its id (works in any
     * language), falling back to the "Allow" label.
     */
    fun autoAllowFolderAccess() {
        if (holdAllow) return // 72r (RP6-72q 2-4): while a picker walk opens folders, a box there is a stray pick: left for the walk
        val who = allowFolderGrantFor ?: return
        val items = screen().filter { it.pkg.contains("documentsui") }
        val asks = items.any { it.text.contains(who, ignoreCase = true) && it.text.contains("access", ignoreCase = true) }
        if (!asks) return
        if (service == null) {
            if (pressId("android:id/button1", items.first().pkg)) Log.i(TapHelperService.TAG, "Allowed folder access for $who")
            return
        }
        val s = service ?: return
        val btn = roots().flatMap { r -> r.findAccessibilityNodeInfosByViewId("android:id/button1") }
            .firstOrNull { it.packageName?.toString()?.contains("documentsui") == true }
        if (btn != null && btn.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            Log.i(TapHelperService.TAG, "Allowed folder access for $who"); return
        }
        if (s.rootInActiveWindow != null && press("allow", exact = true)) Log.i(TapHelperService.TAG, "Allowed folder access for $who")
    }

    /** A readable dump of the screen for the log (test command "dump", and when a script stops). */
    fun dumpToLog(pkg: String? = null, tag: String = TapHelperService.TAG) {
        val items = screen(pkg)
        Log.i(tag, "=== screen${pkg?.let { " ($it)" } ?: ""}: ${items.size} item(s) ===")
        items.forEach {
            val flags = buildString {
                if (!it.enabled) append(" DISABLED")
                it.checked?.let { c -> append(if (c) " [x]" else " [ ]") }
            }
            Log.i(tag, "${if (it.clickable) "[btn] " else "      "}${it.text}  ${it.viewId}  ${it.cls}$flags  ${it.bounds.toShortString()}  ${it.pkg}")
        }
    }
}
