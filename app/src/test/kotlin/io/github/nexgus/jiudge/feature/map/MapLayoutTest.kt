package io.github.nexgus.jiudge.feature.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rectangle

class MapLayoutTest {
    private val portrait =
        MapLayout(
            width = 800,
            height = 1600,
            bannersBottom = 100,
            barTop = 1400,
            card = null,
            rightKeysWidth = 104,
            isLandscape = false,
            density = 2f,
        )
    private val landscape = portrait.copy(width = 1600, height = 800, barTop = 700, isLandscape = true)

    private fun MapLayout.with(
        top: Int,
        right: Int,
    ) = copy(card = MapLayout.CardBounds(top, right))

    @Test
    fun centerWhenNothingCovers() {
        assertEquals(Point(400.0, 800.0), portrait.target())
        assertEquals(Point(400.0, 800.0), portrait.with(top = 864, right = 800).target())
        assertEquals(Point(800.0, 400.0), landscape.with(top = 300, right = 736).target())
    }

    /** 卡片距中央不足 32 dp 時, 移到未被遮住的部分的中央. */
    @Test
    fun uncoveredCenterWhenCardIsNear() {
        assertEquals(Point(400.0, 481.5), portrait.with(top = 863, right = 800).target())
        assertEquals(Point(1168.5, 400.0), landscape.with(top = 300, right = 737).target())
    }

    @Test
    fun visibleRangeExcludesBarButNotCard() {
        val withCard = portrait.with(top = 900, right = 800)
        assertTrue(withCard.shows(Point(10.0, 1399.0)))
        assertFalse(withCard.shows(Point(10.0, 1401.0)))
        assertTrue(portrait.copy(barTop = 1600).shows(Point(10.0, 1401.0)))
        assertFalse(portrait.shows(Point(-1.0, 500.0)))
        assertFalse(portrait.shows(Point(801.0, 500.0)))
        assertFalse(portrait.shows(Point(10.0, -1.0)))
    }

    @Test
    fun coveredByCard() {
        assertFalse(portrait.isCovered(Point(400.0, 1300.0)))
        assertTrue(portrait.with(top = 900, right = 800).isCovered(Point(400.0, 1000.0)))
        assertFalse(portrait.with(top = 900, right = 800).isCovered(Point(400.0, 800.0)))
        assertTrue(landscape.with(top = 300, right = 700).isCovered(Point(600.0, 400.0)))
        assertFalse(landscape.with(top = 300, right = 700).isCovered(Point(900.0, 400.0)))
    }

    @Test
    fun pathsAreFramedInTheUncoveredPart() {
        assertEquals(Rectangle(48.0, 100.0, 752.0, 1400.0), portrait.visibleArea())
        assertEquals(Rectangle(48.0, 100.0, 752.0, 900.0), portrait.with(top = 900, right = 800).visibleArea())
        assertEquals(Rectangle(784.0, 100.0, 1552.0, 700.0), landscape.with(top = 300, right = 736).visibleArea())
        assertEquals(Rectangle(48.0, 100.0, 1456.0, 700.0), landscape.copy(rightKeysWidth = 200).visibleArea())
        assertEquals(Rectangle(48.0, 100.0, 752.0, 1400.0), portrait.copy(rightKeysWidth = 200).visibleArea())
        assertEquals(Rectangle(48.0, 100.0, 1552.0, 700.0), landscape.copy(rightKeysWidth = 0).visibleArea())
        assertEquals(Rectangle(48.0, 80.0, 752.0, 80.0), portrait.with(top = 80, right = 800).visibleArea())
    }
}
