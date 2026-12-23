package com.example.sdcardautoloadforandroidsetup.data

import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.TimeUnit

/**
 * 23 Dec 2026 (owner: "lets really work on the OCR and that in app recognition"): reads the words on the main screen for
 * apps that draw their own screens (PPSSPP, slot.), which Android's screen reader can't see. It uses ML Kit text recognition
 * from Google Play services (about 260 KB in RGF; the model lives in Play services, shared with other apps).
 *
 * Privacy and space (owner): the screenshot is only ever held in memory for the read and dropped straight after. It is never
 * written to the device, never logged, never sent anywhere (ML Kit runs on the handheld).
 *
 * No Google Play services (some GammaOS builds), or the model can't be fetched: [usable] is false and the app keeps its
 * older steps.
 */
object ScreenText {
    private const val TAG = "ScreenText"

    /** One line of text on the screen and its centre, in screen pixels (what `input tap` takes). */
    data class Line(val text: String, val x: Int, val y: Int)

    @Volatile private var broken: String? = null
    /** The words of the last read (capped), logged to logcat when a step misses: what it saw, never the picture. */
    @Volatile var lastSeen: String = ""
    @Volatile private var checked = false
    @Volatile private var hasPlay = false

    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    /** Play services are on this handheld and the reader hasn't failed this run. */
    fun usable(): Boolean {
        if (!checked) {
            val r = ShizukuShell.run("pm path com.google.android.gms")
            hasPlay = String(r.out).contains("package:")
            // Fable 23 Dec (7): an empty answer (shell hiccup) is asked again next time, not taken as "no Play services" for good.
            if (hasPlay || r.code == 0 || r.code == 1) checked = true // 1: pm path found no such package
            if (!hasPlay && checked) Log.i(TAG, "no Google Play services: screen reading is off on this handheld")
        }
        return hasPlay && broken == null
    }

    /**
     * Fable 23 Dec (1): Play services being installed isn't enough (a sideloaded RGF, microG, an old Play services, a model
     * not fetched yet): one real read decides, before an app's first key or tap. False = use the app's older key route.
     */
    fun ready(): Boolean = usable() && read() != null

    /** Why it isn't usable, for the log ("" when it is). */
    fun whyNot(): String = when { !hasPlay -> "this handheld has no Google Play services"; broken != null -> broken!!; else -> "" }

    /**
     * The lines on the main screen now, or null when it couldn't read. The first read on a handheld may wait for Play services
     * to fetch the model (asked for at install by the manifest's com.google.mlkit.vision.DEPENDENCIES): up to [modelWaitMs].
     */
    fun read(modelWaitMs: Long = 45_000): List<Line>? {
        if (!usable()) return null
        val end = System.currentTimeMillis() + modelWaitMs
        var shotMisses = 0
        while (true) {
            // Fable 23 Dec (5): one failed screenshot (a shell hiccup) is tried again, not taken as "not on the screen".
            val bmp = MainScreen.screenshot()
            if (bmp == null) { if (++shotMisses >= 4) return null; Thread.sleep(700); continue }
            val task = recognizer.process(InputImage.fromBitmap(bmp, 0))
            try {
                val text = Tasks.await(task, 20, TimeUnit.SECONDS)
                // Fable 23 Dec (6): taps use the screen's own size; a screenshot in other pixels (a lowered resolution) is scaled.
                val size = MainScreen.size()
                val sx = if (bmp.width > 0) size.width.toFloat() / bmp.width else 1f
                val sy = if (bmp.height > 0) size.height.toFloat() / bmp.height else 1f
                fun at(t: String, r: android.graphics.Rect) = Line(t.trim(), (r.centerX() * sx).toInt(), (r.centerY() * sy).toInt())
                // Whole lines, then each word on its own (Odin 3 Portal, PPSSPP 2.0.2: the OK beside a tick icon; Fable (4): two
                // buttons read as one line). [find] prefers the shortest match, so a word's own position is tapped.
                val lines = text.textBlocks.flatMap { b -> b.lines }
                val out = lines.mapNotNull { l -> l.boundingBox?.let { r -> at(l.text, r) } } +
                    lines.flatMap { l -> if (l.elements.size < 2) emptyList() else l.elements.mapNotNull { w -> w.boundingBox?.let { r -> at(w.text, r) } } }
                lastSeen = out.take(40).joinToString(" | ") { it.text }.take(400)
                return out
            } catch (e: Exception) {
                val cause = (e.cause as? MlKitException) ?: (e as? MlKitException)
                if (cause?.errorCode == MlKitException.UNAVAILABLE && System.currentTimeMillis() < end) {
                    Log.i(TAG, "waiting for Play services to fetch the text model"); Thread.sleep(3_000); continue
                }
                broken = "its text reader didn't work (${(cause ?: e).javaClass.simpleName})"
                Log.w(TAG, "read failed: ${cause?.errorCode} ${e.javaClass.simpleName}")
                return null
            } finally {
                // Dropped straight away: nothing is kept. Fable (7): not while ML Kit may still be reading it (a timeout).
                if (task.isComplete) bmp.recycle()
                else task.addOnCompleteListener { bmp.recycle() }
            }
        }
    }

    /**
     * The top-most text that [regex] matches (case ignored), or null. On the same row (within 24 px) the shortest match wins,
     * so the word "OK" beats a line "Back OK" that holds it (Fable 23 Dec (4)).
     */
    fun find(lines: List<Line>, regex: String): Line? {
        val re = Regex(regex, RegexOption.IGNORE_CASE)
        val hits = lines.filter { re.containsMatchIn(it.text) }
        val top = hits.minOfOrNull { it.y } ?: return null
        return hits.filter { it.y - top <= 24 }.minByOrNull { it.text.length }
    }

    /** Waits up to [timeoutMs] for a line matching [regex]. */
    fun waitFor(regex: String, timeoutMs: Long): Line? {
        val end = System.currentTimeMillis() + timeoutMs
        while (true) {
            if (RunControl.stopRequested) return null
            val lines = read() ?: return null
            find(lines, regex)?.let { return it }
            if (System.currentTimeMillis() > end) return null
            Thread.sleep(800)
        }
    }

    /**
     * 23 Dec (owner: "it should be able to look around especially on many different screen dimensions and smaller devices",
     * RG Rotate 720x720, RP Classic, Konkr Pocket Block): waits up to [timeoutMs] for [regex] on the screen as it is; not
     * there, it scrolls down one screen at a time and reads again, then back up past where it started, stopping in each
     * direction once the page no longer moves (the same words twice). Gives up only after both directions.
     */
    fun findLookingAround(regex: String, timeoutMs: Long, maxScrolls: Int = 6): Line? {
        waitFor(regex, timeoutMs)?.let { return it }
        if (!usable() || RunControl.stopRequested) return null
        for (down in listOf(true, false)) {
            var before = read()?.map { it.text } ?: return null
            for (i in 1..(if (down) maxScrolls else maxScrolls * 2)) {
                if (RunControl.stopRequested) return null
                scroll(down); Thread.sleep(900)
                val lines = read() ?: return null
                find(lines, regex)?.let { Log.i(TAG, "found \"$regex\" after scrolling ${if (down) "down" else "up"}"); return it }
                val now = lines.map { it.text }
                if (now == before) break // this direction is at its end
                before = now
            }
        }
        return null
    }

    /** One screen's swipe in the middle of the main screen: [down] moves the page's content up (to see what's below). */
    private fun scroll(down: Boolean) {
        val s = MainScreen.size()
        val x = s.width / 2
        val (from, to) = (s.height * 7 / 10) to (s.height * 3 / 10)
        MainScreen.input(if (down) "swipe $x $from $x $to 350" else "swipe $x $to $x $from 350")
    }

    /** Forgets this run's failure (each run tries again). */
    fun reset() { broken = null }
}
