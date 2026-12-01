package com.example.sdcardautoloadforandroidsetup.data

import android.content.Context
import android.os.Environment
import android.os.StatFs
import androidx.core.content.ContextCompat
import com.example.sdcardautoloadforandroidsetup.model.StorageVolumeInfo
import java.io.File

class StorageManagerHelper(private val context: Context) {

    fun getStorageVolumes(): List<StorageVolumeInfo> {
        val volumes = mutableListOf<StorageVolumeInfo>()
        val processedPaths = mutableSetOf<String>()

        // 1. Primary Internal Storage (/storage/emulated/0)
        val primaryStorage = Environment.getExternalStorageDirectory()
        if (primaryStorage != null && primaryStorage.exists()) {
            val canonicalPath = getCanonicalPathSafe(primaryStorage)
            processedPaths.add(canonicalPath)
            volumes.add(createVolumeInfo(primaryStorage, "Internal Storage", isSdCard = false))
        }

        // 2. Secondary External Storage / Removable SD Cards via Context
        val externalDirs = ContextCompat.getExternalFilesDirs(context, null)
        for (dir in externalDirs) {
            if (dir != null) {
                val root = getRootStorageDirectory(dir)
                val canonicalPath = getCanonicalPathSafe(root)
                if (root.exists() && !processedPaths.contains(canonicalPath)) {
                    processedPaths.add(canonicalPath)
                    val isRemovable = Environment.isExternalStorageRemovable(root)
                    val label = if (isRemovable) "SD Card (${root.name})" else "Secondary Storage"
                    volumes.add(createVolumeInfo(root, label, isSdCard = isRemovable))
                }
            }
        }

        // 3. Directly inspect /storage/ mounts for handheld SD cards (e.g., /storage/1234-5678)
        val storageRoot = File("/storage")
        if (storageRoot.exists() && storageRoot.isDirectory) {
            val children = storageRoot.listFiles()
            if (children != null) {
                for (child in children) {
                    val pathName = child.name
                    if (child.isDirectory &&
                        pathName != "emulated" &&
                        pathName != "self" &&
                        pathName != "knox-partition" &&
                        !pathName.startsWith(".")
                    ) {
                        val canonicalPath = getCanonicalPathSafe(child)
                        if (!processedPaths.contains(canonicalPath) && child.canRead()) {
                            processedPaths.add(canonicalPath)
                            volumes.add(createVolumeInfo(child, "SD Card ($pathName)", isSdCard = true))
                        }
                    }
                }
            }
        }

        return volumes
    }

    fun getPreferredSetupVolume(): StorageVolumeInfo? {
        val volumes = getStorageVolumes()
        // Prioritize SD Card that has AutoSetup or ROMS
        return volumes.firstOrNull { it.isSdCard && (it.hasAutoSetupFolder || it.hasRomsFolder) }
            ?: volumes.firstOrNull { it.hasAutoSetupFolder || it.hasRomsFolder }
            ?: volumes.firstOrNull { it.isSdCard }
            ?: volumes.firstOrNull()
    }

    private fun createVolumeInfo(root: File, label: String, isSdCard: Boolean): StorageVolumeInfo {
        val (totalBytes, freeBytes) = try {
            val stat = StatFs(root.path)
            Pair(stat.totalBytes, stat.availableBytes)
        } catch (_: Exception) {
            Pair(root.totalSpace, root.usableSpace)
        }

        val hasAutoSetup = hasDirectoryCaseInsensitive(root, "AutoSetup")
        val hasRoms = hasDirectoryCaseInsensitive(root, "ROMS") || hasDirectoryCaseInsensitive(root, "Roms")
        val hasBios = hasDirectoryCaseInsensitive(root, "BIOS") || hasDirectoryCaseInsensitive(root, "Bios")

        return StorageVolumeInfo(
            path = root,
            label = label,
            isSdCard = isSdCard,
            totalBytes = totalBytes,
            freeBytes = freeBytes,
            hasAutoSetupFolder = hasAutoSetup,
            hasRomsFolder = hasRoms,
            hasBiosFolder = hasBios
        )
    }

    private fun getRootStorageDirectory(file: File): File {
        var current: File? = file
        val primaryPath = Environment.getExternalStorageDirectory().path
        while (current != null) {
            val parent = current.parentFile
            if (parent != null && parent.path == "/storage") {
                return current
            }
            if (current.path == primaryPath || current.path == "/storage/emulated/0") {
                return current
            }
            current = parent
        }
        return file
    }

    private fun hasDirectoryCaseInsensitive(parent: File, name: String): Boolean {
        if (!parent.exists() || !parent.isDirectory) return false
        val target = File(parent, name)
        if (target.exists()) return true

        val list = parent.list() ?: return false
        return list.any { it.equals(name, ignoreCase = true) }
    }

    private fun getCanonicalPathSafe(file: File): String {
        return try {
            file.canonicalPath
        } catch (_: Exception) {
            file.absolutePath
        }
    }
}
