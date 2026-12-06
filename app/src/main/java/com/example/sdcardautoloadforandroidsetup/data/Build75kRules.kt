package com.example.sdcardautoloadforandroidsetup.data

/**
 * Test 75k-close (RP5 full run 75g): pure rules behind "close every app this run opened" and "update an old Obtainium first".
 * Unit-tested in Build75kTest.
 */
object Build75kRules {

    /** Apps never closed by the end-of-run clean-up, whatever launched them. */
    private val NEVER = setOf("moe.shizuku.privileged.api", "james.dsp", "it.kokoko3k.jdsp4rp5", "com.radikal.gamelauncher")

    private val MONKEY = Regex("""(?:^|[\s;&|])monkey\s+(?:-\S+\s+)*?-p\s+'?([A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z0-9_]+)+)'?""")
    private val AM_START = Regex("""(?:^|[\s;&|])am\s+start\b""")
    private val COMPONENT = Regex("""(?:^|\s)-n\s+'?([A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z0-9_]+)+)/""")

    /** The package a shell [command] launches (`monkey -p PKG` or `am start ... -n PKG/Activity`), or null. */
    fun launchedPackage(command: String): String? {
        MONKEY.find(command)?.let { return it.groupValues[1] }
        if (AM_START.containsMatchIn(command)) COMPONENT.find(command)?.let { return it.groupValues[1] }
        return null
    }

    /**
     * What to force-stop when the run ends: every package [launched] by this run that is a user-installed app ([thirdParty]),
     * minus RGF itself ([self]), [keep] (keepRunning + parked compiles) and the never-close apps. Sorted, stable.
     */
    fun closeList(launched: Set<String>, keep: Set<String>, thirdParty: Set<String>, self: String): List<String> =
        launched.filter { it.isNotBlank() && it != self && it !in keep && it !in NEVER && it in thirdParty }.sorted()

    /** Seconds from a `ps -o ETIME` value ("ss", "mm:ss", "hh:mm:ss", "d-hh:mm:ss"), or null when unreadable. */
    fun etimeSeconds(t: String): Long? {
        val s = t.trim()
        if (s.isEmpty()) return null
        val days = if (s.contains('-')) s.substringBefore('-').toLongOrNull() ?: return null else 0L
        val parts = s.substringAfter('-').split(':').map { it.toLongOrNull() ?: return null }
        if (parts.size !in 1..3) return null
        return days * 86400 + parts.fold(0L) { acc, v -> acc * 60 + v }
    }

    /**
     * 75q safety net (Thor 75p: RetroArch still running after SET UP FINISHED although no recorded launch named it): the packages in
     * `ps -A -o ETIME,NAME` output [ps] whose process started within the last [runAgeSec] seconds (the run's length plus a margin).
     * Sub-processes ("pkg:remote") count as their package.
     */
    fun startedDuringRun(ps: String, runAgeSec: Long): Set<String> = ps.lineSequence().mapNotNull { line ->
        val f = line.trim().split(Regex("\\s+"))
        if (f.size < 2) return@mapNotNull null
        val age = etimeSeconds(f[0]) ?: return@mapNotNull null
        val name = f[1].substringBefore(':')
        if (age <= runAgeSec && name.contains('.')) name else null
    }.toSet()

    /** The closing list: the recorded launches plus [safetyNet] (running, started during the run) limited to [listed] (RGF's app list). */
    fun closeAll(launched: Set<String>, safetyNet: Set<String>, listed: Set<String>, keep: Set<String>, thirdParty: Set<String>, self: String): List<String> =
        closeList(launched + safetyNet.filter { it in listed }, keep, thirdParty, self)

    fun closedLine(closed: List<String>): String =
        "Closed ${closed.size} app${if (closed.size == 1) "" else "s"} after Set Up to free memory: ${closed.joinToString()}"

    /** The plain log line for an old Obtainium that is removed (owner, 3 Dec). */
    fun removedLine(installed: String, tested: List<String>): String =
        "Removed the old Obtainium ${installed.ifEmpty { "unknown" }} (older than the tested ${tested.joinToString()}) and installing the newest fresh: its old app list is not needed, the import replaces it"

    /** True when [installed] is older than every version in [tested] (compared as dotted numbers). Unreadable = false. */
    fun olderThanTested(installed: String, tested: List<String>): Boolean {
        val r = Build72cRules
        val mine = r.versionNumbers(installed) ?: return false
        val known = tested.mapNotNull { r.versionNumbers(it) }
        return known.isNotEmpty() && known.all { r.compareVersionNumbers(mine, it) < 0 }
    }
}
