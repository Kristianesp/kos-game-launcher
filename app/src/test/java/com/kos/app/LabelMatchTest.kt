package com.kos.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LabelMatchTest {
    private val dat = listOf(
        "Super Mario Bros. (World)",
        "Super Mario Bros. 2 (USA)",
        "Super Mario Bros. 2 (USA) (Rev 1)",
        "Super Mario Bros. 3 (USA)",
        "Super Mario Bros. 3 (Europe)",
        "Legend of Zelda, The (USA)",
        "Legend of Zelda, The (Europe)",
        "Legend of Zelda, The (USA) (Beta)",
        "Final Fantasy II (Japan)",
        "Pokemon - Red Version (USA, Europe) (SGB Enhanced)",
        "Tetris (Japan)",
        "Tetris (World) (Rev 1)",
        "Tetris (World)",
        "Mega Man (USA)",
        "Mega Man (Japan)",
    )

    @Test fun exactNameWins() = assertEquals("Tetris (Japan)", LabelMatch.best("Tetris (Japan).gb", dat))

    @Test fun renamedFileFindsTitle() = assertEquals("Super Mario Bros. (World)", LabelMatch.best("super mario bros.nes", dat))

    @Test fun ownRegionFirst() = assertEquals("Super Mario Bros. 3 (Europe)", LabelMatch.best("Super Mario Bros 3 (Europe) [!].nes", dat))

    @Test fun usaBeforeEuropeWithoutRegion() = assertEquals("Legend of Zelda, The (USA)", LabelMatch.best("The Legend of Zelda.nes", dat))

    @Test fun latestRevision() = assertEquals("Super Mario Bros. 2 (USA) (Rev 1)", LabelMatch.best("Super Mario Bros 2.nes", dat))

    @Test fun worldRevisionOverPlain() = assertEquals("Tetris (World) (Rev 1)", LabelMatch.best("tetris.gb", dat))

    @Test fun romanNumeralsMatchDigits() = assertEquals("Final Fantasy II (Japan)", LabelMatch.best("Final Fantasy 2.sfc", dat))

    @Test fun differentGameIsNotMatched() = assertNull(LabelMatch.best("Pokemon Red.gb", dat))

    @Test fun betaOnlyForBetaFiles() = assertEquals("Legend of Zelda, The (USA) (Beta)", LabelMatch.best("Legend of Zelda, The (USA) (Beta).nes", dat))

    @Test fun ambiguousGivesNothing() = assertNull(LabelMatch.best("Mega Man (Korea).nes", listOf("Mega Man (Asia)", "Mega Man (Brazil)")))

    @Test fun titleKeyIgnoresAccentsAndArticles() = assertEquals(LabelMatch.titleKey("Pokémon Snap (USA)"), LabelMatch.titleKey("Pokemon Snap"))

    @Test fun japaneseTitlesAreNotMixed() = assertNull(LabelMatch.best("ファイナルファンタジーIII.sfc", listOf("ドラゴンクエストIII")))

    @Test fun otherRegionIsBorrowed() {
        assertEquals(false, LabelMatch.sameRegion("Tetris (Japan).gb", "Tetris (USA)"))
        assertEquals(true, LabelMatch.sameRegion("Tetris (USA, Europe).gb", "Tetris (Europe)"))
        assertEquals(true, LabelMatch.sameRegion("Tetris.gb", "Tetris (USA)"))
    }
}
