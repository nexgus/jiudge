package io.github.nexgus.jiudge.feature.map

import org.junit.Assert.assertEquals
import org.junit.Test

class MapBarTest {
    private val widthOf = { text: String -> text.length * 10f }

    @Test
    fun labelIsSplitInTheMiddle() {
        assertEquals(listOf("加入", "一點"), inTwoLines("加入一點", widthOf))
        assertEquals(listOf("線"), inTwoLines("線", widthOf))
        assertEquals(20f, inTwoLines("量測中", widthOf).maxOf(widthOf))
    }

    @Test
    fun oneRowOnlyWhenEveryKeyFits() {
        assertEquals(1, barRows(300f, listOf(60f, 60f, 60f, 60f, 60f)))
        assertEquals(2, barRows(299f, listOf(60f, 60f, 60f, 60f, 60f)))
        assertEquals(2, barRows(300f, listOf(48f, 48f, 48f, 101f)))
    }

    @Test
    fun secondRowHasMoreKeys() {
        val keys = listOf("加入一點", "取消一點", "統計", "儲存", "放棄編輯")
        assertEquals(listOf(keys.take(2), keys.drop(2)), inRows(keys, 2))
        assertEquals(listOf(keys), inRows(keys, 1))
        assertEquals(listOf(listOf("查詢", "取消")), inRows(listOf("查詢", "取消"), 2))
    }
}
