package io.github.nexgus.jiudge.feature.photo

import io.github.nexgus.jiudge.ui.NameInput

/** 描述輸入欄的規則 (PIS §5.4.5). 字數以字素叢集 (使用者看到的字) 計數. */
internal object DescriptionInput {
    const val MAX_LENGTH = 60

    private val BREAKS = Regex("\r\n|[\n\r\u0085\u2028\u2029]")

    /** 把換行換為空白. */
    fun singleLine(text: String): String = text.replace(BREAKS, " ")

    /**
     * 輸入欄由 [previous] 改為 [proposed] 時實際接受的內容. 超過上限時只截短新插入的部分.
     * 讀取到的描述已超過上限時照原樣保留, 只是不能再加長.
     */
    fun limit(
        previous: String,
        proposed: String,
    ): String = NameInput.limit(previous, proposed, MAX_LENGTH)
}
