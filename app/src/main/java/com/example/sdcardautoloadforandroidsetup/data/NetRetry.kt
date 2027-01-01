package com.example.sdcardautoloadforandroidsetup.data

/**
 * Run 69 (fix 16): which download failures are worth one more go at the end of the installs (the Wi-Fi dropped, a name
 * couldn't be looked up, a timeout). Pure, so it is unit-tested on the PC.
 */
object NetRetry {
    private val WORDS = Regex("(?i)unable to resolve host|timed? ?out|timeout|failed to connect|connection (reset|refused|abort)|network is unreachable|no address associated|" +
        "\\bHTTP (408|5\\d\\d)\\b") // 30 Dec: a server that had a bad moment (Dolphin's, HTTP 500, both handhelds) is asked again

    fun isNetwork(e: Throwable?): Boolean {
        var t = e
        var depth = 0
        while (t != null && depth < 6) {
            if (t is java.net.UnknownHostException || t is java.net.SocketTimeoutException || t is java.net.ConnectException ||
                t is java.net.NoRouteToHostException || t is java.net.SocketException) return true
            if (WORDS.containsMatchIn(t.message.orEmpty())) return true
            t = t.cause
            depth++
        }
        return false
    }
}
