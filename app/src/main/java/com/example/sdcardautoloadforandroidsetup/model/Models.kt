package com.example.sdcardautoloadforandroidsetup.model

import java.io.File

data class StorageVolumeInfo(
    val path: File,
    val label: String,
    val isSdCard: Boolean,
    val totalBytes: Long,
    val freeBytes: Long,
    val hasAutoSetupFolder: Boolean,
    val hasRomsFolder: Boolean,
    val hasBiosFolder: Boolean
) {
    val formattedFreeSpace: String
        get() {
            val gb = freeBytes / (1024.0 * 1024.0 * 1024.0)
            return String.format("%.1f GB free", gb)
        }
}

enum class StepStatus { PENDING, IN_PROGRESS, COMPLETED, FAILED, SKIPPED }

data class CascadeStep(
    val id: String,
    val title: String,
    val description: String,
    val status: StepStatus = StepStatus.PENDING,
    val details: String = ""
)

/**
 * An app found in /AutoSetup/apks/: either a single .apk file, or a folder holding
 * base.apk plus split APKs (as saved by Capture for apps that ship as several files).
 */
data class ApkInfo(
    val fileName: String,
    val filePath: String,
    val packageName: String? = null,
    val appName: String,
    val isInstalled: Boolean = false,
    val versionCode: Long = 0,
    val splitPaths: List<String> = emptyList()
) {
    val allPaths: List<String> get() = listOf(filePath) + splitPaths
}

/** One row in the app list: an app from the manifest and its state on this device. */
data class AppRowState(
    val id: String,
    val name: String,
    val packageName: String,
    val isInstalled: Boolean,
    val apkFound: Boolean,
    val hasSavedSettings: Boolean,
    val installOnly: Boolean,
    val manualSteps: List<String>
)

/** Result of checking one BIOS set (e.g. "PlayStation 1 BIOS") against the files on the card. */
data class BiosStatus(
    val setId: String,
    val name: String,
    val required: Boolean,
    val satisfied: Boolean,
    val found: List<String>,
    val missing: List<String>
)

enum class ShizukuState { NOT_RUNNING, NEEDS_PERMISSION, READY }

data class ConsoleLogEntry(
    val timestamp: String,
    val message: String,
    val isError: Boolean = false
)
