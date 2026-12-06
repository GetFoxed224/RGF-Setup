package com.example.sdcardautoloadforandroidsetup.data

import android.annotation.SuppressLint
import android.os.IBinder
import android.os.Parcel
import android.util.Log
import java.io.File
import java.io.InputStream

/**
 * Retroid's own root service, found by us on 2 Dec 2026 (GoldenCardBuild/PSERVER_FIND_2DEC.md): the stock firmware of Retroid
 * and AYN handhelds (Moorechip) has a binder service "PServerBinder" that runs a shell command as root for an app. The adb shell
 * can't reach it (SELinux), apps can. RGF uses it where neither Wireless debugging nor Shizuku can be connected: the RP3+
 * (RP3Plus_V1.0.1.6, Android 11) crashes as soon as Wireless debugging pairing starts.
 *
 * Its limits (seen on the RP3+, and by others): only the first line of output comes back, long commands are dropped, one call
 * at a time, no input, no exit code. So every command is written to a script file in RGF's own cache folder, run as
 * `sh <script>` (a short call), with its input, output, errors and exit code in files beside it. In practice it is used once
 * per run, to start RGF's tap helper ([ShellTap]) as root; the helper then runs everything else with full output.
 */
object PServer {
    private const val TAG = "GoldenCard"

    /** RGF's cache folder (set when the app starts). The files are made there, so they are RGF's own. */
    @Volatile var dir: File? = null

    @SuppressLint("DiscouragedPrivateApi", "PrivateApi")
    private fun binder(): IBinder? = runCatching {
        val sm = Class.forName("android.os.ServiceManager")
        sm.getDeclaredMethod("getService", String::class.java).invoke(null, "PServerBinder") as IBinder?
    }.getOrNull()

    /** One call; the first line of the output, or why it failed. [cmd] must be short (the service drops long ones). */
    @Synchronized
    fun run(cmd: String): Result<String?> {
        val b = binder() ?: return Result.failure(IllegalStateException("PServerBinder not found"))
        val data = Parcel.obtain(); val reply = Parcel.obtain()
        return try {
            data.writeStringArray(arrayOf(cmd, "1"))
            b.transact(0, data, reply, 0)
            Result.success(reply.createByteArray()?.toString(Charsets.UTF_8)?.trim()?.takeIf { it != "null" })
        } catch (e: Exception) { Result.failure(e) } finally { data.recycle(); reply.recycle() }
    }

    @Volatile private var proven = false
    @Volatile private var lastTry = 0L

    /** It is there and really runs as root (checked with `id`; a success is kept, a miss is tried again after 10 s). */
    fun available(): Boolean {
        if (proven) return true
        val now = System.currentTimeMillis()
        if (now - lastTry < 10_000) return false
        lastTry = now
        if (binder() == null) return false
        proven = run("id").getOrNull()?.contains("uid=0") == true
        if (proven) Log.i(TAG, "Retroid's root service (PServerBinder) runs commands for RGF Setup")
        return proven
    }

    /** The call sent for a script file (kept short: the service drops long commands). */
    fun shortCall(script: String): String = "sh $script"

    /** Script text: [command] with its input, output, errors and exit code in files, all handed back to RGF's user id. */
    fun script(command: String, inFile: String?, outFile: String, errFile: String, codeFile: String, uid: Int): String =
        "( $command\n) ${if (inFile != null) "<$inFile" else "</dev/null"} >$outFile 2>$errFile\n" +
            "echo \$? >$codeFile.tmp\nchown $uid $outFile $errFile $codeFile.tmp 2>/dev/null\nmv $codeFile.tmp $codeFile\n"

    /** Runs [command] as root with full output, input and exit code (through files). */
    @Synchronized
    fun exec(command: String, stdin: InputStream? = null): ShizukuShell.Result {
        val d = dir ?: return ShizukuShell.Result(-1, ByteArray(0), "RGF Setup's folder isn't known yet")
        val id = "ps" + System.nanoTime()
        val f = { s: String -> File(d, "$id.$s") }
        val inF = stdin?.let { s -> f("in").also { o -> o.outputStream().use { s.copyTo(it) } } }
        val sh = f("sh"); val out = f("out"); val err = f("err"); val code = f("code")
        try {
            sh.writeText(script(command, inF?.absolutePath, out.absolutePath, err.absolutePath, code.absolutePath, android.os.Process.myUid()))
            run(shortCall(sh.absolutePath)).exceptionOrNull()?.let { return ShizukuShell.Result(-1, ByteArray(0), "Retroid's root service: ${it.message}") }
            // The call returns when the command ends; the code file is written last.
            val until = System.currentTimeMillis() + 5_000
            while (!code.isFile && System.currentTimeMillis() < until) Thread.sleep(50)
            val c = code.takeIf { it.isFile }?.readText()?.trim()?.toIntOrNull() ?: -1
            return ShizukuShell.Result(c, out.takeIf { it.isFile }?.readBytes() ?: ByteArray(0), err.takeIf { it.isFile }?.readText()?.trim().orEmpty())
        } finally {
            listOfNotNull(inF, sh, out, err, code).forEach { it.delete() }
        }
    }
}
