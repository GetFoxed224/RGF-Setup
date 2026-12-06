package com.example.sdcardautoloadforandroidsetup.data

import java.io.File

/** Creates the golden card folders and puts a starter manifest.json on the card if there isn't one. */
class DirectoryStructureBuilder {

    fun ensureGoldenStructure(
        root: File,
        romFolders: List<String>,
        bundledManifest: String,
        bundledObtainium: String,
        onLog: (String, Boolean) -> Unit
    ): Boolean {
        val dirs = buildList {
            add("ROMS")
            // A system the card already has a folder for (any naming, e.g. "PS" for psx) gets no second one.
            val romsDir = RomFolders.romsRoot(root.path) ?: File(root, "ROMS")
            // Build 71: a nested games folder (Thor: Roms/roms/<system>) gets the new folders, never the empty top one.
            val romsRel = try { romsDir.relativeTo(root).path } catch (_: Exception) { romsDir.name }
            romFolders.filterNot { RomFolders.hasFolderFor(romsDir, it) }.forEach { add("$romsRel/$it") }
            // Build 71 (M1): no empty top BIOS folder when the BIOS is already kept somewhere else (ROMs/bios, internal).
            if (BiosFolders.dir(root) == null) add("BIOS")
            add("AutoSetup/apks")
            add("AutoSetup/obtainium")
            add("AutoSetup/configs")
            add("AutoSetup/backups")
            add("AutoSetup/keys/switch")
            add("AutoSetup/keys/switch/firmware")
            add("AutoSetup/keys/wiiu")
            add("AutoSetup/keys/vita")
            add("AutoSetup/keys/ps3")
        }
        var created = 0
        val failed = mutableListOf<String>()
        for (rel in dirs) {
            val d = File(root, rel)
            if (d.isDirectory) continue
            if (d.mkdirs()) created++ else failed += rel
        }

        val manifest = File(root, "AutoSetup/${AppManifest.FILE_NAME}")
        if (!manifest.exists()) {
            try {
                StorageAccess().writeBytes(manifest, bundledManifest.toByteArray()) // 76r: shell retry (RP4 Pro card EPERM)
                onLog("Wrote a starter manifest.json to /AutoSetup/ (edit it to change apps or paths)", false)
            } catch (e: Exception) {
                onLog("Couldn't write manifest.json: ${e.localizedMessage}", true)
            }
        } else if (AppManifest.versionOf(manifest.readText()) < AppManifest.versionOf(bundledManifest)) {
            // This app has newer instructions: keep the card's old copy next to the new one.
            try {
                StorageAccess().writeBytes(File(manifest.parentFile, "manifest.old.json"), manifest.readBytes())
                StorageAccess().writeBytes(manifest, bundledManifest.toByteArray()) // 76r: shell retry (RP4 Pro card EPERM)
                onLog("Updated /AutoSetup/manifest.json to this app's newer version (old copy kept as manifest.old.json)", false)
            } catch (e: Exception) {
                onLog("Couldn't update manifest.json: ${e.localizedMessage}", true)
            }
        }

        val obtainium = File(root, "AutoSetup/obtainium/${AppManifest.OBTAINIUM_FILE_NAME}")
        if (!obtainium.exists()) {
            try {
                obtainium.writeText(bundledObtainium)
                onLog("Wrote the Obtainium import file to /AutoSetup/obtainium/", false)
            } catch (e: Exception) {
                onLog("Couldn't write the Obtainium import file: ${e.localizedMessage}", true)
            }
        }

        if (failed.isNotEmpty()) {
            onLog(
                "Couldn't create ${failed.size} folder(s), e.g. /${failed.first()}. " +
                    "On Android 10 apps can't write to the SD card root; create the folders from a PC instead.",
                true
            )
            return false
        }
        onLog(if (created > 0) "Created $created folder(s) on ${root.name}" else "All folders already in place", false)
        return true
    }
}
