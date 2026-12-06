package com.example.sdcardautoloadforandroidsetup.data

/**
 * 1.0.1 (REMOTE_TRIAGE_TOOLKIT section 5, item 6): the one place every exported text goes through before it leaves the
 * handheld: the exported log, the device report, the blackbox traces and the diagnostics summary. Pure, replayed in
 * Release101DiagTest.
 *
 * Taken out or masked: the name the owner gave the handheld, SD card ids, RetroAchievements names, passwords, tokens and
 * API keys, email addresses, Wi-Fi names, IP and MAC addresses, and account names in text read from an app's page.
 * Kept: model, Android version, app packages and versions, step names and error lines.
 */
object Redact {
    const val DEVICE = "(this handheld)"
    const val RA_NAME = "(your RetroAchievements name)"
    const val GAMER = "(your gamer name)"
    const val HIDDEN = "<hidden>"
    const val EMAIL = "<email>"
    const val NETWORK = "<network>"
    const val IP = "<ip>"
    const val MAC = "<mac>"
    const val CARD = "<card>"
    const val ACCOUNT = "<account>"

    /**
     * What this handheld knows to be private, so it can be taken out by value.
     * [deviceName] is Android's device name; it is only masked when it isn't part of one of [modelNames] (maker, model,
     * detected name), because an unchanged device name is the model and is needed. [cardIds] number the cards in a stable
     * order (the first is "<card>", the second "<card2>"), so a log still shows which storage a step used.
     * [keepVersions] are installed app versions: a four-part version such as 1.2.3.4 is never taken for an IP address.
     */
    data class Known(
        val deviceName: String? = null,
        val modelNames: List<String> = emptyList(),
        val raUser: String? = null,
        val raToken: String? = null,
        val gamerName: String? = null,
        val cardIds: List<String> = emptyList(),
        val keepVersions: Set<String> = emptySet(),
    )

    /** Set by the app when it reads the handheld, so code without the app's state (the blackbox writer) redacts the same way. */
    @Volatile var known: Known = Known()

    private val EMAIL_RE = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}")
    private const val SECRET_KEYS = "(?:[a-z0-9]+[_.])*(?:user(?:[_ ]?name)?|login|pass(?:word|wd|phrase)|token|api[_ -]?key|secret|auth(?:orization)?)"
    private val KEY_VALUE = Regex("(?i)(?<![A-Za-z0-9])([\"']?)($SECRET_KEYS)\\1(\\s*[:=]\\s*)(?![(<])(\"[^\"\\n]*\"|'[^'\\n]*'|[^\\s,;|&)]+)")
    private val HARMLESS = setOf("", "true", "false", "none", "null", "yes", "no", "set", "empty", "missing", "on", "off")
    private val URL_PARAM = Regex("(?i)([?&](?:u|t|y|z|k|user|username|login|token|key|api_key|apikey|password|pass)=)[^&\\s\"']+")
    private val SIGNED_IN_AS = Regex("(?i)((?:signed|logged) in as )(?![(<])\\S+")
    private val SSID_KEY = Regex("(?i)\\b(b?ssid|network name|wi-?fi name)(\\s*[:=]\\s*)(\"[^\"\\n]*\"|'[^'\\n]*'|[^\\s,;|)]+)")
    private val SSID_QUOTED = Regex("(?i)\\b(b?ssid|network name|wi-?fi name|wi-?fi network|network|connected to|joined)(\\s+)\"[^\"\\n]*\"")
    private val MAC_RE = Regex("(?i)(?<![0-9a-f:])(?:[0-9a-f]{2}:){5}[0-9a-f]{2}(?![0-9a-f:])")
    private val IPV6_LONG = Regex("(?i)(?<![0-9a-f:])(?:[0-9a-f]{1,4}:){5,7}[0-9a-f]{1,4}(?![0-9a-f:])")
    private val IPV6_SHORT = Regex("(?i)(?<![0-9a-z:])[0-9a-f]{1,4}(?::[0-9a-f]{1,4})*::[0-9a-f]{1,4}(?::[0-9a-f]{1,4})*(?![0-9a-z:])")
    private val IPV4 = Regex("(?<![\\d.])(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})(?!\\d|\\.\\d)")
    private val VERSION_CUE = Regex("(?i)(?:\\bv|\\bversion |\\bver\\.? |-> |[-_])$")
    private val CARD_ID = Regex("(?i)(?<![0-9a-z-])[0-9a-f]{4}-[0-9a-f]{4}(?![0-9a-z-])")
    private val ON_SCREEN = Regex("(?im)(\\bon screen: )(.*)$")
    private val HANDLE = Regex("(?<![\\w.@])@[A-Za-z0-9_][A-Za-z0-9_.-]{2,}")
    private val ACCOUNT_CUE = Regex("(?i)\\b((?:signed in as|logged in as|account|profile|user(?:name)?)\\s*:\\s*|(?:signed|logged) in as\\s+|welcome back,?\\s+|(?:hello|hi),\\s+)(?![(<|\\s])([^|\\n]+?)(?=\\s*(?:\\||$))")

    /** [text] with everything private taken out or masked (see the file comment). */
    fun text(text: String, k: Known = known): String {
        var out = text
        fun hide(name: String?, with: String) {
            val n = name?.trim().orEmpty()
            if (n.isEmpty()) return
            // A very short name would also hit parts of ordinary words, so only on its own.
            out = if (n.length >= 4) out.replace(n, with, ignoreCase = true)
            else out.replace(Regex("(?i)(?<![A-Za-z0-9])" + Regex.escape(n) + "(?![A-Za-z0-9])"), Regex.escapeReplacement(with))
        }
        hide(k.raToken, HIDDEN)
        hide(k.raUser, RA_NAME)
        hide(k.gamerName, GAMER)
        if (personalDeviceName(k)) hide(k.deviceName, DEVICE)

        // Page text first: a whole account name ("Account: Bob Smith") is masked before the one-word rules below see it.
        out = ON_SCREEN.replace(out) { m -> m.groupValues[1] + screenText(m.groupValues[2]) }
        out = EMAIL_RE.replace(out, EMAIL)
        out = KEY_VALUE.replace(out) { m ->
            val v = m.groupValues[4]
            if (v.trim('"', '\'').lowercase() in HARMLESS) m.value
            else m.groupValues[1] + m.groupValues[2] + m.groupValues[1] + m.groupValues[3] + HIDDEN
        }
        out = URL_PARAM.replace(out) { it.groupValues[1] + HIDDEN }
        out = SIGNED_IN_AS.replace(out) { it.groupValues[1] + RA_NAME }
        out = SSID_KEY.replace(out) { it.groupValues[1] + it.groupValues[2] + NETWORK }
        out = SSID_QUOTED.replace(out) { it.groupValues[1] + it.groupValues[2] + "\"" + NETWORK + "\"" }
        out = MAC_RE.replace(out, MAC)
        out = IPV6_LONG.replace(out, IP)
        out = IPV6_SHORT.replace(out, IP)
        val src = out
        out = IPV4.replace(src) { m ->
            val octets = m.groupValues.drop(1).all { (it.toIntOrNull() ?: 999) <= 255 }
            val port = src.startsWith(":", m.range.last + 1) && src.getOrNull(m.range.last + 2)?.isDigit() == true
            val before = src.substring(maxOf(0, m.range.first - 10), m.range.first)
            val after = src.getOrNull(m.range.last + 1)
            val version = m.value in k.keepVersions || VERSION_CUE.containsMatchIn(before) ||
                (after == '-' || after == '_' || after?.isLetter() == true || src.startsWith(" ->", m.range.last + 1))
            if (octets && (port || !version)) IP else m.value
        }
        val ids = k.cardIds.map { it.lowercase() }
        // A card whose id isn't the usual XXXX-XXXX (a long UUID) is taken out by value.
        k.cardIds.forEachIndexed { i, id -> if (id.length >= 4 && !CARD_ID.matches(id)) hide(id, if (i > 0) "<card${i + 1}>" else CARD) }
        out = CARD_ID.replace(out) { m ->
            val i = ids.indexOf(m.value.lowercase())
            if (i > 0) "<card${i + 1}>" else CARD
        }
        return out
    }

    /**
     * Text read from an app's page when a script stopped. It is kept, because it shows which page the app was on; anything
     * that looks like an account name is masked: "@name" handles and what follows "Signed in as", "Account:", "Welcome back,".
     */
    fun screenText(line: String): String {
        var out = EMAIL_RE.replace(line, EMAIL)
        out = ACCOUNT_CUE.replace(out) { it.groupValues[1] + ACCOUNT }
        return HANDLE.replace(out, "@$ACCOUNT")
    }

    /** True when Android's device name was chosen by the owner: not blank, and not part of the maker, model or detected name. */
    fun personalDeviceName(k: Known): Boolean {
        val n = k.deviceName?.trim().orEmpty()
        if (n.isEmpty()) return false
        val generic = k.modelNames + listOf("Internal storage", "Internal shared storage", "SD card", "Android")
        return generic.none { it.contains(n, ignoreCase = true) }
    }
}
