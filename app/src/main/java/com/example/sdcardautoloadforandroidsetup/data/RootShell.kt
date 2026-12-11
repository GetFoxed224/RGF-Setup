package com.example.sdcardautoloadforandroidsetup.data

import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Root through Magisk's `su` (GammaOS fork, phase 1). Used when GammaOS's open adb on 5555 ([GammaOs.openAdb]) isn't there.
 * The first `su` brings up Magisk's Superuser box (it shows even in GammaOS's nano mode, where there is no notification shade:
 * seen on the Duo Lite, 29 Nov); the user presses GRANT. Nothing here presses it. If nobody answers, Magisk denies.
 */
object RootShell {
    private const val TAG = "GoldenCardRoot"

    /** null = not asked yet, true = granted, false = denied / no su. */
    @Volatile var granted: Boolean? = null
        private set
    private val asking = java.util.concurrent.atomic.AtomicBoolean(false)

    val isGranted: Boolean get() = granted == true
    /** True while Magisk's box is up (or su is still answering). */
    val isAsking: Boolean get() = asking.get()

    const val MAGISK = "com.topjohnwu.magisk"

    /**
     * Opens the Magisk app on its Superuser list (owner, 3 Dec: "idiot proof"). Magisk's MainActivity reads the extra
     * "section" = "superuser" and opens that tab; older Magisk ignores it and opens its home page. False if Magisk isn't installed.
     */
    fun openMagiskSuperuser(context: android.content.Context): Boolean = try {
        val i = context.packageManager.getLaunchIntentForPackage(MAGISK)
        if (i == null) false else {
            context.startActivity(i.putExtra("section", "superuser").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }
    } catch (_: Exception) { false }

    fun magiskInstalled(context: android.content.Context): Boolean = try {
        context.packageManager.getLaunchIntentForPackage(MAGISK) != null
    } catch (_: Exception) { false }
    /** Magisk answered no at once, without its box: it remembers an earlier "deny" (RG DS, 30 Nov). Only the user can change that. */
    @Volatile var remembersNo = false
        private set

    private val SU_PLACES = listOf("/system/bin/su", "/system/xbin/su", "/sbin/su", "/debug_ramdisk/su", "/product/bin/su")

    /**
     * Where su is. RG DS (GammaOS 1.4.4, Magisk 30.6, 30 Nov): only /sbin/su, which isn't on an app's PATH, so a plain "su"
     * failed with "not found" and Use root did nothing. The full path works (uid=0).
     */
    private val su: String by lazy { SU_PLACES.firstOrNull { try { java.io.File(it).exists() } catch (_: Throwable) { false } } ?: "su" }

    /** Is there an `su` at all? (Magisk puts it on the PATH; this doesn't ask for anything.) */
    fun present(): Boolean = listOf("/system/bin/su", "/system/xbin/su", "/sbin/su", "/debug_ramdisk/su", "/product/bin/su")
        .any { try { java.io.File(it).exists() } catch (_: Throwable) { false } } || try {
            val p = ProcessBuilder("sh", "-c", "command -v su").redirectErrorStream(true).start()
            val out = p.inputStream.bufferedReader().readText(); p.waitFor(3, TimeUnit.SECONDS); out.isNotBlank()
        } catch (_: Throwable) { false }

    /**
     * Asks for root once (Magisk's box): true if granted. Blocking for up to [timeoutMs] while the user answers, so call it off
     * the main thread, and only when the user pressed a button (never at app start).
     */
    fun request(timeoutMs: Long = 60_000): Boolean {
        if (isGranted) return true
        if (!asking.compareAndSet(false, true)) return false
        try {
            val t0 = System.currentTimeMillis()
            val p = ProcessBuilder(su, "-c", "id").redirectErrorStream(true).start()
            val out = StringBuilder()
            val reader = thread(isDaemon = true) { try { out.append(p.inputStream.bufferedReader().readText()) } catch (_: Exception) {} }
            val done = p.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            if (!done) p.destroy()
            reader.join(1_000)
            granted = done && out.contains("uid=0")
            remembersNo = granted != true && done && System.currentTimeMillis() - t0 < 2_500
            Log.i(TAG, "root " + if (granted == true) "granted" else "not granted")
            return granted == true
        } catch (e: Throwable) {
            Log.i(TAG, "no su: ${e.javaClass.simpleName}")
            granted = false
            return false
        } finally { asking.set(false) }
    }

    fun requestAsync(done: (Boolean) -> Unit = {}) { thread(isDaemon = true, name = "root-ask") { done(request()) } }

    /** Runs `sh -c [command]` as root, streaming [stdin] into it. Only after [request] said yes. */
    fun run(command: String, stdin: InputStream? = null): ShizukuShell.Result {
        if (!isGranted) return ShizukuShell.Result(-1, ByteArray(0), "root not granted")
        // --mount-master: the system-wide view of storage. In the app's own view (Magisk's default), Android 11+ hides other apps'
        // /data/data folders, so file setups failed with "its data folder isn't there" (RG DS, 30 Nov).
        val p = ProcessBuilder(su, "--mount-master", "-c", command).start()
        val err = StringBuilder()
        val errThread = thread(isDaemon = true) { try { err.append(p.errorStream.bufferedReader().readText()) } catch (_: Exception) {} }
        val out = ByteArrayOutputStream()
        val outThread = thread(isDaemon = true) { try { p.inputStream.use { it.copyTo(out) } } catch (_: Exception) {} }
        try { p.outputStream.use { os -> stdin?.use { it.copyTo(os) } } } catch (_: Exception) {}
        val code = p.waitFor()
        outThread.join(); errThread.join()
        return ShizukuShell.Result(code, out.toByteArray(), err.toString().trim())
    }
}
