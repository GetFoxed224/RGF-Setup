package com.example.sdcardautoloadforandroidsetup.data

/** Test 75t (AYANEO Pocket Air Mini 75): old card ids left in aPS3e's and hakuX's config files. Unit-tested in Test75tTest. */
object Build75tRules {
    /** App -> its text config files under Android/data/<pkg>/files. Game data (isos, hdd.img, saves, caches) is never in this list. */
    val CONFIG_FILES: Map<String, List<String>> = mapOf(
        "aenu.aps3e" to listOf("aps3e/config/game_list.json", "aps3e/config/config.yml", "aps3e/config/games.yml"),
        "com.rfandango.haku_x" to listOf("x1box/xe" + "mu.toml"), // split: user-facing code never spells the engine's name (Build72bTest item1)
        // 76k (Duo 76g: the card is now F929-FA97, these still named 191C-1A43): Eden's game folders (content:// tree URIs, percent-encoded)
        // and Vita3K's data folder ("pref-path: /storage/ID/Vita3K/"). Azahar and Citra keep theirs in Android's own grant list (not a file).
        "dev.eden.eden_emulator" to listOf("config/config.ini"), "dev.igawa6.edenduo" to listOf("config/config.ini"), "dev.lemon.lemon_emulator" to listOf("config/config.ini"), PackExtras.EDEN_NIGHTLY to listOf("config/config.ini"),
        "org.vita3k.emulator" to listOf("config.yml")
    )
    const val MAX_BYTES = 4L * 1024 * 1024

    // JSON writes "/" as "\/", so a tree URI reads tree\/ID in aPS3e's game_list.json.
    private val USE = Regex("""(/storage/|tree[\\]?/|document[\\]?/)([0-9A-Fa-f]{4}-[0-9A-Fa-f]{4})""")

    /** Card ids that config [text] points at ("/storage/ID/", or an ID in a content tree/document URI). */
    fun idsIn(text: String): Set<String> = USE.findAll(text).map { it.groupValues[2].uppercase() }.toSet()

    /** The ids in [text] that are not in [mounted] (all upper case). */
    fun staleIds(text: String, mounted: Set<String>): Set<String> = idsIn(text).filter { it !in mounted.map { m -> m.uppercase() } }.toSet()

    /** [text] with every stale id changed to [current]; the same text when nothing is stale. Nothing else is touched. */
    fun repoint(text: String, mounted: Set<String>, current: String): String {
        val m = mounted.map { it.uppercase() }.toSet()
        return USE.replace(text) { r -> if (r.groupValues[2].uppercase() in m) r.value else r.groupValues[1] + current }
    }

    /** "/storage/F929-FA97" -> "F929-FA97"; null for internal storage or anything that isn't a card id. */
    fun cardId(cardRoot: String): String? = Regex("""^/storage/([0-9A-Fa-f]{4}-[0-9A-Fa-f]{4})/?$""").find(cardRoot.trim())?.groupValues?.get(1)?.uppercase()

    fun line(name: String, file: String, old: Set<String>, current: String) =
        "$name: $file pointed at a card that isn't in this handheld (${old.sorted().joinToString()}); now $current (backup kept, read back)"

    // 76k: the same ids with the folder after them, so a stale id is only changed when that folder exists on the card in use.
    private val STORAGE_REL = Regex("""(/storage/)([0-9A-Fa-f]{4}-[0-9A-Fa-f]{4})(/?)([^\s"'\\,;}]*)""")
    private val TREE_REL = Regex("""(tree[\\]?/)([0-9A-Fa-f]{4}-[0-9A-Fa-f]{4})(%3A|:)([^"'\s\\,;}]*)""", RegexOption.IGNORE_CASE)

    private fun decode(rel: String): String = try { java.net.URLDecoder.decode(rel.replace("+", "%2B"), "UTF-8").trim('/') } catch (_: Exception) { rel.trim('/') }

    /**
     * [text] with a stale id changed to [current] only where [exists] says the same folder is on the current card (it is given the folder
     * relative to the card, "Roms/switch", "Vita3K"; an id with no folder after it counts as existing). A stale id whose folder is not on the card
     * stays as it is, so nothing is pointed at a place that isn't there.
     */
    fun repointExisting(text: String, mounted: Set<String>, current: String, exists: (String) -> Boolean): String {
        val m = mounted.map { it.uppercase() }.toSet()
        fun fix(r: MatchResult, relGroup: Int): String {
            val id = r.groupValues[2]
            if (id.uppercase() in m) return r.value
            val rel = decode(r.groupValues[relGroup])
            return if (rel.isEmpty() || exists(rel)) r.value.replaceFirst(id, current) else r.value
        }
        return TREE_REL.replace(STORAGE_REL.replace(text) { fix(it, 4) }) { fix(it, 4) }
    }

    /** True when [text] holds a content:// tree grant (Android's own folder access, which a rewritten path does not carry). */
    fun hasContentTree(text: String): Boolean = Regex("""content:[\\]?/[\\]?/com\.android\.externalstorage""").containsMatchIn(text)

    fun grantTodo(name: String, folder: String) =
        "$name: its game folder now points at the card in use, but Android keeps its folder access separately. Open $name and add \"$folder\" again (its Settings, game folders) so the games show."

    /** WatermelonDS / melonDS: the dialog shown when Android restored the ROM list without the folder access (Duo, 76g). */
    val RESTORED_DIALOG = "restored the ROM list without restoring folder access"
    const val RESTORED_DIALOG_TEXT = "Android restored the ROM list without restoring folder access. Re-add your ROM folder in Settings to authorize it again."

    /** What to do next while opening DuckStation's side menu for its RetroAchievements page (Odin 3, 76g: "couldn't find Navigate up", once in a run). */
    enum class MenuAction { DONE, PRESS_NAVIGATE_UP, WAIT, PRESS_BACK, GIVE_UP }

    /**
     * [menuOpen]: the menu's Start BIOS/Start File rows are shown. [navigateUp]: the back arrow is shown. [waitedMs]: how long it has been looked for
     * with fresh reads. [backPressed]: Back was already pressed once. Waits up to 10 s for the arrow; then Back once (re-opening Settings is the next
     * round's job, the page being the list again); then gives up with the old message.
     */
    fun menuAction(menuOpen: Boolean, navigateUp: Boolean, waitedMs: Long, backPressed: Boolean): MenuAction = when {
        menuOpen -> MenuAction.DONE
        navigateUp -> MenuAction.PRESS_NAVIGATE_UP
        waitedMs < 10_000 -> MenuAction.WAIT
        !backPressed -> MenuAction.PRESS_BACK
        waitedMs < 20_000 -> MenuAction.WAIT
        else -> MenuAction.GIVE_UP
    }
}
