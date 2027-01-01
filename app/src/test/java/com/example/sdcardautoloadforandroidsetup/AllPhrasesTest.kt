package com.example.sdcardautoloadforandroidsetup

import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** 26 Dec 2026 (owner: "translate all"): every sentence built while RGF Setup runs is listed in ui/Phrases and is in all 9 languages. */
class AllPhrasesTest {
    private fun strings(dir: String): Map<String, String> = Regex("<string name=\"([a-z0-9_]+)\"[^>]*>([\\s\\S]*?)</string>")
        .findAll(File("src/main/res/$dir/strings.xml").readText())
        .associate { it.groupValues[1] to it.groupValues[2].replace("\\'", "'").replace("\\\"", "\"").replace("&gt;", ">").replace("&lt;", "<").replace("&amp;", "&") }
    private val slot = Regex("%\\d+\\\$[sd]")
    private val en = strings("values")
    private val rt = en.filterKeys { it.startsWith("rt_") }
    private val phrases = File("src/main/java/com/example/sdcardautoloadforandroidsetup/ui/Phrases.kt").readText()
    private fun slots(s: String) = slot.findAll(s).map { it.value }.toList().sorted()

    @Test fun everySentenceIsListed() {
        val listed = Regex("R\\.string\\.([a-z0-9_]+)").findAll(phrases.substringBefore("NUMBERS = intArrayOf(")).map { it.groupValues[1] }.toSet()
        assertEquals(emptyList<String>(), rt.keys.filter { it !in listed })
        for (id in Regex("R\\.string\\.([a-z0-9_]+)").findAll(phrases.substringAfter("NUMBERS = intArrayOf(")).map { it.groupValues[1] }) assertTrue(id, id in listed)
    }

    @Test fun allNineLanguagesHaveEverySentenceWithTheSameParts() {
        val bad = mutableListOf<String>()
        for (l in listOf("es", "pt-rBR", "fr", "de", "it", "zh-rCN", "ja", "fil", "in")) {
            val t = strings("values-$l")
            rt.forEach { (k, v) -> val x = t[k]; if (x.isNullOrBlank() || slots(x) != slots(v)) bad += "$l $k" }
        }
        assertEquals(emptyList<String>(), bad)
    }

    /** The "To do by hand" lines of the app list, as Build76xRules.groupTodo shows them. */
    @Test fun everyByHandStepIsFound() {
        val regexes = rt.values.map { Regex(it.split(slot).joinToString("(.+?)") { p -> Regex.escape(p) }) }
        fun known(s: String): Boolean = regexes.any { it.matches(s) || it.matches(s.replaceFirstChar { c -> if (c.isUpperCase()) c.lowercase() else c.uppercase() }) }
        fun found(s: String): Boolean = known(s) || ("; " in s && s.split("; ").all(::found)) ||
            (s.indexOf(": ").let { it > 0 && known(s.substring(0, it)) && found(s.substring(it + 2)) })
        val lines = byHandLines()
        assertTrue("only ${lines.size} steps read", lines.size > 60)
        // groupTodo takes the app's own name off the front ("Azahar: if its games ...").
        fun shown(s: String) = found(s) || (s.indexOf(": ") in 1..40 && found(s.substringAfter(": ").replaceFirstChar { it.uppercase() }))
        assertEquals(emptyList<String>(), lines.filterNot(::shown))
    }

    private fun byHandLines(): List<String> {
        val out = LinkedHashSet<String>()
        File("src/main/assets").walkTopDown().filter { it.extension == "json" }.forEach { f ->
            val text = f.readText()
            if ("\"byHand" !in text) return@forEach
            for (m in Regex("\"byHand[A-Za-z]*\"\\s*:\\s*(\\[[^\\]]*\\]|\"(?:\\\\.|[^\"\\\\])*\")").findAll(text))
                for (s in Regex("\"((?:\\\\.|[^\"\\\\])*)\"").findAll(m.groupValues[1])) {
                    val v = s.groupValues[1].replace("\\n", "\n").replace("\\\"", "\"").replace("\\u0027", "'").replace("\\u003e", ">")
                    v.split('\n').filter { ' ' in it && "guide settings" !in it }.forEach { out += it.trim().replaceFirstChar { c -> c.uppercase() } }
                }
        }
        return out.toList()
    }
}
