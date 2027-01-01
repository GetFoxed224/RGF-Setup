package com.example.sdcardautoloadforandroidsetup.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory

/**
 * The one place that presses, swipes, types, opens apps and measures the screen: always the handheld's MAIN screen
 * (display 0), whatever screen Golden Card was opened on. (Retroid Pocket Duo, 25 Nov: opened from the second screen,
 * the app was told that screen's size and swiped beside the lists.) Sizes are read from Android each time, so any
 * screen size, shape or turn works; positions come from what is on screen, not from fixed numbers.
 */
object MainScreen {
    data class Size(val width: Int, val height: Int, val dpi: Int) { val density: Float get() = dpi / 160f }

    private val HEAD = Regex("""Display: mDisplayId=(\d+)""")
    private val SIZES = Regex("""init=(\d+)x(\d+) (\d+)dpi.*?cur=(\d+)x(\d+)""")
    private val BASE_DPI = Regex("""base=\d+x\d+ (\d+)dpi""")

    /** Screen id to size as it is turned now, from `dumpsys window displays`. */
    fun parse(dump: String): Map<Int, Size> {
        val out = linkedMapOf<Int, Size>()
        var id = -1
        for (line in dump.lineSequence()) {
            HEAD.find(line)?.let { id = it.groupValues[1].toInt() }
            if (id < 0 || id in out) continue
            SIZES.find(line)?.let { m ->
                val dpi = BASE_DPI.find(line)?.groupValues?.get(1) ?: m.groupValues[3]
                out[id] = Size(m.groupValues[4].toInt(), m.groupValues[5].toInt(), dpi.toInt())
            }
        }
        return out
    }

    @Volatile private var cached: Map<Int, Size> = emptyMap()
    @Volatile private var readAt = 0L

    private fun all(): Map<Int, Size> {
        val now = System.currentTimeMillis()
        if (cached.isNotEmpty() && now - readAt < 2_000) return cached
        val read = try { parse(String(ShizukuShell.run("dumpsys window displays").out)) } catch (_: Exception) { emptyMap() }
        if (read.isNotEmpty()) { cached = read; readAt = now }
        return cached
    }

    /** The main screen as last read (asks Android nothing: safe anywhere), or null. */
    val known: Size? get() = cached[0]

    /** How many screens there are now (a TV or a screen share counts while it is there). */
    fun count(): Int = all().size.coerceAtLeast(1)

    /** Where the main screen is in `dumpsys display` (turned as it is now), if the window dump can't be read. */
    private fun other(): Size? = try {
        val m = Regex("""displayId=0, [^}]*?logicalFrame=Rect\(0, 0 - (\d+), (\d+)\)""").find(String(ShizukuShell.run("dumpsys display").out))
        val dpi = Regex("""(\d+)\s*$""").find(String(ShizukuShell.run("wm density").out).trim())?.groupValues?.get(1)?.toInt() ?: 320
        m?.let { Size(it.groupValues[1].toInt(), it.groupValues[2].toInt(), dpi) }
    } catch (_: Exception) { null }

    fun size(): Size = all()[0] ?: other() ?: android.content.res.Resources.getSystem().displayMetrics.let { Size(it.widthPixels, it.heightPixels, it.densityDpi) }

    // Only named when there is another screen: one-screen handhelds keep exactly the commands they were tested with.
    private val several: Boolean get() = count() > 1

    /** `input` on the main screen, e.g. "tap 10 20". */
    fun input(args: String): ShizukuShell.Result = ShizukuShell.run((if (several) "input -d 0 " else "input ") + args)

    /** `am start` on the main screen, e.g. "-n pkg/.Activity". */
    /**
     * RGF Setup's own launch component. Build 69 renamed only the package (com.retrogodfox.rgfsetup); the class keeps
     * the old namespace, so the short form "<package>/.MainActivity" points at nothing (run 69: RetroArch cores 5/5).
     */
    fun selfComponent(pkg: String): String = "$pkg/${com.example.sdcardautoloadforandroidsetup.MainActivity::class.java.name}"

    /** The shell words that open [args] on the main screen; for a command that runs later by itself (RecoveryRules.watcher). */
    fun startLine(args: String): String = (if (several) "am start --display 0 " else "am start ") + args

    fun start(args: String): ShizukuShell.Result = ShizukuShell.run(startLine(args))

    /** A picture of the main screen, or null. */
    /** 72s (RP6 72r 3): the main screen's PNG bytes written straight to [file] (no Bitmap held in memory). True when written. */
    fun screenshotTo(file: java.io.File): Boolean = try {
        val id = if (!several) null else Regex("""displayId=0, uniqueId='local:(\d+)'""")
            .find(String(ShizukuShell.run("dumpsys display").out))?.groupValues?.get(1)
        val png = ShizukuShell.run(if (id == null) "screencap -p" else "screencap -p -d $id").out
        if (png.size < 8) false else { file.writeBytes(png); true }
    } catch (_: Exception) { false }

    fun screenshot(): Bitmap? = try {
        val id = if (!several) null else Regex("""displayId=0, uniqueId='local:(\d+)'""")
            .find(String(ShizukuShell.run("dumpsys display").out))?.groupValues?.get(1)
        val png = ShizukuShell.run(if (id == null) "screencap -p" else "screencap -p -d $id").out
        BitmapFactory.decodeByteArray(png, 0, png.size)
    } catch (_: Exception) { null }
}
