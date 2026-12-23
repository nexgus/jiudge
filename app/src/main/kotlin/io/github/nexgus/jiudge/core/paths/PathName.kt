package io.github.nexgus.jiudge.core.paths

import java.text.BreakIterator
import java.util.Locale

/** 規劃路線與錄製軌跡的名稱規則 (PIS §4.2.7). 字數以字素叢集 (使用者看到的字) 計算. */
object PathName {
    const val MAX_LENGTH = 50

    fun length(text: String): Int {
        val iterator = BreakIterator.getCharacterInstance()
        iterator.setText(text)
        var count = 0
        while (iterator.next() != BreakIterator.DONE) count++
        return count
    }

    /** 前 [count] 個字. */
    fun take(
        text: String,
        count: Int,
    ): String {
        val iterator = BreakIterator.getCharacterInstance()
        iterator.setText(text)
        var end = 0
        repeat(count) {
            val next = iterator.next()
            if (next == BreakIterator.DONE) return text
            end = next
        }
        return text.substring(0, end)
    }

    /** 去除前後的 Unicode 空白字元. */
    fun trim(text: String): String = text.trim { it.isWhitespace() || Character.isSpaceChar(it) || it == '\u0085' }

    /** 兩個名稱是否視為重複, 不分大小寫. */
    fun isSame(
        a: String,
        b: String,
    ): Boolean = key(a) == key(b)

    private fun key(name: String): String = trim(name).uppercase(Locale.ROOT).lowercase(Locale.ROOT)
}
