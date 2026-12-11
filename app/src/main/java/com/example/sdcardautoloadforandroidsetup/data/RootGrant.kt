package com.example.sdcardautoloadforandroidsetup.data

import android.annotation.SuppressLint
import android.net.Uri

/**
 * GammaOS fork, files-only setup (owner, 30 Nov 2026): gives an app a folder the way Android's folder picker does, with no
 * picker (GammaOS's nano mode has no accessibility service, so pickers can't be pressed).
 *
 * Proven on the Duo Lite, 30 Nov (Android 14): the app's launcher activity is started as root with the tree URI and
 * --grant-read/write/persistable/prefix, which gives it a temporary, persistable grant (dumpsys activity permissions:
 * "persistable=0x3"); then takePersistableUriPermission(uri, read|write, pkg) as root (it holds FORCE_PERSISTABLE_URI_PERMISSIONS)
 * makes it permanent, so the app finds it in getPersistedUriPermissions() exactly as after "Use this folder". The app is
 * closed again afterwards. (IActivityManager.newUriPermissionOwner, the other route, is gone in Android 14.)
 */
object RootGrant {
    /**
     * Grants [treeUri] (a content://…/tree/… URI) to [pkg] persistently. Needs a root shell (GammaOS's adb) and the app's
     * [launcher] activity ("pkg/cls"). Returns null when done, else why not.
     */
    fun grant(apk: String, pkg: String, launcher: String, treeUri: String): String? {
        // An app on GammaOS's Dual-Stack list makes GammaOS close every other app when it opens, RGF Setup included (RG DS,
        // 30 Nov: "DualStack killed package: com.retrogodfox.rgfsetup"), so it comes off the list for these seconds only
        // (Fable review 2: every recipe, not just Azahar's).
        return GammaOs.offDualStack(pkg) { grantNow(apk, pkg, launcher, treeUri) }
    }

    private fun grantNow(apk: String, pkg: String, launcher: String, treeUri: String): String? {
        val start = MainScreen.start("-W -n ${ShizukuShell.q(launcher)} -a android.intent.action.MAIN -d ${ShizukuShell.q(treeUri)} " +
            "--grant-read-uri-permission --grant-write-uri-permission --grant-persistable-uri-permission --grant-prefix-uri-permission 2>&1")
        if (!start.text.contains("Status: ok") && !start.text.contains("Activity:")) return "couldn't open it to hand over the folder: " + start.text.trim().takeLast(200)
        val r = run(apk, pkg, treeUri, "")
        ShizukuShell.run("am force-stop ${ShizukuShell.q(pkg)}")
        return r
    }

    /** Makes a temporary grant [pkg] already holds for [treeUri] permanent (the app was given it by an intent). Null when done. */
    fun takeNow(apk: String, pkg: String, treeUri: String): String? = run(apk, pkg, treeUri, "")

    /** Takes back a folder grant (tests, or undoing RGF's own). Null when done. */
    fun release(apk: String, pkg: String, treeUri: String): String? = run(apk, pkg, treeUri, "release")

    private fun run(apk: String, pkg: String, treeUri: String, mode: String): String? {
        val r = ShizukuShell.run(GammaOs.SHELL_ENV + "CLASSPATH=${ShizukuShell.q(apk)} app_process / " +
            "${RootGrantMain::class.java.name} ${ShizukuShell.q(pkg)} ${ShizukuShell.q(treeUri)} $mode 2>&1")
        val out = r.text.trim()
        return if (out.endsWith("granted") || out.endsWith("released")) null else out.ifEmpty { "no answer (exit ${r.code})" }.takeLast(300)
    }

    /** The tree URI the system picker gives for [relPath] on the storage with id [volumeId] ("primary" for internal). */
    fun treeUri(volumeId: String, relPath: String): String =
        "content://com.android.externalstorage.documents/tree/" + Uri.encode("$volumeId:${relPath.trim('/')}")

    /** "primary" for internal storage, else the card's id (the last part of /storage/<id>). */
    fun volumeId(root: java.io.File): String =
        if (root.absolutePath.startsWith("/storage/emulated")) "primary" else root.name
}

/** Runs inside app_process as root (see [RootGrant]). Prints "granted"/"released" or the reason. */
@SuppressLint("PrivateApi", "DiscouragedPrivateApi")
object RootGrantMain {
    @JvmStatic
    fun main(args: Array<String>) {
        try {
            val pkg = args[0]
            val uri = Uri.parse(args[1])
            val ugm = Class.forName("android.app.UriGrantsManager").getMethod("getService").invoke(null)!!
            val name = if (args.getOrNull(2) == "release") "releasePersistableUriPermission" else "takePersistableUriPermission"
            ugm.javaClass.getMethod(name, Uri::class.java, Int::class.javaPrimitiveType, String::class.java, Int::class.javaPrimitiveType)
                .invoke(ugm, uri, 0x1 or 0x2, pkg, 0)
            println(if (name.startsWith("release")) "released" else "granted")
        } catch (e: Throwable) {
            val c = (e as? java.lang.reflect.InvocationTargetException)?.targetException ?: e
            println("${c.javaClass.simpleName}: ${c.message}")
        }
        System.exit(0)
    }
}
