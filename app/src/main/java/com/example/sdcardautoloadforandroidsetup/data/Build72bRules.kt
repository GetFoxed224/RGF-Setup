package com.example.sdcardautoloadforandroidsetup.data

/**
 * Build 72b (GoldenCardBuild/BUILD72B_FIXES.md): small pure rules behind the fixes, unit-tested in Build72bTest.
 */
object Build72bRules {

    // ---- Item 1: names the user sees come from manifest.json ----

    /**
     * The name to show for a list entry [id] called [listName] by the pack: the manifest's [manifestName] when it differs
     * (RG557: the pack calls X1 Box "Xemu Android"), null = keep [listName]. [keep]: entries with their own wording (ES-DE's
     * "choose your APK" row, the two NetherSX2-Turnip builds).
     */
    fun userName(id: String, listName: String, manifestName: String?, keep: Boolean = false): String? =
        if (keep || manifestName.isNullOrBlank() || manifestName == listName || id.isBlank()) null else manifestName

    /** A pack's description with the X1 Box project's own names put right ("xemu" is the upstream project, never shown). */
    fun scrub(text: String): String = text.replace(Regex("(?i)xemu android"), "X1 Box").replace(Regex("(?i)\\bxemu\\b"), "X1 Box")

    // ---- Item 2: a user's untick wins ----

    /** The app a ticked system card adds when none of its apps is ticked: the first the user never unticked (null = none). */
    fun cardPick(ids: List<String>, unticked: Set<String>): String? = ids.firstOrNull { it !in unticked }

    // ---- Item 7: ES-DE tick ----

    /** True when ticking ES-DE must ask for the user's APK: only a new tick, not installed, and no APK chosen yet. */
    fun esdeNeedsFile(isEsde: Boolean, alreadyTicked: Boolean, installed: Boolean, apkChosen: Boolean): Boolean =
        isEsde && !alreadyTicked && !installed && !apkChosen

    // ---- Item 9: low-memory kill ----

    /** What Results says for a run Android closed part-way. */
    const val KILLED = "Android closed RGF Setup part-way (often because the handheld was short of memory)"

    /** A saved run whose stop reason is still the "cut off" mark while the run was in progress = killed, not stopped. */
    fun wasKilled(savedStop: String, runInProgress: Boolean): Boolean = runInProgress && savedStop == KILLED

    /** The app to close before the next script opens [next] (frees memory): the last one opened, unless it is [next] or parked. */
    fun toClose(last: String?, next: String, keepOpen: Set<String>): String? =
        last?.takeIf { it.isNotBlank() && it != next && it !in keepOpen }

    // ---- Item 11: "picked" lines keep their storage id ----

    // Build 72c C14 (owner): folder places keep their storage id too, as the picked lines do: "games folder: XXXX-XXXX:...",
    // folder map "<system> = XXXX-XXXX:...", and paths "/storage/XXXX-XXXX/..." (X1 Box BIOS, BIOS looked for in...).
    // Other mentions (the "SD Card (XXXX-XXXX)" title) stay hidden.
    private val PICKED = Regex("(picked |games folder: |= |/storage/)([0-9A-Fa-f]{4})-([0-9A-Fa-f]{4})(?=[:/),;\\s]|$)")
    private const val MARK = "\u0001"

    /** Hides the storage id of each folder place ("picked XXXX-XXXX:", paths...) from the card-id scrub (see [restorePicked]). */
    fun protectPicked(text: String): String = PICKED.replace(text) { m -> m.groupValues[1] + m.groupValues[2] + MARK + m.groupValues[3] }

    fun restorePicked(text: String): String = text.replace(MARK, "-")

    // ---- Item 14: APKs too new for this Android ----

    /** Android's name for an API level (only the ones that matter for a minSdk line). */
    fun androidName(sdk: Int): String = when (sdk) {
        26 -> "Android 8"; 27 -> "Android 8.1"; 28 -> "Android 9"; 29 -> "Android 10"; 30 -> "Android 11"; 31 -> "Android 12"; 32 -> "Android 12L"; 33 -> "Android 13"
        34 -> "Android 14"; 35 -> "Android 15"; 36 -> "Android 16"; else -> "Android (API $sdk)"
    }

    /** null = it can be installed here; else the reason it can't ("needs Android 12L or newer (this handheld has Android 12)"). */
    fun tooOld(minSdk: Int, deviceSdk: Int): String? =
        if (minSdk <= 0 || minSdk <= deviceSdk) null
        else "needs ${androidName(minSdk)} or newer (this handheld has ${androidName(deviceSdk)})"

    // ---- Item 20: a games folder is never an artwork/media/backup folder ----

    private val NOT_GAMES = setOf("art", "artwork", "media", "downloaded_media", "backup", "backups", "config", "configs", "guides",
        "logs", "saves", "savestates", "states", "wallpapers", "bios", "screenshots", "themes", "videos", "manuals")

    /** True for a folder name that never holds a system's games (Rotate 72a: RetroHrai's games folder became ROMs/Art). */
    fun notGamesFolder(name: String): Boolean = name.trim().lowercase().replace(Regex("[^a-z0-9_]"), "") in NOT_GAMES

    // ---- Items 8/19: iiSU already onboarded ----

    /**
     * What to do with iiSU after it opened (Rotate 72a / RP6 run 72: an onboarded iiSU opens on its library, which shows
     * nothing readable, and the onboarding walk waited for pages that never came). [onboarding]: an onboarding page title was
     * seen; [waitedMs]: how long it has been looked for. "walk" = run the onboarding pages; "done" = already set up;
     * "wait" = look again.
     */
    fun iisuStart(onboarding: Boolean, waitedMs: Long, limitMs: Long = 20_000): String = when {
        onboarding -> "walk"
        waitedMs >= limitMs -> "done"
        else -> "wait"
    }

    // ---- Item 23 (owner): Flycast's Graphics API is always Vulkan ----

    /**
     * Flycast emu.cfg [config] `pvr.rend` (maps/com.flycast.emulator/crawl-2.7-portal/settings/after-crawl/emu.cfg: "pvr.rend = 0",
     * Graphics API OpenGL, Transparent Sorting Per Triangle). Flycast's RenderType: 0 OpenGL, 3 OpenGL OIT, 4 Vulkan, 5 Vulkan OIT;
     * per-triangle sorting kept, so Vulkan = 4. The value 4 is from Flycast's source, not yet read back from its own menu.
     */
    const val FLYCAST_VULKAN = "4"

    /** [cfg] with pvr.rend = Vulkan; null = no [config] section yet (Flycast not started once): left alone. */
    fun flycastVulkan(cfg: String): String? = flycastRend(cfg, FLYCAST_VULKAN)

    /** 76x7: [cfg] with pvr.rend = [value] (the chip's standard API, from GraphicsApi.flycastRend); null = no [config] yet. */
    fun flycastRend(cfg: String, value: String): String? {
        val line = Regex("""(?m)^pvr\.rend[ \t]*=.*$""")
        if (line.containsMatchIn(cfg)) return cfg.replace(line, "pvr.rend = $value")
        val head = Regex("""(?m)^\[config][ \t]*$""").find(cfg) ?: return null
        return cfg.substring(0, head.range.last + 1) + "\npvr.rend = $value" + cfg.substring(head.range.last + 1)
    }

    /** The pvr.rend value in [cfg], or null. */
    fun flycastRenderer(cfg: String): String? = Regex("""(?m)^pvr\.rend[ \t]*=[ \t]*(\S*)""").find(cfg)?.groupValues?.get(1)
}
