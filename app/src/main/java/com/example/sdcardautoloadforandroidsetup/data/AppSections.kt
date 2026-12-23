package com.example.sdcardautoloadforandroidsetup.data

/** 76y61 (1.1 plan, slice 2): the Apps page's five sections, and what is kept off it. */
object AppSections {
    const val EMULATORS = "Emulators"
    const val DUAL_SCREEN = "Dual-screen apps"
    const val FRONT_ENDS = "Front ends"
    const val PC = "PC games and streaming"
    const val TOOLS = "Tools"
    val ORDER = listOf(EMULATORS, DUAL_SCREEN, FRONT_ENDS, PC, TOOLS)

    const val SETS_UP = "Sets up for you"
    const val BY_HAND = "You set it up"

    /** The pack's own entries that are no app (GPU driver files, the pack itself): never a tile. */
    fun hidden(category: String, id: String): Boolean = category == "Track Only" && id != ESDE_CUSTOM

    /** "ES-DE Custom Systems": no app either, but RGF Setup puts its files into ES-DE (owner, 27 Nov), so it stays, under Tools. */
    const val ESDE_CUSTOM = "767644078"

    /** Tools that change how the handheld itself runs: shown only with "Show expert tools". */
    val EXPERT = setOf("de.langerhans.odintools", "com.moonbench.bifrost", "com.aure.clustertune", "com.kei.pulse",
        "local.nova.diagnostic", "com.med.sleepmanager")

    /** [dual] and [frontEnd] = RGF's own lists; they win over the pack's [category]. */
    fun of(category: String, dual: Boolean, frontEnd: Boolean, tool: Boolean): String = when {
        dual -> DUAL_SCREEN
        frontEnd || category == "Frontend" -> FRONT_ENDS
        tool || category == "Utilities" || category == "Track Only" -> TOOLS
        category == "PC Emulation" || category == "Streaming" -> PC
        else -> EMULATORS
    }
}
