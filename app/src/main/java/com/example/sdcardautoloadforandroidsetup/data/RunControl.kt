package com.example.sdcardautoloadforandroidsetup.data

/** The user's "stop" for the run in progress; looked at between steps. */
object RunControl {
    @Volatile
    private var stop = false

    /** The script on screen made no progress for too long: only it is given up (every wait and loop that checks [stopRequested] ends). */
    @Volatile
    var skipScript = false

    val stopRequested: Boolean get() = stop || skipScript

    /** Why the run was stopped when it wasn't the user (Android ended the run notification: review finding 30); null = by the user. */
    @Volatile
    var stopReason: String? = null

    fun requestStop(reason: String? = null) { if (reason != null) stopReason = reason; stop = true }
    fun reset() { stop = false; skipScript = false; stopReason = null }
}
