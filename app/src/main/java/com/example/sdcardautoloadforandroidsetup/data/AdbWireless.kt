package com.example.sdcardautoloadforandroidsetup.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import io.github.muntashirakon.adb.AdbPairingRequiredException
import io.github.muntashirakon.adb.AdbStream
import io.github.muntashirakon.adb.android.AdbMdns
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Date
import kotlin.concurrent.thread

/**
 * The second way to get ADB-level rights (after Shizuku): Golden Card pairs with this handheld's
 * own Wireless debugging once, then connects to its adbd over TLS and runs shell commands itself.
 * Android 11+ only. The key and certificate stay in the app's private storage; the pairing code
 * is never logged or stored; only this device's own adbd is used (mDNS answers are matched to
 * this device's own addresses by libadb).
 */
object AdbWireless {
    private const val TAG = "GoldenCardAdb"
    private const val CHANNEL = "adb_pairing"
    private const val NOTIFY_ID = 4243
    const val ACTION_CODE = "com.retrogodfox.rgfsetup.ADB_PAIR_CODE"
    const val ACTION_STOP = "com.retrogodfox.rgfsetup.ADB_PAIR_STOP"
    const val KEY_CODE = "pairing_code"

    enum class Status { UNSUPPORTED, NOT_PAIRED, GUIDING, PAIRING, CONNECTING, CONNECTED, NOT_CONNECTED }

    data class State(val status: Status, val message: String = "")

    private val _state = MutableStateFlow(State(Status.NOT_PAIRED))
    val state: StateFlow<State> = _state.asStateFlow()

    @Volatile private var appContext: Context? = null
    @Volatile private var manager: Manager? = null
    @Volatile private var pairingPort = -1
    @Volatile private var pairingHost: String? = null
    private var mdns: AdbMdns? = null
    @Volatile private var guiding = false
    private val connectLock = Any()

    val supported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
    /** Kept by connect() and run(); libadb's own isConnected waits on its connect lock, so it is never asked. */
    @Volatile private var connected = false
    /** GammaOS fork: connected to GammaOS's own root adbd on 127.0.0.1:5555 (no pairing), not to Wireless debugging. */
    @Volatile var viaGammaOs = false
        private set
    /**
     * Test 75i: live, not just the remembered flag: Wireless debugging switched off (reboot, Wi-Fi change) ends it at once.
     * GammaOS's own 5555 adbd doesn't use that switch, so it stays connected with it off.
     */
    val isConnected: Boolean get() = connected && (viaGammaOs || wifiDebuggingOn())
    private fun wifiDebuggingOn(): Boolean = try { appContext?.let { Settings.Global.getInt(it.contentResolver, "adb_wifi_enabled", 1) == 1 } ?: true } catch (_: Exception) { true }

    /**
     * Test 75i: checks the remembered connection against the handheld now (the Wireless debugging switch, then adbd's port)
     * and forgets it when it is gone, so the Access page and the routing never claim a connection that has dropped.
     * Blocking for a moment (a socket test): not on the main thread. True while still connected.
     */
    fun recheck(): Boolean {
        if (!connected) return false
        val c = appContext
        val m = manager
        // GammaOS's 5555 connection: only its own port counts (no Wireless debugging switch, no saved port file).
        val off = !viaGammaOs && !wifiDebuggingOn()
        val portDead = !off && (if (viaGammaOs) !open(GammaOs.ADB_PORT)
            else c != null && try { !open(portFile(c).readText().trim().toInt()) } catch (_: Exception) { false })
        if ((off || portDead) && m != null) lost(m)
        return connected && !off && !portDead
    }
    private val connecting = java.util.concurrent.atomic.AtomicBoolean(false)
    @Volatile private var lastAttempt = 0L
    private const val RETRY_MS = 45_000L

    /** Keys and the "paired" mark live where Android's backup and device transfer never reach. */
    private fun adbDir(c: Context) = File(c.noBackupFilesDir, "adb").apply { mkdirs() }
    private fun setPaired(c: Context, on: Boolean) { try { val f = File(adbDir(c), "paired"); if (on) f.writeText("1") else f.delete() } catch (_: Exception) {} }
    fun isPaired(c: Context? = appContext): Boolean = c != null && File(c.noBackupFilesDir, "adb/paired").isFile

    /** Called once at app start (by [AdbWirelessInit]); reconnects in the background if paired before. */
    fun init(context: Context) {
        val c = context.applicationContext
        if (appContext != null) return
        appContext = c
        if (!supported) { _state.value = State(Status.UNSUPPORTED, "Needs Android 11 or newer"); return }
        if (GammaOs.openAdb) { _state.value = State(Status.CONNECTING, "Connecting to GammaOS…"); reconnectAsync(force = true); return }
        if (isPaired(c)) { _state.value = State(Status.NOT_CONNECTED, "Paired. Turn on Wireless debugging to connect"); reconnectAsync() }
    }

    private fun mgr(): Manager? {
        val c = appContext ?: return null
        manager?.let { return it }
        return synchronized(this) { manager ?: try { Manager(c).also { manager = it } } catch (e: Exception) { Log.w(TAG, "keys: $e"); null } }
    }

    /** Connects to the paired adbd (port found by mDNS). True if connected. Blocking: call off the main thread. */
    @RequiresApi(Build.VERSION_CODES.R)
    fun connect(timeoutMs: Long = 12_000): Boolean {
        val c = appContext ?: return false
        val m = mgr() ?: return false
        synchronized(connectLock) {
            if (isConnected) return true
            lastAttempt = System.currentTimeMillis()
            _state.value = State(Status.CONNECTING, "Connecting to Wireless debugging…")
            return try {
                // GammaOS fork (owner OK, 29 Nov): GammaOS's adbd is root, asks for no key and listens on 5555. Tried first.
                if (GammaOs.openAdb && open(GammaOs.ADB_PORT) && tryPort(m, GammaOs.ADB_PORT)) {
                    connected = true; viaGammaOs = true
                    _state.value = State(Status.CONNECTED, if (GammaOs.isCore) "Connected to GammaOS (no pairing needed)" else "Connected to GammaOS (root, no pairing needed)")
                    Log.i(TAG, "connected to GammaOS adb on ${GammaOs.ADB_PORT}")
                    return true
                }
                viaGammaOs = false
                val ok = connectKnown(c, m) || connectFound(c, m, timeoutMs)
                connected = ok
                if (ok) {
                    setPaired(c, true)
                    _state.value = State(Status.CONNECTED, "Connected through Wireless debugging")
                    Log.i(TAG, "connected")
                } else _state.value = State(Status.NOT_CONNECTED, "Couldn't connect. Is Wireless debugging on?")
                ok
            } catch (e: AdbPairingRequiredException) {
                setPaired(c, false)
                _state.value = State(Status.NOT_PAIRED, "Pair again: this handheld forgot RGF Setup")
                false
            } catch (e: Throwable) {
                Log.i(TAG, "connect: ${e.javaClass.simpleName}")
                _state.value = State(if (isPaired(c)) Status.NOT_CONNECTED else Status.NOT_PAIRED,
                    if (isPaired(c)) "Turn on Wireless debugging (Wi-Fi on) to connect" else "Not paired yet")
                false
            }
        }
    }

    private fun portFile(c: Context) = File(adbDir(c), "port")

    /** One port on this device. True if Golden Card is now connected to adbd there. */
    private fun tryPort(m: Manager, port: Int): Boolean = try {
        m.setTimeout(6, java.util.concurrent.TimeUnit.SECONDS)
        m.connect("127.0.0.1", port) || m.isConnected
    } catch (e: AdbPairingRequiredException) { throw e } catch (e: Throwable) {
        Log.i(TAG, "port didn't answer as adb: ${e.javaClass.simpleName}")
        try { m.disconnect() } catch (_: Throwable) {}
        false
    }

    /** The port that worked last time: it stays the same until Wireless debugging is switched off or the handheld restarts. */
    private fun connectKnown(c: Context, m: Manager): Boolean {
        val port = try { portFile(c).readText().trim().toInt() } catch (_: Exception) { return false }
        return open(port) && try { tryPort(m, port) } catch (_: AdbPairingRequiredException) { false }
    }

    /**
     * Finds adbd's port. Android announces it by mDNS, but its discovery service shuts down when idle and
     * the announcement is lost (Retroid Pocket Mini V2, 24 Nov), so the ports adbd can use are also
     * looked through, on this device only.
     */
    private fun connectFound(c: Context, m: Manager, timeoutMs: Long): Boolean {
        val found = java.util.concurrent.LinkedBlockingQueue<Int>()
        val dns = try { AdbMdns(c, AdbMdns.SERVICE_TYPE_TLS_CONNECT) { _, port -> if (port > 0) found.offer(port) }.also { it.start() } } catch (_: Throwable) { null }
        val first = try { found.poll(minOf(timeoutMs, 3_000L), java.util.concurrent.TimeUnit.MILLISECONDS) } finally { try { dns?.stop() } catch (_: Throwable) {} }
        val ports = listOfNotNull(first) + (if (first != null && open(first)) emptyList() else scan())
        for (port in ports.distinct()) if (tryPort(m, port)) {
            try { portFile(c).writeText(port.toString()) } catch (_: Exception) {}
            return true
        }
        return false
    }

    private fun open(port: Int): Boolean = try {
        java.net.Socket().use { it.connect(java.net.InetSocketAddress("127.0.0.1", port), 300); true }
    } catch (_: Exception) { false }

    /** Ports open on this device in the range Android picks adbd's port from. */
    private fun scan(): List<Int> {
        val hits = java.util.concurrent.ConcurrentLinkedQueue<Int>()
        val next = java.util.concurrent.atomic.AtomicInteger(30_000)
        (1..24).map {
            thread(isDaemon = true, name = "adb-port") {
                while (true) { val p = next.getAndIncrement(); if (p > 61_000) break; if (open(p)) hits.add(p) }
            }
        }.forEach { it.join(30_000) }
        return hits.sorted().also { Log.i(TAG, "looked for the connection: ${it.size} open port(s)") }
    }

    /** The connection broke: forget it, so the next command or check reconnects. */
    private fun lost(m: Manager) {
        connected = false
        if (viaGammaOs) {
            viaGammaOs = false; lastAttempt = 0L
            try { m.disconnect() } catch (_: Throwable) {}
            _state.value = State(Status.NOT_CONNECTED, "GammaOS connection lost. Press Connect")
            return
        }
        lastAttempt = 0L
        try { m.disconnect() } catch (_: Throwable) {}
        _state.value = State(Status.NOT_CONNECTED, "Paired. Turn on Wireless debugging to connect")
    }

    /** One attempt at a time, and (unless [force]d by the user) not more often than [RETRY_MS]. Never blocks. */
    fun reconnectAsync(force: Boolean = false) {
        if (!supported || isConnected) return
        if (!force && System.currentTimeMillis() - lastAttempt < RETRY_MS) return
        if (!connecting.compareAndSet(false, true)) return
        thread(isDaemon = true, name = "adb-reconnect") {
            try { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) connect() } finally { connecting.set(false) }
        }
    }

    // ---------------- Pairing guide ----------------

    /** 26 Dec: the pairing steps in the handheld's language (ui/Phrases); the log stays English. */
    private fun say(c: Context, text: String): String = com.example.sdcardautoloadforandroidsetup.ui.Phrases.translate(c, text)

    private fun devOptionsOn(c: Context) =
        Settings.Global.getInt(c.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
    /**
     * Android switched Wireless debugging off mid-run (it does when Wi-Fi changes band): a notification asks for it to be
     * turned on again, with a button to Developer options. [show] false takes it away.
     */
    fun turnBackOnNote(c: Context, show: Boolean) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!show) { nm.cancel(BACK_ON_ID); return }
        nm.createNotificationChannel(NotificationChannel(CHANNEL, say(c, "Wireless debugging pairing"), NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(c, 4, wirelessDebuggingIntent(c),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        nm.notify(BACK_ON_ID, NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(say(c, "Wireless debugging turned off"))
            .setContentText(say(c, "Settings > System > Developer options > Wireless debugging > On. Set Up waits and carries on"))
            .setStyle(NotificationCompat.BigTextStyle().bigText(say(c, Build72cRules.WD_OFF_STEPS))) // 72o (review H6): the exact taps
            .setColor(0xFFD4A017.toInt()).setPriority(NotificationCompat.PRIORITY_MAX).setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setOnlyAlertOnce(true).setOngoing(true)
            .addAction(0, say(c, "Open Developer options"), PendingIntent.getActivity(c, 5, settingsIntent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            .addAction(0, say(c, "Open Wireless debugging"), open).setContentIntent(open).build())
    }

    private const val BACK_ON_ID = 7702

    fun wirelessDebuggingOn(c: Context) =
        try { Settings.Global.getInt(c.contentResolver, "adb_wifi_enabled", 0) == 1 } catch (_: Exception) { false }

    /**
     * Starts the guide: a notification that says the next thing to do (Developer options, Wireless
     * debugging, then "Pair device with pairing code"), with a reply box for the code, so the user
     * never has to leave the pairing dialog. Updates itself every 2 s until paired or stopped.
     */
    @RequiresApi(Build.VERSION_CODES.R)
    fun startGuide(context: Context) {
        init(context)
        val c = appContext ?: return
        // "Show steps" again: post it again (it alerts) and keep it a foreground notification.
        if (guiding) { lastStep = -1; updateGuide(c); PairGuideService.start(context); return }
        guiding = true
        _state.value = State(Status.GUIDING, "Follow the notification")
        lastStep = -1
        updateGuide(c)
        // Started from the Access page (on screen): the guide's notification becomes a foreground one, which
        // Android lists first and expanded (Portal: it was collapsed under "Wireless debugging connected").
        PairGuideService.start(context)
        startPairingDiscovery(c)
        thread(isDaemon = true, name = "adb-guide") {
            while (guiding) {
                updateGuide(c)
                Thread.sleep(2_000)
            }
        }
    }

    fun stopGuide() {
        guiding = false
        try { mdns?.stop() } catch (_: Exception) {}
        mdns = null
        appContext?.let { PairGuideService.stop(it); (it.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(NOTIFY_ID) }
        if (_state.value.status == Status.GUIDING) _state.value = State(Status.NOT_PAIRED, "")
    }

    private fun startPairingDiscovery(c: Context) {
        try { mdns?.stop() } catch (_: Exception) {}
        mdns = AdbMdns(c, AdbMdns.SERVICE_TYPE_TLS_PAIRING) { host, port ->
            pairingHost = host?.hostAddress; pairingPort = port
        }.also { it.start() }
    }

    /**
     * Settings pages for the guide. Developer options opens with Wireless debugging highlighted (":settings:fragment_args_key";
     * ignored where not supported), so it isn't hunted for at the top of a long list (Konkr, 27 Nov).
     */
    fun settingsIntent(action: String): Intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).apply {
        if (action == Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS) {
            putExtra(":settings:fragment_args_key", "toggle_adb_wireless")
            putExtra(":settings:show_fragment_args", android.os.Bundle().apply { putString(":settings:fragment_args_key", "toggle_adb_wireless") })
        }
    }

    private const val WIRELESS_FRAGMENT = "com.android.settings.development.WirelessDebuggingFragment"

    /**
     * The Wireless debugging page itself (its switch and "Pair device with pairing code"), for steps 2 and 3. Tries, in
     * order: an exported Settings activity for that page (found by name: AOSP or an OEM's own), the page the Wireless
     * debugging quick-settings tile opens on a long press, then Developer options with ":settings:show_fragment"
     * (honoured by some builds) and the Wireless debugging row highlighted (always opens). Each is resolved first,
     * so this never fails to open Settings. Only opens a page: it never switches anything on.
     */
    fun wirelessDebuggingIntent(c: Context): Intent {
        val pm = c.packageManager
        val settingsPkg = "com.android.settings"
        fun ok(i: Intent) = try { i.resolveActivity(pm) != null } catch (_: Exception) { false }
        try {
            @Suppress("DEPRECATION")
            val acts = pm.getPackageInfo(settingsPkg, android.content.pm.PackageManager.GET_ACTIVITIES).activities.orEmpty()
            acts.firstOrNull { it.exported && it.enabled && it.permission == null && it.name.contains("WirelessDebugging", ignoreCase = true) }?.let { a ->
                val i = Intent().setClassName(settingsPkg, a.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (ok(i)) return i
            }
        } catch (_: Exception) {}
        try {
            val tile = android.content.ComponentName(settingsPkg, "$settingsPkg.development.qstile.DevelopmentTiles\$WirelessDebugging")
            val i = Intent("android.service.quicksettings.action.QS_TILE_PREFERENCES").setPackage(settingsPkg)
                .putExtra(Intent.EXTRA_COMPONENT_NAME, tile).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            @Suppress("DEPRECATION")
            // AOSP 13 (Portal): QS_TILE_PREFERENCES is taken by Settings$DevelopmentSettingsDashboardActivity, whose fragment
            // opens WirelessDebuggingFragment when EXTRA_COMPONENT_NAME is the Wireless debugging tile
            // (DevelopmentSettingsDashboardFragment.handleQsTileLongPressActionIfAny). Test 61 left it out by its name.
            val all = pm.queryIntentActivities(i, 0).filter { it.activityInfo.exported && it.activityInfo.permission == null }
            val target = all.firstOrNull { it.activityInfo.name.contains("Wireless", true) || it.activityInfo.name.contains("Adb", true) }
                ?: all.firstOrNull { it.activityInfo.name.contains("Development", true) } ?: all.firstOrNull()
            // 76y90 (RG DDS, Android 15): that dashboard stays under the Wireless debugging page and opens it again on
            // every swipe back, so the user is stuck for many swipes. NO_HISTORY finishes the dashboard once the page is
            // on top, so one back returns to RGF.
            if (target != null) return i.setClassName(settingsPkg, target.activityInfo.name).addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY)
        } catch (_: Exception) {}
        return settingsIntent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
            putExtra(":settings:show_fragment", WIRELESS_FRAGMENT)
        }
    }

    /** Where the user is in pairing: 1 = Developer options off, 2 = Wireless debugging off, 3 = pair with the code. */
    fun guideStep(c: Context): Int = when { !devOptionsOn(c) -> 1; !wirelessDebuggingOn(c) -> 2; else -> 3 }

    private var lastStep = -1
    private var lastNote = ""

    /** The guide's latest notification, for [PairGuideService] to show as its foreground notification. */
    @Volatile internal var guideNote: android.app.Notification? = null
    internal const val GUIDE_ID = NOTIFY_ID

    private fun updateGuide(c: Context, note: String = "") {
        val step = when {
            !devOptionsOn(c) -> 1
            !wirelessDebuggingOn(c) -> 2
            else -> 3
        }
        if (step == lastStep && note == lastNote) return
        lastStep = step; lastNote = note
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL, say(c, "Wireless debugging pairing"), NotificationManager.IMPORTANCE_HIGH))
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        fun open(action: String, req: Int) = PendingIntent.getActivity(c, req,
            if (action == Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS) wirelessDebuggingIntent(c) else settingsIntent(action), flags)
        val b = NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            // Gold and colorized: as PairGuideService's foreground notification it sorts above the system's own cards, expanded.
            .setColor(0xFFD4A017.toInt()).setColorized(true).setShowWhen(false)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            // A new step pops up again over Settings (Konkr: the shade hid step 3 behind the USB debugging card).
            .setOnlyAlertOnce(note.isNotEmpty()).setOngoing(true).setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_REMINDER).setDefaults(NotificationCompat.DEFAULT_ALL)
            .addAction(0, say(c, "Stop"), PendingIntent.getBroadcast(c, 9,
                Intent(c, AdbPairingReceiver::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE))
        when (step) {
            1 -> b.setContentTitle(say(c, "Step 1 of 3: turn on Developer options"))
                .setContentText(say(c, "In About, tap Build number 7 times (it may be under Software information)"))
                .addAction(0, say(c, "Open About"), open(Settings.ACTION_DEVICE_INFO_SETTINGS, 1))
            2 -> b.setContentTitle(say(c, "Step 2 of 3: turn on Wireless debugging"))
                .setContentText(say(c, "Turn on Wireless debugging (Wi-Fi must be on), then Allow"))
                .addAction(0, say(c, "Open Wireless debugging"), open(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, 2))
            else -> {
                val reply = PendingIntent.getBroadcast(c, 3,
                    Intent(c, AdbPairingReceiver::class.java).setAction(ACTION_CODE),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
                val input = RemoteInput.Builder(KEY_CODE).setLabel(say(c, "6-digit pairing code")).build()
                b.setContentTitle(say(c, "Step 3 of 3: pair with a code"))
                    .setContentText(say(c, note.ifEmpty { "Open Wireless debugging, tap Pair device with pairing code, then type the code here" }))
                    .addAction(0, say(c, "Open Wireless debugging"), open(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, 2))
                    .addAction(NotificationCompat.Action.Builder(0, say(c, "Enter code"), reply).addRemoteInput(input).build())
            }
        }
        // Expanded text: the whole line shows (it was cut on 960x720).
        b.setStyle(NotificationCompat.BigTextStyle().bigText(say(c, when (step) { 1 -> "In About, tap Build number 7 times (it may be under Software information)"; 2 -> "Turn on Wireless debugging (Wi-Fi must be on), then Allow"; else -> note.ifEmpty { "Open Wireless debugging, tap Pair device with pairing code, then type the code here" } })))
        val n = b.build()
        guideNote = n
        try { nm.notify(NOTIFY_ID, n) } catch (e: SecurityException) { Log.w(TAG, "no notification permission") }
    }

    /** The code typed into the notification. Pairs, then connects. Never logs the code. */
    @RequiresApi(Build.VERSION_CODES.R)
    fun onCode(code: String) {
        val c = appContext ?: return
        val digits = code.filter { it.isDigit() }
        thread(isDaemon = true, name = "adb-pair") {
            _state.value = State(Status.PAIRING, "Pairing…")
            lastStep = -1
            updateGuide(c, "Pairing…")
            // The pairing dialog must still be open: wait a little for its port if mDNS hasn't seen it yet.
            var waited = 0
            while (pairingPort <= 0 && waited < 8_000) { Thread.sleep(250); waited += 250 }
            val port = pairingPort; val host = pairingHost
            val m = mgr()
            val ok = if (digits.length != 6 || port <= 0 || host == null || m == null) false else try {
                m.pair(host, port, digits)
            } catch (e: Throwable) { Log.i(TAG, "pair failed: ${e.javaClass.simpleName}"); false }
            if (!ok) {
                _state.value = State(Status.GUIDING, "That code didn't work. Open Pair device with pairing code again and type the new code")
                lastStep = -1
                updateGuide(c, if (port <= 0) "Keep the pairing code dialog open, then type the code here"
                    else "That code didn't work. Type the new code from the dialog")
                return@thread
            }
            setPaired(c, true)
            guiding = false
            PairGuideService.stop(c)
            try { mdns?.stop() } catch (_: Exception) {}
            val connected = connect(10_000)
            val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            try {
                nm.notify(NOTIFY_ID, NotificationCompat.Builder(c, CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle(say(c, if (connected) "RGF Setup is connected" else "Paired"))
                    .setContentText(say(c, if (connected) "You can go back to RGF Setup" else "Go back to RGF Setup; it connects when Wireless debugging is on"))
                    .setAutoCancel(true).setTimeoutAfter(15_000).build())
            } catch (_: SecurityException) {}
        }
    }

    // ---------------- Running commands ----------------

    /**
     * Runs `sh -c [command]` through adbd's shell protocol v2 (separate stdout/stderr and the exit
     * code), streaming [stdin] into it. Binary-safe. Throws if not connected.
     */
    fun run(command: String, stdin: InputStream? = null): ShizukuShell.Result {
        if (!isConnected && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && System.currentTimeMillis() - lastAttempt >= RETRY_MS) connect()
        val m = manager?.takeIf { isConnected } ?: throw IllegalStateException("Wireless debugging isn't connected")
        val stream: AdbStream = try { m.openStream("shell,v2,raw:$command") } catch (e: Throwable) { lost(m); throw IllegalStateException("Wireless debugging disconnected", e) }
        val lastActivity = java.util.concurrent.atomic.AtomicLong(System.currentTimeMillis())
        val finished = java.util.concurrent.atomic.AtomicBoolean(false)
        var inputError: String? = null
        // Nothing in or out for 10 minutes: the command or the connection has hung, so end it.
        thread(isDaemon = true, name = "adb-watchdog") {
            while (!finished.get()) {
                Thread.sleep(1_000)
                if (System.currentTimeMillis() - lastActivity.get() > 10 * 60_000L) { try { stream.close() } catch (_: Exception) {}; break }
            }
        }
        val writer = thread(isDaemon = true, name = "adb-stdin") {
            try {
                if (stdin != null) stdin.use { input ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        val n = input.read(buf); if (n < 0) break
                        if (n > 0) { stream.write(packet(0, buf, n), 0, n + 5); lastActivity.set(System.currentTimeMillis()) }
                    }
                }
                stream.write(packet(4, ByteArray(0), 0), 0, 5) // close stdin
                stream.flush()
            } catch (e: Exception) {
                // A command that has already ended closes its input: only a failure before that matters.
                if (!finished.get()) { inputError = e.localizedMessage ?: e.javaClass.simpleName; try { stream.close() } catch (_: Exception) {} }
            }
        }
        val out = ByteArrayOutputStream(); val err = ByteArrayOutputStream()
        var exit = -1
        val header = ByteArray(5)
        try {
            while (true) {
                if (!readFully(stream, header, 5)) break
                val id = header[0].toInt()
                val len = (header[1].toInt() and 0xff) or ((header[2].toInt() and 0xff) shl 8) or
                    ((header[3].toInt() and 0xff) shl 16) or ((header[4].toInt() and 0xff) shl 24)
                val data = ByteArray(len)
                if (len > 0 && !readFully(stream, data, len)) break
                lastActivity.set(System.currentTimeMillis())
                when (id) {
                    1 -> out.write(data)
                    2 -> err.write(data)
                    3 -> { exit = if (len > 0) data[0].toInt() and 0xff else 0; finished.set(true); break }
                }
            }
        } catch (_: Exception) {
        } finally {
            finished.set(true)
            try { stream.close() } catch (_: Exception) {}
            writer.join(2_000)
        }
        if (exit < 0) {
            // No exit code: never hand back half an answer.
            val why = inputError
            if (why == null) lost(m)
            return ShizukuShell.Result(-1, ByteArray(0), why ?: "Wireless debugging disconnected")
        }
        return ShizukuShell.Result(exit, out.toByteArray(), err.toString().trim())
    }

    private fun packet(id: Int, data: ByteArray, n: Int): ByteArray {
        val p = ByteArray(n + 5)
        p[0] = id.toByte(); p[1] = n.toByte(); p[2] = (n shr 8).toByte(); p[3] = (n shr 16).toByte(); p[4] = (n shr 24).toByte()
        System.arraycopy(data, 0, p, 5, n)
        return p
    }

    private fun readFully(s: AdbStream, b: ByteArray, len: Int): Boolean {
        var off = 0
        while (off < len) {
            val n = s.read(b, off, len - off)
            if (n < 0) return false
            off += n
        }
        return true
    }

    // ---------------- Keys ----------------

    /** Golden Card's ADB identity: an RSA key and a self-signed certificate, made once, kept privately. */
    private class Manager(c: Context) : AbsAdbConnectionManager() {
        private val key: PrivateKey
        private val cert: Certificate

        init {
            setApi(Build.VERSION.SDK_INT)
            val dir = adbDir(c)
            val kf = File(dir, "key.pk8"); val cf = File(dir, "cert.der")
            if (kf.isFile && cf.isFile) {
                key = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(kf.readBytes()))
                cert = cf.inputStream().use { CertificateFactory.getInstance("X.509").generateCertificate(it) }
            } else {
                val kp = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
                val name = X500Name("CN=RGF Setup")
                val now = System.currentTimeMillis()
                val holder = JcaX509v3CertificateBuilder(name, BigInteger.valueOf(now), Date(now - 86_400_000L),
                    Date(now + 30L * 365 * 86_400_000L), name, kp.public)
                    .build(JcaContentSignerBuilder("SHA256withRSA").build(kp.private))
                key = kp.private
                cert = JcaX509CertificateConverter().getCertificate(holder)
                kf.writeBytes(key.encoded); cf.writeBytes(cert.encoded)
            }
        }

        override fun getPrivateKey(): PrivateKey = key
        override fun getCertificate(): Certificate = cert
        override fun getDeviceName(): String = "RGFSetup"
    }
}

/** Receives the code typed into the pairing notification, and its Stop button. */
class AdbPairingReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AdbWireless.init(context)
        when (intent.action) {
            AdbWireless.ACTION_STOP -> AdbWireless.stopGuide()
            AdbWireless.ACTION_CODE -> {
                val code = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(AdbWireless.KEY_CODE)?.toString() ?: return
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) AdbWireless.onCode(code)
            }
        }
    }
}

/** Starts [AdbWireless] with the app (before any screen), so a paired handheld reconnects by itself. */
class AdbWirelessInit : ContentProvider() {
    override fun onCreate(): Boolean { context?.let { GammaOs.appContext = it.applicationContext; AdbWireless.init(it) }; return true }
    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, s: String?, a: Array<out String>?): Int = 0
}

/**
 * Holds the pairing guide's notification as a foreground notification while the guide runs, so Android sorts it
 * above its own "Wireless debugging connected" / "USB debugging connected" cards and shows it expanded with its
 * buttons and the code box (Portal and Konkr: it was collapsed under them). Does no work itself; if Android refuses
 * the service, the guide carries on as a normal notification.
 */
class PairGuideService : android.app.Service() {
    companion object {
        fun start(c: Context) {
            try { c.applicationContext.startService(Intent(c.applicationContext, PairGuideService::class.java)) }
            catch (e: Exception) { Log.i("GoldenCardAdb", "guide service not started: $e") }
        }
        fun stop(c: Context) {
            try { c.applicationContext.stopService(Intent(c.applicationContext, PairGuideService::class.java)) } catch (_: Exception) {}
        }
    }

    override fun onBind(intent: Intent?): android.os.IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val n = AdbWireless.guideNote
        if (n == null) { stopSelf(); return START_NOT_STICKY }
        // Only one guide: older ones (an earlier install or step, Portal: a grey "Step 3 of 3" 41 min old) go first.
        // The run's own notification (RunService) is left alone.
        try {
            val nm = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
            nm.activeNotifications.filter { it.id != AdbWireless.GUIDE_ID && it.id != 7301 }.forEach { nm.cancel(it.tag, it.id) }
        } catch (_: Exception) {}
        try {
            androidx.core.app.ServiceCompat.startForeground(this, AdbWireless.GUIDE_ID, n,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } catch (e: Exception) {
            Log.i("GoldenCardAdb", "guide service refused: $e")
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int) = quit()
    override fun onTimeout(startId: Int, fgsType: Int) = quit()

    // The notification stays (as a plain one) when Android ends the service; stopGuide cancels it itself.
    private fun quit() {
        try { androidx.core.app.ServiceCompat.stopForeground(this, androidx.core.app.ServiceCompat.STOP_FOREGROUND_DETACH) } catch (_: Exception) {}
        stopSelf()
    }
}
