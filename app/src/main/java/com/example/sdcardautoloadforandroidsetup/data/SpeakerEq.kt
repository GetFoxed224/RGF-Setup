package com.example.sdcardautoloadforandroidsetup.data

/**
 * test 74q (owner, 2 Dec): JamesDSP speaker EQ for the Retroid Pocket 5 and Retroid Pocket Flip 2, as an opt-in.
 *
 * The app is kokoko3k's Jdsp4rp5 (https://github.com/kokoko3k/jdsp4rp5.app, GPL-2.0): it gets temporary root from Retroid's
 * own PServerBinder service, bind-mounts the sound config files and JamesDSP's effect library, and carries JamesDSP Manager
 * 1.6.8 (package james.dsp) inside its APK. A reboot undoes the mounts unless its "Enable JamesDSP at boot?" switch is on.
 *
 * Everything here is plain rules (no Android), crawled on a Retroid Pocket Flip 2 (firmware RPFlip2_HV1.0.0.311, Jdsp4rp5 0.3,
 * JamesDSP 1.6.8) on 2 Dec 2026: maps/it.kokoko3k.jdsp4rp5/crawl-0.3-flip2 and maps/james.dsp/crawl-flip2.
 * The settings go in as a JamesDSP preset file (its own format, read from a preset it saved: crawl-flip2/presets), which is
 * one press to load, instead of three value boxes, a switch and a long string typed on screen.
 */
object SpeakerEq {
    const val PACKAGE = "it.kokoko3k.jdsp4rp5"
    const val JAMESDSP = "james.dsp"
    const val REPO = "https://github.com/kokoko3k/jdsp4rp5.app"
    const val NAME = "Speaker EQ (JamesDSP)"
    /** JamesDSP Manager's APK inside Jdsp4rp5's own APK (what its "Install bundled JamesDSP..." button installs). */
    const val BUNDLED_APK = "assets/app/JamesDSPManagerThePBone.apk"
    /** Retroid's root service the app needs; firmware without it can't switch JamesDSP on. */
    const val ROOT_SERVICE = "PServerBinder"

    /** The plain warning shown with the opt-in (wizard switch and the app list's row). */
    const val WARNING = "Better sound from the built-in speakers. It adds about 70 ms of sound delay and makes sound quieter. " +
        "It is for the built-in speakers. A reboot switches it off unless \"start at boot\" is on (RGF Setup turns that on)."

    /** The README's limiter and gain values (same for both handhelds). */
    const val LIMITER_THRESHOLD = -0.1f
    const val LIMITER_RELEASE = 500.0f
    const val POST_GAIN = 15.0f

    /**
     * The handhelds it is offered on, with the README's "magic string" for each (copied as written there, 2 Dec 2026).
     * [key] is Build.MODEL in [Controllers.modelKey] form. Flip 2: read from the handheld ("Retroid Pocket Flip2").
     * Pocket 5: "Retroid Pocket 5" is the name Geekbench lists; not read from a handheld we own, so unproven.
     */
    enum class Handheld(val key: String, val label: String, val preset: String, val eq: String) {
        FLIP2("retroidpocketflip2", "Retroid Pocket Flip 2", "RGF_speaker_EQ_Flip2",
            "GraphicEQ: 347 0; 450 -4.5; 500 -8 ; 600 -4.5; 1015 -17.5; 1500 -13; 2300 -8; 4000 -8.5; 6000 -13.5; 7000 -16.5; 8500 -22.5; 11000 -12; 12000 -4; 16000 0;"),
        RP5("retroidpocket5", "Retroid Pocket 5", "RGF_speaker_EQ_Pocket5",
            "GraphicEQ: 480 0; 600 -5; 700 -16; 1000 -18; 1200 -10; 1670 -10; 2160 -18; 2800 -18; 3800 -28; 5000 -7; 7000 0;")
    }

    /** The handheld [model] (Build.MODEL) is, or null: every other model (the Mini and Mini V2 too) is never offered it. */
    fun handheld(model: String?): Handheld? = Controllers.modelKey(model.orEmpty()).let { k -> Handheld.entries.firstOrNull { it.key == k } }

    fun offered(model: String?): Boolean = handheld(model) != null

    /** Part of a wizard run only when the user switched it on ([switchOn], off by default) and the handheld is one of the two. */
    fun wanted(switchOn: Boolean, model: String?): Boolean = switchOn && offered(model)

    /** The (frequency, gain) pairs of a "GraphicEQ: f g; f g; ..." string, as written. */
    fun nodes(eq: String): List<Pair<String, String>> = eq.substringAfter(':').split(';').map { it.trim() }.filter { it.isNotEmpty() }
        .mapNotNull { n -> n.split(Regex("\\s+")).takeIf { it.size == 2 }?.let { it[0] to it[1] } }

    /**
     * The string the way JamesDSP itself saves it ("GraphicEQ: 347 0; 450 -4.5; ... 16000 0; ", one space each, a space after
     * the last ";"): crawl-flip2/presets/by_hand/dsp_graphiceq.xml, saved by JamesDSP after the README string was typed in.
     */
    fun normalized(eq: String): String = "GraphicEQ: " + nodes(eq).joinToString("") { "${it.first} ${it.second}; " }

    fun graphicEqXml(eq: String): String = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n" +
        "    <string name=\"geq_nodes\">${normalized(eq)}</string>\n    <boolean name=\"geq_enable\" value=\"true\" />\n</map>\n"

    fun outputControlXml(): String = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n" +
        "    <float name=\"limiter_release\" value=\"$LIMITER_RELEASE\" />\n    <float name=\"limiter_threshold\" value=\"$LIMITER_THRESHOLD\" />\n" +
        "    <float name=\"output_postgain\" value=\"$POST_GAIN\" />\n</map>\n"

    /** A preset's "metadata" entry (JamesDSP's Preset.kt: version 3; it refuses a file newer than itself by min_version_code). */
    const val METADATA = "version=3\napp_version=1.6.8\napp_flavor=rootFull\nliveprog_included=false\nmin_version_code=26"

    /**
     * The preset file for [h]: a tar of the two settings files it changes (limiter + gain, and the equalizer) and the
     * metadata. JamesDSP copies only the files a preset holds, so the user's other effects (bass, reverb...) stay as they are.
     */
    fun presetTar(h: Handheld): ByteArray = tar(listOf(
        "dsp_output_control.xml" to outputControlXml().toByteArray(),
        "dsp_graphiceq.xml" to graphicEqXml(h.eq).toByteArray(),
        "metadata" to METADATA.toByteArray()))

    /** Where JamesDSP lists its presets from (its own files folder on shared storage; reachable by the shell). */
    fun presetPath(h: Handheld): String = "/sdcard/Android/data/$JAMESDSP/files/Presets/${h.preset}.tar"

    /** A plain ustar archive of [entries] (name to bytes): 512-byte headers, data padded to 512, two empty blocks at the end. */
    fun tar(entries: List<Pair<String, ByteArray>>): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        for ((name, data) in entries) {
            val h = ByteArray(512)
            fun put(at: Int, s: String) { val b = s.toByteArray(Charsets.US_ASCII); System.arraycopy(b, 0, h, at, b.size) }
            fun octal(at: Int, len: Int, v: Long) = put(at, v.toString(8).padStart(len - 1, '0'))
            put(0, name)
            octal(100, 8, 0b110_110_000) // rw-rw----
            octal(108, 8, 0); octal(116, 8, 0)
            octal(124, 12, data.size.toLong())
            octal(136, 12, 0)
            h[156] = '0'.code.toByte()
            put(257, "ustar"); put(263, "00")
            for (i in 148 until 156) h[i] = ' '.code.toByte()
            val sum = h.sumOf { it.toInt() and 0xff }
            put(148, sum.toString(8).padStart(6, '0')); h[154] = 0; h[155] = ' '.code.toByte()
            out.write(h); out.write(data)
            val pad = (512 - data.size % 512) % 512
            out.write(ByteArray(pad))
        }
        out.write(ByteArray(1024))
        return out.toByteArray()
    }

    // ---- What JamesDSP's main page shows (maps/james.dsp/crawl-flip2: 12_postgain_15_set, 20_main_geq_set) ----

    /** One thing on screen: its text, view id, top and bottom edge, and tick state (null = not a switch). */
    data class Seen(val text: String, val id: String, val top: Int, val bottom: Int, val checked: Boolean? = null)

    /** What was read off JamesDSP's main page so far (null = not seen yet). */
    data class Reading(val threshold: String? = null, val release: String? = null, val postGain: String? = null,
                       val eqOn: Boolean? = null, val nodes: Int? = null) {
        val complete: Boolean get() = threshold != null && release != null && postGain != null && eqOn != null && (eqOn == false || nodes != null)
        fun plus(o: Reading) = Reading(o.threshold ?: threshold, o.release ?: release, o.postGain ?: postGain, o.eqOn ?: eqOn, o.nodes ?: nodes)
        override fun toString() = "limiter threshold ${threshold ?: "?"}, limiter release ${release ?: "?"}, post gain ${postGain ?: "?"}, " +
            "equalizer ${when (eqOn) { true -> "on"; false -> "off"; null -> "?" }}" + (nodes?.let { ", $it nodes" } ?: "")
    }

    private fun num(s: String?): Float? = s?.let { Regex("-?\\d+(?:\\.\\d+)?").find(it)?.value?.toFloatOrNull() }

    /**
     * Reads one screenful: each value (:id/seekbar_value, "500.00ms") belongs to the row title (:id/title) just above it; the
     * equalizer's switch (:id/switchWidget) is the one level with the "Arbitrary response equalizer" title; ":id/node_count"
     * says "14 nodes". A row cut by the top edge (its title gone or clipped, its value still showing: the Flip 2's first run
     * lost "Post gain" that way, a whole page down) is read from the row below it: the three rows and the "Dynamic range
     * compander" heading always follow each other in that order, so the nearest value above the next title is this row's.
     * Nothing else is guessed.
     */
    private val NEXT_TITLE = mapOf("Limiter threshold" to "Limiter release", "Limiter release" to "Post gain", "Post gain" to "Dynamic range compander")

    fun read(items: List<Seen>): Reading {
        val titles = items.filter { it.id.endsWith(":id/title") }
        val values = items.filter { it.id.endsWith(":id/seekbar_value") }
        fun valueUnder(title: String): String? {
            titles.firstOrNull { it.text.trim().equals(title, true) }?.let { t ->
                val h = (t.bottom - t.top).coerceAtLeast(1)
                values.filter { it.top >= t.bottom - 2 && it.top - t.bottom < h * 3 }.minByOrNull { it.top }?.let { return it.text.trim() }
            }
            val next = titles.firstOrNull { it.text.trim().equals(NEXT_TITLE[title], true) } ?: return null
            val above = values.filter { it.bottom <= next.top + 2 }.maxByOrNull { it.bottom } ?: return null
            // Only when no other title sits between that value and the next row's title (so it can't be an earlier row's).
            return above.text.trim().takeIf { titles.none { t -> t !== next && t.top >= above.top && t.bottom <= next.top + 2 } }
        }
        val eqTitle = titles.firstOrNull { it.text.trim().equals("Arbitrary response equalizer", true) }
        val eqOn = eqTitle?.let { t ->
            val mid = (t.top + t.bottom) / 2
            items.firstOrNull { it.checked != null && it.id.endsWith(":id/switchWidget") && mid in it.top..it.bottom }?.checked
        }
        val nodes = items.firstOrNull { it.id.endsWith(":id/node_count") }?.text?.let { Regex("(\\d+) nodes?").find(it)?.groupValues?.get(1)?.toIntOrNull() }
        return Reading(valueUnder("Limiter threshold"), valueUnder("Limiter release"), valueUnder("Post gain"), eqOn, nodes)
    }

    /** Whether [r] is what the README asks for on [h] (values compared as numbers: "500.00ms" = 500). */
    fun asWanted(r: Reading, h: Handheld): Boolean = num(r.threshold) == LIMITER_THRESHOLD && num(r.release) == LIMITER_RELEASE &&
        num(r.postGain) == POST_GAIN && r.eqOn == true && r.nodes == nodes(h.eq).size

    // ---- What the shell can read ----

    /** `mount`: Jdsp4rp5's sound files are mounted (JamesDSP's library folder and the effects list). */
    fun mounted(mounts: String): Boolean = mounts.lines().any { Regex("\\son /vendor/lib/soundfx type tmpfs\\b").containsMatchIn(it) } &&
        mounts.lines().any { it.contains(" on /vendor/etc/audio_effects.xml type ") }

    /** `dumpsys media.audio_flinger`: Android's sound service has loaded JamesDSP's effect library. */
    fun libraryLoaded(flinger: String): Boolean = flinger.contains("/vendor/lib/soundfx/libjamesdsp.so")

    enum class Effect { PROCESSING, OFF, ABSENT }

    /**
     * `dumpsys media.audio_flinger`: JamesDSP's effect in a sound output's effect chain (crawl-flip2/35_audio_flinger_after_restart.txt):
     *   "Session State Registered Enabled Suspended:" / "00000   002   y          y       n" ... "- name: JamesDSP v4.01".
     * PROCESSING = there and Enabled "y"; OFF = there, not enabled (its power button is off: 40_audio_flinger_power_off.txt);
     * ABSENT = in no chain (30_audio_flinger_after_setup.txt).
     */
    fun effect(flinger: String): Effect {
        val lines = flinger.lines()
        var found = Effect.ABSENT
        for ((i, l) in lines.withIndex()) {
            if (!l.contains("Session State Registered Enabled")) continue
            val row = lines.getOrNull(i + 1)?.trim()?.split(Regex("\\s+")) ?: continue
            val named = lines.drop(i + 2).take(12).takeWhile { !it.contains("Session State Registered Enabled") }.any { it.contains("name: JamesDSP") }
            if (!named || row.size < 4) continue
            if (row[3] == "y") return Effect.PROCESSING
            found = Effect.OFF
        }
        return found
    }

    /** The audio session of that chain ("00000" = session 0, every sound: Legacy mode), for the log line. */
    fun effectSession(flinger: String): String? {
        val lines = flinger.lines()
        for ((i, l) in lines.withIndex()) {
            if (!l.contains("Session State Registered Enabled")) continue
            if (lines.drop(i + 2).take(12).none { it.contains("name: JamesDSP") }) continue
            return lines.getOrNull(i + 1)?.trim()?.split(Regex("\\s+"))?.firstOrNull()?.trimStart('0')?.ifEmpty { "0" }
        }
        return null
    }

    /** The app list's entry (an Obtainium-style GitHub entry: the newest release's APK), never on the ticked-by-default list. */
    const val LIST_ENTRY = """{"apps":[{"id":"it.kokoko3k.jdsp4rp5","url":"https://github.com/kokoko3k/jdsp4rp5.app","author":"kokoko3k","name":"Speaker EQ (JamesDSP)","preferredApkIndex":0,"additionalSettings":"{\"includePrereleases\":false,\"fallbackToOlderReleases\":true,\"apkFilterRegEx\":\"\",\"invertAPKFilter\":false,\"autoApkFilterByArch\":true,\"about\":\"Opt-in, Retroid Pocket 5 and Flip 2 only: better sound from the built-in speakers. Adds about 70 ms of sound delay and makes sound quieter. A reboot switches it off unless start at boot is on\"}","categories":["Tool"],"allowIdChange":false,"overrideSource":"GitHub"}]}"""

    /** Android Settings' own box that JamesDSP opens when its Legacy mode is off (title, and the package the box belongs to). */
    const val BACKGROUND_BOX = "^Let app always run in background\\?$"
    const val SETTINGS_PKG = "com.android.settings"

    /** Shown under To do by hand when a part couldn't be done or checked. */
    const val BY_HAND = "Open Jdsp4rp5: press Enable JDSP, then Install bundled JamesDSP. Open JamesDSP: limiter threshold -0.10 dB, " +
        "limiter release 500 ms, post gain 15 dB, switch on Arbitrary response equalizer, tap the graph > Edit as string and paste your handheld's " +
        "string from github.com/kokoko3k/jdsp4rp5.app; cog > Audio processing > Legacy mode on; power button on. Back in Jdsp4rp5 switch on Enable JamesDSP at boot."
}
