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
        if (AdbWireless.isConnected) return ShizukuState.READY
        if (AdbWireless.isPaired()) AdbWireless.reconnectAsync()
        return s
    }

    /** Which backend runs commands now: "Shizuku", "Wireless debugging", or "" (none). */
    val backendName: String get() = when {
        shizukuState() == ShizukuState.READY -> "Shizuku"
        AdbWireless.isConnected -> "Wireless debugging"
        ShellTap.shellAlive -> "the run's helper"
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
        if (ShellTap.inServer) return ShellTap.exec(command) // the helper process is the shell already
        if (ShellTap.shellAlive) ShellTap.shell(command, stdin)?.let { return it }
        if (shizukuState() != ShizukuState.READY && AdbWireless.supported && (AdbWireless.isConnected || AdbWireless.isPaired()))
            return AdbWireless.run(command, stdin)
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
