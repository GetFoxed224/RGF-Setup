package com.example.sdcardautoloadforandroidsetup.data

import android.content.Context
import android.content.pm.ApplicationInfo
import java.io.File

/**
 * GammaOS (TheGammaSqueeze's LineageOS builds for handhelds). GammaOS fork, phase 1 (owner, 29 Nov 2026).
 *
 * - Detected by `ro.gammaos.build.version` (Duo Lite: 1.5.0, `ro.gammaos.device` = retroidpocketduolite).
 * - Root shell: GammaOS ships adbd as root, without authentication (`ro.adb.secure=0`), listening on TCP 5555, so RGF connects
 *   to 127.0.0.1:5555 with no pairing ([AdbWireless.connect]); owner approved using it, 29 Nov. Magisk `su` ([RootShell]) is
 *   the second way.
 * - Owner rule: **never change an app GammaOS installed** ([isProtected]): RGF doesn't install over it, write its files or run
 *   scripts in it. Checked in MainViewModel.mayChange / installApk and in [StorageAccess.write].
 */
object GammaOs {

    private fun prop(key: String): String = try {
        val c = Class.forName("android.os.SystemProperties")
        (c.getMethod("get", String::class.java).invoke(null, key) as? String).orEmpty().trim()
    } catch (_: Throwable) { "" }

    /**
     * GammaOS's own version ("1.5.0"), empty when this isn't GammaOS. Older GammaOS Core builds (Powkiddy X55, RK3566,
     * Android 13 TV GSI, 3 Dec) have no ro.gammaos.* props: there `ro.lineage.version` = "GammaOS_Core_Beta3" -> "Core Beta3".
     */
    val version: String by lazy { coreVersion(prop("ro.gammaos.build.version"), prop("ro.lineage.version")) }

    /** Core builds: only ro.lineage.version says GammaOS (no nano mode, one screen, adbd runs as shell, screen reading works). */
    val isCore: Boolean by lazy { prop("ro.gammaos.build.version").isEmpty() && version.isNotEmpty() }

    internal fun coreVersion(gamma: String, lineage: String): String = when {
        gamma.isNotEmpty() -> gamma
        lineage.startsWith("GammaOS", ignoreCase = true) -> lineage.substring(7).trim('_', ' ', '-').replace('_', ' ').ifEmpty { "Core" }
        else -> ""
    }
    val isGammaOs: Boolean get() = version.isNotEmpty()
    /** GammaOS's device code ("retroidpocketduolite"). */
    val device: String by lazy { prop("ro.gammaos.device") }
    /** "lite", or empty. */
    val variant: String by lazy { prop("ro.gammaos.variant") }

    const val ADB_PORT = 5555

    /**
     * GammaOS (nano) after a boot draws its home straight to the screens (DRM), with `sys.gammaos.nano.app_launched` = 0.
     * An app started any other way than from GammaOS's launcher (adb, RGF's own restart) then sits hidden behind it, and apps
     * RGF opens can stop drawing (Cocoon's Welcome froze on both handhelds, 3 Dec). Opening RGF from GammaOS's launcher hands
     * the screens over (app_launched 1). Flipping the props ourselves does NOT hand them over, so the user is told instead.
     */
    val homeOwnsScreens: Boolean get() = isGammaOs && !isCore && prop("sys.gammaos.nano.app_launched") == "0"

    const val OPEN_FROM_LAUNCHER = "Open RGF Setup from GammaOS's own launcher, then press Start. Opened another way, GammaOS keeps " +
        "its home on the screens and the apps RGF Setup opens can't show."

    /**
     * Shell prefix for starting Java programs (app_process: RGF's tap helper). GammaOS starts its adbd early in boot, so its
     * shells have no BOOTCLASSPATH and app_process aborts ("BOOTCLASSPATH and DEX2OATBOOTCLASSPATH must not be empty", Duo
     * Lite, 30 Nov). Copied from zygote's environment only when missing; a no-op everywhere else. Values hold no spaces.
     */
    val SHELL_ENV: String get() = if (!isGammaOs) "" else
        "if [ -z \"\$BOOTCLASSPATH\" ]; then for v in \$(tr '\\0' '\\n' < /proc/\$(pidof zygote64 | cut -d' ' -f1)/environ | " +
        "grep -E '^(BOOTCLASSPATH|DEX2OATBOOTCLASSPATH|SYSTEMSERVERCLASSPATH|ANDROID_[A-Z_]+)='); do export \"\$v\"; done; fi; "

    /**
     * GammaOS's open root adb: adbd runs as root, asks for no key, and listens on 5555. Whether the port answers is checked
     * when connecting; this only reads the settings that say it should.
     */
    val openAdb: Boolean get() = isGammaOs && prop("ro.adb.secure") == "0" &&
        (prop("persist.adb.tcp.port") == ADB_PORT.toString() || prop("service.adb.tcp.port") == ADB_PORT.toString())

    /** Device codes -> the name people know. Unknown codes are spelled out from the code. */
    private val DEVICE_NAMES = mapOf(
        "retroidpocketduolite" to "Retroid Pocket Duo Lite",
        "anbernicrgds" to "Anbernic RG DS",
        "retroidpocketduo" to "Retroid Pocket Duo",
        "retroidpocketmini" to "Retroid Pocket Mini",
        "retroidpocket5" to "Retroid Pocket 5",
        "retroidpocketflip2" to "Retroid Pocket Flip 2",
        "retroidpocketclassic" to "Retroid Pocket Classic",
        "retroidpocket4pro" to "Retroid Pocket 4 Pro",
        "retroidpocket4" to "Retroid Pocket 4"
    )

    /** "Retroid Pocket Duo Lite (GammaOS 1.5.0)", or null when this isn't GammaOS. (ro.product.model says "GammaOS Next Lite".) */
    fun deviceName(): String? {
        if (!isGammaOs) return null
        val d = device.lowercase()
        val name = DEVICE_NAMES[d] ?: d.takeIf { it.isNotEmpty() }?.let { spell(it) }
            ?: prop("ro.product.vendor.model").takeIf { isCore && it.isNotBlank() }?.let { "$it handheld" } ?: "GammaOS handheld"
        return "$name (GammaOS $version)"
    }

    /** "retroidpocketx" -> "Retroid Pocket X" (best effort for codes not in the table). */
    internal fun spell(code: String): String {
        var s = code
        for (w in listOf("retroid", "pocket", "anbernic", "ayn", "odin", "thor", "mini", "duo", "lite", "flip", "classic", "pro"))
            s = s.replace(w, " $w ")
        return s.split(' ').filter { it.isNotBlank() }.joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
    }

    /**
     * Apps GammaOS puts on the handheld (seen on the Duo Lite, 29 Nov): its emulators, launcher and tools. Never changed by RGF.
     * Magisk, Shizuku and the browser are listed too so nothing ever touches them.
     */
    val SHIPPED: Set<String> = setOf(
        "com.retroarch.aarch64", "org.ppsspp.ppsspp", "com.flycast.emulator", "org.mupen64plusae.v3.fzurita",
        "com.dsemu.drastic", "com.magneticchen.daijishou", "com.aurora.store", "com.mixplorer",
        "org.mozilla.firefox_beta", "com.topjohnwu.magisk", "moe.shizuku.privileged.api"
    )

    @Volatile private var bundled: Set<String>? = null

    /** Package names of the installer APKs GammaOS keeps in /system/etc (Duo Lite: RetroArch_aarch64.apk, drastic_r2.6.0.4a.apk). */
    fun bundledPackages(context: Context): Set<String> {
        bundled?.let { return it }
        val found: Set<String> = try {
            val pm = context.packageManager
            val top = File("/system/etc").listFiles().orEmpty()
            val apks = top.filter { it.isFile && it.name.endsWith(".apk", true) } +
                top.filter { it.isDirectory }.flatMap { d -> d.listFiles().orEmpty().filter { it.isFile && it.name.endsWith(".apk", true) } }
            apks.mapNotNull { f -> try { pm.getPackageArchiveInfo(f.absolutePath, 0)?.packageName } catch (_: Throwable) { null } }.toSet()
        } catch (_: Throwable) { emptySet() }
        bundled = found
        return found
    }

    /** True when [pkg] is one of GammaOS's own apps (owner rule: never change it). Always false off GammaOS. */
    fun isProtected(context: Context?, pkg: String): Boolean {
        if (!isGammaOs || pkg.isEmpty()) return false
        if (pkg.startsWith("com.gammaos.")) return true
        if (context == null) return pkg in SHIPPED
        // GammaOS Core (Powkiddy X55, 3 Dec): none of the nano list was installed (the owner had removed them), and RGF Setup
        // refused to install RetroArch, PPSSPP and Flycast ("it came with GammaOS"). An app that isn't on the handheld has no
        // GammaOS setting to keep: only an installed copy counts as GammaOS's own.
        val ai = try { context.packageManager.getApplicationInfo(pkg, 0) } catch (_: Throwable) { null } ?: return false
        // An install RGF Setup made itself (its gcinstall_ record matches this install) is RGF's to set up, not GammaOS's
        // (X55, 3 Dec: RetroArch, PPSSPP and Flycast installed by RGF were then skipped as "GammaOS's").
        val ours = try {
            val first = context.packageManager.getPackageInfo(pkg, 0).firstInstallTime
            context.getSharedPreferences("golden_card", Context.MODE_PRIVATE).getLong("gcinstall_$pkg", -1L) == first
        } catch (_: Throwable) { false }
        if (ours) return false
        if (pkg in SHIPPED || pkg in bundledPackages(context)) return true
        return ai.flags and ApplicationInfo.FLAG_SYSTEM != 0
    }

    /**
     * GammaOS's own Turnip driver as a driver zip in Download (name only), for emulators' driver managers; empty when there is
     * none. Set by [prepareTurnip] at the start of a run.
     */
    @Volatile var turnipZip: String = ""

    /**
     * Puts GammaOS's Turnip (TheGammaSqueeze's gammaos-turnip, built for this handheld's Adreno) into [downloads] as an
     * adrenotools zip (meta.json + .so), the format Azahar, Eden and Dolphin import. Made from the copy GammaOS's own 3DS
     * emulator uses (/system/etc/azahar-nano/gpu_drivers/<driver>/: the newest, 27 Nov on the Duo Lite), else copied from
     * /vendor/etc/gammaos-turnip-*.zip. Taken from the handheld itself at run time, so it is never shipped in the APK and always
     * matches the GammaOS build. An existing zip of the same name is reused. Returns the zip's name, or "".
     */
    fun prepareTurnip(downloads: File): String {
        turnipZip = ""
        if (!isGammaOs) return ""
        try {
            val dirs = File("/system/etc/azahar-nano/gpu_drivers").listFiles().orEmpty()
                // Only Turnip: GammaOS keeps other drivers there too (Duo Lite: malisx2-g52, a Mali driver).
                .filter { d -> d.isDirectory && d.name.contains("turnip", true) && File(d, "meta.json").isFile && d.listFiles().orEmpty().any { it.name.endsWith(".so") } }
            dirs.maxByOrNull { File(it, "meta.json").lastModified() }?.let { d ->
                val meta = org.json.JSONObject(File(d, "meta.json").readText())
                val ver = meta.optString("packageVersion").ifBlank { "build" }.replace(Regex("[^A-Za-z0-9._-]"), "")
                val name = d.name.replace(Regex("[^A-Za-z0-9._-]"), "-") + "-" + ver + ".zip"
                val dest = File(downloads, name)
                if (!dest.isFile || dest.length() < 100_000) {
                    val tmp = File(downloads, "$name.rgfpart")
                    java.util.zip.ZipOutputStream(tmp.outputStream().buffered()).use { z ->
                        for (f in d.listFiles().orEmpty().filter { it.isFile }) {
                            z.putNextEntry(java.util.zip.ZipEntry(f.name)); f.inputStream().use { it.copyTo(z) }; z.closeEntry()
                        }
                    }
                    if (!tmp.renameTo(dest)) { tmp.copyTo(dest, true); tmp.delete() }
                }
                turnipZip = name
                return name
            }
            File("/vendor/etc").listFiles().orEmpty().filter { it.isFile && it.name.startsWith("gammaos-turnip", true) && it.name.endsWith(".zip", true) }
                .maxByOrNull { it.lastModified() }?.let { src ->
                    val dest = File(downloads, src.name)
                    if (!dest.isFile || dest.length() != src.length()) src.copyTo(dest, true)
                    turnipZip = src.name
                    return src.name
                }
        } catch (_: Exception) {}
        return ""
    }

    /**
     * The screen GammaOS treats as its main (top) one: `persist.gammaos.nano.primary_display` holds its display port
     * (Duo Lite 130 = Android display 0; RG DS 1, while Android opens apps on port 0, the bottom screen). Android names each
     * built-in screen "Built-in Screen (port N)".
     */
    private fun mainScreenId(context: Context): Int? {
        val port = prop("persist.gammaos.nano.primary_display").toIntOrNull() ?: return null
        val dm = context.getSystemService(android.hardware.display.DisplayManager::class.java) ?: return null
        return dm.displays.firstOrNull { Regex("\\(port (\\d+)\\)").find(it.name.orEmpty())?.groupValues?.get(1)?.toIntOrNull() == port }?.displayId
    }

    /**
     * On the wrong screen of a two-screen GammaOS handheld: moves RGF Setup's task to the main (top) one with
     * `am display move-stack <task> <display>` (proven on the RG DS, 30 Nov: task 2 to display 2 = port 1). Needs the root
     * shell, so it waits for it in the background (up to 60 s; Magisk may still be waiting for GRANT). Never on other
     * systems, one-screen handhelds, or when already there.
     */
    /** GammaOS's main screen's Android display id, or 0 (not GammaOS, one screen, or unknown). */
    fun mainDisplay(context: Context): Int = if (!isGammaOs) 0 else try { mainScreenId(context) ?: 0 } catch (_: Throwable) { 0 }

    /**
     * RG DS (2 Dec): Android opens RGF Setup on display 0, which there is the bottom screen under GammaOS's Control Centre, so
     * a run's end left it hidden and "in front" said no. Moves RGF Setup's own task to GammaOS's main screen (root shell, now).
     * Nothing when that screen is display 0 (Duo Lite) or on other systems.
     */
    fun moveSelfToMainScreen(context: Context) {
        val target = mainDisplay(context)
        if (target == 0 || !ShizukuShell.isReady) return
        if (android.os.Build.VERSION.SDK_INT < 29) return // TaskInfo.taskId is Android 10+ (main supports Android 9; GammaOS is 12+)
        val task = try { context.getSystemService(android.app.ActivityManager::class.java)?.appTasks?.firstOrNull()?.taskInfo?.taskId } catch (_: Throwable) { null } ?: return
        try { ShizukuShell.run("am display move-stack $task $target") } catch (_: Throwable) {}
        hideLauncherLayer()
    }

    /**
     * GammaOS draws its launcher layer ("Game"/"Applications" tile) over an app that it didn't open itself, on the top screen,
     * until these props say an app was launched. RG DS by hand (2 Dec): it sticks only once the app is drawn, and in this
     * order with about a second between: show_overlay 1, app_launched 1, show_overlay 0 (set straight after am start or
     * move-stack, the tile sometimes came back). It doesn't touch the bottom screen's Control Centre. GammaOS resets these
     * itself when it opens an app from its own launcher.
     */
    fun hideLauncherLayer() {
        if (!isGammaOs || !ShizukuShell.isReady) return
        try {
            for (cmd in listOf("setprop sys.gammaos.nano.show_overlay 1", "setprop sys.gammaos.nano.app_launched 1", "setprop sys.gammaos.nano.show_overlay 0")) {
                Thread.sleep(1_000)
                ShizukuShell.run(cmd)
            }
        } catch (_: Throwable) {}
    }

    fun moveToMainScreen(activity: android.app.Activity) {
        if (!isGammaOs) return
        val target = try { mainScreenId(activity) } catch (_: Throwable) { null } ?: return
        val here = try {
            if (android.os.Build.VERSION.SDK_INT >= 30) activity.display?.displayId
            else @Suppress("DEPRECATION") activity.windowManager.defaultDisplay?.displayId
        } catch (_: Throwable) { null } ?: return
        if (here == target) return
        val task = activity.taskId
        kotlin.concurrent.thread(isDaemon = true, name = "gammaos-screen") {
            val until = System.currentTimeMillis() + 60_000
            while (!ShizukuShell.isReady && System.currentTimeMillis() < until) Thread.sleep(1_000)
            if (ShizukuShell.isReady) try { ShizukuShell.run("am display move-stack $task $target") } catch (_: Throwable) {}
        }
    }

    /**
     * GammaOS's per-app "Dual-Stack Display" (GammaOS menu > app > X Options > Dual-Stack Display > Enabled), stored as a comma
     * list in `persist.gammaos.dualstack.pkgs` (found by the owner on the Duo Lite, 30 Nov). An app on it keeps the bottom
     * screen for its own picture (a 3DS/DS bottom screen) instead of GammaOS's Control Center covering it.
     * Owner OK'd RGF switching it on for the dual-screen emulators it sets up (30 Nov): only adding, never removing.
     */
    const val DUAL_STACK_PROP = "persist.gammaos.dualstack.pkgs"

    /** Emulators that draw a second (bottom) screen of their own. */
    val DUAL_SCREEN_APPS: List<String> = listOf(
        "io.github.rfandango.azahar", "org.azahar_emu.azahar", "io.github.azaharplus.android", "org.citra.emu", "me.magnum.melonds", "me.magnum.melondualds"
    )

    /**
     * Runs [block] with [pkg] off GammaOS's Dual-Stack list (put back afterwards). An app on the list makes GammaOS close every
     * other app when it opens, RGF Setup included (RG DS: "DualStack killed package: com.retrogodfox.rgfsetup"), so RGF
     * takes it off for any launch of its own: folder hand-overs and the first launch (RG DS check, 1 Dec).
     */
    inline fun <T> offDualStack(pkg: String, block: () -> T): T {
        val ds = if (isGammaOs) try { ShizukuShell.run("getprop $DUAL_STACK_PROP").text.trim() } catch (_: Exception) { "" } else ""
        val onList = ds.split(',').map { it.trim() }.contains(pkg)
        if (onList) ShizukuShell.run("setprop $DUAL_STACK_PROP ${ShizukuShell.q(ds.split(',').map { it.trim() }.filter { it.isNotEmpty() && it != pkg }.joinToString(","))}")
        try { return block() } finally { if (onList) ShizukuShell.run("setprop $DUAL_STACK_PROP ${ShizukuShell.q(ds)}") }
    }

    /** [current] without the [DUAL_SCREEN_APPS] that aren't [installed]; other entries are kept as they are. */
    fun pruneUninstalled(current: String, installed: (String) -> Boolean): String {
        val items = current.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val kept = items.filter { it !in DUAL_SCREEN_APPS || installed(it) }
        return if (kept.size == items.size) current else kept.joinToString(",")
    }

    /** Android keeps at most 91 characters in a non-read-only system property. */
    const val PROP_MAX = 91

    /**
     * [current] with [pkg] added (comma list, nothing removed, no duplicates); [current] itself when it is there already;
     * null when it wouldn't fit in [PROP_MAX] characters.
     */
    fun withPackage(current: String, pkg: String): String? {
        val items = current.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        if (pkg in items) return current
        val next = (items + pkg).joinToString(",")
        return next.takeIf { it.length <= PROP_MAX }
    }

    /**
     * Azahar's custom portrait layout for GammaOS's Dual-Stack (proven on the RG DS, 30 Nov: "correct" per the owner).
     * Dual-Stack runs the app as one tall window as wide as the top screen and cuts it in two: the top screen's height goes to
     * the top screen, the rest (the bottom screen scaled to that width) to the bottom one (RG DS log: app=640x960, crops
     * 0-480 and 480-960). Azahar's default portrait layout starts the bottom 3DS screen at 384, so it showed too high.
     * Here each 3DS screen fits its own half, aspect kept and centred: top 400x240 (5:3), bottom 320x240 (4:3).
     * Keys are Azahar's config.ini [Layout] names; portrait_layout_option 1 = custom.
     */
    fun dualStackPortraitLayout(topW: Int, topH: Int, bottomW: Int, bottomH: Int): Map<String, Int> {
        val w = topW
        val bh = Math.round(bottomH.toDouble() * w / bottomW).toInt()
        fun fit(boxW: Int, boxH: Int, aw: Int, ah: Int): IntArray {
            val s = minOf(boxW.toDouble() / aw, boxH.toDouble() / ah)
            val fw = Math.round(aw * s).toInt(); val fh = Math.round(ah * s).toInt()
            return intArrayOf((boxW - fw) / 2, (boxH - fh) / 2, fw, fh)
        }
        val t = fit(w, topH, 400, 240)
        val b = fit(w, bh, 320, 240)
        return linkedMapOf(
            "portrait_layout_option" to 1,
            "custom_portrait_top_x" to t[0], "custom_portrait_top_y" to t[1],
            "custom_portrait_top_width" to t[2], "custom_portrait_top_height" to t[3],
            "custom_portrait_bottom_x" to b[0], "custom_portrait_bottom_y" to topH + b[1],
            "custom_portrait_bottom_width" to b[2], "custom_portrait_bottom_height" to b[3]
        )
    }

    /** (top, bottom) screen sizes on a two-screen GammaOS handheld: top = GammaOS's main screen. Null if not two screens. */
    fun screenSizes(context: Context): Pair<android.graphics.Point, android.graphics.Point>? {
        val dm = context.getSystemService(android.hardware.display.DisplayManager::class.java) ?: return null
        val built = dm.displays.filter { Regex("\\(port \\d+\\)").containsMatchIn(it.name.orEmpty()) }
        if (built.size < 2) return null
        val mainId = mainScreenId(context) ?: built.first().displayId
        val top = built.firstOrNull { it.displayId == mainId } ?: return null
        val bottom = built.firstOrNull { it.displayId != mainId } ?: return null
        fun size(d: android.view.Display) = android.graphics.Point().also { p ->
            val m = d.mode; p.x = maxOf(m.physicalWidth, m.physicalHeight); p.y = minOf(m.physicalWidth, m.physicalHeight) }
        return size(top) to size(bottom)
    }

    /** Turns Dual-Stack Display on for [pkg] (root shell). "on", "already on", or why not ("no room"/an error). */
    fun enableDualStack(pkg: String): String {
        val raw = try { ShizukuShell.run("getprop $DUAL_STACK_PROP").text.trim() } catch (e: Exception) { return "couldn't read the list (${e.message})" }
        // RG DS check (1 Dec): entries RGF added for apps since uninstalled kept their slot and filled the 91 characters.
        // Only RGF's own emulators that aren't installed any more are taken out; every other entry stays.
        val cur = pruneUninstalled(raw) { p -> ShizukuShell.run("pm path ${ShizukuShell.q(p)}").text.contains("package:") }
        if (cur != raw) ShizukuShell.run("setprop $DUAL_STACK_PROP ${ShizukuShell.q(cur)}")
        val next = withPackage(cur, pkg) ?: return "no room"
        if (next == cur) return "already on"
        ShizukuShell.run("setprop $DUAL_STACK_PROP ${ShizukuShell.q(next)}")
        val back = ShizukuShell.run("getprop $DUAL_STACK_PROP").text.trim()
        return if (back.split(',').map { it.trim() }.contains(pkg)) "on" else "didn't read back"
    }

    @Volatile var appContext: Context? = null

    /** The protected app whose own folder [path] is in (Android/data|obb|media/<pkg>, /data/data/<pkg>, /data/user/N/<pkg>), else null. */
    fun protectedOwner(path: String): String? {
        if (!isGammaOs) return null
        val m = OWN_DIR.find(path) ?: return null
        val pkg = m.groupValues[1]
        return pkg.takeIf { isProtected(appContext, it) }
    }

    internal val OWN_DIR = Regex("/(?:Android/(?:data|obb|media)|data/data|data/user(?:_de)?/\\d+)/([A-Za-z0-9_.]+)(?:/|$)")

    /** Thrown by a write into a GammaOS app's own folder. */
    class Protected(pkg: String) : java.io.IOException("$pkg came with GammaOS, so RGF Setup leaves it as GammaOS set it")
}
