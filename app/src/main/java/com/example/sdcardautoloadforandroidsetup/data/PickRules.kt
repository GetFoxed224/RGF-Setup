package com.example.sdcardautoloadforandroidsetup.data

/**
 * Pure rules behind some tap-script decisions (no Android classes, so they are unit-tested on the PC).
 * From the review of test 68 (GoldenCardBuild/REVIEW_TEST68.md), findings 7, 10, 11, 24 and 26.
 */
object PickRules {
    /** A row read from the screen: its text, view id and bounds in pixels. */
    data class Box(val text: String, val viewId: String, val left: Int, val top: Int, val right: Int, val bottom: Int,
                   val clickable: Boolean = false) {
        val width: Int get() = right - left
        val height: Int get() = bottom - top
    }

    /** documentsui's side-menu (roots list) rows carry their name as android:id/title (RG557 dump citra_3_roots.xml). */
    fun isRootTitle(b: Box): Boolean = b.viewId.endsWith(":id/title")

    /**
     * Finding 10: the first side-menu row directly under "Downloads" (file pickers) or "Open from" (folder pickers).
     * Only rows of the roots list count (android:id/title), never the toolbar title "Downloads" or a file under it.
     * [refuse]: a title not to take (the SD card's name when internal storage is wanted and a real card is in).
     */
    fun belowDownloads(items: List<Box>, refuse: String? = null): Box? {
        val dl = items.filter { isRootTitle(it) && it.text.trim().equals("Downloads", true) }.minByOrNull { it.left }
            ?: items.filter { it.text.trim().equals("Open from", true) }.minByOrNull { it.top } ?: return null
        val free = Regex("(?i)^\\s*\\d+([.,]\\d+)? ?[KMGT]?B (free|of|used)")
        val row = items.filter { it !== dl && isRootTitle(it) && it.text.isNotBlank() && !free.containsMatchIn(it.text) &&
                it.top >= dl.bottom - 2 && it.left < dl.right && it.right > dl.left }
            .minByOrNull { it.top } ?: return null
        if (refuse != null && refuse.isNotBlank() && row.text.trim().equals(refuse.trim(), true)) return null
        return row
    }

    /** True when the roots list is showing (a "Downloads" root row, or a folder picker's "Open from"). */
    fun rootsShown(items: List<Box>): Boolean =
        items.any { isRootTitle(it) && it.text.trim().equals("Downloads", true) } || items.any { it.text.trim().equals("Open from", true) }

    /** After pressing a root: the path bar's first entry (breadcrumb), or null if the picker shows none. */
    fun firstCrumb(items: List<Box>): String? =
        items.filter { it.viewId.endsWith(":id/breadcrumb_text") && it.text.isNotBlank() }.minByOrNull { it.left }?.text?.trim()

    /** Finding 11: Citra's ⋮ menu entry that adds a games folder (word bounds: never "from", "Chrome", "Refresh Library"). */
    private val CITRA_FOLDER = Regex("(?i)\\b(add (game )?(folder|directory)|game ?(folder|path|director\\w*)|rom ?(folder|path|director\\w*)|select .*(folder|director\\w*))\\b")
    private val CITRA_NOT = Regex("(?i)refresh|install|about")
    fun citraFolderEntry(menu: List<String>): String? = menu.firstOrNull { CITRA_FOLDER.containsMatchIn(it) && !CITRA_NOT.containsMatchIn(it) }

    /** Finding 24: top-bar buttons in dp, not pixels (top above 90 dp, 24-72 dp square-ish). */
    fun topBarButtons(items: List<Box>, density: Float): List<Box> {
        val d = if (density > 0f) density else 1f
        return items.filter { it.clickable && it.top < 90 * d && it.width >= 24 * d && it.width <= 72 * d && it.height >= 24 * d && it.height <= 72 * d }
    }

    /** Finding 7: step [i] is followed by a picker step, directly or after one pause. [kinds]: "picker", "pause" or other. */
    fun pickerNext(kinds: List<String>, i: Int): Boolean {
        val n = kinds.getOrNull(i + 1)
        return n == "picker" || (n == "pause" && kinds.getOrNull(i + 2) == "picker")
    }

    /**
     * Finding 26: may a crash dialog be closed? Android's "keeps stopping" box belongs to package "android" and names the
     * app by its label ("Eden"), so with the owner's own Eden build (dev.eden.nx2*) installed it could be that one's. Then
     * it is only closed while the regular Eden's own script runs. Owner rule: never touch dev.eden.nx2*.
     */
    fun mayCloseCrash(owner: String, text: String, runningPkg: String?, nx2Installed: Boolean): Boolean {
        if (owner.startsWith("dev.eden.nx2") || text.contains("dev.eden.nx2")) return false
        if (owner == "android" && nx2Installed && text.contains("Eden", ignoreCase = true)) return runningPkg == "dev.eden.eden_emulator"
        return true
    }
}

/**
 * Build 72 (BUILD72_SPEC 5, RUN70 rules R3/R4; M2, M4): reading Android's picker before acting. From the picker dumps in
 * maps (APP_KNOWLEDGE 1.1, 1.2): Recent on the RG557 (maps/aenu.aps3e/crawl-2.43-rg557/03-fw-picker.xml), Downloads on the RP6
 * (maps/aenu.aps3e/crawl-2.43-rp6/04-p02-picker.xml), a folder on the card with the drawer open (the breadcrumb trap:
 * maps/com.magneticchen.daijishou/crawl-1.5.0-rotate/09-roots.xml) and the internal root with "Can't use this folder"
 * (maps/rip.moth.cocoonshell/crawl-3.11-rotate/11-roots.xml).
 */
object PickerRead {
    /** 72q (Thor 72o): a folder ROW of the picker's list (documentsui's android:id/title), never its path bar or title. */
    fun isFolderRow(viewId: String): Boolean = viewId.endsWith("android:id/title")

    /**
     * 30 Dec: the picker's title bar (above [barBottom]) or its list heading ("FILES IN BIOS") names the folder [name]. Never a
     * folder row or the path bar.
     */
    fun titled(items: List<PickRules.Box>, name: String, barBottom: Int): Boolean = items.any {
        (it.viewId.endsWith(":id/header_title") && it.text.trim().equals("Files in " + name.trim(), true)) ||
            (it.text.trim() == name.trim() && !isFolderRow(it.viewId) && !it.viewId.endsWith(":id/breadcrumb_text") && (it.top + it.bottom) / 2 < barBottom)
    }

    /** Where the picker is: "recent", "downloads", "root" (a storage root: "Can't use this folder"), "folder", or "unknown". */
    fun place(items: List<PickRules.Box>): String {
        val header = items.firstOrNull { it.viewId.endsWith(":id/header_title") }?.text?.trim().orEmpty()
        val crumbs = items.filter { it.viewId.endsWith(":id/breadcrumb_text") && it.text.isNotBlank() }
        return when {
            header.equals("Recent files", true) || items.any { it.text.trim().equals("BROWSE FILES IN OTHER APPS", true) } -> "recent"
            header.equals("Files in Downloads", true) || (crumbs.size == 1 && crumbs[0].text.trim().equals("Downloads", true)) -> "downloads"
            items.any { it.viewId.endsWith(":id/message_title") && Regex("(?i)can.t use this folder").containsMatchIn(it.text) } -> "root"
            crumbs.size > 1 -> "folder"
            else -> "unknown"
        }
    }

    /** The roots drawer's header: "Open from" (folder pickers) or the drawer's own Downloads row (file pickers). */
    private fun anchor(items: List<PickRules.Box>): PickRules.Box? =
        items.filter { it.text.trim().equals("Open from", true) }.minByOrNull { it.top }
            ?: items.filter { PickRules.isRootTitle(it) && it.text.trim().equals("Downloads", true) }.minByOrNull { it.left }

    /**
     * The drawer's rows: android:id/title rows in the drawer's own column (the same left edge as its first row under the
     * header). Files and folders behind the drawer are also android:id/title rows, but start further right (RP6: drawer 147,
     * files 166; Rotate: drawer 96, grid 107 and 437).
     */
    fun drawerRows(items: List<PickRules.Box>): List<PickRules.Box> {
        val a = anchor(items) ?: return emptyList()
        val below = items.filter { PickRules.isRootTitle(it) && it.text.isNotBlank() && it.top >= a.bottom - 2 }
        // 30 Dec, a precaution (GUESS, not seen on a handheld; it did NOT fix the Flip): a file behind the menu higher than its first row, so the FILES' column
        // was taken for the menu's. The menu's own Downloads row, always there in a file picker, says which column is the menu's.
        val own = items.filter { PickRules.isRootTitle(it) && it.text.trim().equals("Downloads", true) }.minByOrNull { it.left }
        val first = own?.takeIf { items.any { h -> h.text.trim().equals("Open from", true) && h.left <= it.left } } ?: below.minByOrNull { it.top } ?: return emptyList()
        return below.filter { kotlin.math.abs(it.left - first.left) <= 4 }.sortedBy { it.top }
    }

    /**
     * The drawer row named [name] (spec 5.2), never the breadcrumb (":id/breadcrumb_text") or the toolbar title that show the
     * same words. Null when the drawer is shut.
     */
    fun drawerRow(items: List<PickRules.Box>, name: String): PickRules.Box? =
        drawerRows(items).firstOrNull { it.text.trim().equals(name.trim(), true) }

    /**
     * 23 Dec (owner, Odin 3 Portal aPS3e picker): the card's drawer row is found by its eject button, whatever the card is
     * called ("Samsung SD card", "SanDisk", "Disk", …). Only removable storage has one; internal storage and app rows
     * (aPS3e, Xenia Edge) never do. Exactly one such row, or null.
     */
    fun ejectRow(items: List<PickRules.Box>): PickRules.Box? {
        val ejects = items.filter { e -> e.text.trim().equals("Eject", true) || e.viewId.endsWith(":id/eject_icon") ||
            e.viewId.endsWith(":id/action_icon") || e.viewId.endsWith(":id/action_icon_area") }
        if (ejects.isEmpty()) return null
        return drawerRows(items).filter { t -> ejects.any { e -> e.top < t.bottom + t.height && e.bottom > t.top - t.height && e.left >= t.left } }
            .filter { t -> PROVIDERS.none { it.equals(t.text.trim(), true) } }.singleOrNull()
    }

    /** App storage providers seen in the drawer (APP_KNOWLEDGE 1.1 rule 1): never the card. */
    val PROVIDERS = setOf("aPS3e", "aX360e", "Cemu", "Citra", "Dolphin Emulator", "DraStic", "Drive", "Eden", "RetroArch",
        "RetroArch (AArch64)", "Bug reports", "XenDroid", "Xenia Edge", "Lemon", "Azahar", "Vita3K", "ARMSX2", "ARMSX3", "NetherSX2", "Images", "Videos", "Audio", "Documents", "Recent", "Downloads", "Large files", "This week")

    /**
     * An unknown card label (spec 5.3): the drawer's storage rows are the title rows under its header that are not an app
     * provider and have no "… free" line of their own; take away the internal labels and the row right below Downloads
     * (internal storage, owner 27 Nov). Exactly one left = the card; otherwise null (logged by the caller).
     */
    fun cardRow(items: List<PickRules.Box>, internalLabels: List<String>): PickRules.Box? {
        val free = Regex("(?i)\\d+([.,]\\d+)? ?[KMGT]?B (free|of|used)")
        val titles = drawerRows(items)
        if (titles.isEmpty()) return null
        val withFree = titles.filter { t -> items.any { s -> s.viewId.endsWith(":id/summary") && free.containsMatchIn(s.text) && s.top >= t.bottom - 2 && s.top <= t.bottom + t.height && s.left < t.right && s.right > t.left } }
        val below = PickRules.belowDownloads(items)
        val left = titles.filter { t -> t !in withFree && PROVIDERS.none { it.equals(t.text.trim(), true) } &&
                internalLabels.none { it.equals(t.text.trim(), true) } && t != below }
        return left.singleOrNull()
    }

    /** Spec 5.4: the breadcrumb's first part is [storage] (or the picker shows no breadcrumb at all). */
    fun onStorage(items: List<PickRules.Box>, storage: String): Boolean {
        val first = PickRules.firstCrumb(items) ?: return true
        return first.equals(storage.trim(), true)
    }

    /** Spec 5.5: in Downloads: its title or header reads Downloads and "Recent" is gone. */
    fun inDownloads(items: List<PickRules.Box>): Boolean =
        place(items) == "downloads" && items.none { it.text.trim().equals("Recent files", true) || it.text.trim().equals("BROWSE FILES IN OTHER APPS", true) }

    /** Spec 5.9: the proof line "picked <storage>:<path>" (primary for internal storage, else the card's volume id). */
    fun proof(internal: Boolean, volumeId: String, path: List<String>): String =
        "picked " + (if (internal) "primary" else volumeId) + ":" + path.joinToString("/")
}
