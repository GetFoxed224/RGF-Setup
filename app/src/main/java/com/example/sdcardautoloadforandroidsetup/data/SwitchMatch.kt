package com.example.sdcardautoloadforandroidsetup.data

import java.io.File
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * Owner, 29 Dec 2026: "how do we make sure we are using the latest keys and firmware and matching keys and firmware all the time
 * auto detected?" File names can be wrong or missing, so the files themselves are read, with the user's own keys and only on the
 * handheld: each firmware file's header says how new it is (SDK version) and which master key it needs. Nothing is downloaded,
 * and no key is ever logged. MEASURED on 19.0.1 / 22.5.0 / 23.5.0: they need master keys 0x12 / 0x15 / 0x16.
 */
object SwitchMatch {
    /** What a firmware holds: its files, the highest master key it needs, and its newest SDK version (higher = newer). */
    data class Info(val files: Int, val needs: Int, val sdk: Long)

    /** How much of each .nca is read. */
    const val HEAD = 1024
    private const val SECTOR = 512
    private val HEADER_KEY = Regex("""(?im)^\s*header_key\s*=\s*([0-9a-f]{64})\s*$""")

    fun headerKey(keys: String): ByteArray? = HEADER_KEY.find(keys)?.groupValues?.get(1)?.chunked(2)?.map { it.toInt(16).toByte() }?.toByteArray()

    /** Sector 1 of an .nca header (AES-128-XTS, the sector number big-endian). [encrypt]: for tests. */
    internal fun sector1(sector: ByteArray, key: ByteArray, encrypt: Boolean = false): ByteArray {
        fun ecb(k: ByteArray, mode: Int) = Cipher.getInstance("AES/ECB/NoPadding").apply { init(mode, SecretKeySpec(k, "AES")) }
        val t = ecb(key.copyOfRange(16, 32), Cipher.ENCRYPT_MODE).doFinal(ByteArray(16).also { it[15] = 1 })
        val tweaks = ByteArray(SECTOR)
        for (i in 0 until SECTOR step 16) {
            t.copyInto(tweaks, i)
            var carry = 0
            for (j in 0 until 16) { val v = t[j].toInt() and 0xff; t[j] = ((v shl 1) or carry).toByte(); carry = v ushr 7 }
            if (carry != 0) t[0] = (t[0].toInt() xor 0x87).toByte()
        }
        val x = ByteArray(SECTOR) { (sector[it].toInt() xor tweaks[it].toInt()).toByte() }
        val y = ecb(key.copyOfRange(0, 16), if (encrypt) Cipher.ENCRYPT_MODE else Cipher.DECRYPT_MODE).doFinal(x)
        return ByteArray(SECTOR) { (y[it].toInt() xor tweaks[it].toInt()).toByte() }
    }

    /** The firmware whose files start with [heads] ([HEAD] bytes each), or null when none could be read with [key]. */
    fun info(heads: Sequence<ByteArray>, key: ByteArray): Info? {
        var n = 0; var gen = 0; var sdk = 0L
        for (h in heads) {
            if (h.size < HEAD) continue
            val d = sector1(h.copyOfRange(SECTOR, HEAD), key)
            if (String(d, 0, 3, Charsets.ISO_8859_1) != "NCA") continue
            n++
            gen = maxOf(gen, d[0x06].toInt() and 0xff, d[0x20].toInt() and 0xff)
            sdk = maxOf(sdk, (0..3).fold(0L) { a, i -> a or ((d[0x1c + i].toLong() and 0xff) shl (8 * i)) })
        }
        return if (n == 0) null else Info(n, maxOf(0, gen - 1), sdk)
    }

    private fun head(s: java.io.InputStream): ByteArray {
        val b = ByteArray(HEAD); var n = 0
        while (n < HEAD) { val r = s.read(b, n, HEAD - n); if (r < 0) break; n += r }
        return b.copyOf(n)
    }

    /** Reading 238 files takes a moment and the same zip is asked for several times in a run. */
    private val seen = java.util.concurrent.ConcurrentHashMap<String, java.util.Optional<Info>>()

    /** A firmware zip or folder, or null when it can't be read. */
    fun infoOf(f: File, key: ByteArray): Info? = seen.getOrPut("${f.path}|${f.length()}|${f.lastModified()}|${key.contentHashCode()}") {
        java.util.Optional.ofNullable(try {
            if (f.isDirectory) info(f.listFiles().orEmpty().asSequence().filter { it.isFile && it.extension.equals("nca", true) }.map { n -> n.inputStream().use(::head) }, key)
            else java.util.zip.ZipFile(f).use { z -> info(z.entries().asSequence().filter { !it.isDirectory && it.name.endsWith(".nca", true) }.map { e -> z.getInputStream(e).use(::head) }, key) }
        } catch (_: Exception) { null })
    }.orElse(null)

    private fun text(f: File) = try { if (f.length() < 5_000_000) f.readText() else "" } catch (_: Exception) { "" }

    /**
     * Firmware best first: the newest the best keys can open, then the ones that need newer keys. [keys] is best first. By file name
     * alone (as before) when no keys file can read them.
     */
    fun rankFirmware(firmware: List<File>, keys: List<File>): List<File> {
        val byName = FirmwareFinder.newestFirst(firmware)
        val texts = keys.map(::text)
        val hk = texts.firstNotNullOfOrNull(::headerKey) ?: return byName
        val level = texts.maxOf(FirmwareFinder::masterKeyLevel)
        val info = byName.associateWith { infoOf(it, hk) }
        if (info.values.all { it == null }) return byName
        return byName.sortedWith(compareByDescending<File> { f -> info[f]?.let { it.needs <= level } ?: false }.thenByDescending { info[it]?.sdk ?: -1L })
    }

    /**
     * Whether the user's earlier choice [pick] gives way to [best], a file that wasn't there when they chose ([known] = what was).
     * Only for something really newer: an equal copy never replaces their choice.
     */
    fun givesWay(key: String, pick: File, best: File, known: Set<String>, keys: List<File>): Boolean {
        if (pick.path == best.path || best.path in known) return false
        return when (key) {
            "prod.keys" -> FirmwareFinder.masterKeyLevel(text(best)) > FirmwareFinder.masterKeyLevel(text(pick))
            "switch_firmware" -> {
                val hk = keys.firstNotNullOfOrNull { headerKey(text(it)) }
                val a = hk?.let { infoOf(best, it) }; val b = hk?.let { infoOf(pick, it) }
                if (a != null && b != null) a.sdk != b.sdk && rankFirmware(listOf(pick, best), keys).first() == best
                else a == null && b == null && FirmwareFinder.versionOf(best.name) != FirmwareFinder.versionOf(pick.name) && FirmwareFinder.newestFirst(listOf(pick, best)).first() == best
            }
            else -> false
        }
    }

    enum class Act { INSTALL, UPDATE, KEEP, KEYS_TOO_OLD }

    /** What to do with an emulator's firmware: [mine] = the user's file, [has] = what is in the emulator, [level] = its keys. */
    fun decide(hasFiles: Int, mine: Info?, has: Info?, level: Int): Act = when {
        hasFiles == 0 -> Act.INSTALL
        mine == null || has == null || mine.sdk <= has.sdk -> Act.KEEP
        mine.needs > level -> Act.KEYS_TOO_OLD
        else -> Act.UPDATE
    }
}
