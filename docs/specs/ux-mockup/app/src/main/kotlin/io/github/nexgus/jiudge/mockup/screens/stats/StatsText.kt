package io.github.nexgus.jiudge.mockup.screens.stats

/** 統計畫面用到, 而 Msg 與 Labels 沒有收錄的文字: 游標資訊方塊的項目名稱 (PES §8.2, PIS 表 6-3). */
internal object StatsText {
    const val CURSOR_DISTANCE = "距離"
    const val CURSOR_ELEVATION = "海拔"
    const val CURSOR_GRADE = "坡度"
    const val CURSOR_CLOCK = "時刻"
    const val CURSOR_ELAPSED = "經過時間"

    /** 游標在地點上時另列的項目 (PES §8.2). PES 未規定這兩個項目的名稱, 以 "名稱" 與 "類別" 對應 §8.4 的用語. */
    const val CURSOR_PLACE_NAME = "名稱"
    const val CURSOR_PLACE_CATEGORY = "類別"
}
