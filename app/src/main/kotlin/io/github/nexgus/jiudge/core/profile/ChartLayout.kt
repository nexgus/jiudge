package io.github.nexgus.jiudge.core.profile

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.nexgus.jiudge.core.elevation.SlopeClass
import io.github.nexgus.jiudge.core.places.PlaceKind
import io.github.nexgus.jiudge.core.places.ProfileMark
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/** 圖形的尺寸, dp (PIS §5.11). */
internal object ChartDp {
    const val CURVE = 4f
    const val LINE = 1f
    const val CURSOR_RADIUS = 5f
    const val CURSOR_RING = 2f
    const val DOT_RADIUS = 3f
    const val PIN_HEIGHT = 20f

    /** 圖釘的寬度, 依圖示的比例. */
    const val PIN_WIDTH = 16.6f

    /** 標記的外圈與名稱的描邊. */
    const val HALO = 1.5f
    const val DASH = 6f
    const val DASH_GAP = 4f

    const val TICK_SPACING = 48f
    const val TICK_LABEL_GAP = 8f

    /** 座標軸的文字與繪圖區的間隔. */
    const val AXIS_GAP = 6f

    /** 繪圖區之上的空間, 容納位於最高處的圖釘. */
    const val TOP = 22f
    const val RIGHT = 12f

    /** 名稱與標記的間隔. */
    const val NAME_GAP = 2f

    /** 地點的標記的點選範圍的一半 (UX §4.10). */
    const val TOUCH_HALF = 24f

    /** 游標的資訊的候選位置的間隔. */
    const val INFO_STEP = 8f

    /** 游標的資訊與繪圖區邊緣的間隔. */
    const val INFO_MARGIN = 8f

    /** 游標的資訊與曲線的間隔. */
    const val INFO_CLEARANCE = 4f
}

/** 文字的量測, 使版面的計算不依賴繪圖的類別. */
internal class ChartText(
    val height: Float,
    val width: (String) -> Float,
)

/** 一個可見的地點. [point] 為它在曲線上的位置. 名稱放不下時 [name] 為 null. */
internal class PlacedMark(
    val mark: ProfileMark,
    val point: Offset,
    val bounds: Rect,
    val name: PlacedName?,
) {
    /** 標記的中心, 點選範圍以它為準. */
    val center: Offset get() = bounds.center
}

/** [bounds] 為文字的範圍, 不含描邊. */
internal class PlacedName(
    val text: String,
    val bounds: Rect,
)

/** 坡度分級相同的一段曲線在畫面上的各點. */
internal data class PlacedRun(
    val slope: SlopeClass,
    val points: List<Offset>,
)

/** 一次繪製的版面, 座標為像素. */
internal class ChartLayout(
    size: Size,
    val series: ChartSeries,
    marks: List<ProfileMark>,
    private val viewport: Viewport,
    private val scale: ChartScale,
    private val text: ChartText,
) {
    /** 繪圖區. */
    val plot: Rect

    /** 可放置游標資訊的範圍. */
    val infoArea: Rect get() = plot.deflate(dp(ChartDp.INFO_MARGIN))

    /** 繪圖區與橫軸文字的間隔. 不小於半個字高, 使最低的縱軸文字不與橫軸的文字重疊. */
    val belowPlot: Float get() = maxOf(dp(ChartDp.AXIS_GAP), text.height / 2)

    val elevation: ElevationAxis
    val ticks: List<Tick>

    /** 可見的地點, 名稱優先者在前 (PES §8.4). */
    val marks: List<PlacedMark>

    init {
        val usual = text.width(WIDEST_ELEVATION)
        val area = plotArea(size, usual)
        val fitted = fitElevation(area)
        val widest = fitted.ticks.maxOfOrNull { text.width(it.label) } ?: 0f
        // 很長的路線因誇大的上限而有五位數或負的刻度, 比一般的海拔寬.
        plot = if (widest > usual) plotArea(size, widest) else area
        elevation = if (widest > usual) fitElevation(plot) else fitted
        ticks =
            ChartTicks.horizontal(series.axis, viewport, plot.width, dp(ChartDp.TICK_SPACING)) {
                text.width(it) + dp(ChartDp.TICK_LABEL_GAP)
            }
        this.marks = place(marks)
    }

    fun xOf(value: Double): Float = (plot.left + (value - viewport.start) / viewport.span.coerceAtLeast(TINY) * plot.width).toFloat()

    fun yOf(meters: Double): Float = (plot.bottom - (meters - elevation.low) / (elevation.high - elevation.low) * plot.height).toFloat()

    /** 畫面上 [x] 處最近的取樣點 (PIS §5.11). 沒有取樣點時為 null. */
    fun sampleAt(x: Float): Int? =
        if (series.samples.isEmpty()) null else series.nearestSample(viewport.start + fractionAt(x).toDouble() * viewport.span)

    /** [x] 在繪圖區寬度中的比例. */
    fun fractionAt(x: Float): Float = ((x - plot.left) / plot.width).coerceIn(0f, 1f)

    /** 點選處的地點, 數個皆在範圍內時取最近者 (UX 第 6 章). */
    fun markAt(position: Offset): ProfileMark? {
        val half = dp(ChartDp.TOUCH_HALF)
        return marks
            .filter { abs(it.center.x - position.x) <= half && abs(it.center.y - position.y) <= half }
            .minByOrNull { (it.center - position).getDistanceSquared() }
            ?.mark
    }

    /** 可見的錄製區段的相接處. */
    val junctions: List<Double> get() = series.junctions.filter(::isVisible)

    /** 可見的曲線. 線寬可及繪圖區的各點皆包括在內. */
    val curve: List<PlacedRun> by lazy {
        val margin = dp(ChartDp.CURVE) / plot.width * viewport.span
        series.runs
            .filter { it.points.last().x >= viewport.start && it.points.first().x <= viewport.end }
            .map { run ->
                val points = run.points
                val from = (firstIndex(points.size) { points[it].x >= viewport.start - margin } - 1).coerceAtLeast(0)
                val to = (firstIndex(points.size) { points[it].x > viewport.end + margin } + 1).coerceAtMost(points.size)
                val line = points.subList(from, to).map { Offset(xOf(it.x), yOf(it.elevationM)) }
                PlacedRun(run.slope, if (series.axis == Axis.TIME) thin(line) else line)
            }
    }

    private fun isVisible(value: Double): Boolean = value in viewport.start..viewport.end

    /** 取樣點 [sample] 在橫軸上的位置, 不在可見範圍內時為 null. */
    fun cursorX(sample: Int): Float? =
        series.xs
            .getOrNull(sample)
            ?.takeIf(::isVisible)
            ?.let(::xOf)

    /** 取樣點 [sample] 在曲線上的位置. 不在可見範圍內, 或沒有海拔時為 null. */
    fun cursorPoint(sample: Int): Offset? {
        val x = cursorX(sample) ?: return null
        return series.samples[sample].elevationM?.let { Offset(x, yOf(it.toDouble())) }
    }

    /**
     * 大小為 [info] 的游標資訊的位置. 候選者沿 [infoArea] 的上緣與下緣排列, 遮住曲線或游標點者除外 (PES §8.2).
     * 依序以不遮住地點的標記與名稱, 不遮住游標的垂直線, 離垂直線最遠者優先. 沒有候選者時為 null.
     *
     * @param previous 目前的位置. 它在前兩項上仍不遜於其他候選者時沿用, 使拖曳游標時資訊不左右跳動.
     */
    fun infoPosition(
        info: Size,
        cursor: Int,
        previous: Rect? = null,
    ): Rect? {
        val point = cursorPoint(cursor)
        val lineX = cursorX(cursor)
        val ring = dp(ChartDp.CURSOR_RADIUS + ChartDp.CURSOR_RING + ChartDp.INFO_CLEARANCE)
        val spots = infoSpots(info).filter { point == null || !it.box.inflate(ring).contains(point) }

        fun rank(spot: InfoSpot): Int {
            val coversLine = lineX != null && lineX in spot.box.left - infoClearance..spot.box.right + infoClearance
            return (if (spot.coversMark) 2 else 0) + if (coversLine) 1 else 0
        }
        val best = spots.minOfOrNull(::rank) ?: return null
        val equals = spots.filter { rank(it) == best }.map { it.box }
        return equals.nearestTo(previous) ?: equals.maxBy { abs(it.center.x - (lineX ?: plot.center.x)) }
    }

    /**
     * 與 [previous] 在同一側, 且左緣或右緣相距不超過一個候選間隔者. 資訊的內容改變時寬度隨之改變,
     * 因此不要求位置完全相同.
     */
    private fun List<Rect>.nearestTo(previous: Rect?): Rect? {
        if (previous == null) return null

        fun shift(box: Rect) = minOf(abs(box.left - previous.left), abs(box.right - previous.right))
        return filter { (it.top == infoArea.top) == (previous.top == infoArea.top) && shift(it) <= dp(ChartDp.INFO_STEP) }
            .minWithOrNull(compareBy({ shift(it) }, { abs(it.center.x - previous.center.x) }))
    }

    private class InfoSpot(
        val box: Rect,
        val coversMark: Boolean,
    )

    private val infoClearance: Float get() = dp(ChartDp.CURVE / 2 + ChartDp.INFO_CLEARANCE)

    // 不遮住曲線的候選者與游標無關, 拖曳游標時沿用.
    private var spotsSize: Size? = null
    private var spots: List<InfoSpot> = emptyList()

    private fun infoSpots(info: Size): List<InfoSpot> {
        if (info != spotsSize) {
            spots = findInfoSpots(info)
            spotsSize = info
        }
        return spots
    }

    private fun findInfoSpots(info: Size): List<InfoSpot> {
        val area = infoArea
        val room = area.width - info.width
        if (room < 0 || info.height > area.height) return emptyList()
        val step = dp(ChartDp.INFO_STEP)
        val lefts = List(ceil(room / step).toInt()) { area.left + it * step } + (area.left + room)
        val taken = marks.flatMap { listOfNotNull(it.bounds, it.name?.bounds?.inflate(dp(ChartDp.HALO))) }
        return listOf(area.top, area.bottom - info.height)
            .flatMap { top -> lefts.map { Rect(Offset(it, top), info) } }
            .filterNot { coversCurve(it.inflate(infoClearance)) }
            .map { box -> InfoSpot(box, taken.any(box::overlaps)) }
    }

    private fun coversCurve(box: Rect): Boolean =
        curve.any { (_, points) ->
            val first = firstIndex(points.size) { points[it].x >= box.left }.coerceAtLeast(1)
            var i = first
            while (i < points.size && points[i - 1].x <= box.right) {
                if (crosses(points[i - 1], points[i], box)) return@any true
                i++
            }
            false
        }

    private fun dp(value: Float): Float = value * scale.density

    /** 左側留出寬 [labelWidth] 的刻度文字後的繪圖區. */
    private fun plotArea(
        size: Size,
        labelWidth: Float,
    ): Rect {
        val left = labelWidth + 2 * dp(ChartDp.AXIS_GAP)
        val top = dp(ChartDp.TOP)
        return Rect(
            left = left,
            top = top,
            right = maxOf(size.width - dp(ChartDp.RIGHT), left + 1),
            bottom = maxOf(size.height - dp(ChartDp.AXIS_GAP) - text.height - belowPlot, top + 1),
        )
    }

    /** 可見的曲線的最低與最高處決定縱軸, 含曲線與可見範圍邊緣的交點. */
    private fun fitElevation(plot: Rect): ElevationAxis {
        var min = Double.POSITIVE_INFINITY
        var max = Double.NEGATIVE_INFINITY
        for (run in series.runs) {
            val points = run.points
            var i = firstIndex(points.size) { points[it].x >= viewport.start }.coerceAtLeast(1)
            while (i < points.size && points[i - 1].x <= viewport.end) {
                val a = points[i - 1]
                val b = points[i]
                i++
                if (b.x < viewport.start) continue
                for (end in 0..1) {
                    val x = if (end == 0) maxOf(a.x, viewport.start) else minOf(b.x, viewport.end)
                    val meters = if (b.x > a.x) a.elevationM + (b.elevationM - a.elevationM) * (x - a.x) / (b.x - a.x) else a.elevationM
                    min = minOf(min, meters)
                    max = maxOf(max, meters)
                }
            }
        }
        if (min > max) {
            // 可見範圍內沒有曲線, 只有一點的路線亦同.
            val all = series.samples.mapNotNull { it.elevationM?.toDouble() }
            min = all.minOrNull() ?: 0.0
            max = all.maxOrNull() ?: 0.0
        }
        val minRange = plot.height * visibleDistance() / (MAX_EXAGGERATION * plot.width)
        return ChartTicks.elevation(min, max, minRange, plot.height, dp(ChartDp.TICK_SPACING))
    }

    /** 可見範圍涵蓋的沿線距離. 以時間為橫軸而停留不動時趨近於 0, 因此有下限. */
    private fun visibleDistance(): Double {
        if (series.axis == Axis.DISTANCE || series.samples.isEmpty()) return viewport.span
        val from = series.samples[series.nearestSample(viewport.start)].distanceM
        val to = series.samples[series.nearestSample(viewport.end)].distanceM
        return maxOf(to - from, Axis.DISTANCE.minSpan)
    }

    private fun place(marks: List<ProfileMark>): List<PlacedMark> {
        val visible =
            marks.sortedWith(PRIORITY).mapNotNull { mark -> cursorPoint(mark.sample)?.let { Triple(mark, it, boundsOf(mark, it)) } }
        val taken = mutableListOf<Rect>()
        return visible.mapIndexed { i, (mark, point, bounds) ->
            val others = visible.filterIndexed { k, _ -> k != i }.map { it.third }
            val name = placeName(shorten(mark.name), bounds, taken + others)
            if (name != null) taken += name.bounds.inflate(dp(ChartDp.HALO))
            PlacedMark(mark, point, bounds, name)
        }
    }

    /** 標記的範圍, 含外圈. */
    private fun boundsOf(
        mark: ProfileMark,
        point: Offset,
    ): Rect {
        if (mark.addedId == null) return Rect(point, dp(ChartDp.DOT_RADIUS + ChartDp.HALO))
        val half = dp(ChartDp.PIN_WIDTH / 2)
        return Rect(point.x - half, point.y - dp(ChartDp.PIN_HEIGHT), point.x + half, point.y).inflate(dp(ChartDp.HALO))
    }

    /** 依上, 下, 右, 左的順序, 取第一個在繪圖區內且不與 [taken] 重疊的位置. */
    private fun placeName(
        name: String,
        mark: Rect,
        taken: List<Rect>,
    ): PlacedName? {
        val width = text.width(name)
        val height = text.height
        val gap = dp(ChartDp.NAME_GAP)
        val spots =
            listOf(
                Offset(mark.center.x - width / 2, mark.top - gap - height),
                Offset(mark.center.x - width / 2, mark.bottom + gap),
                Offset(mark.right + gap, mark.center.y - height / 2),
                Offset(mark.left - gap - width, mark.center.y - height / 2),
            )
        return spots
            .map { Rect(it, Size(width, height)) }
            .firstOrNull { spot ->
                val outline = spot.inflate(dp(ChartDp.HALO))
                spot.left >= plot.left &&
                    spot.top >= plot.top &&
                    spot.right <= plot.right &&
                    spot.bottom <= plot.bottom &&
                    taken.none(outline::overlaps)
            }?.let { PlacedName(name, it) }
    }

    internal companion object {
        /** 縱向誇大的上限 (PIS §5.11). */
        const val MAX_EXAGGERATION = 25.0

        private const val NAME_CHARS = 8
        private const val WIDEST_ELEVATION = "0000 m"
        private const val TINY = 1e-9

        /** 自行加入的地點, 山頭 (海拔高者在前), 其他類別; 相同時沿路線在前者優先 (PES §8.4). */
        private val PRIORITY: Comparator<ProfileMark> =
            compareBy<ProfileMark> {
                when {
                    it.addedId != null -> 0
                    it.place?.kind == PlaceKind.SUMMIT.code -> 1
                    else -> 2
                }
            }.thenByDescending { if (it.place?.kind == PlaceKind.SUMMIT.code) it.place.elevationM ?: Int.MIN_VALUE else 0 }
                .thenBy { it.sample }

        /** 超過 8 個字的名稱只留前 8 個字. */
        fun shorten(name: String): String =
            if (name.codePointCount(0, name.length) <= NAME_CHARS) name else name.substring(0, name.offsetByCodePoints(0, NAME_CHARS)) + "…"

        /**
         * 略去 [line] 中看不出差別的點. 錄製點可達數萬個, 遠多於橫向的像素. 同一行像素之內只留下第一點, 最高,
         * 最低與最後一點, 因此跨越數行的線段 (例如停留) 不受影響.
         */
        fun thin(line: List<Offset>): List<Offset> {
            val kept = ArrayList<Offset>()
            var from = 0
            while (from < line.size) {
                val column = floor(line[from].x)
                var highest = from
                var lowest = from
                var last = from
                while (last + 1 < line.size && floor(line[last + 1].x) == column) {
                    last++
                    if (line[last].y < line[highest].y) highest = last
                    if (line[last].y > line[lowest].y) lowest = last
                }
                var previous = -1
                for (i in intArrayOf(from, minOf(highest, lowest), maxOf(highest, lowest), last)) {
                    if (i != previous) kept += line[i]
                    previous = i
                }
                from = last + 1
            }
            return kept
        }

        /** 線段 [a] [b] 是否經過 [box]. */
        fun crosses(
            a: Offset,
            b: Offset,
            box: Rect,
        ): Boolean {
            var enter = 0f
            var leave = 1f
            val d = b - a
            for ((delta, low, high) in listOf(
                Triple(d.x, box.left - a.x, box.right - a.x),
                Triple(d.y, box.top - a.y, box.bottom - a.y),
            )) {
                if (delta == 0f) {
                    if (low > 0 || high < 0) return false
                } else {
                    enter = maxOf(enter, minOf(low / delta, high / delta))
                    leave = minOf(leave, maxOf(low / delta, high / delta))
                }
            }
            return enter <= leave
        }
    }
}
