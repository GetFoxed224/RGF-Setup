package com.example.sdcardautoloadforandroidsetup.data

/**
 * Test 75x (RG 55G1, Android 14, ARMSX3 1.7.6): the press on a folder row worked but RGF read the old accessibility tree and
 * called the browser stuck. Pure rule, unit-tested in Build75xTest.
 */
object Build75xRules {
    /** Where ARMSX3's browser is after pressing [next] in [old], from a FRESH read of its texts; null = it has not moved. */
    fun armsxBrowserNow(old: String, next: String, texts: List<String>): String? {
        val t = texts.map { it.trim() }
        val path = t.firstOrNull { Build72cRules.armsxBrowserPath(it) }
        if (path != null && path.trimEnd('/') != old.trimEnd('/')) return path
        // Path line unchanged: moved anyway when the row we pressed is gone and ".." is listed (we are inside it).
        val rowGone = t.none { it.equals(next, true) || it.endsWith(" $next", true) }
        return if (next != ".." && rowGone && t.any { it == ".." || it.endsWith(" ..") }) old.trimEnd('/') + "/" + next else null
    }

    /** Stock copies whose steps are not tried when they are older than every proven version (the handheld's own NetherSX2 1.4-2953). */
    fun skipOldStock(pkg: String, version: String, proven: List<String>): Boolean =
        pkg == "xyz.aethersx2.android" && Build75vRules.staleStock(version, proven, false)

    /** A folder-picker step with no result for this long logs an ERROR with the screen (76a). */
    const val PICKER_STALL_MS = 180_000L
    /** One search for a folder row in a picker list stops after this long (a list of 69 rows takes well under a minute). */
    const val ROW_SEARCH_MS = 150_000L

    /** 1 Jan 2027 (Duo, 251 folders: "Xbox360" took 78 s): pages passed in one go while the list is still before [name]'s first letter. */
    const val SKIP_PAGES = 4
    private fun firstLetters(rows: List<String>): List<Char>? = rows.map { it.trim().lowercase().firstOrNull() ?: return null }
        .takeIf { c -> c.isNotEmpty() && c.all { it in 'a'..'z' || it in '0'..'9' } && c == c.sorted() }

    /** How many pages to move on: [SKIP_PAGES] only when this page is in A-Z order and ends before [name]'s first letter; else 1, as ever. */
    fun pagesOn(rows: List<String>, name: String): Int {
        val want = name.trim().lowercase().firstOrNull() ?: return 1
        val c = firstLetters(rows) ?: return 1
        return if (rows.size >= 2 && c.last() < want) SKIP_PAGES else 1
    }

    /** After a skip: this page starts at [name]'s letter or later, so its row may have been passed. */
    fun skippedPast(rows: List<String>, name: String): Boolean {
        val want = name.trim().lowercase().firstOrNull() ?: return true
        return (rows.firstOrNull()?.trim()?.lowercase()?.firstOrNull() ?: return true) >= want
    }

    /** 30 Dec: a RetroArch with its files folder but no settings file has never been opened (the maker's own copy on a new handheld). */
    fun retroArchNeverOpened(pkg: String, filesFolder: Boolean, cfg: Boolean): Boolean = pkg.startsWith("com.retroarch") && filesFolder && !cfg

    /** 30 Dec: paging a file picker's list this long without finding the file (at least 2 tries, for a slow list) = use its Search. */
    const val FILE_SCROLL_MS = 75_000L // 30 s was too short for a 1 TB card (RG 47G1), whose Search is slow too
    fun searchNow(tries: Int, ms: Long): Boolean = tries >= 2 && ms >= FILE_SCROLL_MS

    /** True once a step has run for [limitMs] without finishing. */
    fun stalled(startedMs: Long, nowMs: Long, limitMs: Long = PICKER_STALL_MS): Boolean = nowMs - startedMs >= limitMs

    /** The ERROR line: what the step was doing, how long, and the words on screen (first 20, joined). */
    fun stallLine(what: String, elapsedMs: Long, texts: List<String>): String {
        val seen = texts.map { it.trim() }.filter { it.isNotEmpty() }.take(20).joinToString(" | ").ifEmpty { "(nothing could be read)" }
        return "folder picker for $what has not finished after ${elapsedMs / 1000} s; on screen: $seen"
    }

    /** Dolphin's own default Controller 1 device (Android/<n>/Touchscreen, or empty/Emulated) may be replaced by the built-in pad (76b). */
    fun replaceableDolphinDevice(device: String): Boolean {
        val d = device.trim()
        return d.isEmpty() || d.equals("Emulated", true) || Regex("^Android/\\d+/Touchscreen$", RegexOption.IGNORE_CASE).matches(d)
    }

    /** Azahar's GPU Driver Manager is open and lists the new driver (so selecting and reading it back can go on). */
    fun azaharTurnipUsable(onManager: Boolean, driverListed: Boolean): Boolean = onManager && driverListed

    const val AZAHAR_TURNIP_CRASH_NOTE =
        "Azahar 2127.1 closed itself in its GPU Driver Manager (its own bug when only the system driver is listed). To use Turnip, open Azahar, the GPU driver tile, Install driver, pick the Turnip zip, then tick its card."

    /** A step that stopped because the app crashed is retried once: only when a crash was recorded and it has not been retried yet. */
    fun retryAfterCrash(crashed: Boolean, alreadyRetried: Boolean): Boolean = crashed && !alreadyRetried

    /** After the retry: the step still failed ([err] set, not a stop by the user) and a crash is on record since the step began: it ends as a note. */
    fun stillBrokenAfterCrash(crashRecorded: Boolean, err: String?): Boolean = crashRecorded && !err.isNullOrBlank()

    /** (log line, To do line) for an app that crashed on both opens. Citra MMJ's crash on a cold start is cured by clearing its data (its saved folder list). */
    fun crashedOnOpen(name: String, pkg: String = ""): Pair<String, String> =
        "$name closed by itself when RGF Setup opened it, twice (the app's own crash)" to
            (if (pkg == "org.citra.emu") "Citra MMJ crashes when it opens: clear Citra's data in Android Settings > Apps, then run Set Up again."
             else "$name crashed when it was opened, twice. Open it once by hand, then run Set Up again.")

    /** The marker file name (on the card, in AutoSetup) that says Citra's 3DS folder was added on this handheld and this Citra version. */
    fun citraAddedMarker(model: String, version: String): String =
        "citra-n3ds-added-" + (model + "-" + version).lowercase().filter { it.isLetterOrDigit() || it == '-' || it == '.' } + ".txt"

    /** The folder is already in Citra when its tab (named like the folder) is on screen, or this handheld's marker is set. */
    fun citraFolderAlreadyAdded(tabTexts: List<String>, folderName: String, markerSet: Boolean): Boolean =
        markerSet || tabTexts.any { it.trim().equals(folderName, true) }

    /** Citra MMJ's first page: its "no games" text ("File Support: .CCI, ...") = false; its top bar without that text = true; not its page = null. */
    fun citraListHasGames(texts: List<String>): Boolean? = when {
        texts.any { it.contains("File Support:", true) } -> false
        texts.any { it.trim().equals("Add Folder to Library", true) } -> true
        else -> null
    }

    /** Whether the 3DS folder's top level holds a game Citra reads (a folder of games counts too). */
    fun has3dsGame(names: List<String>): Boolean = names.any { Regex("(?i)[.](3ds|3dsx|cci|cxi|app)$").containsMatchIn(it) }

    /** Smallest height (px) of a Dolphin mapping row name that counts as fully on screen: 22 px at 160 dpi, about 40 px at 380 dpi. */
    const val MIN_ROW_NAME_PX = 18

    /** Seconds added to the run's age when the end-of-run clean-up looks for apps the run started (apps on RGF's list only). */
    const val CLOSE_MARGIN_SEC = 60L
}
