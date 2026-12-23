package io.github.nexgus.jiudge.core.overlay

import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rectangle
import java.util.Locale

/** 疊圖標記的尺寸 (PIS 表 5-4), dp. */
internal object MarkerSize {
    const val FLAG_CIRCLE_RADIUS = 6.0
    const val FLAG_EDGE = 1.0
    const val FLAG_POLE_HEIGHT = 35.0
    const val FLAG_POLE_WIDTH = 2.5
    const val FLAG_WIDTH = 24.0
    const val FLAG_HEIGHT = 17.0

    /** 旗面的上緣低於旗桿頂端的距離. */
    const val FLAG_INSET = 1.5
    const val FLAG_FRAME = 3.0

    /** 旗面的波浪超出其上下緣的幅度, 由貝茲曲線的控制點偏移 3.5 dp 而來. */
    const val FLAG_BULGE = 1.0

    const val POINT_RADIUS = 4.0
    const val EDITING_POINT_RADIUS = 6.0
    const val MEASURE_POINT_RADIUS = 5.0
    const val MOVING_POINT_RADIUS = 7.0
    const val IMPORTED_POINT_HALF = 5.0
    const val POINT_RING = 2.0

    const val PHOTO_HALF = 18.0
    const val PHOTO_BORDER = 2.5
    const val PHOTO_RING = 1.5

    /** 照片標記的外緣的一半. */
    const val PHOTO_EDGE = PHOTO_HALF + PHOTO_BORDER + PHOTO_RING
    const val BADGE_HEIGHT = 18.0
    const val BADGE_RING = 1.5

    /** 外框左右與上下各留的空白的合計. */
    const val LABEL_PADDING_X = 8.0
    const val LABEL_PADDING_Y = 2.0

    /** 總距離與終點旗的位置圓圈的間隔. 準心在終點時為與準心圓圈的間隔. */
    const val TOTAL_GAP = 3.0

    /** 準心落在點上時的圓圈的半徑, 含白邊. */
    const val CROSSHAIR_RADIUS = 16.5
}

/** 疊圖上的文字的大小, 像素. */
internal class TextSize(
    val height: Double,
    val widthOf: (String) -> Double,
)

/**
 * 起點旗或終點旗. ([x], [y]) 為路線的端點, 即位置圓圈的中心.
 *
 * @property facing 旗面展開的方向, 1 朝右, -1 朝左.
 */
internal data class FlagMark(
    val x: Double,
    val y: Double,
    val isEnd: Boolean,
    val facing: Int,
)

/** 使用者放下的一點. [radiusDp] 不含外圈. */
internal class PointMark(
    val x: Double,
    val y: Double,
    val radiusDp: Double,
    val isSquare: Boolean,
    val isFilled: Boolean,
)

/** 里程標記或總距離. */
internal class DistanceMark(
    val box: Rectangle,
    val text: String,
)

internal class PhotoSpot(
    val x: Double,
    val y: Double,
    val group: PhotoGroup,
)

/** 一條路線的標記. 順序與 [PathScene] 相同. */
internal class ItemMarks(
    val points: List<PointMark>,
    val flags: List<FlagMark>,
    val photos: List<PhotoSpot>,
    val distances: List<DistanceMark>,
)

/**
 * 標記的版面 (PIS §5.10). 座標為 [ScreenFrame] 旋轉與縮放後, 平移之前的像素, 平移地圖時不須重新計算.
 *
 * @property occupied 全部標記佔用的範圍. 與其重疊的方向箭頭不畫.
 */
internal class MarkerLayout(
    val items: List<ItemMarks>,
    val occupied: List<Rectangle>,
) {
    companion object {
        /** 旗面水平位置的差小於此值時視為相同, 像素. */
        private const val SAME_X_PX = 1.0
        private val INTERVALS_KM = listOf(1, 2, 5, 10)

        /** [frame] 的平面座標以全世界的寬度為 1. */
        fun of(
            scene: PathScene,
            frame: ScreenFrame,
            density: Float,
            text: TextSize,
            hasDistances: Boolean,
            hasPhotos: Boolean,
        ): MarkerLayout = Placement(scene, frame, density.toDouble(), text).layout(hasDistances, hasPhotos)

        fun flagsOf(
            kind: PathStyleKind,
            start: Point,
            end: Point,
            hasLength: Boolean,
            density: Double,
        ): List<FlagMark> {
            // 終點即錄製中的錄製軌跡的起點, 朝左而與其起點旗錯開.
            if (kind == PathStyleKind.GUIDANCE) return listOf(FlagMark(end.x, end.y, isEnd = true, facing = -1))
            val first = FlagMark(start.x, start.y, isEnd = false, facing = 1)
            if (!hasLength || kind == PathStyleKind.RECORDING) return listOf(first)
            val last = FlagMark(end.x, end.y, isEnd = true, facing = 1)
            val collides =
                clothOf(first, density).intersects(clothOf(last, density)) ||
                    clothOf(first, density).intersects(circleOf(last, density)) ||
                    clothOf(last, density).intersects(circleOf(first, density))
            val isEndOnLeft = start.x - end.x >= SAME_X_PX
            val turned =
                when {
                    !collides -> listOf(first, last)
                    isEndOnLeft -> listOf(first, last.copy(facing = -1))
                    else -> listOf(first.copy(facing = -1), last)
                }
            // 畫面上較低者後畫.
            return turned.sortedBy { it.y }
        }

        private fun circleOf(
            flag: FlagMark,
            density: Double,
        ) = square(flag.x, flag.y, (MarkerSize.FLAG_CIRCLE_RADIUS + MarkerSize.FLAG_EDGE) * density)

        /** 旗面含波浪與白色外框的範圍. */
        private fun clothOf(
            flag: FlagMark,
            density: Double,
        ): Rectangle {
            val frame = MarkerSize.FLAG_FRAME / 2
            val reach = flag.x + flag.facing * (MarkerSize.FLAG_WIDTH + frame) * density
            val top = flag.y - (MarkerSize.FLAG_POLE_HEIGHT - MarkerSize.FLAG_INSET + MarkerSize.FLAG_BULGE + frame) * density
            val height = (MarkerSize.FLAG_HEIGHT + 2 * (MarkerSize.FLAG_BULGE + frame)) * density
            return Rectangle(minOf(flag.x, reach), top, maxOf(flag.x, reach), top + height)
        }

        /** 旗桿含白邊與圓端的範圍. */
        private fun poleOf(
            flag: FlagMark,
            density: Double,
        ): Rectangle {
            val half = (MarkerSize.FLAG_POLE_WIDTH / 2 + MarkerSize.FLAG_EDGE) * density
            return Rectangle(flag.x - half, flag.y - MarkerSize.FLAG_POLE_HEIGHT * density - half, flag.x + half, flag.y)
        }

        fun boxesOf(
            flag: FlagMark,
            density: Double,
        ): List<Rectangle> = listOf(circleOf(flag, density), poleOf(flag, density), clothOf(flag, density))
    }

    /** 依序放置一次. 後放置者讓開先放置者. */
    private class Placement(
        private val scene: PathScene,
        private val frame: ScreenFrame,
        private val density: Double,
        private val text: TextSize,
    ) {
        fun layout(
            hasDistances: Boolean,
            hasPhotos: Boolean,
        ): MarkerLayout {
            val points = scene.items.map { pointsOf(it.path) }
            val flags = scene.items.map(::flagsOf)
            val photos = scene.items.map { item -> if (hasPhotos) item.path.photos.map(::photoOf) else emptyList() }
            val pointBoxes = points.flatten().map { square(it.x, it.y, (it.radiusDp + MarkerSize.POINT_RING) * density) }
            val fixed = flags.flatten().flatMap { boxesOf(it, density) } + photos.flatten().flatMap(::boxesOf)
            val distances = List(scene.items.size) { mutableListOf<DistanceMark>() }
            // 選擇中的路線位於最上層, 因此由上而下放置.
            val order =
                scene.items.indices
                    .reversed()
                    .filter { hasDistances && hasDistanceMarks(scene.items[it]) }
            val totals = order.associateWith { totalOf(scene.items[it], flags[it].first { flag -> flag.isEnd }, fixed) }
            val placed = mutableListOf<Rectangle>()
            for ((i, total) in totals) {
                if (placed.any(total.box::intersects)) continue
                placed += total.box
                distances[i] += total
            }
            val markers = fixed + pointBoxes
            for ((i, total) in totals) {
                for (mark in intervalMarks(scene.items[i].line, total)) {
                    if (markers.any(mark.box::intersects) || placed.any(mark.box::intersects)) continue
                    placed += mark.box
                    distances[i] += mark
                }
            }
            val items = scene.items.indices.map { ItemMarks(points[it], flags[it], photos[it], distances[it]) }
            return MarkerLayout(items, markers + placed)
        }

        private fun hasDistanceMarks(item: SceneItem) = item.path.kind.hasDistanceMarkers && item.line.totalM > 0

        private fun turned(at: Point) = Point(frame.turnedX(at.x, at.y), frame.turnedY(at.x, at.y))

        private fun turned(at: LatLong) = turned(unitPoint(at))

        private fun flagsOf(item: SceneItem): List<FlagMark> {
            val line = item.line
            return flagsOf(
                kind = item.path.kind,
                start = turned(Point(line.x.first(), line.y.first())),
                end = turned(Point(line.x.last(), line.y.last())),
                hasLength = line.totalM > 0,
                density = density,
            )
        }

        /** 第一點與最後一點以旗幟顯示. 移動中的點由繪製者畫在檢視的中央. */
        private fun pointsOf(path: PaintedPath): List<PointMark> =
            path.points.mapIndexedNotNull { i, point ->
                if (i == 0 || i == path.points.lastIndex || point.isMoving) return@mapIndexedNotNull null
                val at = turned(point.at)
                val isSquare = path.kind == PathStyleKind.EDITING && point.isImported
                val radius =
                    when {
                        isSquare -> MarkerSize.IMPORTED_POINT_HALF
                        path.kind == PathStyleKind.EDITING -> MarkerSize.EDITING_POINT_RADIUS
                        path.kind == PathStyleKind.MEASURE -> MarkerSize.MEASURE_POINT_RADIUS
                        else -> MarkerSize.POINT_RADIUS
                    }
                PointMark(at.x, at.y, radius, isSquare, point.isAtCrosshair)
            }

        private fun photoOf(group: PhotoGroup): PhotoSpot {
            val at = turned(group.photos.first().at)
            return PhotoSpot(at.x, at.y, group)
        }

        private fun boxesOf(photo: PhotoSpot): List<Rectangle> {
            val marker = square(photo.x, photo.y, MarkerSize.PHOTO_EDGE * density)
            val count = photo.group.photos.size
            if (count == 1) return listOf(marker)
            val badge = badgeSize(count, text, density)
            val ring = MarkerSize.BADGE_RING * density
            val corner = MarkerSize.PHOTO_HALF * density
            return listOf(marker, centered(photo.x + corner, photo.y - corner, badge.x + 2 * ring, badge.y + 2 * ring))
        }

        private fun box(
            x: Double,
            y: Double,
            label: String,
        ) = centered(x, y, text.widthOf(label) + MarkerSize.LABEL_PADDING_X * density, text.height + MarkerSize.LABEL_PADDING_Y * density)

        /** 終點的總距離. 依右, 左, 下, 上的順序取第一個不與 [fixed] 重疊的位置, 皆重疊時在右側. */
        private fun totalOf(
            item: SceneItem,
            flag: FlagMark,
            fixed: List<Rectangle>,
        ): DistanceMark {
            val label = String.format(Locale.ROOT, "%.1f km", item.line.totalM / 1000)
            val size = box(0.0, 0.0, label)
            val isUnderCrosshair =
                item.path.points
                    .lastOrNull()
                    ?.let { it.isAtCrosshair || it.isMoving } == true
            val radius = if (isUnderCrosshair) MarkerSize.CROSSHAIR_RADIUS else MarkerSize.FLAG_CIRCLE_RADIUS
            val gap = (radius + MarkerSize.TOTAL_GAP) * density
            val beside = gap + size.width / 2
            val above = gap + size.height / 2
            val sides = listOf(Point(beside, 0.0), Point(-beside, 0.0), Point(0.0, above), Point(0.0, -above))
            val boxes = sides.map { box(flag.x + it.x, flag.y + it.y, label) }
            return DistanceMark(boxes.firstOrNull { side -> fixed.none(side::intersects) } ?: boxes.first(), label)
        }

        /** 取第一個使相鄰的標記皆不重疊的間隔, 最後一個標記的相鄰者為 [total]. 皆重疊時為空. */
        private fun intervalMarks(
            line: PathLine,
            total: DistanceMark,
        ): List<DistanceMark> {
            for (interval in INTERVALS_KM) {
                val marks =
                    generateSequence(interval) { it + interval }
                        .takeWhile { it * 1000.0 < line.totalM }
                        .map { km ->
                            val at = turned(line.positionAt(km * 1000.0))
                            DistanceMark(box(at.x, at.y, "$km"), "$km")
                        }.toList()
                if ((marks + total).zipWithNext().none { (a, b) -> a.box.intersects(b.box) }) return marks
            }
            return emptyList()
        }
    }
}

/** 照片標記右上角的張數的大小, 不含外圈. 文字較寬時加寬 (PIS 表 5-4). */
internal fun badgeSize(
    count: Int,
    text: TextSize,
    density: Double,
): Point {
    val height = maxOf(MarkerSize.BADGE_HEIGHT * density, text.height)
    return Point(maxOf(height, text.widthOf("$count") + MarkerSize.LABEL_PADDING_X * density), height)
}

private fun square(
    x: Double,
    y: Double,
    half: Double,
) = Rectangle(x - half, y - half, x + half, y + half)

private fun centered(
    x: Double,
    y: Double,
    width: Double,
    height: Double,
) = Rectangle(x - width / 2, y - height / 2, x + width / 2, y + height / 2)
