package com.example.sdcardautoloadforandroidsetup.data

/**
 * Build 72 (BUILD72_SPEC 7, 11, 23.7): settings files changed line by line, everything else kept byte for byte. Pure
 * functions, round-trip tested on the crawl copies (app/src/test/resources/crawl/files).
 */
object FileEdits {
    /** The line ending a file uses (kept as found). */
    private fun eol(text: String) = if (text.contains("\r\n")) "\r\n" else "\n"

    private const val GAMEDIRS = "Paths\\gamedirs\\"

    /**
     * Eden (Qt ini): every `Paths\gamedirs\N\path` gets `Paths\gamedirs\N\deep_scan\default=false` and
     * `Paths\gamedirs\N\deep_scan=true`, written as Eden writes them after a ticked "Deep scan" box
     * (maps/dev.eden.eden_emulator/crawl-1f6734c-rp6/settings/config.after-wizard.ini lines 1159-1161, against
     * config.pre-clear.ini: deep_scan\default=true, deep_scan=false). Only folders counted by `Paths\gamedirs\size`.
     * Returns the new text (unchanged when there is nothing to do) and how many folders it covers.
     */
    fun edenDeepScan(text: String): Pair<String, Int> {
        val nl = eol(text)
        val lines = text.split(nl).toMutableList()
        val size = gamedirCount(text)
        var covered = 0
        for (n in 1..size) {
            val pathAt = lines.indexOfFirst { it.startsWith("$GAMEDIRS$n\\path=") }
            if (pathAt < 0) continue
            covered++
            fun set(key: String, value: String, after: Int): Int {
                val at = lines.indexOfFirst { it.startsWith("$key=") }
                return if (at >= 0) { lines[at] = "$key=$value"; at } else { lines.add(after + 1, "$key=$value"); after + 1 }
            }
            val d = set("$GAMEDIRS$n\\deep_scan\\default", "false", pathAt)
            set("$GAMEDIRS$n\\deep_scan", "true", d)
        }
        return lines.joinToString(nl) to covered
    }

    /** `Paths\gamedirs\size=N` (0 when absent). */
    private fun gamedirCount(text: String): Int = text.lineSequence().map { it.trim() }
        .firstOrNull { it.startsWith(GAMEDIRS + "size=") }?.substringAfter('=')?.trim()?.toIntOrNull() ?: 0

    /** Eden reads back: every listed games folder has deep_scan=true (and at least one is listed). */
    fun edenDeepScanOn(text: String): Boolean {
        val size = gamedirCount(text)
        val lines = text.lineSequence().map { it.trim() }.toSet()
        return size > 0 && (1..size).all { n -> "$GAMEDIRS$n\\deep_scan=true" in lines }
    }

    /**
     * Eden [GpuDriver]: `driver_path\default=false` and `driver_path=<path>` (config.pre-clear.ini lines 1421-1422 of the
     * same crawl: the Turnip zip in files/gpu_drivers). Only lines inside the [GpuDriver] section change.
     */
    fun edenDriver(text: String, path: String): String {
        val nl = eol(text)
        val lines = text.split(nl).toMutableList()
        var start = lines.indexOfFirst { it.trim() == "[GpuDriver]" }
        if (start < 0) {
            val endsBlank = lines.isNotEmpty() && lines.last().isEmpty()
            if (endsBlank) lines.removeAt(lines.size - 1)
            lines += "[GpuDriver]"; start = lines.size - 1
            if (endsBlank) lines += ""
        }
        var end = (start + 1 until lines.size).firstOrNull { lines[it].startsWith("[") } ?: lines.size
        fun set(key: String, value: String) {
            val at = (start + 1 until end).firstOrNull { lines[it].startsWith("$key=") }
            if (at != null) lines[at] = "$key=$value" else { lines.add(start + 1, "$key=$value"); end++ }
        }
        set("driver_path", path)
        set("driver_path\\default", "false")
        return lines.joinToString(nl)
    }

    /**
     * aPS3e `config.yml` (maps/aenu.aps3e/APS3E_CRAWL_2.43_rp6.md: lines 141-142 are the only ones the driver changes;
     * crawl-2.43-rp6/settings/config.pre-clear.yml shows them set): replaces exactly the lines `Use Custom Driver:` and
     * `Custom Driver Library Path:`, keeping their indentation; null when either is missing (the file is then left alone).
     */
    fun aps3eDriver(text: String, libPath: String): String? {
        val nl = eol(text)
        val lines = text.split(nl).toMutableList()
        val use = lines.indexOfFirst { it.trimStart().startsWith("Use Custom Driver:") }
        val lib = lines.indexOfFirst { it.trimStart().startsWith("Custom Driver Library Path:") }
        if (use < 0 || lib < 0) return null
        lines[use] = lines[use].substringBefore("Use Custom Driver:") + "Use Custom Driver: true"
        lines[lib] = lines[lib].substringBefore("Custom Driver Library Path:") + "Custom Driver Library Path: " + libPath
        return lines.joinToString(nl)
    }
}
