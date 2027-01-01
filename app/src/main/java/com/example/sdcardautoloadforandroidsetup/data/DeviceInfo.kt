package com.example.sdcardautoloadforandroidsetup.data

import android.os.Build

/**
 * Which handheld this is and how strong it is, read from what Android reports (maker, model, chip),
 * so no device list has to be complete: a known chip gives the power level, and an unknown one
 * falls back on the GPU maker and RAM. The user can change the level on the Systems page.
 */
object DeviceInfo {

    /** 1 = up to PS1/N64/PSP/DS, 2 = + Dreamcast/Saturn/3DS, 3 = + PS2/GameCube/Vita/Xbox/PC, 4 = + Switch/Wii U/PS3/360. */
    val TIER_NAMES = mapOf(1 to "Basic", 2 to "Mid", 3 to "Strong", 4 to "Very strong")

    data class Detected(val name: String, val chip: String, val tier: Int, val knownChip: Boolean)

    private fun prop(key: String): String = try {
        val c = Class.forName("android.os.SystemProperties")
        (c.getMethod("get", String::class.java).invoke(null, key) as? String).orEmpty()
    } catch (_: Throwable) { "" }

    /**
     * Chip code (as Android reports it) -> (friendly chip name, tier). Matched case-insensitively at the
     * start of each code, first match wins, so model numbers (SoC model, checked first) and the more
     * specific patterns come before the platform code names that several chips share.
     * MediaTek boards often report "k6897v1_64"-style names, hence the (mt|k) prefix.
     * Sources: Geekbench 6 uploads (board names), Notebookcheck/Android Authority/retrohandhelds.gg
     * device pages; tiers follow Retro Game Corps / review consensus for handhelds on that chip.
     */
    private val CHIPS: List<Triple<Regex, String, Int>> = listOf(
        // ---- Qualcomm: gaming-branded model numbers first (they share platform names with phone chips).
        // G3x Gen 2 = QTI SG8275 (Notebookcheck); AYANEO Pocket S / DMG report board "kalama" (Geekbench).
        Triple(Regex("(?i)^sg8275"), "Snapdragon G3x Gen 2", 4),
        // G3x Gen 1 = SG8175P, a revised 888 (Notebookcheck); Razer Edge. PS2/GC fine, Switch light.
        Triple(Regex("(?i)^sg8175"), "Snapdragon G3x Gen 1", 3),
        // G1 Gen 2 = QTI SG4250P on board "parrot" (Geekbench, Retroid Pocket Classic). 4 Gen 2-class.
        Triple(Regex("(?i)^sg4250"), "Snapdragon G1 Gen 2", 2),
        // ---- Qualcomm flagship by model number and platform code name.
        Triple(Regex("(?i)^(sm8850|canoe)"), "Snapdragon 8 Elite Gen 5", 4), // "canoe" from Qualcomm kernel trees, not seen on a handheld yet
        // Retroid Pocket Duo: CQ7790S, Adreno 722, on board "sun" (read off the device, 24 Nov): far below the 8 Elite.
        Triple(Regex("(?i)^cq7790"), "Snapdragon 7-class (CQ7790)", 3),
        Triple(Regex("(?i)^(sm8750|sun(?![0-9]))"), "Snapdragon 8 Elite", 4), // AYN Odin 3, Konkr Pocket FIT 8 Elite; lookahead keeps Allwinner "sun50i..." out
        Triple(Regex("(?i)^sm8735"), "Snapdragon 8s Gen 4", 4),
        Triple(Regex("(?i)^(sm8650|qcs8650)"), "Snapdragon 8 Gen 3", 4),
        // "pineapple" is also reported by G3 Gen 3 (AYANEO Pocket S2 Pro) and G2 Gen 2 (Retroid Pocket G2,
        // which reviews put at about Odin 2 level: Notebookcheck, Steam Deck HQ) - all tier 4.
        Triple(Regex("(?i)^pineapple"), "Snapdragon 8 Gen 3 family (8 Gen 3 / G3 Gen 3 / G2 Gen 2)", 4),
        Triple(Regex("(?i)^(sm8635|cliffs)"), "Snapdragon 8s Gen 3", 4),
        Triple(Regex("(?i)^(sm8550|qcs8550)"), "Snapdragon 8 Gen 2", 4), // Retroid Pocket 6 reports QCS8550 (Geekbench)
        Triple(Regex("(?i)^kalama"), "Snapdragon 8 Gen 2 / G3x Gen 2", 4), // Odin 2 family, Thor, RP6, AYANEO Pocket S/DMG
        Triple(Regex("(?i)^(sm8475|sm8450|taro)"), "Snapdragon 8 Gen 1 / 8+ Gen 1", 3),
        Triple(Regex("(?i)^(sm8350|lahaina)"), "Snapdragon 888", 3),
        Triple(Regex("(?i)^(sm8250|kona)"), "Snapdragon 865/870", 3), // RP5 / RP Mini / RP Flip 2 report "kona" (Geekbench)
        Triple(Regex("(?i)^(sm8150|msmnile)"), "Snapdragon 855/860", 3),
        Triple(Regex("(?i)^(sdm845)"), "Snapdragon 845", 3), // AYN Odin (1) / Odin Pro: PS2 and GameCube well
        // ---- Qualcomm 7-series. Tier 3 unless the GPU is clearly weaker; not seen in handhelds, phone-class guesses noted.
        Triple(Regex("(?i)^sm7675"), "Snapdragon 7+ Gen 3", 3), // 8s Gen 3 CPU, weaker Adreno 732; kept at 3 (phone data only)
        Triple(Regex("(?i)^sm7475"), "Snapdragon 7+ Gen 2", 3),
        Triple(Regex("(?i)^sm7550"), "Snapdragon 7 Gen 3", 3),
        Triple(Regex("(?i)^(sm7325|sm7450|yupik)"), "Snapdragon 778 / 7 Gen 1", 3),
        Triple(Regex("(?i)^(sm7435|sm6450|sm4450|parrot)"), "Snapdragon 7s Gen 2 / 6 Gen 1 / G1 Gen 2 class", 2),
        // Logitech G Cloud: Snapdragon 720G, board "atoll" (Geekbench leak via Notebookcheck).
        Triple(Regex("(?i)^(sm7125|sm7150|atoll|sm6150|sdm710|sdm712)"), "Snapdragon 720G/730/710", 2),
        // Mangmi Air X: Snapdragon 662 (SM6115, mangmi.com / retrohandhelds.gg review).
        // 76x7 (owner, 7 Dec): Snapdragon 662 (SM6115) gets Vulkan, so it has its own row; the board "bengal" alone is also the 460.
        Triple(Regex("(?i)^sm6115"), "Snapdragon 662", 2),
        Triple(Regex("(?i)^(sm6375|sm6225|sm6125|sm4350|holi|bengal|trinket|sdm660|sdm665)"), "Snapdragon 6xx", 2),
        // ---- MediaTek.
        Triple(Regex("(?i)^(mt|k)6991"), "Dimensity 9400", 4),
        Triple(Regex("(?i)^(mt|k)6989"), "Dimensity 9300", 4), // AYANEO Pocket Play
        Triple(Regex("(?i)^(mt|k)6985"), "Dimensity 9200", 4),
        Triple(Regex("(?i)^((mt|k)6983|mt8798)"), "Dimensity 9000", 4),
        // Dimensity 8000-series: strong CPU, but Mali GPUs lag Adreno in Switch/PS3; reviews of RG557/RG477M
        // (Dimensity 8300, board "k6897v1_64" on Geekbench) place them with the 865 class.
        Triple(Regex("(?i)^(mt|k)6899"), "Dimensity 8400", 3),
        Triple(Regex("(?i)^(mt|k)6897"), "Dimensity 8300", 3),
        Triple(Regex("(?i)^(mt|k)6896"), "Dimensity 8200", 3),
        Triple(Regex("(?i)^(mt|k)6895"), "Dimensity 8000/8100", 3),
        Triple(Regex("(?i)^((mt|k)6893|(mt|k)6891|mt8791)"), "Dimensity 1100/1200", 3), // Retroid Pocket 4 Pro, AYANEO Pocket Air, Konkr Pocket FIT (older)
        Triple(Regex("(?i)^((mt|k)6885|(mt|k)6889|(mt|k)6873|(mt|k)6875)"), "Dimensity 1000/800", 3),
        Triple(Regex("(?i)^(mt|k)6878"), "Dimensity 7300", 3), // KT Pocket KT-R1
        Triple(Regex("(?i)^(mt|k)6886"), "Dimensity 7200", 3),
        Triple(Regex("(?i)^((mt|k)6877|mt8797)"), "Dimensity 900/920/1080", 3), // AYN Odin Lite, Retroid Pocket 4
        Triple(Regex("(?i)^((mt|k)6833|(mt|k)6853|(mt|k)6855)"), "Dimensity 700/720/930", 2),
        Triple(Regex("(?i)^((mt|k)6789|mt8781)"), "Helio G99", 2), // AYANEO Pocket Micro
        Triple(Regex("(?i)^((mt|k)6785|(mt|k)6781)"), "Helio G90T/G95/G96", 2), // AYANEO Pocket Air Mini (G90T)
        Triple(Regex("(?i)^((mt|k)6768|(mt|k)6769|mt8786|mt8788)"), "Helio G85", 2), // Konkr Pocket Block (MT8786V/CU, mt6768)
        Triple(Regex("(?i)^((mt|k)6771|mt8183)"), "Helio P60", 2),
        Triple(Regex("(?i)^mt8370"), "MediaTek Genio 510", 2), // Abxylute One Pro: 2x A78 + Mali-G57 MC2, G99 class
        Triple(Regex("(?i)^mt8365"), "MediaTek Genio 350", 1), // original Abxylute (cloud handheld), 4x A53
        Triple(Regex("(?i)^((mt|k)6765|(mt|k)6762|(mt|k)6580)"), "Helio G35/P22/MT6580", 1), // MT6580 = Retroid Pocket 2
        // ---- Unisoc. ums9620 board name confirmed on Anbernic RG556 Geekbench uploads ("ums9620_2h10").
        Triple(Regex("(?i)^(t820|t770|t760|ums9620)"), "Unisoc T820", 2), // RG556, RG406H/V, RG Cube, RG476H; PS2 hit-or-miss
        Triple(Regex("(?i)^(t618|t616|t612|t610|t606|ums512|ums9230)"), "Unisoc T6xx", 2), // RG405M/V, RP3+, Powkiddy X28
        Triple(Regex("(?i)^(t310|ums312)"), "Unisoc T310", 1), // Retroid Pocket 2+/2S/3
        Triple(Regex("(?i)^(sc9863|sp9863|ums9863)"), "Unisoc SC9863A", 1),
        // ---- Rockchip.
        Triple(Regex("(?i)^rk3588"), "Rockchip RK3588", 3), // GameForce Ace
        Triple(Regex("(?i)^rk3576"), "Rockchip RK3576", 2), // unverified in a handheld; A72 + Mali-G52 class
        Triple(Regex("(?i)^(rk3566|rk3568|rk356)"), "Rockchip RK3566", 1), // Anbernic RG353/RG503 Android, Abxylute E1
        Triple(Regex("(?i)^(rk3399|rk3326)"), "Rockchip RK3399/RK3326", 1),
        // ---- Allwinner (Android builds report sunXXiwY board names).
        Triple(Regex("(?i)^(a527|a523|t527|sun55i)"), "Allwinner A523/A527", 1), // GameMT E6 Max: 8x A55 + Mali-G57
        Triple(Regex("(?i)^(a133|sun50iw10)"), "Allwinner A133", 1),
        Triple(Regex("(?i)^(h700|h616|h618|sun50i)"), "Allwinner H700", 1),
        // ---- Amlogic (Powkiddy RGB10 Max 3 Pro-class): Dreamcast/PSP fine, 3DS weak, so tier 1. Board name unverified.
        Triple(Regex("(?i)^(s922|a311d|g12b)"), "Amlogic S922X/A311D", 1)
    )

    /** Build.MODEL values that read badly -> the name people know. Keys are lower case. */
    private val MODEL_NAMES = mapOf(
        "gr0006" to "Logitech G Cloud" // model number from the G Cloud Geekbench leaks (Notebookcheck / Liliputing)
    )

    fun detect(context: android.content.Context): Detected {
        val maker = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim().replace('_', ' ')
        // Retroid units report maker "Moorechip" (Geekbench), which nobody knows them by: keep just the model.
        // GammaOS fork: GammaOS reports model "GammaOS Next Lite", maker "unknown"; its ro.gammaos.device names the handheld.
        val name = GammaOs.deviceName() ?: MODEL_NAMES[model.lowercase()] ?: MODEL_NAMES[Build.MODEL.orEmpty().trim().lowercase()]
            ?: if (model.startsWith(maker, ignoreCase = true) || maker.isEmpty() || model.startsWith("Retroid", ignoreCase = true)) model
            else maker.lowercase().replaceFirstChar { it.uppercase() } + " " + model
        val codes = chipCodes()
        // Little memory: suggest up to tier 3 only, so the systems that need more aren't ticked by default.
        val ram = ramGb(context)
        fun suggested(tier: Int) = if (ram > 0 && ram < BIG_SYSTEMS_GB) minOf(tier, 3) else tier
        for (c in codes) CHIPS.firstOrNull { it.first.containsMatchIn(c) }?.let { return Detected(name, it.second, suggested(it.third), true) }
        // Unknown chip: a Qualcomm GPU with lots of RAM is usually a recent strong chip; otherwise assume mid.
        val ramGib = ram * 1e9 / (1024.0 * 1024 * 1024)
        val qcom = codes.any { it.contains("qcom", true) || it.startsWith("sm", true) } ||
            (Build.VERSION.SDK_INT >= 31 && Build.SOC_MANUFACTURER.contains("qti", true))
        val tier = when { qcom && ramGib >= 11 -> 4; ramGib >= 7 -> 3; else -> 2 }
        return Detected(name, codes.firstOrNull() ?: "unknown chip", tier, false)
    }

    /** This handheld's chip codes (SoC model first, then platform, board and hardware names), as [detect] checks them. */
    fun chipCodes(): List<String> = listOfNotNull(
        if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else null,
        prop("ro.soc.model"), prop("ro.board.platform"), prop("ro.hardware.chipname"), Build.BOARD, Build.HARDWARE
    ).map { it.trim() }.filter { it.isNotEmpty() && it != "unknown" }

    /**
     * Owner rule (7 Dec 2026): Vulkan is the standard graphics backend on Snapdragon 865 and stronger, the Duo and the 662; every other chip
     * (weaker Snapdragons, MediaTek, Unisoc, Rockchip, Allwinner, Amlogic, unknown) gets OpenGL. Names from [CHIPS].
     */
    private val VULKAN_CHIPS = setOf(
        "Snapdragon G3x Gen 2", "Snapdragon G3x Gen 1", "Snapdragon 8 Elite Gen 5", "Snapdragon 8 Elite", "Snapdragon 8s Gen 4",
        "Snapdragon 8 Gen 3", "Snapdragon 8 Gen 3 family (8 Gen 3 / G3 Gen 3 / G2 Gen 2)", "Snapdragon 8s Gen 3",
        "Snapdragon 8 Gen 2", "Snapdragon 8 Gen 2 / G3x Gen 2", "Snapdragon 8 Gen 1 / 8+ Gen 1", "Snapdragon 888", "Snapdragon 865/870",
        // Owner, 7 Dec: also the Retroid Pocket Duo (CQ7790S) and Snapdragon 662 (Mangmi Air X). The Duo Lite (Snapdragon 6xx) stays OpenGL.
        "Snapdragon 7-class (CQ7790)", "Snapdragon 662"
    )

    /** True when [codes] (from [chipCodes]) are a chip where Vulkan is the standard; the first code a [CHIPS] row knows decides. */
    fun vulkanStandard(codes: List<String>): Boolean {
        for (c in codes) CHIPS.firstOrNull { it.first.containsMatchIn(c.trim()) }?.let { return it.second in VULKAN_CHIPS }
        return false
    }

    /**
     * Total RAM in GB (1 GB = 1,000,000,000 bytes), or 0.0 if unknown. Android reports a little less than is
     * fitted, so in these units an 8 GB handheld reads about 7.7 and a 6 GB one about 5.8.
     */
    fun ramGb(context: android.content.Context): Double = try {
        val mi = android.app.ActivityManager.MemoryInfo()
        (context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager).getMemoryInfo(mi)
        mi.totalMem / 1e9
    } catch (_: Exception) { 0.0 }

    private const val BIG_SYSTEMS_GB = 7.5
    /** Switch, Wii U, PS3, Xbox 360: Android closed Eden for low memory on a handheld with 5.8 GB. */
    private val BIG_SYSTEMS = setOf("switch", "wiiu", "ps3", "xbox360")

    /** True if this system group ([SystemGroup.key]) needs more memory than [ramGb] (unknown memory counts as enough). */
    fun needsMoreMemory(key: String, ramGb: Double): Boolean = key in BIG_SYSTEMS && ramGb > 0 && ramGb < BIG_SYSTEMS_GB

    /** A system group on the Systems page: the apps that play it and the power level it needs. */
    data class SystemGroup(val key: String, val label: String, val tier: Int, val packages: List<String>)

    val SYSTEMS = listOf(
        SystemGroup("retro", "Retro (NES to SNES, arcade)", 1, listOf("com.retroarch.aarch64")),
        // Its own tile (owner, 26 Nov): inside "Retro" it always went to RetroArch, so DuckStation was never chosen.
        SystemGroup("psx", "PlayStation", 1, listOf("com.github.stenzek.duckstation", "com.nanodata.armsx")),
        SystemGroup("n64", "Nintendo 64", 1, listOf("org.mupen64plusae.v3.fzurita.pro", "io.github.gopher64.gopher64")),
        SystemGroup("psp", "PSP", 1, listOf("org.ppsspp.ppsspp", "org.ppsspp.ppssppgold")),
        SystemGroup("nds", "Nintendo DS", 1, listOf("me.magnum.melonds", "me.magnum.melondualds")),
        SystemGroup("dreamcast", "Dreamcast", 2, listOf("com.flycast.emulator", "io.recompiled.redream")),
        SystemGroup("n3ds", "3DS", 2, listOf("org.azahar_emu.azahar", "io.github.rfandango.azahar", "io.github.azaharplus.android", "io.github.lime3ds.android", "org.citra.emu")),
        SystemGroup("ps2", "PlayStation 2", 3, listOf("xyz.aethersx2.android", "xyz.aethersx2.cturnip", "xyz.aethersx2.tturnip", "com.armsx2")),
        SystemGroup("gc", "GameCube and Wii", 3, listOf("org.dolphinemu.dolphinemu")),
        SystemGroup("vita", "PS Vita", 3, listOf("org.vita3k.emulator")),
        SystemGroup("xbox", "Xbox", 3, listOf("com.rfandango.haku_x", "com.izzy2lost.x1box")),
        SystemGroup("pc", "PC games (Steam)", 3, listOf("app.gamenative", "com.droiddeck.launcher")),
        SystemGroup("switch", "Switch", 4, listOf("dev.eden.eden_emulator", "dev.igawa6.edenduo", "dev.lemon.lemon_emulator")),
        SystemGroup("wiiu", "Wii U", 4, listOf("info.cemu.cemu", DualScreenApps.WATERMELONU)),
        SystemGroup("ps3", "PlayStation 3", 4, listOf("aenu.aps3e", "com.armsx3")),
        SystemGroup("xbox360", "Xbox 360", 4, listOf("xendroid.compose", "emu.x360mobile.com", "app.bones360.emu"))
    )

    /** Front ends, chosen on their own page. */
    val FRONT_ENDS = listOf(
        "org.es_de.frontend" to "ES-DE",
        "com.neogamelab.neostation" to "NeoStation",
        "com.magneticchen.daijishou" to "Daijishō",
        "dev.cannoli.scorza" to "Cannoli",
        "com.retrohrai.launcher" to "RetroHrai",
        "rip.moth.cocoonshell" to "Cocoon FE",
        "com.iisulauncher" to "iiSU",
        "com.zneko.launcher" to "ZNeko Launcher", "com.ruby.wavelauncher" to "Wave Launcher", "jr.brian.home" to "Jarngreipr", // 76y58 (owner, 17 Dec)
        PantasRules.PACKAGE to "Pantas", // 31 Dec 2026 (owner): phones and tablets; free on Google Play
        "fyi.slot.konkr" to "slot." // 7 Dec 2026: RJNY pack v8.1.0 front end (TapScripts.SLOT_SETUP)
    ) + (if (GammaOs.isGammaOs) listOf("com.radikal.gamelauncher" to "Beacon") else emptyList()) // GammaOS fork (X55, 3 Dec)
}
