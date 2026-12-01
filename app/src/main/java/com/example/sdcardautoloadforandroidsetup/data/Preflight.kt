package com.example.sdcardautoloadforandroidsetup.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Resources
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.view.Display
import androidx.core.content.ContextCompat
import com.example.sdcardautoloadforandroidsetup.model.StorageVolumeInfo
import java.io.File
import java.util.UUID

/**
 * Checks made before Start, so a run doesn't begin where it can't work. Reads only, apart from one small
 * test file of its own that it makes in AutoSetup and deletes again. Call it off the main thread.
 */
object Preflight {

    /** BLOCK: Start stays off. WARN: the run may have trouble. INFO: only worth knowing. */
    enum class Level { BLOCK, WARN, INFO }

    data class Finding(val level: Level, val text: String)

    private const val GB = 1_000_000_000L

    /** Never throws. The texts hold no card id or path, so they can go in the log. Worst first. */
    fun check(context: Context, volume: StorageVolumeInfo?, activityDisplayId: Int): List<Finding> {
        val out = mutableListOf<Finding>()
        fun add(level: Level, text: String) { out += Finding(level, text) }
        fun part(block: () -> Unit) { try { block() } catch (_: Exception) {} }

        if (volume == null) add(Level.BLOCK, "No SD card or storage found. Put the card in, then press Check again.")
        else {
            val where = if (volume.isSdCard) "the SD card" else "this storage"
            // Without storage access the write test says nothing; the Access page already asks for it.
            if (hasStorageAccess(context) && !canWrite(volume.path)) {
                if (Build.VERSION.SDK_INT == 29 && volume.isSdCard)
                    add(Level.BLOCK, "RGF Setup can't write to the SD card. Android 10 doesn't let apps do that: use a handheld with Android 11 or newer.")
                else add(Level.BLOCK, "RGF Setup can't write to $where. Check that it is in, not locked and not full, then press Check again.")
            }
            // Only when a card is there but not chosen: a handheld with internal storage only is fine (Classic, 27 Nov).
            if (!volume.isSdCard && java.io.File("/storage").listFiles()?.any { it.isDirectory && it.name != "emulated" && it.name != "self" && it.name != "sdcard0" } == true)
                add(Level.WARN, "No SD card chosen: folder steps inside emulators may not work.")
            else part {
                val free = StatFs(volume.path.path).availableBytes
                if (free < 2 * GB) add(Level.WARN, "The SD card has only ${gb(free)} free. Set Up needs about 2 GB.")
            }
        }
        part {
            val free = StatFs(Environment.getDataDirectory().path).availableBytes
            if (free < 3 * GB) add(Level.WARN, "This handheld has only ${gb(free)} free inside. Apps may not install: free up at least 3 GB.")
        }
        part { networkProblem(context)?.let { add(Level.WARN, it) } }
        part {
            val bm = context.getSystemService(BatteryManager::class.java)
            val percent = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 0
            if (bm != null && percent in 1..29 && !bm.isCharging) add(Level.WARN, "Battery at $percent%: plug the handheld in.")
        }
        part {
            val language = Resources.getSystem().configuration.locales[0]
            // Build 72o (review H7): no longer only a warning: with another language every on-screen step is left to you.
            if (!Build72cRules.englishSystem(language.language)) add(Level.WARN,
                "The system language isn't English. RGF Setup reads app screens in English only, so it will install the apps and write " +
                    "their settings files, but every on-screen step goes under To do by hand. To have it all done, set the language " +
                    "to English (Settings > System > Languages) before Start.")
        }
        part {
            if (activityDisplayId != Display.DEFAULT_DISPLAY) add(Level.BLOCK, "RGF Setup is on the second screen. Move it to the main screen.")
            val screens = context.getSystemService(DisplayManager::class.java)?.displays.orEmpty()
            if (screens.size > 1) add(Level.INFO, "${screens.size} screens: " + screens.joinToString {
                "${it.name} ${it.mode.physicalWidth}x${it.mode.physicalHeight}" + if (it.displayId == Display.DEFAULT_DISPLAY) " (main)" else ""
            })
        }
        return out.sortedBy { it.level.ordinal }
    }

    private fun gb(bytes: Long): String = "%.1f GB".format(java.util.Locale.US, bytes / GB.toDouble())

    private fun hasStorageAccess(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager()
        else ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    /** Makes and deletes one uniquely named file in AutoSetup (and AutoSetup itself, if it wasn't there). */
    private fun canWrite(root: File): Boolean {
        val dir = File(root, "AutoSetup")
        val madeDir = !dir.isDirectory && dir.mkdir()
        val test = File(dir, "gc-write-test-${UUID.randomUUID()}.tmp")
        var made = false
        return try {
            made = test.createNewFile()
            if (made) test.writeText("test")
            made && test.delete() && !test.exists()
        } catch (_: Exception) {
            false
        } finally {
            // Only what this call made: delete() leaves a folder that isn't empty alone.
            if (made) test.delete()
            if (madeDir) dir.delete()
        }
    }

    private fun networkProblem(context: Context): String? {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return null
        val caps = try {
            cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        } catch (_: SecurityException) {
            return null // can't be checked without ACCESS_NETWORK_STATE
        }
        return when {
            caps == null -> "No internet. Connect to Wi-Fi: the apps are downloaded during Set Up."
            !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) -> "Connected, but the internet can't be reached. Check the Wi-Fi."
            !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && !caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ->
                "Not on Wi-Fi. Downloads are large, and Wireless debugging needs Wi-Fi."
            Build.VERSION.SDK_INT >= 29 && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && caps.signalStrength in -120..-72 ->
                "The Wi-Fi signal is weak. Move closer to the router and stay there: if the handheld changes Wi-Fi band, Android turns Wireless debugging off."
            else -> null
        }
    }
}
