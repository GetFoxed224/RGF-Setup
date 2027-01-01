package com.example.sdcardautoloadforandroidsetup.data

/**
 * Build 72 (BUILD72_SPEC 6, RUN70 R14; owner: update pop-ups handled, "press yes, wait 45 s, carry on" where the update
 * happens inside the app): one decision for the windows that can cover a step. Pure, unit-tested on the crawl dumps:
 * - Xendroid "No updates available" > OK: maps/xendroid.compose/crawl-0b11201-rotate/01-first.xml (XENDROID_CRAWL_0b11201_rotate.md)
 * - NeoStation "Systems Update Available" > LATER (owner, 17 Dec: No to every update): maps/com.neogamelab.neostation/crawl-1.0.0-rc.2-rotate/15-p15.xml
 * - Google Play wall (com.android.vending "Buy game"): never pressed, Back: maps/org.devmiyax.yabasanshioro2.pro/crawl-1.20.53-rp6/02-p01-fresh.xml
 * - Android's "<app> isn't responding" > Wait, never Close app: maps/com.armsx3/crawl-1.7.2-rotate/12-picked.xml (ARMSX3_CRAWL_1.7.2_rotate.md)
 * - Android's "Open with" chooser > Back: maps/info.cemu.cemu/crawl-0.5.2-duo/63-open-cemu-folder.xml (CEMU_CRAWL_0.5.2_duo.md)
 * - Azahar / Vita3K "Update Available" > Cancel (its OK only opens a web page): build 71's rule (APP_KNOWLEDGE 1.11).
 * Not built (cut): Cocoon's "is out" banner and Chrome, permission boxes (permissions are granted before each app opens).
 */
object WindowRules {
    /** One readable element: its text (or description) and the package of its window. */
    data class Seen(val text: String, val pkg: String)

    /** What to do: press [button] in [inPkg] (null = Back), then wait up to [waitGoneMs] for [gone] to go; [line] for the log. */
    data class Act(val window: String, val button: String?, val inPkg: String, val line: String, val gone: String? = null, val waitGoneMs: Long = 0)

    const val PLAY = "com.android.vending"

    private fun has(items: List<Seen>, pkg: String?, re: String): Boolean {
        val r = Regex(re, RegexOption.IGNORE_CASE)
        return items.any { (pkg == null || it.pkg == pkg) && r.containsMatchIn(it.text) }
    }

    /** The window on screen that needs an answer, or null. [app]: the package whose script runs. */
    fun decide(items: List<Seen>, app: String?): Act? = when {
        // Never pressed: Back only, and the Results line says so.
        has(items, PLAY, "^Buy game|buy it on Google Play") ->
            Act("Google Play wall", null, PLAY, "Google Play asks to buy it (nothing was pressed there)")
        has(items, "android", "isn.t responding\\s*$") && has(items, "android", "^Wait$") ->
            Act("isn't responding", "Wait", "android", "Android said it isn't responding: pressed Wait")
        has(items, "android", "^Open with$") && has(items, "android", "^Just once$|^Always$") ->
            Act("Open with", null, "android", "an \"Open with\" box opened and was closed")
        // 1.1 slice 1 (maps/_boxes/wave_avd.xml, Android 17 virtual handheld): Android's hint over an app's first full-screen page.
        has(items, "com.android.systemui", "^Viewing full screen$") && has(items, "com.android.systemui", "^Got it$") ->
            Act("full-screen hint", "Got it", "com.android.systemui", "Android's full-screen hint was closed")
        // 30 Dec (Retroid Pocket Flip, Android 11): older Androids draw the same hint from their own "android" package.
        has(items, "android", "^Viewing full screen$") && has(items, "android", "^Got it$") ->
            Act("full-screen hint", "Got it", "android", "Android's full-screen hint was closed")
        app == "xendroid.compose" && has(items, app, "^No updates available$") ->
            Act("Xendroid update box", "OK", app, "its \"No updates available\" box: OK")
        app == "com.neogamelab.neostation" && has(items, app, "^Systems Update Available") && has(items, app, "^UPDATE NOW$") ->
            Act("NeoStation update", "LATER", app, "its systems update offer: said No")
        (app == "org.azahar_emu.azahar" || app == "io.github.rfandango.azahar" || app == "io.github.azaharplus.android" || app == "io.github.lime3ds.android" || app == "org.vita3k.emulator") && has(items, app, "^Update Available$") ->
            Act("Update Available", "Cancel", app, "its \"Update Available\" box only opens a web page: closed")
        // Thor, 31 Dec: Eden Nightly's offer can pop up some seconds after it opens, over the button about to be pressed. No to every update.
        (app?.startsWith("dev.eden.") == true || app == "dev.igawa6.edenduo" || app == "dev.lemon.lemon_emulator") && has(items, app, "^Update Available$") && has(items, app, "^Cancel$") ->
            Act("Update Available", "Cancel", app, "its update offer: said No")
        else -> null
    }
}
