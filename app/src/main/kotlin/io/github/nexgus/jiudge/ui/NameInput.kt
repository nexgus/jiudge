package io.github.nexgus.jiudge.ui

import io.github.nexgus.jiudge.core.paths.PathName

/** 名稱欄的字數規則 (PIS §4.2.7), 以字素叢集 (使用者看到的字) 計數. */
object NameInput {
    const val MAX_LENGTH = PathName.MAX_LENGTH

    fun length(text: String): Int = PathName.length(text)

    /** 前 [count] 個字. */
    fun take(
        text: String,
        count: Int,
    ): String = PathName.take(text, count)

    /**
     * 輸入欄由 [previous] 改為 [proposed] 時實際接受的內容, 上限為 [max] 字.
     * 超過上限時只截短新插入的部分, 使在中間插入不會刪掉原有的結尾. [previous] 已超過上限時, 不加長的改動照常接受.
     */
    fun limit(
        previous: String,
        proposed: String,
        max: Int = MAX_LENGTH,
    ): String {
        if (length(proposed) <= maxOf(max, length(previous))) return proposed
        val start = proposed.commonPrefixWith(previous).length
        val end = proposed.substring(start).commonSuffixWith(previous.substring(start)).length
        val head = proposed.substring(0, start)
        val tail = proposed.substring(proposed.length - end)
        val room = max - length(head) - length(tail)
        if (room <= 0) return previous
        val inserted = proposed.substring(start, proposed.length - end)
        return take(head + take(inserted, room) + tail, max)
    }

    /** 送出的名稱: 去除前後的 Unicode 空白字元後取前 [MAX_LENGTH] 字. 空字串表示不可送出. */
    fun normalize(text: String): String = take(PathName.trim(text), MAX_LENGTH)
}
