package io.github.nexgus.jiudge.ui

import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class IconsTest {
    @Test
    fun everyVariantHasDifferentFilesForLightAndDark() {
        val drawnByUs = setOf(JiudgeIcons.SLOPE, JiudgeIcons.TRAILS_ON_TOP)
        JiudgeIcons.entries.filter { it !in drawnByUs }.forEach { icon ->
            for ((variant, file) in icon.files) {
                assertNotEquals("${icon.name} $variant", file, icon.resId(variant.copy(dark = !variant.dark)))
            }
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
        val filled =
            listOf(
                JiudgeIcons.HELP,
                JiudgeIcons.NAVIGATION,
                JiudgeIcons.FIBER_MANUAL_RECORD,
                JiudgeIcons.LINEAR_SCALE,
                JiudgeIcons.SLOPE,
                JiudgeIcons.TRAILS_ON_TOP,
            )
        val small =
            listOf(
                JiudgeIcons.STRAIGHTEN,
                JiudgeIcons.ELEVATION,
                JiudgeIcons.EDIT_ROAD,
                JiudgeIcons.SEARCH,
                JiudgeIcons.CLOSE,
                JiudgeIcons.CHECK_CIRCLE,
                JiudgeIcons.NEW_RELEASES,
                JiudgeIcons.ERROR,
                JiudgeIcons.SIGNAL_GOOD,
                JiudgeIcons.SIGNAL_FAIR,
                JiudgeIcons.SIGNAL_WEAK,
            )
        // 主選單與路線卡的 "更多" 選單, 開啟選單時才會失敗.
        val menus =
            listOf(
                JiudgeIcons.PLAYLIST_ADD_CHECK,
                JiudgeIcons.SETTINGS,
                JiudgeIcons.UPDATE,
                JiudgeIcons.INFO,
                JiudgeIcons.MORE_VERT,
                JiudgeIcons.SWAP_VERT,
                JiudgeIcons.IMAGE,
                JiudgeIcons.MOVIE,
            )
        for (dark in listOf(false, true)) {
            menus.forEach { it.resId(IconVariant(filled = false, size = IconSize.STANDARD, dark = dark)) }
            filled.forEach { it.resId(IconVariant(filled = true, size = IconSize.STANDARD, dark = dark)) }
            JiudgeIcons.FIBER_MANUAL_RECORD.resId(IconVariant(filled = true, size = IconSize.SMALL, dark = dark))
            small.forEach { it.resId(IconVariant(filled = false, size = IconSize.SMALL, dark = dark)) }
        }
    }
}
