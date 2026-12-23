package io.github.nexgus.jiudge.ui

import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class IconsTest {
    @Test
    fun lightAndDarkUseDifferentFiles() {
        JiudgeIcons.entries.filter { it != JiudgeIcons.SLOPE }.forEach {
            val light = it.resId(IconVariant(filled = false, size = IconSize.STANDARD, dark = false))
            val dark = it.resId(IconVariant(filled = false, size = IconSize.STANDARD, dark = true))
            assertNotEquals(it.name, light, dark)
        }
    }

    @Test
    fun unregisteredVariantFails() {
        assertThrows(IllegalArgumentException::class.java) {
            JiudgeIcons.ERROR.resId(IconVariant(filled = true, size = IconSize.SMALL, dark = false))
        }
    }

    /** 地圖畫面使用的樣式若未登記, 顯示該畫面時才會失敗. */
    @Test
    fun variantsOnMapScreenAreRegistered() {
        val filled = listOf(JiudgeIcons.HELP, JiudgeIcons.NAVIGATION, JiudgeIcons.FIBER_MANUAL_RECORD)
        val small =
            listOf(
                JiudgeIcons.STRAIGHTEN,
                JiudgeIcons.SEARCH,
                JiudgeIcons.CLOSE,
                JiudgeIcons.CHECK_CIRCLE,
                JiudgeIcons.NEW_RELEASES,
                JiudgeIcons.ERROR,
                JiudgeIcons.SIGNAL_GOOD,
                JiudgeIcons.SIGNAL_FAIR,
                JiudgeIcons.SIGNAL_WEAK,
            )
        for (dark in listOf(false, true)) {
            filled.forEach { it.resId(IconVariant(filled = true, size = IconSize.STANDARD, dark = dark)) }
            small.forEach { it.resId(IconVariant(filled = false, size = IconSize.SMALL, dark = dark)) }
        }
    }
}
