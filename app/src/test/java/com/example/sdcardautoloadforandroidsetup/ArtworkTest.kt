package com.example.sdcardautoloadforandroidsetup

import com.example.sdcardautoloadforandroidsetup.data.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ArtworkTest {
    private val dir = listOf(File("src/main/assets/artwork"), File("app/src/main/assets/artwork")).first { it.isDirectory }
    private fun index(repo: String) = ArtIndex.load(repo) { n -> File(dir, n).takeIf { it.isFile }?.inputStream() }!!

    @Test fun everyCollectionIsThere() {
        for ((k, r) in ArtSystems.REPOS) for (x in r) assertTrue("$k $x", File(dir, "$x.bin").isFile)
    }

    @Test fun snesSpellings() {
        val i = index("Nintendo_-_Super_Nintendo_Entertainment_System")
        assertEquals("Super Mario World (USA)", i.find("Super Mario World (USA)", ArtType.COVER))
        for (n in listOf("Super Mario World", "super mario world (U) [!]", "Super_Mario_World", "Super Mario World (USA) (Rev 1) (Virtual Console)"))
            assertTrue(n + " -> " + i.find(n, ArtType.COVER), i.find(n, ArtType.COVER)!!.startsWith("Super Mario World (USA"))
        assertTrue(i.find("The Legend of Zelda - A Link to the Past", ArtType.COVER)!!.startsWith("Legend of Zelda, The - A Link to the Past (USA"))
        assertTrue(i.find("Final Fantasy 3 (USA)", ArtType.COVER)!!.startsWith("Final Fantasy III (USA"))
        assertTrue(i.find("Mega Man X3", ArtType.COVER)!!.startsWith("Mega Man X3"))
        assertNull(i.find("My Own Homebrew Nobody Has 99", ArtType.COVER))
        assertNull(i.find("Super Mario Worl", ArtType.COVER))
    }

    @Test fun regionOfTheFileWins() {
        val i = index("Sony_-_PlayStation")
        val eu = i.find("Crash Bandicoot (Europe)", ArtType.COVER)!!
        assertTrue(eu, eu.contains("Europe"))
        val us = i.find("Crash Bandicoot", ArtType.COVER)!!
        assertTrue(us, us.contains("USA"))
    }

    @Test fun arcadeCodes() {
        val i = index("FBNeo_-_Arcade_Games")
        assertTrue(i.find("sf2", ArtType.SCREEN).toString(), i.find("sf2", ArtType.SCREEN)!!.startsWith("Street Fighter II"))
        assertTrue(i.find("mslug", ArtType.SCREEN).toString(), i.find("mslug", ArtType.SCREEN)!!.startsWith("Metal Slug"))
    }

    @Test fun scanner() {
        val d = Files.createTempDirectory("art").toFile()
        try {
            for (n in listOf("Game A (USA).cue", "Game A (USA) (Track 1).bin", "readme.txt", "Sub/Game B.chd", "images/x.png", ".hidden/y.chd", "Game C.srm")) File(d, n).apply { parentFile!!.mkdirs(); writeText("x") }
            assertEquals(listOf("Game A (USA)", "Sub/Game B"), ArtScan.games(d, "psx").map { it.rel }.sorted())
            val md = File(d, "md").apply { mkdirs() }; File(md, "Sonic (USA).bin").writeText("x")
            assertEquals(listOf("Sonic (USA)"), ArtScan.games(md, "genesis").map { it.rel })
        } finally { d.deleteRecursively() }
    }

    @Test fun harderNames() {
        val gc = index("Nintendo_-_GameCube")
        val d = Files.createTempDirectory("art2").toFile()
        try {
            for (n in listOf("Super Smash Bros. Melee (USA).nkit.iso", "PSP Game/EBOOT.PBP", "Multi (USA).m3u/Multi (USA) (Disc 1).chd", "A.cue", "A (Track 2).bin", "Other Game.iso", "Halo (USA).xiso.iso", "x.zip.nvmem", "artwork/y.zip", "save.eep")) File(d, n).apply { parentFile!!.mkdirs(); writeText("x") }
            val g = ArtScan.games(d, "gc").associate { it.rel to it.stem }
            assertEquals("Super Smash Bros. Melee (USA)", g["Super Smash Bros. Melee (USA).nkit"])
            assertEquals("PSP Game", g["PSP Game/EBOOT"]); assertEquals("Halo (USA)", g["Halo (USA).xiso"])
            assertEquals(setOf("Halo (USA).xiso", "Super Smash Bros. Melee (USA).nkit", "PSP Game/EBOOT", "Multi (USA)", "A", "Other Game"), g.keys)
            val md = File(d, "md").apply { mkdirs() }
            for (n in listOf("Sonic (USA).md", "readme.md")) File(md, n).writeText("x")
            assertEquals(listOf("Sonic (USA)"), ArtScan.games(md, "genesis").map { it.rel })
        } finally { d.deleteRecursively() }
        assertNotNull(gc.find("Super Smash Bros. Melee", ArtType.COVER))
        val ps = index("Sony_-_PlayStation")
        for (n in listOf("Final Fantasy IX - Disc 1", "Final Fantasy 9 (USA) (Disc 2)", "Final Fantasy IX CD1", "Final_Fantasy_IX_v1.0")) assertTrue(n + " " + ps.find(n, ArtType.COVER), ps.find(n, ArtType.COVER).orEmpty().startsWith("Final Fantasy IX"))
        val sn = index("Nintendo_-_Super_Nintendo_Entertainment_System")
        assertTrue(sn.find("Kirby Super Star v1.0", ArtType.COVER)!!.startsWith("Kirby Super Star"))
        assertTrue(sn.find("Final Fantasy 5", ArtType.COVER).orEmpty().startsWith("Final Fantasy V"))
        assertTrue(sn.find("Mega Man X", ArtType.COVER)!!.startsWith("Mega Man X (USA"))
        assertNull(sn.find("Crash", ArtType.COVER))
        assertEquals("fba", ArtSystems.mediaName("fba", "arcade")); assertEquals("sg-1000", ArtSystems.mediaName("sg-1000", "sg1000"))
    }

    @Test fun keepingOnlyTheCardsRowsFindsTheSame() {
        for (repo in listOf("Sony_-_PlayStation", "FBNeo_-_Arcade_Games", "Nintendo_-_Nintendo_64")) {
            val all = index(repo)
            val some = listOf("Crash Bandicoot", "Wild 9 (Europe)", "sf2", "mslug3", "The Legend of Zelda - Ocarina of Time", "Super Mario 64 (U) [!]", "0012 - Banjo-Kazooie", "Nothing like this 5")
            val few = ArtIndex.load(repo, some) { n -> File(dir, n).takeIf { it.isFile }?.inputStream() }!!
            for (s in some) for (t in ArtType.entries) assertEquals("$repo $s $t", all.find(s, t), few.find(s, t))
        }
    }

    @Test fun folders() {
        assertEquals("ps2", ArtSystems.keyFor("Ps2")); assertEquals("n3ds", ArtSystems.mediaName("3ds", "n3ds")); assertEquals("megadrive", ArtSystems.mediaName("megadrive", "genesis"))
        assertEquals("n3ds", ArtSystems.mediaName("N3ds", "n3ds")); assertNull(ArtSystems.keyFor("My holiday photos"))
    }

    @Test fun address() {
        val j = ArtJob(ArtType.COVER, "Sony_-_PlayStation", "master", "Tom & Jerry + 100% (USA)", File("x"))
        assertTrue(ArtFetcher.url(j, false).endsWith("/Named_Boxarts/Tom%20%26%20Jerry%20%2B%20100%25%20%28USA%29.png"))
    }
}
