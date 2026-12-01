package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Real downloads, only when asked for (a file named art-live.txt in the temp folder holds the number of threads). */
class ArtworkLiveTest {
    @Test fun speed() {
        val ask = File(System.getProperty("java.io.tmpdir"), "art-live.txt")
        assumeTrue(ask.isFile)
        val (threads, count) = ask.readText().trim().split(" ").map { it.toInt() }
        val dir = listOf(File("src/main/assets/artwork"), File("app/src/main/assets/artwork")).first { it.isDirectory }
        val repo = "Nintendo_-_Super_Nintendo_Entertainment_System"
        val ix = ArtIndex.load(repo) { n -> File(dir, n).takeIf { it.isFile }?.inputStream() }!!
        val names = java.util.zip.GZIPInputStream(File(dir, "$repo.bin").inputStream()).bufferedReader().readLines().drop(1).map { it.substringBefore('\t') }
        val out = Files.createTempDirectory("artlive").toFile()
        try {
            val type = if (count > 500) ArtType.SCREEN else ArtType.COVER
            val jobs = names.shuffled(java.util.Random(7)).take(count).mapNotNull { n -> ix.find(n, type)?.let { ArtJob(type, repo, ix.branch, it, File(out, n)) } }
            val f = ArtFetcher(threads, { false }, null)
            val t = System.currentTimeMillis()
            f.run(jobs, { "" }) {}
            File(System.getProperty("java.io.tmpdir"), "art-live.out").appendText("threads $threads jobs ${jobs.size} got ${f.got} failed ${f.failed} missing ${f.missing} MB ${f.bytes.get() / 1e6} in ${System.currentTimeMillis() - t} ms ${f.errors}\n")
        } finally { out.deleteRecursively() }
    }
}
