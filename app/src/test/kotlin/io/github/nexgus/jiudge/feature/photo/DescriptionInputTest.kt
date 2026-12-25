package io.github.nexgus.jiudge.feature.photo

import io.github.nexgus.jiudge.ui.NameInput
import org.junit.Assert.assertEquals
import org.junit.Test

private const val SMILE = "\uD83D\uDE00"

private fun text(
    count: Int,
    unit: String = "山",
) = unit.repeat(count)

class DescriptionInputTest {
    @Test
    fun theSixtyFirstCharacterIsRejected() {
        assertEquals(text(60), DescriptionInput.limit(text(59), text(60)))
        assertEquals(text(60), DescriptionInput.limit(text(60), text(60) + "水"))
    }

    @Test
    fun aPasteIsCutToTheRemainingRoom() {
        assertEquals(text(60), DescriptionInput.limit("", text(80)))
        // 插在中間時保留原有的結尾.
        assertEquals("頭" + text(58, "水") + "尾", DescriptionInput.limit("頭尾", "頭" + text(70, "水") + "尾"))
    }

    @Test
    fun aCharacterMadeOfSeveralCodeUnitsCountsAsOne() {
        assertEquals(text(60, SMILE), DescriptionInput.limit("", text(61, SMILE)))
        assertEquals(text(60, SMILE), DescriptionInput.limit(text(59, SMILE), text(60, SMILE)))
    }

    @Test
    fun aLongerDescriptionAlreadyStoredIsKeptAndCanOnlyShrink() {
        val long = text(70)
        assertEquals(long, DescriptionInput.limit(long, long + "水"))
        assertEquals(text(69), DescriptionInput.limit(long, text(69)))
        assertEquals(text(69) + "水", DescriptionInput.limit(long, text(69) + "水"))
    }

    @Test
    fun lineBreaksBecomeSpaces() {
        assertEquals("甲 乙 丙 丁 戊 己", DescriptionInput.singleLine("甲\n乙\r\n丙\r丁\u2028戊\u2029己"))
    }

    @Test
    fun namesKeepTheirOwnLimit() {
        assertEquals(text(50), NameInput.limit("", text(60)))
    }
}
