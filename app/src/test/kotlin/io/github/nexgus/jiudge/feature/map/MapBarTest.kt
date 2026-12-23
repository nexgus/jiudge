package io.github.nexgus.jiudge.feature.map

import org.junit.Assert.assertEquals
import org.junit.Test

class MapBarTest {
    private val widthOf = { text: String -> text.length * 10f }

    @Test
    fun labelIsSplitInTheMiddle() {
        assertEquals(listOf("移動", "此點"), inTwoLines("移動此點", widthOf))
        assertEquals(listOf("+"), inTwoLines("+", widthOf))
        assertEquals(20f, inTwoLines("插入點", widthOf).maxOf(widthOf))
    }

    @Test
    fun oneRowOnlyWhenEveryKeyFits() {
        assertEquals(1, barRows(300f, listOf(listOf(60f, 60f, 60f, 60f, 60f), listOf(100f, 48f))))
        assertEquals(2, barRows(299f, listOf(listOf(60f, 60f, 60f, 60f, 60f), listOf(100f, 48f))))
        assertEquals(2, barRows(300f, listOf(listOf(60f), listOf(48f, 48f, 48f, 101f))))
    }

    @Test
    fun fixedKeysStayInSecondRow() {
        val fixed = listOf("統計", "儲存", "取消")
        assertEquals(listOf(listOf("+", "−"), fixed), inRows(listOf("+", "−") + fixed, 2))
        assertEquals(listOf(listOf("移動此點", "移除此點", "−"), fixed), inRows(listOf("移動此點", "移除此點", "−") + fixed, 2))
        assertEquals(listOf(listOf("確定", "取消移動")), inRows(listOf("確定", "取消移動"), 2))
        assertEquals(listOf(listOf("+") + fixed), inRows(listOf("+") + fixed, 1))
    }
}
