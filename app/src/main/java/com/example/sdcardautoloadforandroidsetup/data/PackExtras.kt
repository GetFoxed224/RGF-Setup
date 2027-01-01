package com.example.sdcardautoloadforandroidsetup.data

/**
 * 29 Dec 2026 (owner: "yes add support for DolphinCS and Seedless DS also", "ARMSX2 nightly and Eden Nightly ... can have a go at setting
 * them up"): apps that share another app's screens and files, with a package of their own. MEASURED on the AYN Thor: same first pages as
 * the app they come from.
 */
object PackExtras {
    const val DOLPHIN = "org.dolphinemu.dolphinemu"
    /** JoeysRetroHandhelds/DolphinCS: Dolphin 2612 with a choice of data folder; left on its default (Android/data), like Dolphin. */
    const val DOLPHIN_CS = "com.joeyos.dolphinemu"
    /** Medard22/Dolphin-MMJR2-VBI: plain files in mmjr2-vbi/Config on internal storage, the same keys as Dolphin for Handheld. */
    const val DOLPHIN_MMJR2 = "org.dolphinemu.mmjr"
    const val DOLPHIN_MMJR2_DIR = "mmjr2-vbi"
    /** The first MMJR2 (2.0-16805, which Anbernic installs on the RG 47G1): the same package and files, another folder. */
    const val DOLPHIN_MMJR2_OLD_DIR = "mmjr-revamp"
    const val ARMSX2_NIGHTLY = "com.armsx2.nightly"
    const val EDEN_NIGHTLY = "dev.eden.eden_emulator.nightly"
    /** SapphireRhodonite/SeedlessDS (by WatermelonDS's maker). */
    const val SEEDLESS = "com.seedlessds.app"

    /** Dolphins that keep their settings in Android/data/<package>/files/Config. */
    val DOLPHINS = linkedMapOf(DOLPHIN to "Dolphin", DOLPHIN_CS to "DolphinCS")

    /** The pack's id where it isn't the package the APK installs as (pack v9.1.0: Eden Nightly's APK is dev.eden.eden_emulator.nightly). */
    private val REAL_IDS = mapOf("dev.eden.eden_nightly" to EDEN_NIGHTLY)
    fun realId(id: String): String = REAL_IDS[id] ?: id
}
