package com.example.sdcardautoloadforandroidsetup.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import java.lang.ref.WeakReference

/**
 * Keeps Golden Card's process going while a run has other apps in front, with a quiet notification that
 * names the step and has a Stop button. It does no work itself, and nothing here can end a run: if Android
 * refuses the service (started from the background, time limit used up), the run carries on without it.
 */
class RunService : Service() {

    companion object {
        private const val TAG = "GoldenCardRun"
        private const val CHANNEL = "run"
        private const val NOTIFY_ID = 7301
        private const val ACTION_STOP_RUN = "com.retrogodfox.rgfsetup.STOP_RUN"
        private const val UPDATE_MS = 700L

        @Volatile private var current: WeakReference<RunService>? = null
        @Volatile private var line = ""
        private val main = Handler(Looper.getMainLooper())
        // 76u: a flag instead of Handler.hasCallbacks (Android 10+), so the RP2+ (Android 9) runs this too.
        private val pending = java.util.concurrent.atomic.AtomicBoolean(false)
        private val post = Runnable { pending.set(false); current?.get()?.show() }

        /** Starts the service (call it while Golden Card is on screen). Safe from any thread. */
        fun start(context: Context, text: String) {
            line = text
            try {
                val app = context.applicationContext
                // Plain startService: unlike startForegroundService, a refused or late start can't crash the app.
                app.startService(Intent(app, RunService::class.java))
            } catch (e: Exception) {
                android.util.Log.i(TAG, "Run service not started: $e")
            }
        }

        /** Changes the notification's text. Frequent calls (download progress) are grouped. Safe from any thread. */
        fun update(text: String) {
            if (text == line) return
            line = text
            if (current?.get() == null || !pending.compareAndSet(false, true)) return
            main.postDelayed(post, UPDATE_MS)
        }

        /** Ends the service and takes its notification away. Does nothing if it isn't running. */
        fun stop(context: Context) {
            main.removeCallbacks(post)
            pending.set(false)
            try {
                val app = context.applicationContext
                app.stopService(Intent(app, RunService::class.java))
            } catch (e: Exception) {
                android.util.Log.i(TAG, "Run service not stopped: $e")
            }
        }
    }

    private var inForeground = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_RUN) {
            RunControl.requestStop()
            if (inForeground) {
                line = "Stopping after the current step"
                show()
            } else stopSelf() // a button left over from a process that has gone: nothing is running
            return START_NOT_STICKY
        }
        try {
            manager().createNotificationChannel(
                NotificationChannel(CHANNEL, com.example.sdcardautoloadforandroidsetup.ui.Phrases.translate(this, "Set Up in progress"), NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) }
            )
            ServiceCompat.startForeground(this, NOTIFY_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            inForeground = true
            current = WeakReference(this)
        } catch (e: Exception) {
            android.util.Log.i(TAG, "Run service refused: $e")
            stopSelf()
        }
        return START_NOT_STICKY
    }

    // Android 15: a data sync service may run 6 hours a day. Without it Android froze RGF Setup once an emulator was in
    // front (RG557, 26 Nov), so the run is stopped cleanly instead (review finding 30): "stopped part-way", Continue works.
    override fun onTimeout(startId: Int) = timedOut()
    override fun onTimeout(startId: Int, fgsType: Int) = timedOut()

    private fun timedOut() {
        android.util.Log.e(TAG, "Run notification ended by Android (6-hour daily limit): stopping the run cleanly")
        RunControl.requestStop("Android ended the run notification (its 6-hour daily limit), so Set Up stopped cleanly. Answer Yes to Carry on where you left off later")
        quit()
    }

    private fun quit() {
        current = null
        inForeground = false
        try { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) } catch (_: Exception) {}
        stopSelf()
    }

    override fun onDestroy() {
        if (current?.get() === this) current = null
        inForeground = false
        main.removeCallbacks(post)
        super.onDestroy()
    }

    private fun manager() = getSystemService(NOTIFICATION_SERVICE) as NotificationManager

    private fun show() {
        if (!inForeground) return
        try { manager().notify(NOTIFY_ID, notification()) } catch (_: Exception) {}
    }

    private fun notification(): Notification {
        val step = line.ifBlank { "working" }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val stop = PendingIntent.getService(this, 1, Intent(this, RunService::class.java).setAction(ACTION_STOP_RUN), flags)
        val open = packageManager.getLaunchIntentForPackage(packageName)?.let { PendingIntent.getActivity(this, 2, it, flags) }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle(com.example.sdcardautoloadforandroidsetup.ui.Phrases.translate(this, "RGF Setup is setting up: $step"))
            .setStyle(NotificationCompat.BigTextStyle().bigText(com.example.sdcardautoloadforandroidsetup.ui.Phrases.translate(this, step)))
            .setContentIntent(open)
            .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, com.example.sdcardautoloadforandroidsetup.ui.Phrases.translate(this, "Stop"), stop)
            .build()
    }
}
