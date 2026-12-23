package io.github.nexgus.jiudge.ui

import java.text.BreakIterator

/** 名稱欄的字數規則 (PIS §4.2.7), 以字素叢集 (使用者看到的字) 計數. */
object NameInput {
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

    /**
     * 輸入欄由 [previous] 改為 [proposed] 時實際接受的內容.
     * 超過上限時只截短新插入的部分, 使在中間插入不會刪掉原有的結尾.
     */
    fun limit(
        previous: String,
        proposed: String,
    ): String {
        if (length(proposed) <= MAX_LENGTH) return proposed
        val start = proposed.commonPrefixWith(previous).length
        val end = proposed.substring(start).commonSuffixWith(previous.substring(start)).length
        val head = proposed.substring(0, start)
        val tail = proposed.substring(proposed.length - end)
        val room = MAX_LENGTH - length(head) - length(tail)
        if (room <= 0) return take(previous, MAX_LENGTH)
        val inserted = proposed.substring(start, proposed.length - end)
        return take(head + take(inserted, room) + tail, MAX_LENGTH)
    }

    /** 送出的名稱: 去除前後的 Unicode 空白字元後取前 [MAX_LENGTH] 字. 空字串表示不可送出. */
    fun normalize(text: String): String = take(text.trim { it.isWhitespace() || Character.isSpaceChar(it) || it == '\u0085' }, MAX_LENGTH)
}
