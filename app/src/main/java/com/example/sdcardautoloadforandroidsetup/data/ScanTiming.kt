package com.example.sdcardautoloadforandroidsetup.data

/**
 * When Google's install scan is paused and put back (owner-approved, 27 Nov, final build 69). Pure decisions, so they
 * are unit-tested (ScanTimingTest); [RunRestore] does the writing and [ScanTimer] the safety alarm.
 *
 * - Paused only for the install phase: from just before the first install of a run to straight after the LAST one,
 *   before the setup scripts run.
 * - Inside the phase every install makes sure it is still paused (the safety alarm may have put it back on a very long
 *   phase); it is not put back between installs.
 * - An install outside the phase (none today; a later step that installs an app) pauses it for that install only and
 *   puts it back straight after.
 * - The run's end, stop, error, a crash and the next app open still put it back too.
 * - A 2-hour safety alarm puts it back even if RGF Setup was killed; a restart of the handheld puts it back at boot.
 */
object ScanTiming {
    /** The longest the scan stays off after the latest pause. */
    const val SAFETY_MS = 2 * 60 * 60_000L

    /** How soon the alarm tries again when it couldn't put the scan back. */
    const val RETRY_MS = 30 * 60_000L

    /** The alarm is never set for less than this ahead (a pause long ago, a clock moved back). */
    const val MIN_AHEAD_MS = 60_000L

    /** Turn the scan off before an install? Only when the user chose it, there is a connection and it isn't off yet. */
    fun pauseBeforeInstall(skipScan: Boolean, connected: Boolean, alreadyPaused: Boolean): Boolean =
        skipScan && connected && !alreadyPaused

    /**
     * Put it back straight after one install? Only outside the install phase, and only when that install was the one
     * that paused it (a pause still pending from somewhere else is left to its own restore).
     */
    fun restoreAfterInstall(inInstallPhase: Boolean, pausedForThisInstall: Boolean): Boolean =
        !inInstallPhase && pausedForThisInstall

    /** Put it back at the end of the install phase? Whenever it is still off: before the setup scripts. */
    fun restoreAtPhaseEnd(stillPaused: Boolean): Boolean = stillPaused

    /** When the safety alarm should go off for a pause that began at [pausedAt] (ms since 1970), given [now]. */
    fun alarmAt(pausedAt: Long, now: Long, retry: Boolean = false): Long {
        if (retry) return now + RETRY_MS
        val due = (if (pausedAt <= 0L || pausedAt > now) now else pausedAt) + SAFETY_MS
        return maxOf(due, now + MIN_AHEAD_MS)
    }

    /**
     * Should the safety alarm (or a boot) put the scan back now? A boot always does when it is still off (no run lives
     * through a restart); the alarm does once 2 hours have passed since the latest pause (an earlier alarm left over
     * from an older pause sets itself again instead). A pause time in the future (clock moved back) counts as due.
     */
    fun timerShouldRestore(stillPaused: Boolean, pausedAt: Long, now: Long, boot: Boolean): Boolean = when {
        !stillPaused -> false
        boot -> true
        pausedAt <= 0L || pausedAt > now -> true
        else -> now - pausedAt >= SAFETY_MS - MIN_AHEAD_MS
    }
}
