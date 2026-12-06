package com.example.sdcardautoloadforandroidsetup.data

/**
 * Test 75l (owner, 3 Dec): iiSU is never set up inside a full Set Up run. Its ROM indexing takes 10+ minutes on a big card, so it
 * gets its own run (Apps tab > iiSU > Set up, or the test hook only:com.iisulauncher), which stays with iiSU until its own log says
 * the indexing ended (or its screen moved past Asset Prep), with a 45-minute safety cap. Pure rules, no device calls.
 */
object Build75lRules {
    const val IISU_PKG = "com.iisulauncher"
    const val IISU_OWN_CAP_MS = 45 * 60_000L
    const val IISU_OWN_POLL_MS = 15_000L
    const val IISU_OWN_HEARTBEAT_MS = 60_000L
    /** The walk's own total cap (the wait inside it is longer than the old 40 minutes). */
    const val IISU_OWN_WALK_CAP_MS = 90 * 60_000L

    const val IISU_SKIP_LINE = "iiSU: its setup is skipped in a full run (its game indexing takes too long); it gets its own run"
    const val IISU_SKIP_TODO = "Set up iiSU on its own: Apps tab > iiSU > Set up"
    const val IISU_CAP_LINE = "iiSU was still indexing after 45 minutes, so RGF Setup closed it. Open iiSU again to carry on, or run its own Set Up again"

    /** An iiSU run: iiSU is the only app in it. */
    fun isIisuOwnRun(only: Set<String>?): Boolean = only != null && only.size == 1 && only.contains(IISU_PKG)

    /** iiSU's setup is left out of every run except its own (a full run has [only] = null). */
    fun skipIisuHere(pkg: String, only: Set<String>?): Boolean = pkg == IISU_PKG && !isIisuOwnRun(only)

    private val END = Regex("""AssetPrep phase end phase=IndexingRoms durationMs=(\d+)""")
    private val START = Regex("""AssetPrep phase start phase=IndexingRoms""")

    /** How many "phase end ... IndexingRoms" lines iiSU's log (logcat -d -s OnboardingPrep:I) has. Read before the wait as the baseline. */
    fun iisuEndCount(logcat: String): Int = END.findAll(logcat).count()

    /**
     * The indexing's duration in ms when this run's indexing ended: more end lines than at the start of the wait, and the last end
     * line comes after the last start line (an older run's pair in the log buffer never counts). Null = not ended.
     */
    fun iisuIndexDone(logcat: String, endsBefore: Int): Long? {
        val ends = END.findAll(logcat).toList()
        if (ends.size <= endsBefore) return null
        val last = ends.last()
        val lastStart = START.findAll(logcat).lastOrNull()
        if (lastStart != null && lastStart.range.first > last.range.first) return null
        return last.groupValues[1].toLongOrNull()
    }

    /** What an iiSU run's wait does next: "done" (end marker), "gone" (process missing on 2 reads), "cap" (45 min), else "wait". */
    fun ownRunVerdict(totalMs: Long, alive: Boolean, ended: Boolean): String = when {
        ended -> "done"
        !alive -> "gone"
        totalMs >= IISU_OWN_CAP_MS -> "cap"
        else -> "wait"
    }
}
