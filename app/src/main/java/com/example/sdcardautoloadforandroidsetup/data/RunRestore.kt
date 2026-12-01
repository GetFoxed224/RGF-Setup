package com.example.sdcardautoloadforandroidsetup.data

import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log
import androidx.core.content.edit

/**
 * The one system change a run makes for its own length, and how it is always put back (review of test 68, finding 3):
 *
 * - "Skip Google's scan": global verifier_verify_adb_installs is set to 0 for the INSTALLS only (owner, 27 Nov, final 69:
 *   see [ScanTiming]). The value it had is kept in prefs ("scan_was") and put back straight after the run's last install,
 *   before the setup scripts; also at the run's end, stop or error, at the next app start, from the crash handler, and by
 *   a 2-hour safety alarm ([ScanTimer]) that works even if RGF Setup was killed. An install later on pauses it again for
 *   that install only.
 *   To put it back with NO connection (a dropped Wireless debugging is the usual reason a run stops), RGF Setup grants
 *   itself WRITE_SECURE_SETTINGS through its own connection the first time it has one, then writes the one key with
 *   [Settings.Global.putString]. The shell command stays as the fallback.
 *   WRITE_SECURE_SETTINGS is used for verifier_verify_adb_installs ONLY. RGF Setup must never write adb_wifi_enabled,
 *   development_settings_enabled or any other developer setting.
 *
 * - Wi-Fi high-performance mode was dropped in build 70 (refused on every handheld: uid 2000); see [clearOldWifiMark].
 */
object RunRestore {
    private const val TAG = "GoldenCard"
    private const val PREFS = "golden_card"
    private const val SCAN_KEY = "verifier_verify_adb_installs"
    private const val PERM = "android.permission.WRITE_SECURE_SETTINGS"
    private val lock = Any()

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** App start tries the grant once per process (a run's pauseScan tries again). */
    @Volatile var grantTried = false

    fun hasSecureGrant(c: Context): Boolean = c.checkSelfPermission(PERM) == PackageManager.PERMISSION_GRANTED


    /**
     * Grants RGF Setup WRITE_SECURE_SETTINGS through its own connection, once. Null when it holds it (now or before),
     * else why not. Never runs without a connection.
     */
    fun ensureSecureGrant(c: Context): String? {
        if (hasSecureGrant(c)) return null
        if (!ShizukuShell.isReady) return "no connection to this handheld yet"
        return try {
            val r = ShizukuShell.run("pm grant ${c.packageName} $PERM")
            if (hasSecureGrant(c)) { Log.i(TAG, "Granted RGF Setup the secure-settings permission (used for Google's scan setting only)"); null }
            else "pm grant answered: " + (r.err.ifBlank { r.text.trim() }.ifBlank { "exit ${r.code}" }).take(160)
        } catch (e: Exception) { "pm grant failed: ${e.message ?: e.javaClass.simpleName}" }
    }

    /** What the scan setting reads now ("null" when unset). */
    private fun scanNow(c: Context): String = try { Settings.Global.getString(c.contentResolver, SCAN_KEY) ?: "null" } catch (_: Exception) { "?" }

    /**
     * Where a log line from outside a run's own code goes (the safety alarm firing while RGF Setup is open). Set by the
     * screen's ViewModel; when null the line is kept in prefs ("scan_note") and logged at the next app start.
     */
    @Volatile var logSink: ((String, Boolean) -> Unit)? = null

    /** Logs [line] in the app's log if it is open, else keeps it for the next start. */
    fun note(c: Context, line: String, error: Boolean) {
        Log.i(TAG, line)
        val sink = logSink
        if (sink != null) try { sink(line, error); return } catch (_: Exception) {}
        try { prefs(c).edit().putString("scan_note", (if (error) "!" else " ") + line).commit() } catch (_: Exception) {}
    }

    /** A line kept by [note] while the app wasn't open (and whether it was an error), removed once read. */
    fun takeNote(c: Context): Pair<String, Boolean>? {
        val p = prefs(c)
        val s = p.getString("scan_note", null) ?: return null
        p.edit().remove("scan_note").commit()
        return s.drop(1) to s.startsWith("!")
    }

    /**
     * Turns Google's scan off for [forWhat] ("the installs", "installing X"), if it isn't already. Needs the connection
     * and WRITE_SECURE_SETTINGS (granted here through the connection): without the permission it is NOT paused, since
     * it couldn't be put back by itself. Arms the 2-hour safety alarm. Returns the line to log and whether it is an
     * error, or null when it was already paused.
     */
    fun pauseScan(c: Context, forWhat: String): Pair<String, Boolean>? = synchronized(lock) {
        val p = prefs(c)
        if (p.contains("scan_was")) {
            // Already off (a cut-off pause): the safety alarm starts again from now.
            p.edit().putLong("scan_paused_at", System.currentTimeMillis()).commit()
            ScanTimer.arm(c)
            return null
        }
        if (!ShizukuShell.isReady) return "Google's scan stays on for $forWhat: no connection to this handheld" to true
        ensureSecureGrant(c)?.let { why ->
            return "Google's scan stays on for $forWhat: RGF Setup couldn't get the permission to put it back by itself ($why)" to true
        }
        return try {
            val was = String(ShizukuShell.run("settings get global $SCAN_KEY").out).trim().ifEmpty { "null" }
            // Marked first: a crash right after the change must still put it back.
            p.edit().putString("scan_was", was).putLong("scan_paused_at", System.currentTimeMillis()).commit()
            ShizukuShell.run("settings put global $SCAN_KEY 0")
            val timer = ScanTimer.arm(c)
            "Google's scan of installed apps paused for $forWhat, as you chose (it's turned back on straight after; $timer)" to false
        } catch (e: Exception) {
            "Couldn't pause Google's scan for $forWhat (${e.message ?: e.javaClass.simpleName}): an install it flags waits for your tap" to true
        }
    }

    /** When the current pause began (ms since 1970), or 0. */
    fun pausedAt(c: Context): Long = prefs(c).getLong("scan_paused_at", 0L)

    /**
     * Puts Google's scan back if a run turned it off; [whenText] says why now ("after the last install", "run ended",
     * "2-hour safety timer"). Returns null when there was nothing to do, else the line to log (and whether it is an
     * error). Works with no connection once the permission was granted.
     */
    fun restoreScan(c: Context, whenText: String = ""): Pair<String, Boolean>? = synchronized(lock) {
        val p = prefs(c)
        val was = p.getString("scan_was", null) ?: return null
        val want = if (was == "null") null else was
        fun back(): Boolean = scanNow(c) == (want ?: "null")
        var how = ""
        if (hasSecureGrant(c)) try {
            Settings.Global.putString(c.contentResolver, SCAN_KEY, want)
            if (back()) how = "directly"
        } catch (e: Exception) { Log.w(TAG, "Scan restore (direct) failed: $e") }
        if (how.isEmpty() && ShizukuShell.isReady) try {
            ShizukuShell.run(if (want == null) "settings delete global $SCAN_KEY" else "settings put global $SCAN_KEY $want")
            if (back()) how = "through the connection"
        } catch (e: Exception) { Log.w(TAG, "Scan restore (shell) failed: $e") }
        val why = if (whenText.isBlank()) "" else " ($whenText)"
        if (how.isNotEmpty()) {
            p.edit().remove("scan_was").remove("scan_paused_at").commit()
            ScanTimer.cancel(c)
            "Google's scan of installed apps is back on$why" to false
        } else "Google's scan is still off$why: it is turned back on as soon as RGF Setup is opened, or by its 2-hour safety timer" to true
    }

    /** True while a run's pause of the scan is waiting to be put back. */
    fun scanStillOff(c: Context): Boolean = prefs(c).contains("scan_was")

    /**
     * Run 69 (fix 11): Wi-Fi high-performance mode is gone (every handheld refused it: uid 2000 has no access to
     * force-hi-perf-mode). Build 69 could only have left its mark in prefs, never the mode itself: the mark is cleared
     * silently, with no shell command and no log line.
     */
    fun clearOldWifiMark(c: Context) {
        val p = prefs(c)
        if (p.contains("wifi_hiperf_on") || p.contains("wifi_hiperf_boot")) p.edit { remove("wifi_hiperf_on"); remove("wifi_hiperf_boot") }
    }

    /**
     * Crash handler: put the scan back as far as possible (directly when the permission is held), then hand the crash on.
     * The next app start finishes anything left.
     */
    fun installCrashHandler(c: Context) {
        val app = c.applicationContext
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        if (prev is Handler) return
        Thread.setDefaultUncaughtExceptionHandler(Handler(app, prev))
    }

    private class Handler(val app: Context, val prev: Thread.UncaughtExceptionHandler?) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(t: Thread, e: Throwable) {
            try {
                Log.e(TAG, "RGF Setup crashed: putting Google's scan back", e)
                val worker = Thread {
                    try { restoreScan(app)?.let { Log.i(TAG, "Crash: " + it.first) } } catch (_: Throwable) {}
                }
                worker.isDaemon = true
                worker.start()
                worker.join(4_000)
            } catch (_: Throwable) {}
            prev?.uncaughtException(t, e)
        }
    }
}
