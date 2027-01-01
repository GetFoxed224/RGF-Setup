package com.example.sdcardautoloadforandroidsetup.data

/**
 * 30 Dec 2026 (owner: "simple errors like this are still tripping RGF Setup ... addressed on the spot"): what Set Up does by itself
 * when an app's steps stop. Before this, only a dropped connection or a crash was tried again; everything else was a red line.
 * On the spot: the app is closed, what is in the way is closed, and its steps run once more (they look at each page first).
 * Still not: once more after the other apps, while the run's extra time lasts. Pure, so it is unit-tested on the PC.
 */
object RecoveryRules {
    /** Extra time one run may spend on tries after the other apps. */
    const val LATER_BUDGET_MS = 15 * 60_000L
    /** A file or folder picker still busy after this is given up, so that the app can be started again. */
    const val PICKER_GIVE_UP_MS = 300_000L
    /** Times one run carries on by itself after Android closed RGF Setup. */
    const val MAX_RESUMES = 3
    private const val LOW_FREE_KB = 1_100_000L
    private const val SMALL_TOTAL_KB = 4_300_000L

    /** Trying again can't change these: something the user has to add or do, or an answer the app gave for good. */
    private val FINAL = Regex("(?i)wasn.t found on this handheld|there.s no .{0,40}(folder|game)|needs Android|isn.t supported|set this folder again by hand|" +
        "tried (this )?once already|wrong (password|user)|stopped by you|not enough (space|room)|needs a newer")

    /** Worth another go: never a login (a second wrong try can lock an account) and never key presses made without reading the screen. */
    fun again(err: String?, sensitive: Boolean, blindKeysPressed: Boolean): Boolean =
        err != null && !sensitive && !blindKeysPressed && !FINAL.containsMatchIn(err)

    // 31 Dec (owner, on Joey64's "Can't reach your ROMs folder": "why could it not figure it out by itself?"): an app that stops on a page no
    // step knows is read. One button that plainly means "choose the games folder" is pressed, and the folder its steps would pick is picked.
    private val FOLDER_BUTTON = Regex("(?i)^(re-?)?(choose|select|pick|add|set|change|locate|find)\\b.{0,24}\\b(folders?|director(y|ies))\\b.{0,12}$")
    private val NEVER = Regex("(?i)\\b(remove|delete|reset|clear|erase|format|sign|log ?in|buy|donate|export|import|back ?up|restore|move|download|user|data|bios|firmware|keys?|saves?|states?|memory|textures?|cheats?|screenshots?|cache|new)\\b")
    private val ABOUT_GAMES = Regex("(?i)\\b(roms?|games?|applications?)\\b")
    private val ABOUT_ELSE = Regex("(?i)\\b(bios|firmware|user folder|memory cards?|(keep|store|save) (your|its) (data|saves?)|data folder|save folder|delete|factory reset)\\b")

    /** The button to press on a page showing [texts] (top to bottom), or null: not a games folder page, or not plain enough to press anything. */
    fun folderButton(texts: List<String>): String? {
        val t = texts.map { it.trim() }.filter { it.isNotEmpty() }
        if (t.none { ABOUT_GAMES.containsMatchIn(it) } || t.any { ABOUT_ELSE.containsMatchIn(it) }) return null
        return t.lastOrNull { FOLDER_BUTTON.matches(it) && !NEVER.containsMatchIn(it) } // the button is below a title that says the same
    }

    /** Which of the games folders an app's steps pick ([names]) this page is about: the only one, else the one it names; null = can't tell. */
    fun <T> whichFolder(dirs: List<T>, name: (T) -> String, texts: List<String>): T? = dirs.singleOrNull()
        ?: dirs.filter { d -> texts.any { Regex("(?i)(^|[^a-z0-9])" + Regex.escape(name(d)) + "($|[^a-z0-9])").containsMatchIn(it) } }.singleOrNull()

    fun later(spentMs: Long): Boolean = spentMs < LATER_BUDGET_MS

    /** Short of memory ([meminfo] = /proc/meminfo): a small handheld, or little free now. Unknown = no. */
    fun lowMemory(meminfo: String): Boolean {
        fun kb(key: String) = Regex("(?m)^$key:\\s+(\\d+) kB").find(meminfo)?.groupValues?.get(1)?.toLongOrNull()
        val total = kb("MemTotal"); val free = kb("MemAvailable")
        return (total != null && total < SMALL_TOTAL_KB) || (free != null && free < LOW_FREE_KB)
    }

    /**
     * Whether a cut-off run carries on by itself. [reason]: Android's ApplicationExitInfo reason (null: Android 10 or older).
     * Closed for memory (3), killed by a signal (2), by the system (13, 14) or an app crash (4, 5, 6): yes, a few times.
     * Closed by the user (10, 11), or for an update of RGF Setup: no, the Carry on question stays.
     */
    fun resumes(reason: Int?, sofar: Int): Boolean = sofar < MAX_RESUMES && (reason == null || reason in setOf(2, 3, 4, 5, 6, 13, 14))

    /**
     * The shell line that watches over a run from outside RGF Setup: when its process is gone and [flag] is still there, RGF Setup is
     * opened again with [openAgain] (once, MainScreen.startLine), then the watcher ends. It ends by itself when the run removes [flag], or after 6 hours.
     */
    fun watcher(pkg: String, openAgain: String, flag: String): String =
        "touch $flag && (trap '' HUP; setsid sh -c 'n=0; while [ -e $flag ] && [ \$n -lt 1440 ]; do sleep 15; n=\$((n+1)); [ -e $flag ] || exit 0; " +
            "if [ -z \"\$(pidof $pkg)\" ]; then rm -f $flag; sleep 5; $openAgain; exit 0; fi; done; rm -f $flag' >/dev/null 2>&1 &)"

    const val RESUME_EXTRA = "rgf_resume"
}
