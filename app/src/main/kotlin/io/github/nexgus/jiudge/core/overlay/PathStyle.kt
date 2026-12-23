package io.github.nexgus.jiudge.core.overlay

/** 疊圖的顏色 (UX 表 3-3). 不隨深淺色改變. */
internal object OverlayColors {
    const val OUTLINE = 0xFFFFFFFF.toInt()
    const val BLACK = 0xFF212121.toInt()
    const val RECORDING = 0xFFB90C55.toInt()
    const val TRACK = 0xFF1565C0.toInt()
    const val PLAN = 0xFF6A1B9A.toInt()
    const val PLAN_LIGHT = 0xFFD9C3E6.toInt()
    const val MEASURE_LIGHT = 0xFFD0D0D0.toInt()
    const val START = 0xFF2E7D32.toInt()

    /** `#00B8D4`, 不透明度 45%. */
    const val GUIDANCE_BAND = 0x7300B8D4
}

/** 深淺相間的色帶. 深色段的中心位於 [periodDp] 的整數倍處, 因此與方向箭頭重合 (PIS §5.10). */
internal class Banding(
    val lightColor: Int,
    val darkDp: Double,
    val periodDp: Double,
)

private val PLAN_BANDING = Banding(OverlayColors.PLAN_LIGHT, darkDp = 22.0, periodDp = 32.0)
private val MEASURE_BANDING = Banding(OverlayColors.MEASURE_LIGHT, darkDp = 8.0, periodDp = 16.0)

internal val PathStyleKind.color: Int
    get() =
        when (this) {
            PathStyleKind.RECORDING, PathStyleKind.GUIDANCE -> OverlayColors.RECORDING
            PathStyleKind.TRACK -> OverlayColors.TRACK
            PathStyleKind.PLAN, PathStyleKind.EDITING -> OverlayColors.PLAN
            PathStyleKind.MEASURE -> OverlayColors.BLACK
        }

/** 單一顏色的種類為 null. */
internal val PathStyleKind.banding: Banding?
    get() =
        when (this) {
            PathStyleKind.PLAN, PathStyleKind.EDITING -> PLAN_BANDING
            PathStyleKind.MEASURE -> MEASURE_BANDING
            else -> null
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
            PathStyleKind.GUIDANCE -> 4
        }

internal val PaintedPath.hasBand: Boolean
    get() = isGuided || kind == PathStyleKind.GUIDANCE

/** 錄製中的錄製軌跡與返回的路線沒有里程標記 (PES §7). */
internal val PathStyleKind.hasDistanceMarkers: Boolean
    get() = isOpened || isBeingPlaced
