package io.github.nexgus.jiudge.core.map

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TapRecognizerTest {
    private val tap = TapRecognizer()

    @Test
    fun `every quick touch is a tap when the finger leaves`() {
        repeat(2) {
            tap.onDown()
            assertTrue(tap.onUp())
        }
    }

    /** 雙指縮放, 拖曳, 長按與取消皆以 onOtherGesture 告知. */
    @Test
    fun `a touch with another gesture is not a tap`() {
        tap.onDown()
        tap.onOtherGesture()
        assertFalse(tap.onUp())
        tap.onDown()
        assertTrue(tap.onUp())
    }

    @Test
    fun `an up without a down is not a tap`() {
        assertFalse(tap.onUp())
        tap.onDown()
        tap.onUp()
        assertFalse(tap.onUp())
    }
}
