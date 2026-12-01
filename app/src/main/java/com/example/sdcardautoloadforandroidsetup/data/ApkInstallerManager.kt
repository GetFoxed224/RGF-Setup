package com.example.sdcardautoloadforandroidsetup.data

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.content.pm.PackageInfoCompat
import com.example.sdcardautoloadforandroidsetup.model.ApkInfo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

/**
 * Installs apps from /AutoSetup/apks/ and saves installed apps back to it.
 * With Shizuku: silent `pm install`. Without it: Android's PackageInstaller, which shows one
 * confirmation per app. Both handle split APKs (a folder with base.apk + split_*.apk).
 */
class ApkInstallerManager(private val context: Context) {

    private val pm: PackageManager get() = context.packageManager

    fun apksDir(sdCardRoot: File) = File(sdCardRoot, "AutoSetup/apks")

    // ---------------- scanning ----------------

    /**
     * Every app on the card: in /AutoSetup/apks, plus loose .apk files in the card's top folder
     * (e.g. a paid ES-DE APK copied there by hand). If one package appears more than once,
     * only the newest version is kept.
     */
    fun scanApks(sdCardRoot: File): List<ApkInfo> {
        val dir = apksDir(sdCardRoot)
        val loose: List<File> = sdCardRoot.listFiles()?.toList().orEmpty()
            .filter { it.isFile && it.extension.equals("apk", ignoreCase = true) }
        val entries: List<File> = dir.listFiles()?.toList().orEmpty() + loose
        if (entries.isEmpty()) return emptyList()
        val found = mutableListOf<ApkInfo>()
        for (entry in entries) {
            when {
                entry.isFile && entry.extension.equals("apk", ignoreCase = true) ->
                    readApk(entry, emptyList())?.let { found += it }
                entry.isDirectory -> {
                    val apks = entry.listFiles { f -> f.isFile && f.extension.equals("apk", ignoreCase = true) }
                        ?.sortedBy { it.name } ?: continue
                    val base = apks.firstOrNull { it.name.equals("base.apk", ignoreCase = true) } ?: continue
                    readApk(base, apks.filter { it != base }, displayName = entry.name)?.let { found += it }
                }
            }
        }
        return found
            .groupBy { it.packageName ?: it.filePath }
            .map { (_, list) -> list.maxByOrNull { it.versionCode }!! }
            .sortedBy { it.appName.lowercase() }
    }

    /** A folder holding one app as base.apk plus its split APKs (the owner's paid apps in Download/PaidAPKs/<package>/). */
    fun readApkDir(dir: File): ApkInfo? {
        val apks = dir.listFiles { f -> f.isFile && f.extension.equals("apk", ignoreCase = true) }?.sortedBy { it.name } ?: return null
        val base = apks.firstOrNull { it.name.equals("base.apk", ignoreCase = true) } ?: return null
        return readApk(base, apks.filter { it != base }, displayName = dir.name)
    }

    /** Reads one downloaded .apk (package name, version, label). */
    fun readApkFile(file: File): ApkInfo? = readApk(file, emptyList())

    private fun readApk(base: File, splits: List<File>, displayName: String? = null): ApkInfo? {
        var packageName: String? = null
        var appName = displayName ?: base.nameWithoutExtension
        var versionCode = 0L
        try {
            val info: PackageInfo? = pm.getPackageArchiveInfo(base.absolutePath, 0)
            if (info != null) {
                packageName = info.packageName
                versionCode = PackageInfoCompat.getLongVersionCode(info)
                info.applicationInfo?.let { ai ->
                    ai.sourceDir = base.absolutePath
                    ai.publicSourceDir = base.absolutePath
                    val label = ai.loadLabel(pm).toString()
                    if (label.isNotBlank()) appName = label
                }
            }
        } catch (_: Exception) {
        }
        return ApkInfo(
            fileName = displayName ?: base.name,
            filePath = base.absolutePath,
            packageName = packageName,
            appName = appName,
            isInstalled = isPackageInstalled(packageName),
            versionCode = versionCode,
            splitPaths = splits.map { it.absolutePath }
        )
    }

    fun isPackageInstalled(packageName: String?): Boolean = installedInfo(packageName) != null

    private fun installedInfo(packageName: String?): PackageInfo? {
        if (packageName.isNullOrEmpty()) return null
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }

    // ---------------- snapshot (installed app -> card) ----------------

    /**
     * Copies an installed app's APK(s) onto the card as AutoSetup/apks/<id>.apk, or as a
     * folder AutoSetup/apks/<id>/ for apps made of several APKs. Returns null on success.
     */
    fun saveInstalledApk(packageName: String, id: String, sdCardRoot: File): String? {
        val info = installedInfo(packageName) ?: return "not installed"
        val ai: ApplicationInfo = info.applicationInfo ?: return "no app info"
        val base = File(ai.sourceDir)
        val splits = ai.splitSourceDirs?.map { File(it) }.orEmpty()
        val dir = apksDir(sdCardRoot).apply { mkdirs() }
        return try {
            if (splits.isEmpty()) {
                val dest = File(dir, "$id.apk")
                if (!(dest.exists() && dest.length() == base.length())) base.copyTo(dest, overwrite = true)
                File(dir, id).takeIf { it.isDirectory }?.deleteRecursively()
            } else {
                val folder = File(dir, id)
                folder.deleteRecursively()
                folder.mkdirs()
                base.copyTo(File(folder, "base.apk"), overwrite = true)
                splits.forEach { it.copyTo(File(folder, it.name), overwrite = true) }
                File(dir, "$id.apk").delete()
            }
            null
        } catch (e: Exception) {
            e.localizedMessage ?: "copy failed"
        }
    }

    /** Copies this setup app itself to the card root, so a new handheld can install it from there. */
    fun saveSelf(sdCardRoot: File): String? = try {
        val src = File(context.applicationInfo.sourceDir)
        src.copyTo(File(sdCardRoot, "RGFSetup.apk"), overwrite = true)
        null
    } catch (e: Exception) {
        e.localizedMessage
    }

    // ---------------- installing ----------------

    /** Installs one app and waits for the result. Returns null on success, or an error message. */
    suspend fun install(apk: ApkInfo, useShizuku: Boolean): String? {
        val files = apk.allPaths.map { File(it) }
        if (!useShizuku) return installWithPackageInstaller(files)
        val err = installWithShizuku(files) ?: return null
        // Google Play Protect can refuse a silent install ("INSTALL_FAILED_VERIFICATION_FAILURE", seen for
        // Citra MMJ on the Konkr Pocket Block). Android's own installer then shows Google's warning with
        // "Install anyway", which is the user's choice to tap; Golden Card never presses it for them.
        if (!err.contains("VERIFICATION", ignoreCase = true)) return err
        ShizukuShell.run("appops set ${context.packageName} REQUEST_INSTALL_PACKAGES allow")
        onNeedsUserTap?.invoke()
        return installWithPackageInstaller(files)?.let { "Google Play Protect blocked it, and it wasn't installed from the warning either ($it)" }
    }

    /** Called when an install needs the user to tap through Google's warning (so the app can say so). */
    @Volatile var onNeedsUserTap: (() -> Unit)? = null

    private fun installWithShizuku(files: List<File>): String? {
        if (files.size == 1) {
            val f = files.first()
            val r = ShizukuShell.run("pm install -r -S ${f.length()}", f.inputStream())
            return r.text.trim().let { if (it.contains("Success")) null else it.ifBlank { r.err.ifBlank { "pm install failed" } } }
        }
        val total = files.sumOf { it.length() }
        val create = ShizukuShell.run("pm install-create -r -S $total").text
        val sessionId = Regex("\\[(\\d+)]").find(create)?.groupValues?.get(1)
            ?: return "Couldn't start install: ${create.trim()}"
        for ((i, f) in files.withIndex()) {
            val w = ShizukuShell.run("pm install-write -S ${f.length()} $sessionId $i.apk -", f.inputStream())
            if (!w.ok || !w.text.contains("Success")) {
                ShizukuShell.run("pm install-abandon $sessionId")
                return "Couldn't write ${f.name}: ${w.text.trim().ifBlank { w.err }}"
            }
        }
        val c = ShizukuShell.run("pm install-commit $sessionId").text.trim()
        return if (c.contains("Success")) null else c.ifBlank { "pm install-commit failed" }
    }

    private suspend fun installWithPackageInstaller(files: List<File>): String? {
        val installer = pm.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Only skips the prompt for updates of apps this app installed; harmless otherwise.
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val sessionId = installer.createSession(params)
        val result = CompletableDeferred<String?>()
        val action = "${context.packageName}.INSTALL_RESULT_$sessionId"

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -999)) {
                    PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                        val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                        if (confirm == null) {
                            result.complete("Android didn't show the install screen")
                        } else {
                            confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            try {
                                ctx.startActivity(confirm)
                            } catch (e: Exception) {
                                result.complete("Couldn't open the install screen: ${e.localizedMessage}")
                            }
                        }
                    }
                    PackageInstaller.STATUS_SUCCESS -> result.complete(null)
                    else -> result.complete(
                        intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Install failed (code $status)"
                    )
                }
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)

        try {
            installer.openSession(sessionId).use { session ->
                for ((i, f) in files.withIndex()) {
                    f.inputStream().use { input ->
                        session.openWrite("$i.apk", 0, f.length()).use { out ->
                            input.copyTo(out)
                            session.fsync(out)
                        }
                    }
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
                val pending = PendingIntent.getBroadcast(
                    context, sessionId, Intent(action).setPackage(context.packageName), flags
                )
                session.commit(pending.intentSender)
            }
            // Generous timeout: the person may take a while to tap Install.
            return withTimeoutOrNull(10 * 60 * 1000L) { result.await() } ?: "Timed out waiting for install"
        } catch (e: Exception) {
            try { installer.abandonSession(sessionId) } catch (_: Exception) {}
            return "Install error: ${e.localizedMessage}"
        } finally {
            try { context.unregisterReceiver(receiver) } catch (_: Exception) {}
        }
    }
}
