package com.example.sdcardautoloadforandroidsetup.data

import android.app.UiAutomation
import android.accessibilityservice.AccessibilityServiceInfo
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Rect
import android.os.HandlerThread
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.Writer
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

/**
 * The tap helper without the accessibility permission: during a run, a small process with ADB-level
 * rights (through Shizuku or Wireless debugging) reads the screen and presses buttons for Golden Card,
 * so nothing has to be switched on in Accessibility. It runs the same [TapHelper] code; only where the
 * screen comes from differs.
 *
 * The app opens a port on this device only (127.0.0.1) and gives the process a one-time token through its
 * standard input; a connection without the token is refused. The process ends with the run, or as soon as
 * the app goes away. Nothing sent is logged.
 *
 * It is started detached, so it outlives the connection that started it: Android switches Wireless debugging
 * off whenever the Wi-Fi moves to another access point (2.4/5 GHz routers; Retroid Pocket Duo, 24 Nov). For
 * the length of the run it also runs the shell commands, over [SHELLS] more connections with the same token.
 */
@SuppressLint("StaticFieldLeak") // the application context
object ShellTap {
    private const val TAG = "GoldenCardTap"

    /** In the helper process only: the screen. */
    @Volatile internal var automation: UiAutomation? = null
    val inServer: Boolean get() = automation != null

    class Client internal constructor(private val socket: Socket, private val reader: BufferedReader, private val writer: Writer) {
        @Volatile var alive = true
            private set
        /** It can read the screen and press (not started that way while the accessibility helper does it). */
        @Volatile internal var hasScreen = true
        @Volatile internal var shellCount = 0

        @Synchronized
        internal fun call(method: String, vararg args: Any?): Any? {
            if (!alive) return null
            return try {
                val a = JSONArray()
                args.forEach { a.put(it ?: JSONObject.NULL) }
                writer.write(JSONObject().put("m", method).put("a", a).toString() + "\n")
                writer.flush()
                val line = reader.readLine() ?: throw java.io.IOException("the helper ended")
                JSONObject(line).opt("r")
            } catch (e: Exception) {
                Log.w(TAG, "shell tap helper: $method stopped (${e.javaClass.simpleName})")
                close()
                null
            }
        }

        internal fun bool(method: String, vararg args: Any?): Boolean = call(method, *args) == true

        internal fun screen(pkg: String?): List<TapHelper.Item> {
            val arr = call("screen", pkg) as? JSONArray ?: return emptyList()
            return (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val b = o.getJSONArray("b")
                TapHelper.Item(o.getString("t"), o.getString("i"), o.getBoolean("c"),
                    Rect(b.getInt(0), b.getInt(1), b.getInt(2), b.getInt(3)), o.getString("p"), o.getBoolean("e"),
                    if (o.has("k")) o.getBoolean("k") else null, o.getString("s"))
            }
        }

        internal fun windows(): List<BoxRules.Win> {
            val arr = call("windows") as? JSONArray ?: return emptyList()
            return (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i); val b = o.getJSONArray("b"); val e = o.getJSONArray("e")
                BoxRules.Win(o.getString("p"), o.getInt("y"), o.getInt("l"), b.getInt(0), b.getInt(1), b.getInt(2), b.getInt(3), (0 until e.length()).map { j ->
                    val x = e.getJSONArray(j); val f = x.getInt(3)
                    BoxRules.El(x.getString(0), x.getString(1), x.getString(2), f and 1 != 0, f and 2 != 0, f and 4 != 0, f and 8 != 0, x.getInt(4), x.getInt(5), x.getInt(6), x.getInt(7))
                })
            }
        }

        fun close() {
            alive = false
            try { socket.close() } catch (_: Exception) {}
        }
    }

    @Volatile private var current: Client? = null
    @Volatile private var context: Context? = null

    /** The running helper that can read the screen, or null. */
    val client: Client? get() = current?.takeIf { it.alive && it.hasScreen }

    private const val SHELLS = 4
    private class Shell(val socket: Socket) {
        val input = java.io.DataInputStream(socket.getInputStream().buffered())
        val output = java.io.DataOutputStream(socket.getOutputStream().buffered())
    }
    private val shells = java.util.concurrent.LinkedBlockingQueue<Shell>()

    /** The run's helper can run commands. */
    val shellAlive: Boolean get() = !inServer && current?.alive == true && current?.shellCount?.let { it > 0 } == true

    /** Runs [command] in the helper; null if it can't (the caller then uses the connection itself). Binary-safe. */
    internal fun shell(command: String, stdin: java.io.InputStream?): ShizukuShell.Result? {
        val owner = current ?: return null
        // All busy with long commands: wait a little, then let the caller use the connection.
        val sh = shells.poll(if (AdbWireless.isConnected) 2 else 600, java.util.concurrent.TimeUnit.SECONDS) ?: return null
        try {
            val cmd = command.toByteArray()
            sh.output.writeInt(cmd.size); sh.output.write(cmd); sh.output.flush()
            var inputError: String? = null
            val writer = thread(isDaemon = true, name = "helper-stdin") {
                try {
                    var bad = false
                    try {
                        stdin?.use { input ->
                            val buf = ByteArray(32 * 1024)
                            while (true) {
                                val n = input.read(buf); if (n < 0) break
                                if (n > 0) synchronized(sh) { sh.output.writeInt(n); sh.output.write(buf, 0, n) }
                            }
                        }
                    } catch (e: java.net.SocketException) { throw e
                    } catch (e: Exception) { bad = true; inputError = e.localizedMessage ?: e.javaClass.simpleName }
                    synchronized(sh) { sh.output.writeInt(if (bad) -1 else 0); sh.output.flush() } // -1: never use half an input
                } catch (_: Exception) {}
            }
            val o = java.io.ByteArrayOutputStream(); val e = java.io.ByteArrayOutputStream()
            var code: Int
            while (true) {
                val kind = sh.input.readByte().toInt()
                if (kind == 3) { code = sh.input.readInt(); break }
                val data = ByteArray(sh.input.readInt()); sh.input.readFully(data)
                (if (kind == 1) o else e).write(data)
            }
            writer.join(60_000)
            if (writer.isAlive) throw java.io.IOException("the input didn't finish")
            shells.put(sh)
            inputError?.let { return ShizukuShell.Result(-1, ByteArray(0), it) }
            return ShizukuShell.Result(code, o.toByteArray(), e.toString().trim())
        } catch (e: Exception) {
            try { sh.socket.close() } catch (_: Exception) {}
            owner.shellCount--
            Log.w(TAG, "shell helper: a command stopped (${e.javaClass.simpleName})")
            // It may have run: never repeat it, never hand back half an answer.
            return ShizukuShell.Result(-1, ByteArray(0), "the run's helper ended")
        }
    }

    /** Could be started now (the paired connection or Shizuku is ready). */
    val available: Boolean get() = ShizukuShell.isReady

    /** Starts the helper process; null if it is running, else what went wrong. Blocking: not on the main thread. */
    @Synchronized
    fun start(c: Context, screen: Boolean = true): String? {
        if (client != null || (!screen && shellAlive)) return null
        context = c.applicationContext
        if (!ShizukuShell.isReady) return "Shizuku or Wireless debugging isn't connected"
        val token = java.util.UUID.randomUUID().toString() + java.util.UUID.randomUUID()
        val server = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
        var ended: String? = null
        try {
            val apk = c.applicationInfo.sourceDir
            // Detached (its own session, nothing tied to this connection), so it stays when Wireless debugging is switched off.
            val command = GammaOs.SHELL_ENV + "read -r T; trap '' HUP; printf '%s\\n' \"\$T\" | CLASSPATH=${ShizukuShell.q(apk)} setsid app_process / " +
                "--nice-name=goldencard_tap ${ShellTapMain::class.java.name} ${server.localPort} ${if (screen) "screen" else "shell"} >/dev/null 2>&1 &"
            thread(isDaemon = true, name = "shell-tap") {
                try {
                    val r = ShizukuShell.run(command, (token + "\n").byteInputStream())
                    if (!r.ok) ended = "it ended (code ${r.code}) ${r.err.take(200)}"
                } catch (e: Exception) { ended = e.localizedMessage ?: e.javaClass.simpleName }
            }
            server.soTimeout = 500
            val until = System.currentTimeMillis() + 45_000 // the Konkr took longer than 25 s right after pairing
            while (System.currentTimeMillis() < until && ended == null) {
                val s = try { server.accept() } catch (_: java.net.SocketTimeoutException) { continue }
                s.soTimeout = 5_000
                val reader = s.getInputStream().bufferedReader()
                val hello = try { reader.readLine() } catch (_: Exception) { null }
                if (hello != token) { try { s.close() } catch (_: Exception) {}; continue }
                s.soTimeout = 60_000
                val cl = Client(s, reader, s.getOutputStream().bufferedWriter())
                cl.hasScreen = screen
                if (screen && cl.call("ping") != true) { cl.close(); return "it couldn't read the screen" }
                // 1.0.1 language support: the folder picker's words in this handheld's language, for the helper's own matching.
                if (SystemWords.map.isNotEmpty() || SystemWords.title != null) cl.call("words", SystemWords.toJson())
                // Its extra connections, for commands. Fewer (or none) only means the paired connection is used.
                val old = current
                shells.clear()
                val shellUntil = System.currentTimeMillis() + 6_000
                while (cl.shellCount < SHELLS && System.currentTimeMillis() < shellUntil) {
                    val x = try { server.accept() } catch (_: java.net.SocketTimeoutException) { continue }
                    x.soTimeout = 5_000
                    val sh = Shell(x)
                    val said = try { sh.input.readUTF() } catch (_: Exception) { null }
                    if (said != token) { try { x.close() } catch (_: Exception) {}; continue }
                    x.soTimeout = 10 * 60_000
                    shells.put(sh); cl.shellCount++
                }
                current = cl
                old?.close()
                watchFolderAllow(cl)
                Log.i(TAG, "shell tap helper running, ${cl.shellCount} command connection(s)")
                return null
            }
            return ended ?: "it didn't start in time"
        } catch (e: Exception) {
            return e.localizedMessage ?: e.javaClass.simpleName
        } finally {
            try { server.close() } catch (_: Exception) {}
        }
    }

    fun stop() {
        current?.close()
        current = null
        while (true) { val sh = shells.poll() ?: break; try { sh.socket.close() } catch (_: Exception) {} }
    }

    /** The accessibility service hears about the folder-access question by event; here it is looked for. */
    private fun watchFolderAllow(cl: Client) {
        thread(isDaemon = true, name = "shell-tap-allow") {
            while (cl.alive && current === cl) {
                try { if (TapHelper.isArmed && TapHelper.allowFolderGrantFor != null) TapHelper.autoAllowFolderAccess() } catch (_: Exception) {}
                Thread.sleep(900)
            }
        }
    }

    internal fun screenOn(): Boolean = try {
        (context?.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager)?.isInteractive ?: true
    } catch (_: Exception) { true }

    // ---------------- in the helper process ----------------

    internal fun roots(ui: UiAutomation): List<AccessibilityNodeInfo> =
        (try { ui.windows.filter { it.type != AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY && onMain(it) }.mapNotNull { it.root } } catch (_: Exception) { emptyList() })
            .ifEmpty { listOfNotNull(try { ui.rootInActiveWindow?.takeIf { r -> r.window?.let { onMain(it) } != false } } catch (_: Exception) { null }) }

    /** On the main screen (older Androids can't say). */
    internal fun onMain(w: AccessibilityWindowInfo): Boolean =
        android.os.Build.VERSION.SDK_INT < 30 || w.displayId == android.view.Display.DEFAULT_DISPLAY

    /**
     * Test 75e (RP3+ RP3PLUS_PICKER_FIX.md fix 2): a tap marked as a finger touch on the touchscreen, injected through this
     * process's UiAutomation (Android 11's `input tap` leaves the tool type unset and the picker's rows drop it).
     */
    internal fun fingerTap(x: Float, y: Float): Boolean {
        val ui = automation ?: return false
        return try {
            val down = android.os.SystemClock.uptimeMillis()
            fun ev(action: Int, time: Long): android.view.MotionEvent {
                val pp = arrayOf(android.view.MotionEvent.PointerProperties().apply { id = 0; toolType = android.view.MotionEvent.TOOL_TYPE_FINGER })
                val pc = arrayOf(android.view.MotionEvent.PointerCoords().apply { this.x = x; this.y = y; pressure = 1f; size = 1f })
                return android.view.MotionEvent.obtain(down, time, action, 1, pp, pc, 0, 0, 1f, 1f, 0, 0, android.view.InputDevice.SOURCE_TOUCHSCREEN, 0)
            }
            val d = ev(android.view.MotionEvent.ACTION_DOWN, down)
            val ok1 = ui.injectInputEvent(d, true); d.recycle()
            Thread.sleep(60)
            val u = ev(android.view.MotionEvent.ACTION_UP, android.os.SystemClock.uptimeMillis())
            val ok2 = ui.injectInputEvent(u, true); u.recycle()
            ok1 && ok2
        } catch (_: Exception) { false }
    }

    /** Runs a command here (this process already has ADB-level rights). */
    internal fun exec(command: String): ShizukuShell.Result {
        val p = ProcessBuilder("sh", "-c", command).redirectErrorStream(true).start()
        p.outputStream.close()
        val out = p.inputStream.readBytes()
        return ShizukuShell.Result(p.waitFor(), out, "")
    }

    @SuppressLint("PrivateApi", "DiscouragedPrivateApi", "BlockedPrivateApi", "SoonBlockedPrivateApi")
    internal fun connect(): UiAutomation {
        val looper = HandlerThread("ui").apply { start() }.looper
        val conn = Class.forName("android.app.UiAutomationConnection").getDeclaredConstructor().apply { isAccessible = true }.newInstance()
        val ctor = UiAutomation::class.java.declaredConstructors.filter { k -> k.parameterTypes.any { it == Looper::class.java } }
            .minBy { it.parameterTypes.size }.apply { isAccessible = true }
        val args = ctor.parameterTypes.map { t ->
            when {
                t == Looper::class.java -> looper
                t == Int::class.javaPrimitiveType -> 0 // the default display
                else -> conn
            }
        }.toTypedArray()
        val ui = ctor.newInstance(*args) as UiAutomation
        // 1 = don't switch off the handheld's own accessibility services meanwhile.
        UiAutomation::class.java.getDeclaredMethod("connect", Int::class.javaPrimitiveType).apply { isAccessible = true }.invoke(ui, 1)
        val info = ui.serviceInfo
        info.flags = info.flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
            AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
        ui.serviceInfo = info
        return ui
    }

    internal fun handle(m: String, a: JSONArray): Any? {
        fun s(i: Int): String? = if (a.isNull(i)) null else a.getString(i)
        val t = TapHelper
        return when (m) {
            "ping" -> (1..10).any { if (it > 1) Thread.sleep(300); t.screen().isNotEmpty() }
            "words" -> { SystemWords.fromJson(a.getString(0)); true }
            "screen" -> JSONArray().also { out ->
                t.screen(s(0)).forEach { x ->
                    out.put(JSONObject().put("t", x.text).put("i", x.viewId).put("c", x.clickable).put("p", x.pkg).put("e", x.enabled).put("s", x.cls)
                        .put("b", JSONArray(listOf(x.bounds.left, x.bounds.top, x.bounds.right, x.bounds.bottom)))
                        .apply { x.checked?.let { put("k", it) } })
                }
            }
            "windows" -> JSONArray().also { out ->
                t.windows().forEach { w ->
                    out.put(JSONObject().put("p", w.pkg).put("y", w.type).put("l", w.layer).put("b", JSONArray(listOf(w.l, w.t, w.r, w.b)))
                        .put("e", JSONArray().also { es -> w.els.forEach { x ->
                            val f = (if (x.pressable) 1 else 0) or (if (x.editable) 2 else 0) or (if (x.checkable) 4 else 0) or (if (x.enabled) 8 else 0)
                            es.put(JSONArray(listOf(x.text, x.viewId, x.cls, f, x.l, x.t, x.r, x.b)))
                        } }))
                }
            }
            "press" -> t.press(a.getString(0), a.getBoolean(1), s(2), a.getBoolean(3))
            "pressLast" -> t.pressLast(a.getString(0), s(1))
            "pressId" -> t.pressId(a.getString(0), s(1))
            "clickRow" -> t.clickRow(a.getString(0), a.getString(1), s(2))
            "focusedText" -> t.focusedText(a.getString(0), s(1)) // test 75d
            "focusedNode" -> t.focusedNode(s(0))?.let { (b, id) -> JSONArray(listOf(b.left, b.top, b.right, b.bottom, id)) } // 76q RG Home
            "fingerTap" -> fingerTap(a.getDouble(0).toFloat(), a.getDouble(1).toFloat()) // test 75e
            "pressTab" -> t.pressTab(a.getString(0), s(1))
            "pressRoot" -> t.pressRoot(a.getString(0), a.getString(1))
            "setSwitch" -> t.setSwitch(a.getString(0), a.getBoolean(1), s(2))
            "setTextById" -> t.setTextById(a.getString(0), a.getString(1), s(2))
            "setTextByFocus" -> t.setTextByFocus(a.getString(0), a.getString(1), a.getString(2), s(3))
            "rowOf" -> t.rowOf(a.getString(0), s(1))?.let { JSONArray(listOf(it.left, it.top, it.right, it.bottom)) } // 76y51: login rows
            "setFocusedText" -> t.setFocusedText(a.getString(0), a.getString(1), s(2)) // 76y38: Joey64 password box after D-pad down
            "clickIdAnywhere" -> t.clickIdAnywhere(a.getString(0), s(1))
            "scrollWindowContaining" -> t.scrollWindowContaining(a.getString(0))
            "scrollArea" -> t.scrollArea(s(0))?.let { JSONArray(listOf(it.left, it.top, it.right, it.bottom)) }
            "scrollForward" -> t.scrollForward(s(0))
            "switchState" -> t.switchState(a.getString(0), s(1))
            "scrollAllToStart" -> { t.scrollAllToStart(s(0), a.getInt(1), a.optBoolean(2, false)); true }
            "pageDown" -> t.pageDown(s(0))
            "freshen" -> { t.freshen(); true }
            "showFully" -> t.showFully(a.getString(0), s(1))
            else -> false
        }
    }
}

/** The helper process: started with `app_process` by [ShellTap.start], never by Android itself. */
@SuppressLint("PrivateApi", "DiscouragedPrivateApi", "BlockedPrivateApi", "SoonBlockedPrivateApi")
object ShellTapMain {
    @JvmStatic
    fun main(args: Array<String>) {
        // Android 16's UiAutomation uses the process's main looper (Retroid Pocket Duo, 24 Nov: it crashed without one).
        @Suppress("DEPRECATION")
        Looper.prepareMainLooper()
        thread(name = "goldencard_tap") { serve(args) }
        Looper.loop()
    }

    /** Commands for the app, one at a time on this connection: size + command, then input chunks; back come output chunks and the exit code. */
    private fun serveShell(port: Int, token: String) {
        val s = Socket(InetAddress.getByName("127.0.0.1"), port)
        val input = java.io.DataInputStream(s.getInputStream().buffered())
        val output = java.io.DataOutputStream(s.getOutputStream().buffered())
        output.writeUTF(token); output.flush()
        while (true) {
            val cmd = ByteArray(input.readInt()); input.readFully(cmd)
            val p = ProcessBuilder("sh", "-c", String(cmd)).apply { environment().remove("CLASSPATH") }.start()
            fun pump(from: java.io.InputStream, kind: Int) = thread(isDaemon = true) {
                try {
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        val n = from.read(buf); if (n < 0) break
                        if (n > 0) synchronized(output) { output.writeByte(kind); output.writeInt(n); output.write(buf, 0, n); output.flush() }
                    }
                } catch (_: Exception) {}
            }
            val a = pump(p.inputStream, 1); val b = pump(p.errorStream, 2)
            // All of the input is read even if the command has ended, so the next command starts cleanly.
            var open = true
            while (true) {
                val n = input.readInt()
                if (n == 0) break
                if (n < 0) { p.destroyForcibly(); break }
                val data = ByteArray(n); input.readFully(data)
                if (open) try { p.outputStream.write(data) } catch (_: Exception) { open = false }
            }
            try { p.outputStream.close() } catch (_: Exception) {}
            val code = p.waitFor()
            // Something left running in the background may keep the output open: don't wait for it.
            a.join(3_000); b.join(3_000)
            synchronized(output) { output.writeByte(3); output.writeInt(code); output.flush() }
        }
    }

    private fun serve(args: Array<String>) {
        try {
            val token = System.`in`.bufferedReader().readLine()
            // Out of the group Android stops together with the debugging service (allowed on some versions only).
            for (g in listOf("/acct", "/dev/cg2_bpf", "/sys/fs/cgroup")) try { java.io.File(g, "cgroup.procs").writeText(android.os.Process.myPid().toString()) } catch (_: Throwable) {}
            val socket = Socket(InetAddress.getByName("127.0.0.1"), args[0].toInt())
            val writer = socket.getOutputStream().bufferedWriter()
            val reader = socket.getInputStream().bufferedReader()
            if (args.getOrNull(1) != "shell") ShellTap.automation = ShellTap.connect()
            TapHelper.armedUntil = Long.MAX_VALUE // the app checks that it is armed before it asks
            writer.write(token + "\n")
            writer.flush()
            repeat(4) { thread(isDaemon = true, name = "shell-$it") { try { serveShell(args[0].toInt(), token) } catch (_: Throwable) {} } }
            while (true) {
                val line = reader.readLine() ?: break
                val o = JSONObject(line)
                val r = try { ShellTap.handle(o.getString("m"), o.getJSONArray("a")) } catch (_: Exception) { null }
                writer.write(JSONObject().put("r", r ?: JSONObject.NULL).toString() + "\n")
                writer.flush()
            }
        } catch (e: Throwable) {
            System.err.println("goldencard_tap: ${e.javaClass.simpleName} ${e.message}")
        } finally {
            try {
                ShellTap.automation?.let { u -> UiAutomation::class.java.getDeclaredMethod("disconnect").apply { isAccessible = true }.invoke(u) }
            } catch (_: Throwable) {}
            System.exit(0)
        }
    }
}
