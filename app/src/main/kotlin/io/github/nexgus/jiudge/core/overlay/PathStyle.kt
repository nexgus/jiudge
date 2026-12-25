package io.github.nexgus.jiudge.core.overlay

/** 疊圖的顏色 (UX 表 3-3). 不隨深淺色改變. */
internal object OverlayColors {
    const val OUTLINE = 0xFFFFFFFF.toInt()
    const val BLACK = 0xFF212121.toInt()

    /** 錄製軌跡, 錄製中與已開啟兩者相同. */
    const val TRACK = 0xFFB90C55.toInt()

    const val PLAN = 0xFF8E24FF.toInt()
    const val START = 0xFF2E7D32.toInt()
}

/** 路線的總寬, 即描邊或邊線的寬度, dp (PIS §5.9). */
internal const val LINE_WIDTH_DP = 10.0

internal val PathStyleKind.color: Int
    get() =
        when (this) {
            PathStyleKind.RECORDING, PathStyleKind.TRACK -> OverlayColors.TRACK
            PathStyleKind.PLAN, PathStyleKind.EDITING -> OverlayColors.PLAN
            PathStyleKind.MEASURE -> OverlayColors.BLACK
        }

internal val PathStyleKind.isOpened: Boolean
    get() = this == PathStyleKind.TRACK || this == PathStyleKind.PLAN

/** 使用者正以準心操作的路線. 其他路線變淡. */
internal val PathStyleKind.isBeingPlaced: Boolean
    get() = this == PathStyleKind.EDITING || this == PathStyleKind.MEASURE

/** 由下而上的順序 (UX §5.7). 相同者先列出的在下. */
internal val PathStyleKind.level: Int
    get() =
        when (this) {
            PathStyleKind.TRACK, PathStyleKind.PLAN -> 0
            PathStyleKind.MEASURE -> 1
            PathStyleKind.EDITING -> 2
            PathStyleKind.RECORDING -> 3
        }

/** 錄製中的錄製軌跡沒有里程標記 (PES §7). */
internal val PathStyleKind.hasDistanceMarkers: Boolean
    get() = isOpened || isBeingPlaced
