package com.example.sdcardautoloadforandroidsetup.data

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * RetroAchievements, once for every emulator: the user types their username and password into
 * Golden Card on the handheld; Golden Card signs in with RetroAchievements' own login API and
 * keeps the login token. Set Up then writes username + token into each emulator that accepts a
 * token in its settings (RetroArch, Dolphin, PPSSPP, Flycast, ARMSX2), so it is signed in without
 * being asked. For apps that only take a typed login, the password is kept encrypted with an
 * Android Keystore key (never in plain text, never logged) so a tap script can fill their login
 * box; "Sign out" deletes it.
 */
class RetroAchievements(private val prefs: SharedPreferences) {

    data class Login(val user: String, val token: String)

    val login: Login?
        get() {
            val u = prefs.getString(K_USER, null) ?: return null
            val t = prefs.getString(K_TOKEN, null) ?: return null
            return if (u.isNotBlank() && t.isNotBlank()) Login(u, t) else null
        }

    /** Signs in (network): returns null on success, else the reason. Never logs the password. */
    fun signIn(user: String, password: String): String? {
        if (user.isBlank() || password.isEmpty()) return "Enter your RetroAchievements username and password"
        return try {
            val conn = (URL("https://retroachievements.org/dorequest.php").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000; readTimeout = 15_000
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            }
            val body = "r=login2&u=" + URLEncoder.encode(user.trim(), "UTF-8") + "&p=" + URLEncoder.encode(password, "UTF-8")
            conn.outputStream.use { it.write(body.toByteArray()) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = try { JSONObject(text) } catch (_: Exception) { null }
            if (json?.optBoolean("Success") == true && json.optString("Token").isNotBlank()) {
                prefs.edit()
                    .putString(K_USER, json.optString("User").ifBlank { user.trim() })
                    .putString(K_TOKEN, json.optString("Token"))
                    .putString(K_PASS, encrypt(password))
                    .apply()
                null
            } else json?.optString("Error")?.ifBlank { null } ?: "RetroAchievements said no (HTTP $code)"
        } catch (e: Exception) {
            "Couldn't reach RetroAchievements (${e.javaClass.simpleName})"
        }
    }

    /** Hardcore (no save states, cheats or slow motion) or softcore (the default): the user's choice on the card. */
    var hardcore: Boolean
        get() = prefs.getBoolean(K_HARD, false)
        set(v) { prefs.edit().putBoolean(K_HARD, v).apply() }

    /** The saved password, for tap-script logins only (decrypted on the fly, never stored in plain text). */
    fun passwordForScripts(): String? = prefs.getString(K_PASS, null)?.let { try { decrypt(it) } catch (_: Exception) { null } }

    fun signOut() {
        prefs.edit().remove(K_USER).remove(K_TOKEN).remove(K_PASS).apply()
        try { KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(KEY_ALIAS) } catch (_: Exception) {}
    }

    // ---- writing the token into emulators' settings ----

    /** Sets keys in one [section] of an ini-style file (adds the section or keys when missing). */
    fun setIniKeys(text: String, section: String, keys: Map<String, String>, sep: String = " = "): String {
        val lines = text.lines().toMutableList()
        var start = lines.indexOfFirst { it.trim().equals("[$section]", ignoreCase = true) }
        if (start < 0) {
            if (lines.isNotEmpty() && lines.last().isNotBlank()) lines.add("")
            lines.add("[$section]"); start = lines.size - 1
        }
        var end = (start + 1 until lines.size).firstOrNull { lines[it].trim().startsWith("[") } ?: lines.size
        for ((k, v) in keys) {
            val i = (start + 1 until end).firstOrNull { lines[it].substringBefore('=').trim().equals(k, ignoreCase = true) }
            if (i != null) lines[i] = "$k$sep$v" else { lines.add(end, "$k$sep$v"); end++ }
        }
        return lines.joinToString("\n")
    }

    /** retroarch.cfg style: key = "value" (whole file, no sections). */
    fun setCfgKeys(text: String, keys: Map<String, String>): String {
        var out = text
        for ((k, v) in keys) {
            val re = Regex("(?m)^${Regex.escape(k)}\\s*=.*$")
            val line = "$k = \"$v\""
            out = if (re.containsMatchIn(out)) out.replace(re, Regex.escapeReplacement(line)) else out.trimEnd() + "\n" + line + "\n"
        }
        return out
    }

    // ---- Android Keystore (AES-GCM) ----

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build())
        return gen.generateKey()
    }

    private fun encrypt(plain: String): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val ct = c.doFinal(plain.toByteArray())
        return Base64.encodeToString(c.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(ct, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): String {
        val (iv, ct) = stored.split(':').let { Base64.decode(it[0], Base64.NO_WRAP) to Base64.decode(it[1], Base64.NO_WRAP) }
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv)) }
        return String(c.doFinal(ct))
    }

    companion object {
        private const val K_USER = "ra_user"
        private const val K_TOKEN = "ra_token"
        private const val K_PASS = "ra_pass_enc"
        private const val K_HARD = "ra_hardcore"
        private const val KEY_ALIAS = "goldencard_ra"
        const val USER_AGENT = "GoldenCardSetup/1.0 (Android)"
    }
}
