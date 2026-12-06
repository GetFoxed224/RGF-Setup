package com.example.sdcardautoloadforandroidsetup.data

/** 1.0.1 (SECURITY_REVIEW_1.0.0.md / SECURITY_FIX_PLAN_1.0.1.md): small checks that keep normal use unchanged. */
object SecurityRules {
    /** A relative path from a manifest or the card: not absolute, no ".." step, no empty name. */
    fun safeRel(rel: String): Boolean {
        val p = rel.replace('\\', '/')
        if (p.isBlank() || p.startsWith("/") || p.contains(":")) return false
        return p.split('/').none { it == ".." }
    }

    /**
     * Restore (H/M1): a file saved under an app's folder on the card goes back only to one of that app's own settings paths
     * (the same paths "Save this setup" copied from), never anywhere else in internal storage.
     */
    fun restoreAllowed(rel: String, configs: List<String>): Boolean {
        val p = rel.replace('\\', '/').trim('/')
        if (!safeRel(p)) return false
        return configs.map { it.replace('\\', '/').trim('/') }.filter { it.isNotEmpty() }
            .any { c -> p == c || p.startsWith("$c/") }
    }

    /**
     * First installs (H1): the downloaded APK must be the app that was asked for. [expected] null (a pasted link, whose
     * package is only known from the file) or an unreadable file ([actual] null) is allowed, as before.
     */
    fun installMatches(expected: String?, actual: String?): Boolean =
        expected.isNullOrBlank() || actual.isNullOrBlank() || expected == actual
}
