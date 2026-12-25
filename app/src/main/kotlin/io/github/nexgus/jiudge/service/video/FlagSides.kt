package io.github.nexgus.jiudge.service.video

/** 起點旗與終點旗的旗面方向, 1 為朝右, -1 為朝左. */
internal data class FlagSides(
    val start: Int,
    val end: Int,
) {
    companion object {
        // 相近時採用的先後與偏置. 起點與終點幾乎重合時, 起點旗朝左而終點旗朝右.
        private val CANDIDATES =
            listOf(FlagSides(1, 1) to 0.0, FlagSides(-1, 1) to 300.0, FlagSides(1, -1) to 301.0, FlagSides(-1, -1) to 600.0)
        private val SCREEN = Area(0.0, 0.0, VideoFrame.WIDTH.toDouble(), VideoFrame.HEIGHT.toDouble())

        /**
         * 整部影片採用的方向 (PIS §5.12.4). 比較旗面互相重疊, 蓋住另一面旗的位置圓圈, 以及超出畫面的面積.
         *
         * @param views 片頭與片尾的畫面中, 起點與終點的位置.
         */
        fun choose(views: List<Pair<ScreenPoint, ScreenPoint>>): FlagSides =
            CANDIDATES
                .minBy { (sides, bias) ->
                    bias +
                        views.sumOf { (start, end) ->
                            val startCloth = cloth(start, sides.start)
                            val endCloth = cloth(end, sides.end)
                            startCloth.overlap(endCloth) + startCloth.overlap(circle(end)) + endCloth.overlap(circle(start)) +
                                2 * (outside(startCloth) + outside(endCloth))
                        }
                }.first

        private fun cloth(
            at: ScreenPoint,
            side: Int,
        ) = Area(minOf(at.x, at.x + 68 * side), at.y - 102, maxOf(at.x, at.x + 68 * side), at.y - 34)

        private fun circle(at: ScreenPoint) = Area(at.x - 17, at.y - 17, at.x + 17, at.y + 17)

        private fun outside(area: Area): Double = area.width * area.height - area.overlap(SCREEN)
    }
}
