package io.github.nexgus.jiudge.ui

import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class IconsTest {
    @Test
    fun lightAndDarkUseDifferentFiles() {
        JiudgeIcons.entries.forEach {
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
}
