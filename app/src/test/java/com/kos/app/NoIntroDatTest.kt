package com.kos.app

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class NoIntroDatTest {
    @Test fun readsGamesAndCrcs() {
        val file = File.createTempFile("dat", ".dat")
        file.writeText(
            """
            clrmamepro (
            	name "Nintendo - Nintendo Entertainment System"
            	version "2026.11.14"
            )

            game (
            	name "Super Mario Bros. (World)"
            	region "World"
            	rom ( name "Super Mario Bros. (World).nes" size 40976 crc 3337EC46 md5 00 sha1 00 )
            )
            game (
            	name "Super Mario Bros. (World)"
            	rom ( name "Super Mario Bros. (World).unh" size 40960 crc d445f698 md5 00 sha1 00 )
            )
            """.trimIndent() + "\n",
        )
        val dat = NoIntroDat.parse(file)
        file.delete()
        assertEquals(setOf("Super Mario Bros. (World)"), dat.names)
        assertEquals("Super Mario Bros. (World)", dat.byCrc["3337EC46"])
        assertEquals("Super Mario Bros. (World)", dat.byCrc["D445F698"])
    }
}
