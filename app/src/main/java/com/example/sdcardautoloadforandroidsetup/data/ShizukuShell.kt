package com.example.sdcardautoloadforandroidsetup.data

import android.content.pm.PackageManager
import com.example.sdcardautoloadforandroidsetup.model.ShizukuState
import rikka.shizuku.Shizuku
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.lang.reflect.Method
import kotlin.concurrent.thread

/**
 * Runs shell commands with ADB-level rights: through Shizuku when it is running, otherwise through
 * Golden Card's own Wireless debugging connection ([AdbWireless], Android 11+, paired once).
 * This is what lets the app write into Android/data, install APKs silently and grant permissions.
 */
object ShizukuShell {

    const val PERMISSION_REQUEST_CODE = 4242

    class Result(val code: Int, val out: ByteArray, val err: String) {
        val ok: Boolean get() = code == 0
        val text: String get() = String(out)
    }

    /** Shizuku's own state (running, needs permission, not running), ignoring Wireless debugging. */
    fun shizukuState(): ShizukuState = try {
        when {
            !Shizuku.pingBinder() || Shizuku.isPreV11() -> ShizukuState.NOT_RUNNING
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> ShizukuState.READY
            else -> ShizukuState.NEEDS_PERMISSION
        }
    } catch (_: Throwable) {
        ShizukuState.NOT_RUNNING
    }

    /** READY if either backend can run commands now; otherwise Shizuku's own state. */
    fun state(): ShizukuState {
        val s = shizukuState()
        if (s == ShizukuState.READY || ShellTap.shellAlive) return ShizukuState.READY
        if (AdbWireless.isConnected || RootShell.isGranted) return ShizukuState.READY
        if (AdbWireless.isPaired() || GammaOs.openAdb) AdbWireless.reconnectAsync()
        if (!rootServiceOff && PServer.available()) return ShizukuState.READY // test 74u: Retroid / AYN root service (RP3+: pairing crashes); never on GammaOS
        return s
    }

    /**
     * Test 75f (owner): where the Retroid / AYN root service works it stays the default route. A person can pick Wireless debugging
     * as the fallback on the Access page (for when the root service stops working); the choice is kept in prefs.
     */
    var rootServiceOff: Boolean
        get() = AppLocale.prefs?.getBoolean("root_service_off", false) == true
        set(v) { AppLocale.prefs?.edit()?.putBoolean("root_service_off", v)?.apply() }

    /** Test 74u: commands go through Retroid's root service (no Shizuku and no Wireless debugging connection). */
    val viaPServer: Boolean get() = shizukuState() != ShizukuState.READY && !AdbWireless.isConnected && !rootServiceOff && PServer.available()

    /** Which backend runs commands now: "Shizuku", "Wireless debugging", or "" (none). */
    val backendName: String get() = when {
        shizukuState() == ShizukuState.READY -> "Shizuku"
        AdbWireless.isConnected && AdbWireless.viaGammaOs -> "GammaOS root adb"
        AdbWireless.isConnected -> "Wireless debugging"
        RootShell.isGranted -> "root (Magisk)"
        ShellTap.shellAlive -> "the run's helper"
        !rootServiceOff && PServer.available() -> "Retroid / AYN root service"
        else -> ""
    }

    val isReady: Boolean get() = state() == ShizukuState.READY

    fun requestPermission() {
        try {
            Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
        } catch (_: Throwable) {
        }
    }

    // Shizuku 13 made newProcess private (it prefers bound "user services").
    // For simple shell commands the reflective call is the widely used approach.
    private val newProcess: Method by lazy {
        Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        ).apply { isAccessible = true }
    }

    /** Runs [command] with `sh -c`. If [stdin] is given it is streamed into the command. */
    fun run(command: String, stdin: InputStream? = null): Result {
        Build75kRules.launchedPackage(command)?.let { TapScripts.launchedThisRun += it } // 75k: every app this run starts is closed when it ends
        if (ShellTap.inServer) return ShellTap.exec(command) // the helper process is the shell already
        if (ShellTap.shellAlive) ShellTap.shell(command, stdin)?.let { return it }
        if (shizukuState() != ShizukuState.READY && GammaOs.isGammaOs) {
            // GammaOS fork (only on GammaOS): its own root adbd on 5555 first, then Magisk root when that isn't connected.
            if (AdbWireless.supported && AdbWireless.isConnected) return AdbWireless.run(command, stdin)
            if (RootShell.isGranted) return RootShell.run(command, stdin)
            if (AdbWireless.supported && GammaOs.openAdb) return AdbWireless.run(command, stdin)
        }
        if (shizukuState() != ShizukuState.READY) {
            val pserver = !rootServiceOff && PServer.available()
            when (com.example.sdcardautoloadforandroidsetup.data.Build75iRules.route(false, AdbWireless.isConnected, AdbWireless.supported, AdbWireless.isPaired(), rootServiceOff, pserver)) {
                "adb" -> try { return AdbWireless.run(command, stdin) } catch (e: IllegalStateException) { if (!pserver) throw e }
                "pserver" -> return PServer.exec(command, stdin) // test 74u
            }
            if (pserver) return PServer.exec(command, stdin) // 75i: Wireless debugging dropped mid-command: the root service takes over
        }

        val process = newProcess.invoke(null, arrayOf("sh", "-c", command), null, null) as Process
        val errBuf = StringBuilder()
        val errThread = thread(isDaemon = true) {
            process.errorStream.bufferedReader().use { r -> errBuf.append(r.readText()) }
        }
        val outBuf = ByteArrayOutputStream()
        val outThread = thread(isDaemon = true) {
            process.inputStream.use { it.copyTo(outBuf) }
        }
        process.outputStream.use { os -> stdin?.use { it.copyTo(os) } }
        val code = process.waitFor()
        outThread.join()
        errThread.join()
        return Result(code, outBuf.toByteArray(), errBuf.toString().trim())
    }

    /** Quotes a path for the shell. */
    fun q(s: String): String = "'" + s.replace("'", "'\\''") + "'"
}
