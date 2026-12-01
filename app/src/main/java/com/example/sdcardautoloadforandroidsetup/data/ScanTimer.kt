package com.example.sdcardautoloadforandroidsetup.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

/**
 * The 2-hour safety timer for Google's install scan (owner, 27 Nov, final build 69). An AlarmManager alarm wakes
 * [ScanTimerReceiver], which writes the setting back directly (WRITE_SECURE_SETTINGS, no connection needed) even when
 * RGF Setup was closed or killed. A restart of the handheld clears alarms, so the receiver also runs at boot.
 *
 * Exact when Android allows it (SCHEDULE_EXACT_ALARM: given by Android 12-13 to apps that declare it; on 14+ RGF Setup
 * asks for it through its own connection with appops, the same way as its other self-grants), else within a 10-minute
 * window. Not covered: a Force stop of RGF Setup (Android then drops its alarms until it is opened again).
 */
object ScanTimer {
    private const val TAG = "GoldenCard"
    private const val REQ = 4207

    private fun intent(c: Context): PendingIntent = PendingIntent.getBroadcast(
        c.applicationContext, REQ, Intent(c.applicationContext, ScanTimerReceiver::class.java).setAction(ScanTimerReceiver.ACTION),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun canExact(am: AlarmManager): Boolean = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()

    /** Sets (or moves) the alarm. Returns a few words for the log about how it was set. */
    fun arm(c: Context, retry: Boolean = false): String {
        val am = c.getSystemService(AlarmManager::class.java) ?: return "no safety timer: no alarm service"
        val now = System.currentTimeMillis()
        val at = ScanTiming.alarmAt(RunRestore.pausedAt(c), now, retry)
        val mins = (at - now + 30_000) / 60_000
        if (!canExact(am) && ShizukuShell.isReady) try {
            ShizukuShell.run("appops set ${c.packageName} SCHEDULE_EXACT_ALARM allow")
            Log.i(TAG, "Safety timer: asked for exact alarms through the connection (" + (if (canExact(am)) "given" else "not given") + ")")
        } catch (e: Exception) { Log.w(TAG, "Safety timer: appops failed: $e") }
        return try {
            if (canExact(am)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent(c))
                "safety timer set: on again within $mins minutes at the latest"
            } else {
                am.setWindow(AlarmManager.RTC_WAKEUP, at, 10 * 60_000L, intent(c))
                "safety timer set: on again within about $mins minutes (not exact on this handheld)"
            }
        } catch (e: Exception) {
            Log.w(TAG, "Safety timer couldn't be set: $e")
            "no safety timer (${e.message ?: e.javaClass.simpleName}): it is put back at the run's end or when RGF Setup is opened"
        }
    }

    fun cancel(c: Context) {
        try { c.getSystemService(AlarmManager::class.java)?.cancel(intent(c)) } catch (_: Exception) {}
    }
}

/** The safety alarm, and the boot after a restart: puts Google's scan back if a pause is still waiting. */
class ScanTimerReceiver : BroadcastReceiver() {
    companion object { const val ACTION = "com.retrogodfox.rgfsetup.SCAN_SAFETY" }

    override fun onReceive(context: Context, intent: Intent) {
        val boot = intent.action == Intent.ACTION_BOOT_COMPLETED
        if (!boot && intent.action != ACTION) return
        val app = context.applicationContext
        val pending = goAsync()
        Thread {
            try {
                val still = RunRestore.scanStillOff(app)
                val now = System.currentTimeMillis()
                if (ScanTiming.timerShouldRestore(still, RunRestore.pausedAt(app), now, boot)) {
                    val r = RunRestore.restoreScan(app, if (boot) "the handheld restarted" else "2-hour safety timer")
                    if (r != null) {
                        RunRestore.note(app, r.first, r.second)
                        if (r.second && !boot) ScanTimer.arm(app, retry = true) // couldn't: try again in 30 minutes
                    }
                } else if (still) ScanTimer.arm(app) // an alarm from an older pause: set it for the latest one
            } catch (e: Throwable) {
                Log.w("GoldenCard", "Scan safety timer: $e")
            } finally { pending.finish() }
        }.start()
    }
}
