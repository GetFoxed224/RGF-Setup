package com.example.sdcardautoloadforandroidsetup.data

/**
 * 76i (owner): when RGF Setup does not know a handheld, it has a go: it finds the closest known handheld (Android version, GPU family,
 * power class, screen class, sticks, card) and sets the new one up the same way, saying so plainly. Pure rules (no Android calls), unit-tested
 * in HandheldMatchTest. Every step still reads its result back; a failure is a To do line. Vendor-specific steps are only ever used on an
 * exactly known model (see [Plan.vendorSteps]).
 */
object HandheldMatch {
    enum class Gpu(val label: String) { ADRENO("Adreno"), MALI("Mali"), POWERVR("PowerVR"), OTHER("other GPU") }
    enum class Screen { SMALL, MID, FULL }

    /** What this handheld is, read at the start. [model] is Build.MODEL; [tier] is DeviceInfo's power class (1-4). */
    data class Fingerprint(
        val model: String, val sdk: Int, val gpu: Gpu, val tier: Int, val shortSidePx: Int, val dpadOnly: Boolean? = null,
        val builtInPad: Boolean = true, val hasCard: Boolean? = null, val access: String = "none", val touch: Boolean = true
    )

    /** A handheld RGF Setup knows (its facts are from owner devices and LESSONS_LEARNED section 2; proven ones are in CHANGELOG_1.0.1). */
    data class Profile(val id: String, val name: String, val modelKey: String, val sdk: Int, val gpu: Gpu, val tier: Int,
                       val screen: Screen, val dpadOnly: Boolean, val card: Boolean)

    data class Match(val profile: Profile, val score: Int, val exact: Boolean, val why: List<String>)

    /** What RGF Setup does on this handheld, from its real facts plus the nearest profile where a fact is unknown. */
    data class Plan(val turnip: Boolean, val fingerTapsOnOldAndroid: Boolean, val freshReads: Boolean, val dpadOnly: Boolean,
                    val speakerEq: Boolean, val vendorSteps: Boolean)

    val PROFILES: List<Profile> = listOf(
        Profile("rp6", "Retroid Pocket 6", "retroidpocket6", 33, Gpu.ADRENO, 4, Screen.FULL, false, true),
        Profile("flip2", "Retroid Pocket Flip 2", "retroidpocketflip2", 33, Gpu.ADRENO, 3, Screen.FULL, false, true),
        Profile("rp5", "Retroid Pocket 5", "retroidpocket5", 33, Gpu.ADRENO, 3, Screen.FULL, false, true),
        Profile("nova", "Retroid Pocket Nova", "retroidpocketnova", 33, Gpu.ADRENO, 4, Screen.FULL, false, true),
        Profile("classic", "Retroid Pocket Classic", "retroidpocketclassic", 34, Gpu.ADRENO, 2, Screen.FULL, true, true),
        Profile("duo", "Retroid Pocket Duo", "retroidpocketduo", 36, Gpu.ADRENO, 3, Screen.FULL, false, true),
        // 76y72 (GitHub issue 1, 15 Dec: a Duo Lite 4/64 GB on its own Android 14 was guessed as a Classic). Four Retroid two-screen
        // models (goretroid.com, read 21 Dec 2026): Duo (Q-7790, Adreno 722, Android 16); Duo Lite 4+64 and 6+128 (QCS6125, Adreno 610,
        // Android 15; the owner's read 17 Nov: SDK 35, board trinket, 1920x1080 + 1280x960); Duo Lite+ 8+128 (Q-7790, Adreno 722, Android 16,
        // the Duo's chip). Their menus are built like the Duo's (owner, 21 Dec). Their exact Build.MODEL names were never read, so any model
        // starting "Retroid Pocket Duo Lite" is the Lite family, and its chip (power, Android version) picks Lite or Lite+ ([sameFamily]).
        Profile("duolite", "Retroid Pocket Duo Lite", "retroidpocketduolite", 35, Gpu.ADRENO, 2, Screen.FULL, false, true),
        Profile("duoliteplus", "Retroid Pocket Duo Lite+", "retroidpocketduoliteplus", 36, Gpu.ADRENO, 3, Screen.FULL, false, true),
        Profile("thor", "AYN Thor", "aynthor", 33, Gpu.ADRENO, 4, Screen.FULL, false, true),
        Profile("odin2portal", "AYN Odin 2 Portal", "odin2portal", 33, Gpu.ADRENO, 4, Screen.FULL, false, true),
        Profile("odin3portal", "AYN Odin 3 Portal", "odin3portal", 35, Gpu.ADRENO, 4, Screen.FULL, false, true),
        Profile("rgdds", "Anbernic RG DDS", "rgdds", 36, Gpu.ADRENO, 4, Screen.MID, false, true),
        Profile("rg55g1", "Anbernic RG 55G1", "rg55g1", 34, Gpu.ADRENO, 2, Screen.FULL, false, true),
        Profile("rg557", "Anbernic RG 557", "rg557", 34, Gpu.MALI, 3, Screen.FULL, false, false),
        Profile("rg405v", "Anbernic RG 405V", "rg405v", 31, Gpu.MALI, 2, Screen.SMALL, false, true),
        Profile("rotate", "Anbernic RG Rotate", "rgrotate", 32, Gpu.MALI, 2, Screen.MID, true, true),
        Profile("rp3plus", "Retroid Pocket 3+", "retroidpocket3plus", 30, Gpu.MALI, 2, Screen.MID, false, true),
        Profile("pocketblock", "Konkr Pocket Block", "pocketblock", 31, Gpu.MALI, 2, Screen.MID, true, true),
        Profile("gt78vn", "AYANEO / Konkr Pocket Advance (GT78-VN)", "gt78vn", 30, Gpu.MALI, 2, Screen.MID, true, true),
        // 30 Dec 2026: the first Flip (T618, read from the owner's handheld: Android 11, 752x1336, two sticks). At the end, so that a tie
        // for an unknown handheld still goes to the ones proven earlier.
        Profile("flip1", "Retroid Pocket Flip", "retroidpocket35flip", 30, Gpu.MALI, 2, Screen.MID, false, true),
        // RG 47G1: 4:3 1280x960, same chip and Android as the RG 55G1. Build.MODEL read 30 Dec.
        Profile("rg47g1", "Anbernic RG 47G1", "rg47g1", 34, Gpu.ADRENO, 2, Screen.FULL, false, true)
    )

    /** Short side of the screen in pixels: up to 500 small (480x640), up to 800 mid (720x720, 960x640), above that full (1080). */
    fun screenClass(shortSidePx: Int): Screen = when { shortSidePx <= 500 -> Screen.SMALL; shortSidePx <= 800 -> Screen.MID; else -> Screen.FULL }

    /** Adreno / Mali / PowerVR from the GL renderer text ("Adreno (TM) 740", "Mali-G52"); falls back on the chip maker. */
    fun gpuFamily(glRenderer: String, qualcomm: Boolean): Gpu = when {
        glRenderer.contains("adreno", true) -> Gpu.ADRENO
        glRenderer.contains("mali", true) -> Gpu.MALI
        glRenderer.contains("powervr", true) || glRenderer.contains("img ", true) -> Gpu.POWERVR
        qualcomm -> Gpu.ADRENO
        else -> Gpu.OTHER
    }

    private fun key(model: String) = Controllers.modelKey(model)

    private fun score(fp: Fingerprint, p: Profile): Pair<Int, List<String>> {
        var s = 0
        val why = mutableListOf<String>()
        val dSdk = Math.abs(fp.sdk - p.sdk)
        s += when (dSdk) { 0 -> 30; 1 -> 22; 2 -> 14; 3 -> 8; else -> 0 }
        if (dSdk <= 1) why += "Android ${p.sdk.toAndroid()}"
        if (fp.gpu == p.gpu) { s += 40; why += p.gpu.label }
        val dTier = Math.abs(fp.tier - p.tier)
        s += when (dTier) { 0 -> 20; 1 -> 10; else -> 0 }
        val sc = screenClass(fp.shortSidePx)
        if (sc == p.screen) { s += 10; why += "similar screen" } else if (Math.abs(sc.ordinal - p.screen.ordinal) == 1) s += 4
        when (fp.dpadOnly) { null -> s += 5; p.dpadOnly -> { s += 10; why += if (p.dpadOnly) "D-pad only" else "sticks" }; else -> {} }
        when (fp.hasCard) { null -> s += 2; p.card -> s += 4; else -> {} }
        return s to why
    }

    /** The closest known handheld. A model that is on the list matches itself exactly (+1000 so identical-looking handhelds never swap). */
    fun nearest(fp: Fingerprint): Match {
        val ranked = PROFILES.map { p ->
            val exact = key(fp.model).isNotEmpty() && (key(fp.model) == p.modelKey || sameFamily(key(fp.model), p.modelKey))
            val (s, why) = score(fp, p)
            Match(p, s + if (exact) 1000 else 0, exact, why)
        }
        return ranked.maxByOrNull { it.score }!!
    }

    /** 76y72: the Duo Lite family (Lite 4+64, 6+128, Lite+): whatever follows "Retroid Pocket Duo Lite" in the model name, both profiles
     *  match exactly and the score (chip power, Android version) picks between them. The Duo itself is not in it. */
    private const val DUO_LITE = "retroidpocketduolite"
    fun sameFamily(modelKey: String, profileKey: String): Boolean = modelKey.startsWith(DUO_LITE) && profileKey.startsWith(DUO_LITE)

    /** sdk 30 = Android 11, 31 and 32 = Android 12, 33 = 13, 34 = 14, 35 = 15, 36 = 16. */
    private fun Int.toAndroid(): Int = when { this <= 30 -> this - 19; this <= 32 -> 12; else -> this - 20 }

    /** The plain sentence for the Ready page and the log; null when the model is known. */
    fun plainLine(fp: Fingerprint, m: Match): String? {
        if (m.exact) return null
        val bits = listOf("Android ${fp.sdk.toAndroid()}", fp.gpu.label).joinToString(", ")
        return "RGF Setup doesn't know this handheld yet. It looks closest to ${m.profile.name} ($bits), so it will set it up the same way. " +
            "Every step is checked after it is done, and anything that doesn't work is listed under To do."
    }

    /** What to do here. Facts that were read (GPU, Android version) are used as read; the sticks answer and layout come from the nearest profile only when unread. */
    fun plan(fp: Fingerprint, m: Match): Plan = Plan(
        turnip = fp.gpu == Gpu.ADRENO,                       // Turnip only on Adreno, known or not
        fingerTapsOnOldAndroid = fp.sdk <= 30,               // Android 11 and older: the finger-tap routes
        freshReads = fp.sdk >= 34,                           // Android 14+: a fresh read before every look
        dpadOnly = fp.dpadOnly ?: m.profile.dpadOnly,
        speakerEq = SpeakerEq.offered(fp.model),             // JamesDSP: the Retroid Pocket 5 / Flip 2 only, never by a guess
        vendorSteps = m.exact                                // vendor-specific steps only on a model RGF Setup knows exactly
    )

    /** The guess is acted on only for a handheld whose model is not on the list; a known model behaves exactly as before. */
    fun actOnGuess(m: Match): Boolean = !m.exact

    /** One line about what was read, for the log. */
    fun fingerprintLine(fp: Fingerprint): String =
        "Handheld read: model ${fp.model.ifEmpty { "(unknown)" }}, Android ${fp.sdk.toAndroid()} (sdk ${fp.sdk}), ${fp.gpu.label}, power ${fp.tier}, " +
            "screen ${screenClass(fp.shortSidePx)} (${fp.shortSidePx} px), ${when (fp.dpadOnly) { true -> "D-pad only"; false -> "sticks"; null -> "sticks unknown" }}, " +
            "${if (fp.builtInPad) "built-in pad" else "no built-in pad"}, card ${fp.hasCard ?: "unknown"}, access ${fp.access}, touch ${if (fp.touch) "yes" else "no"}"

    /** What the guess decides, one plain line each (logged when the guess is used). */
    fun decisionLines(fp: Fingerprint, m: Match, p: Plan): List<String> = listOf(
        "Guess: closest known handheld is ${m.profile.name} (score ${m.score}; ${m.why.joinToString(", ").ifEmpty { "weak match" }})",
        "Guess: Turnip GPU drivers ${if (p.turnip) "used (Adreno)" else "not used (" + fp.gpu.label + ")"}",
        "Guess: ${if (p.dpadOnly) "D-pad only" else "analogue sticks"} unless you answer the sticks question",
        "Guess: Android ${fp.sdk.toAndroid()} screen reading: ${if (p.fingerTapsOnOldAndroid) "finger-tap routes" else if (p.freshReads) "a fresh read before every look" else "node-by-node reads"}",
        "Guess: vendor-specific steps off, speaker EQ off"
    )
}
