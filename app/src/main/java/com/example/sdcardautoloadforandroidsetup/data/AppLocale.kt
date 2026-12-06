package com.example.sdcardautoloadforandroidsetup.data

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import java.util.Locale

/**
 * 1.0.1 language support, part 1 (owner, 3 Dec 2026; GoldenCardBuild/LANGUAGE_SUPPORT_PLAN.md). RGF's scripts find an app's
 * buttons by their English text. On Android 13+ an app RGF is about to read is switched to English for the run (Android's
 * per-app language, `cmd locale set-app-locales`, read back) and put back to its own language afterwards (read back too).
 * Its own language is saved (commit) before the switch, so a run that is cut off is put right when RGF next opens or runs.
 * Only apps proven to set up in another language (Build72cRules.LANGUAGE_PROVEN) get screen steps on a non-English
 * handheld; the rest keep today's "to do by hand". Android's own folder picker is handled by [SystemWords].
 * `--user 0`: every handheld we know has one user.
 */
object AppLocale {
    private const val KEY = "applocale_saved" // set of "<package>=<its own languages, or empty>"

    /** On for 1.0.1 (owner, 3 Dec): which apps it applies to is decided by Build72cRules.LANGUAGE_PROVEN. */
    const val ENABLED = true

    @Volatile var prefs: SharedPreferences? = null
    @Volatile var context: Context? = null

    /** Android 13+ can give one app its own language. */
    val perAppSupported: Boolean get() = Build.VERSION.SDK_INT >= 33

    /** The HANDHELD's language (not RGF's own, which a per-app language could change; plan F9). */
    fun systemLocale(): Locale {
        val c = context
        if (Build.VERSION.SDK_INT >= 33 && c != null) try {
            val lm = c.getSystemService(android.app.LocaleManager::class.java)
            lm?.systemLocales?.takeIf { !it.isEmpty }?.let { return it[0] }
        } catch (_: Exception) {}
        return try { android.content.res.Resources.getSystem().configuration.locales[0] } catch (_: Exception) { Locale.getDefault() }
    }

    fun handheldNotEnglish(locale: Locale = systemLocale()): Boolean = !locale.language.equals("en", ignoreCase = true)

    /** Its languages from `cmd locale get-app-locales` ("Locales for <pkg> for user 0 are [ja-JP]"), "" for the system's. */
    fun parseGet(out: String): String? {
        val m = Regex("""are \[([^\]]*)\]""").find(out) ?: return null
        return m.groupValues[1].trim()
    }

    /** [own] = the app's own languages ("" = it follows the handheld). English is needed unless it will show English anyway. */
    fun needsEnglish(own: String, handheldNotEnglish: Boolean): Boolean =
        if (own.isBlank()) handheldNotEnglish else !own.split(',').first().trim().startsWith("en", ignoreCase = true)

    fun setCommand(qPkg: String, locales: String): String = "cmd locale set-app-locales $qPkg --user 0 --locales ${ShizukuShell.q(locales)}"
    private fun getLocales(pkg: String): String? = parseGet(ShizukuShell.run("cmd locale get-app-locales ${ShizukuShell.q(pkg)} --user 0").text)

    enum class Switch { NOT_NEEDED, ENGLISH, FAILED }

    /** Before RGF reads [pkg]'s screens: English for this run, its own language saved first (once, committed), read back. */
    fun english(pkg: String): Switch {
        val prefs = prefs ?: return Switch.FAILED
        if (!ENABLED || !perAppSupported) return Switch.FAILED
        val saved = prefs.getStringSet(KEY, emptySet()).orEmpty()
        if (saved.none { it.startsWith("$pkg=") }) {
            val own = getLocales(pkg) ?: return Switch.FAILED
            if (!needsEnglish(own, handheldNotEnglish())) return Switch.NOT_NEEDED
            if (!prefs.edit().putStringSet(KEY, saved + "$pkg=$own").commit()) return Switch.FAILED // plan F8
        }
        ShizukuShell.run(setCommand(ShizukuShell.q(pkg), "en-US"))
        return if (getLocales(pkg)?.startsWith("en") == true) Switch.ENGLISH else Switch.FAILED // plan F7: read back
    }

    /** Apps still switched to English by RGF (shown on the Ready page while any are left over). */
    fun leftOver(): List<String> = prefs?.getStringSet(KEY, emptySet()).orEmpty().map { it.substringBefore('=') }

    /**
     * Every app back to its own language, read back (plan F5, F7). [skip]: apps still running a parked job (an ARMSX3 or RPCSX
     * compile, plan F4): a language change rebuilds their screen, so they keep their entry for the next chance. An entry for an
     * app no longer installed is dropped (uninstalling clears its language anyway, plan F10).
     */
    fun restoreAll(skip: Set<String> = emptySet(), log: (String) -> Unit) {
        val prefs = prefs ?: return
        val saved = prefs.getStringSet(KEY, emptySet()).orEmpty()
        if (saved.isEmpty()) return
        val pm = context?.packageManager
        var back = 0
        val left = saved.filter { entry ->
            val pkg = entry.substringBefore('='); val own = entry.substringAfter('=')
            if (pkg in skip) return@filter true
            if (pm != null && !installed(pm, pkg)) return@filter false
            ShizukuShell.run(setCommand(ShizukuShell.q(pkg), own))
            val ok = getLocales(pkg)?.let { now -> sameLocales(now, own) } == true
            if (ok) back++
            !ok
        }.toSet()
        prefs.edit().putStringSet(KEY, left).commit()
        if (back > 0) log("Language: $back app(s) put back to their own language (read back)")
        val failed = left.map { it.substringBefore('=') }.filter { it !in skip }
        if (failed.isNotEmpty()) log("Language: ${failed.joinToString()} still in English. $RETRY_NOTE")
    }

    /** Plan F6: Android's Settings has no Language page for most emulators, so the cure is RGF itself. */
    const val RETRY_NOTE = "Open RGF Setup with Wireless debugging (or Shizuku) connected and it puts them back; uninstalling the app also clears it"

    fun sameLocales(a: String, b: String): Boolean = a.replace(" ", "").equals(b.replace(" ", ""), ignoreCase = true)

    private fun installed(pm: PackageManager, pkg: String): Boolean = try { pm.getPackageInfo(pkg, 0); true } catch (_: Exception) { false }

    /** Plan F12: one text for the Ready page and the Preflight warning (Android 12 and older, or apps not proven yet). */
    const val OLD_ANDROID_NOTE = "This handheld isn't set to English. RGF Setup reads the emulators' English buttons, so set Android to " +
        "English (Settings > System > Languages) for Set Up, then switch it back"
}
