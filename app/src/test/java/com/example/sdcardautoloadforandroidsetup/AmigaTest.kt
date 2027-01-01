package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** 27 Dec 2026: Amiga through RetroArch (PUAE core). */
class AmigaTest {
    private val manifest = File("src/main/assets/manifest.json").readText()
    private fun roms(vararg files: String): File {
        val root = kotlin.io.path.createTempDirectory("amiga").toFile()
        files.forEach { File(root, "Roms/$it").apply { parentFile!!.mkdirs(); writeText("x") } }
        return root
    }

    /** RetroArch reads the BIOS folder in place, so this is never called; its constructor needs Android. */
    private fun unusedAccess(): StorageAccess = Class.forName("sun.misc.Unsafe").let { u ->
        val unsafe = u.getDeclaredField("theUnsafe").apply { isAccessible = true }.get(null)
        u.getMethod("allocateInstance", Class::class.java).invoke(unsafe, StorageAccess::class.java) as StorageAccess
    }

    @Test fun coreIsAlwaysInstalled() = assertTrue("puae" in CoreRules.coresFor(emptySet()))

    @Test fun everyEsdeAmigaFolderIsAmiga() {
        for (n in listOf("amiga", "Amiga", "Commodore Amiga", "amiga500", "Amiga 1200", "amiga600", "amigacd32", "Amiga CD32", "cdtv"))
            assertEquals(n, "amiga", RomFolders.systemOf(n))
        for (n in listOf("atari2600", "c64", "atarist", "amstradcpc", "neogeocd")) assertNotEquals(n, "amiga", RomFolders.systemOf(n))
    }

    @Test fun gamesAreFoundWhenOnlyTheA1200FolderHasThem() {
        val root = roms("amiga/systeminfo.txt", "amiga1200/systeminfo.txt", "amiga1200/A.lha", "amiga1200/B.lha")
        try { assertEquals("amiga1200", RomFolders.findIn(root.absolutePath, "amiga")!!.name) } finally { root.deleteRecursively() }
    }

    @Test fun kickstartsAreInTheManifestAndGivenToRetroArch() {
        val set = org.json.JSONObject(manifest).getJSONObject("bios").getJSONObject("amiga")
        assertFalse(set.getBoolean("required"))
        val md5 = (0 until set.getJSONArray("files").length()).map { set.getJSONArray("files").getJSONObject(it) }.associate { it.getString("name") to it.optString("md5") }
        // libretro's PUAE core info (firmware0..n).
        assertEquals("82a21c1890cae844b3df741f2762d48d", md5["kick34005.A500"])
        assertEquals("646773759326fbac3b2311fd8c8793ee", md5["kick40068.A1200"])
        assertEquals("5f8924d013dd57a89cf349f4cdedc6b1", md5["kick40060.CD32"])
        assertEquals("bb72565701b1b6faece07d68ea5da639", md5["kick40060.CD32.ext"])
        assertTrue("\"amiga\"" in manifest.substringAfter("\"package\": \"com.retroarch.aarch64\"").substringBefore("\"biosDirs\""))
        // A BIOS folder the user already had in RetroArch gets every one of them too.
        md5.keys.forEach { assertTrue(it, RetroArchSetup.CORE_BIOS.matches(it)) }
        assertFalse(RetroArchSetup.CORE_BIOS.matches("kick34005.A500.sav"))
    }

    @Test fun renamedKickstartInASubfolderIsPutWhereTheCoreLooks() {
        val root = roms("amiga/A.adf")
        try {
            val body = "not a real kickstart".toByteArray()
            File(root, "bios/amiga/Kickstart v1.3.rom").apply { parentFile!!.mkdirs(); writeBytes(body) }
            val md5 = java.security.MessageDigest.getInstance("MD5").digest(body).joinToString("") { "%02x".format(it) }
            val m = AppManifest.parse(manifest.replace("82a21c1890cae844b3df741f2762d48d", md5))
            val scan = BiosDeployer().scan(root, m)
            assertEquals(listOf("kick34005.A500"), scan.matches["amiga"]!!.map { it.targetName })
            BiosDeployer().deployForApp(m.apps.first { it.packageName == RetroArchSetup.PACKAGE }, scan, unusedAccess(), { _, _ -> }, root)
            assertArrayEquals(body, File(root, "bios/kick34005.A500").readBytes())
            assertTrue(File(root, "bios/amiga/Kickstart v1.3.rom").isFile)
        } finally { root.deleteRecursively() }
    }

    @Test fun toDoLineOnlyWhenAGameNeedsAMissingKickstart() {
        fun missing(root: File, vararg have: String) = try {
            AmigaRules.kickstartMissing(AmigaRules.folders(RomFolders.findIn(root.absolutePath, "amiga")), have.toSet())
        } finally { root.deleteRecursively() }
        assertFalse(missing(roms("snes/A.sfc")))
        assertFalse(missing(roms("amiga/systeminfo.txt")))
        assertTrue(missing(roms("amiga/A.adf")))
        assertFalse(missing(roms("amiga/A.adf"), "kick34005.A500"))
        assertTrue(missing(roms("amiga/A.lha"), "kick34005.A500"))
        assertFalse(missing(roms("amiga/A.lha"), "kick34005.A500", "kick40068.A1200"))
        assertTrue(missing(roms("amiga/A.adf", "amiga/B.adf", "amigacd32/C.chd"), "kick34005.A500", "kick40068.A1200"))
        assertFalse(missing(roms("amigacd32/C.cue", "amigacd32/C.bin", "amigacd32/systeminfo.txt"), "kick40060.CD32"))
    }

    /** The core's Android default ("normal") hangs Street Rod and crashes Worms: The Director's Cut. */
    @Test fun amigaCoreNeverStaysOnItsFastButInexactDefault() {
        for (tier in 1..4) assertTrue(AmigaRules.options(tier) in setOf("puae_cpu_compatibility = \"compatible\"\n", "puae_cpu_compatibility = \"exact\"\n"))
        assertTrue(AmigaRules.accuracy(3) == "exact" && AmigaRules.accuracy(2) == "compatible")
        assertTrue(AmigaRules.OPTIONS_FILE == "PUAE/PUAE.opt")
        val src = File("src/main/java/com/example/sdcardautoloadforandroidsetup/data/ResolutionScale.kt").readText()
        assertTrue("an existing options file is the user's own", src.contains("if (access.exists(f)) return false"))
        val vm = File("src/main/java/com/example/sdcardautoloadforandroidsetup/ui/MainViewModel.kt").readText()
        val call = vm.indexOf("ResolutionScale.amigaAccuracy(")
        assertTrue("runs whether or not resolutions are chosen", call > 0 && !vm.substring(vm.lastIndexOf("if (shizuku", call), call).contains("runResolution"))
    }

    @Test fun pegasusStartsAmigaWithPuae() {
        val l = PegasusMeta.launchFor("amiga", { true }, setOf("puae"))
        assertTrue(l!!.label, "PUAE" in l.label)
        val b = PegasusMeta.block(PegasusMeta.Collection("amiga", "/storage/X/Roms/amiga", l))
        assertTrue(b, "collection: Commodore Amiga" in b && "adf" in b && "lha" in b && "puae_libretro_android.so" in b)
    }

    /**
     * 28 Dec 2026 (Flip 2): a card already set up keeps its own manifest.json until the app's has a higher "version". The Amiga set
     * went in without raising it, so that card never saw it. Changed manifest.json? Raise "version", then put both new values here.
     */
    @Test fun aChangedManifestHasANewVersion() {
        val body = manifest.replace("\r", "").replaceFirst(Regex("\"version\": \\d+"), "")
        val md5 = java.security.MessageDigest.getInstance("MD5").digest(body.toByteArray()).joinToString("") { "%02x".format(it) }
        assertEquals("manifest.json changed: raise its version, then update this line", 70 to "0b470abae9236b856fe56422cb05ff31", AppManifest.versionOf(manifest) to md5)
    }
}
