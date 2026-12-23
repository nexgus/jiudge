package io.github.nexgus.jiudge.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class NameInputTest {
    private val full = "山".repeat(50)

    @Test
    fun surrogatePairCountsAsOneCharacter() {
        assertEquals(2, NameInput.length("𠮷野"))
        assertEquals("𠮷", NameInput.take("𠮷野", 1))
    }

    @Test
    fun typingBeyondLimitIsRejected() {
        assertEquals(full, NameInput.limit(full, full + "路"))
        val middle = full.substring(0, 10) + "路" + full.substring(10)
        assertEquals(full, NameInput.limit(full, middle))
    }

    @Test
    fun pasteIsTruncatedAndKeepsTail() {
        val previous = "甲".repeat(47) + "尾"
        val proposed = "甲".repeat(47) + "乙丙丁" + "尾"
        assertEquals("甲".repeat(47) + "乙丙尾", NameInput.limit(previous, proposed))
    }

    @Test
    fun pasteIntoEmptyFieldKeepsFirstFifty() {
        assertEquals(full, NameInput.limit("", "山".repeat(60)))
    }

    @Test
    fun normalizeTrimsUnicodeSpaces() {
        assertEquals("大屯 山", NameInput.normalize("\u3000\u00A0大屯 山 \n"))
        assertEquals("", NameInput.normalize("  \u3000"))
    }
}
