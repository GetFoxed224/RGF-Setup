package com.example.sdcardautoloadforandroidsetup.data

/**
 * Build 71 (RUN70 M6, maps/_controllers/KONKRADV_CONTROLLERS.md section 3): which input device is the handheld's pad, and
 * whether the handheld is D-pad only. Pure logic (unit-tested); MainViewModel feeds it Android's InputDevices.
 *
 * Run 70, Konkr Pocket Advance: "mtk-kpd" (the MediaTek keypad) was taken because it is built in, while the real controls
 * ("Microsoft X-box 360 pad") are on USB, so Android calls them external. Azahar, Cemu and Dolphin were then written for
 * the keypad (false passes). The pad is now chosen by what it has (gamepad source, face buttons, D-pad), never by its name
 * or by "external".
 */
object Controllers {

    /** One input device as RGF Setup sees it. */
    data class Device(
        val name: String,
        val gamepadSource: Boolean,
        val face: Int,          // how many of A, B, X, Y it has
        val shoulders: Int,     // how many of L1, R1
        val startSelect: Int,   // how many of Start, Select
        val dpad: Boolean,      // D-pad keys or a hat
        val external: Boolean,
        val virtual: Boolean = false
    )

    /** Devices that can be the pad: gamepad source, not virtual, at least two face buttons. A keypad is never one. */
    fun candidates(all: List<Device>): List<Device> =
        all.filter { !it.virtual && it.gamepadSource && it.face >= 2 }

    /**
     * The pad: the candidate with the most of face buttons, shoulders, Start/Select and D-pad; a tie goes to the built-in one,
     * then to the first listed. Null when there is none.
     */
    fun choose(all: List<Device>): Device? =
        candidates(all).withIndex().maxWithOrNull(compareBy<IndexedValue<Device>>(
            { it.value.face * 4 + it.value.shoulders * 2 + it.value.startSelect + (if (it.value.dpad) 2 else 0) },
            { if (it.value.external) 0 else 1 },
            { -it.index }
        ))?.value

    /**
     * In an emulator's device list: the entry whose text ends with the pad's name; else, when exactly one entry is listed,
     * that one (logged by the caller). Null when neither.
     */
    fun pickEntry(entries: List<String>, padName: String): String? =
        entries.firstOrNull { it.trim().endsWith(padName.trim(), true) } ?: entries.singleOrNull()

    /**
     * D-pad only, by model (GoldenCardBuild/handheld-controls.json, "confirmed" rows only). Keys are Build.MODEL with spaces,
     * "_" and "-" removed, lower case. True = no sticks, false = has sticks; a model not here is unknown (the wizard asks).
     */
    val MODELS: Map<String, Boolean> = mapOf(
        "gt78vn" to true,                 // Konkr Pocket Advance
        "pocketblock" to true,            // Konkr Pocket Block
        "rgrotate" to true,               // Anbernic RG Rotate
        "retroidpocketclassic" to true,   // Retroid Pocket Classic
        "rg557" to false,
        "retroidpocketflip2" to false,
        "retroidpocket6" to false,
        "retroidpocket3plus" to false,
        "aynthor" to false,
        "odin2portal" to false
    )

    fun modelKey(model: String): String = model.lowercase().filter { it.isLetterOrDigit() }

    /** True/false from the model table, or null when the model isn't known. */
    fun dpadOnlyByModel(model: String): Boolean? = MODELS[modelKey(model)]

    /**
     * Whether the handheld is D-pad only. Order: the user's answer ("Does your handheld have analogue sticks?", changeable
     * later), then the model table, then the old switch, then the pad's axes (unreliable: some pads list sticks they lack).
     */
    fun dpadOnly(userHasSticks: Boolean?, model: String, oldSwitch: Boolean, axesSayNoSticks: Boolean): Boolean =
        userHasSticks?.not() ?: dpadOnlyByModel(model) ?: (oldSwitch || axesSayNoSticks)

    /** The question is asked once, only when the model isn't in the table and the user hasn't answered. */
    fun shouldAsk(userHasSticks: Boolean?, model: String): Boolean = userHasSticks == null && dpadOnlyByModel(model) == null

    /** Built-in keypads that are never the pad (names seen so far). */
    val KEYPADS = listOf("mtk-kpd", "gpio-keys", "gpio_keys", "qpnp_pon", "pmic_pwrkey", "sprd-keypad")

    /**
     * A controller file written for a keypad (run 70: "mtk-kpd") is stale and is written again. [mapped]: the device name in
     * the file; [pads]: the pads Android lists now; [nonPads]: the other input devices listed now. A file for a pad that is
     * simply not connected now (the user's own Bluetooth pad) is left alone.
     */
    fun isStale(mapped: String?, pads: List<String>, nonPads: List<String> = emptyList()): Boolean {
        val m = mapped?.trim().orEmpty()
        if (m.isEmpty() || pads.any { m.endsWith(it.trim(), true) }) return false
        return KEYPADS.any { m.contains(it, true) } || nonPads.any { it.isNotBlank() && m.endsWith(it.trim(), true) }
    }
}
