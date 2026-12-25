package io.github.nexgus.jiudge.feature.transfer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.material3.Typography
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import io.github.nexgus.jiudge.core.elevation.DemElevation
import io.github.nexgus.jiudge.core.elevation.ElevationSource
import io.github.nexgus.jiudge.core.elevation.SlopeClass
import io.github.nexgus.jiudge.core.elevation.SlopeSampler
import io.github.nexgus.jiudge.core.elevation.SlopeScale
import io.github.nexgus.jiudge.core.elevation.TraceStats
import io.github.nexgus.jiudge.core.map.MapImageRenderer
import io.github.nexgus.jiudge.core.map.MapLayerKind
import io.github.nexgus.jiudge.core.map.MapProjection
import io.github.nexgus.jiudge.core.overlay.MarkerSize
import io.github.nexgus.jiudge.core.overlay.PaintOptions
import io.github.nexgus.jiudge.core.overlay.PaintedPath
import io.github.nexgus.jiudge.core.overlay.PathPainter
import io.github.nexgus.jiudge.core.overlay.PathPoint
import io.github.nexgus.jiudge.core.overlay.PathScene
import io.github.nexgus.jiudge.core.overlay.PathStyleKind
import io.github.nexgus.jiudge.core.overlay.unitPoint
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.activityAt
import io.github.nexgus.jiudge.core.paths.parts
import io.github.nexgus.jiudge.core.paths.waypoints
import io.github.nexgus.jiudge.core.places.PlaceIndex
import io.github.nexgus.jiudge.core.places.ProfileMark
import io.github.nexgus.jiudge.core.places.ProfilePlaces
import io.github.nexgus.jiudge.core.profile.Axis
import io.github.nexgus.jiudge.core.profile.ChartScale
import io.github.nexgus.jiudge.core.profile.ProfileChartPainter
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.feature.files.dateText
import io.github.nexgus.jiudge.feature.stats.ProfileChartColors
import io.github.nexgus.jiudge.feature.stats.StatGroup
import io.github.nexgus.jiudge.feature.stats.StatItem
import io.github.nexgus.jiudge.feature.stats.hasElevation
import io.github.nexgus.jiudge.feature.stats.isElevationReadable
import io.github.nexgus.jiudge.feature.stats.notice
import io.github.nexgus.jiudge.feature.stats.statGroups
import io.github.nexgus.jiudge.feature.stats.statsOf
import io.github.nexgus.jiudge.feature.stats.timeRecord
import io.github.nexgus.jiudge.ui.IconSize
import io.github.nexgus.jiudge.ui.IconVariant
import io.github.nexgus.jiudge.ui.JiudgeIcons
import io.github.nexgus.jiudge.ui.JiudgeTextStyles
import io.github.nexgus.jiudge.ui.LightColors
import io.github.nexgus.jiudge.ui.Messages
import org.mapsforge.core.model.LatLong
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

private const val WIDTH_PX = 1080

/** 1 dp 的像素數. 圖片的寬度因此為 360 dp, 在手機上看時文字與畫面上的大小相近. */
private const val DENSITY = 3f

// 以下為 dp.
private const val SIDE = 16f
private const val HEADER_TOP = 20f
private const val HEADER_BOTTOM = 16f
private const val DATE_GAP = 4f
private const val MIN_MAP_HEIGHT = 240f
private const val MAX_MAP_HEIGHT = 420f
private const val CHART_TOP = 8f
private const val CHART_HEIGHT = 180f
private const val CHART_START = 8f
private const val STATS_GAP = 16f
private const val TITLE_GAP = 8f
private const val ROW_GAP = 12f
private const val COLUMN_GAP = 8f
private const val ARROW_SIZE = 20f
private const val ARROW_GAP = 2f
private const val DIVIDER = 1f
private const val SOURCES_TOP = 12f
private const val SOURCES_BOTTOM = 16f

/** 一組的項目在一列中的個數, 取各項目皆放得下的最大者. */
private const val MAX_COLUMNS = 4
private const val MIN_COLUMNS = 2

/** 標記與地圖邊緣的間隔, dp. */
private const val MAP_MARGIN = 6.0

/** 路線與里程標記由路線的中心線伸出的距離, dp. */
private const val LINE_REACH = 14.0

/** 旗面含白框由端點伸出的距離, dp. 旗面可朝向任一側. */
private const val FLAG_REACH = MarkerSize.FLAG_WIDTH + MarkerSize.FLAG_FRAME / 2

/** 旗桿含白邊與圓端的高度, dp. */
private const val FLAG_RISE = MarkerSize.FLAG_POLE_HEIGHT + MarkerSize.FLAG_POLE_WIDTH / 2 + MarkerSize.FLAG_EDGE

/** 終點的總距離由端點向兩側與向下伸出的距離, dp. 足以容納 "999.9 km". */
private const val TOTAL_REACH = 72.0
private const val TOTAL_DROP = 28.0

/** 縮放的上限, 等同圖磚為 256 dp 時的縮放 17, 與地圖畫面框住路線時相同. */
private const val MAX_WORLD = 256.0 * DENSITY * (1 shl 17)

private const val MAP_MAX_PIXELS = 8_388_608L
private const val MAP_RETRIES = 3

/** 存成的圖片的繪製選項, 不受地圖畫面的開關影響 (PES §10.3). */
private fun paintOptions(stats: TraceStats) =
    PaintOptions(slope = stats.isElevationReadable, trailsOnTop = false, distanceMarkers = true, photoMarkers = false)

/** 存成的圖片的產生 (PES §10.3, PIS §5.11). 一律為淺色, 尺寸不受手機的螢幕密度與字級影響. */
class PathImage(
    private val context: Context,
) {
    private val styles = JiudgeTextStyles(Typography())
    private val primary = LightColors.onSurface.toArgb()
    private val secondary = LightColors.onSurfaceVariant.toArgb()

    /** [path] 的 PNG 圖片. 不可在主執行緒呼叫. 失敗時拋出 [JiudgeException]. */
    fun create(path: SavedPath): ByteArray {
        val stats = statsOf(path)
        val marks = ProfilePlaces.mark(path.parts(), stats.profile, PlaceIndex.places().orEmpty(), path.hidden)
        try {
            val image = draw(path, stats, marks)
            // 直接寫入檔案時, Bitmap 不告知寫入失敗的原因.
            val png = ByteArrayOutputStream()
            image.compress(Bitmap.CompressFormat.PNG, 100, png)
            image.recycle()
            return png.toByteArray()
        } catch (e: OutOfMemoryError) {
            throw JiudgeException(ErrorCode.OUT_OF_MEMORY, e)
        }
    }

    internal fun draw(
        path: SavedPath,
        stats: TraceStats,
        marks: List<ProfileMark>,
    ): Bitmap {
        val blocks =
            listOfNotNull(
                header(path),
                map(path, stats),
                if (stats.hasElevation) chart(stats, marks) else null,
                figures(path, stats),
                sources(path),
            )
        val image = createBitmap(WIDTH_PX, blocks.sumOf { it.height })
        val canvas = Canvas(image)
        canvas.drawColor(LightColors.surface.toArgb())
        var top = 0
        try {
            for (block in blocks) {
                canvas.withTranslation(0f, top.toFloat()) { block.draw(this) }
                top += block.height
            }
        } catch (e: Throwable) {
            image.recycle()
            throw e
        }
        return image
    }

    /** 圖片的一個區塊, 寬度為整張圖片. [draw] 的原點為區塊的左上角. */
    private class Block(
        val height: Int,
        val draw: (Canvas) -> Unit,
    )

    private fun header(path: SavedPath): Block {
        val name = wrapped(path.name, styles.dialogTitle, primary)
        val date = wrapped(dateText(path.activityAt), styles.secondary, secondary)
        val dateTop = px(HEADER_TOP) + name.height + px(DATE_GAP)
        return Block(dateTop + date.height + px(HEADER_BOTTOM)) { canvas ->
            canvas.withTranslation(px(SIDE).toFloat(), px(HEADER_TOP).toFloat()) { name.draw(this) }
            canvas.withTranslation(px(SIDE).toFloat(), dateTop.toFloat()) { date.draw(this) }
        }
    }

    private fun map(
        path: SavedPath,
        stats: TraceStats,
    ): Block {
        val parts = path.parts()
        val extents = extentsOf(parts.flatten())
        val height = RouteFit.heightFor(WIDTH_PX, extents, MAX_WORLD).coerceIn(px(MIN_MAP_HEIGHT), px(MAX_MAP_HEIGHT))
        val projection = RouteFit.fit(WIDTH_PX, height, extents, MAX_WORLD)
        val dem = DemElevation()
        val options = paintOptions(stats)
        val scene =
            PathScene.of(
                listOf(path.painted(parts)),
                projection,
                DENSITY,
                if (options.slope) {
                    {
                        part,
                        _,
                        ->
                        SlopeSampler.sample(part, dem)
                    }
                } else {
                    null
                },
            )
        val painter = PathPainter(DENSITY, sizeOf(styles.overlayLabel))
        return Block(height) { canvas ->
            canvas.clipRect(0, 0, WIDTH_PX, height)
            drawMap(projection) { layer ->
                drawLayer(canvas, projection, layer(MapLayerKind.BASE))
                painter.draw(canvas, projection, scene, options, drawMarkings = {}) {
                    drawLayer(it, projection, layer(MapLayerKind.LABELS))
                }
            }
        }
    }

    /**
     * 以 [draw] 畫出整個地圖區塊, 其參數為繪製一層的函數. 記憶體不足時縮放減 1 重畫, 至多 [MAP_RETRIES] 次.
     */
    private fun drawMap(
        projection: MapProjection,
        draw: (layer: (MapLayerKind) -> Bitmap) -> Unit,
    ) {
        val zoom = projection.camera.zoom.toInt()
        for (retry in 0..MAP_RETRIES) {
            try {
                draw { kind ->
                    MapImageRenderer
                        .render(projection.bounds, (zoom - retry).coerceAtLeast(0), projection.tileSize, MAP_MAX_PIXELS, kind)
                        .getOrThrow()
                }
                return
            } catch (e: JiudgeException) {
                if (e.code != ErrorCode.TOO_LARGE && e.code != ErrorCode.OUT_OF_MEMORY) throw e
            }
        }
        throw JiudgeException(ErrorCode.OUT_OF_MEMORY)
    }

    /** 畫滿整個區塊後釋放 [layer]. */
    private fun drawLayer(
        canvas: Canvas,
        projection: MapProjection,
        layer: Bitmap,
    ) {
        val area = RectF(0f, 0f, projection.width.toFloat(), projection.height.toFloat())
        canvas.drawBitmap(layer, null, area, Paint(Paint.FILTER_BITMAP_FLAG))
        layer.recycle()
    }

    private fun chart(
        stats: TraceStats,
        marks: List<ProfileMark>,
    ): Block =
        Block(px(CHART_TOP + CHART_HEIGHT)) { canvas ->
            canvas.withTranslation(px(CHART_START).toFloat(), px(CHART_TOP).toFloat()) {
                ProfileChartPainter.draw(
                    canvas = this,
                    size = Size(WIDTH_PX - CHART_START * DENSITY, CHART_HEIGHT * DENSITY),
                    profile = stats.profile,
                    marks = marks,
                    axis = Axis.DISTANCE,
                    viewport = Axis.DISTANCE.fullViewport(stats),
                    cursor = null,
                    colors = ProfileChartColors,
                    scale = ChartScale(DENSITY, sizeOf(styles.label)),
                )
            }
        }

    /** 統計數據的各組, 以分隔線隔開. 關於時間的說明位於第一組之後, 與統計畫面相同. */
    private fun figures(
        path: SavedPath,
        stats: TraceStats,
    ): Block {
        val groups =
            statGroups(stats).map { group ->
                group.copy(items = group.items.filter { stats.isElevationReadable || !it.isFromElevation })
            }
        val sections = groups.map(::group).toMutableList()
        path.timeRecord.notice?.let { sections.add(1, wrapped(it, styles.secondary, secondary)) }
        return stacked(sections)
    }

    private fun group(group: StatGroup): Block {
        val title = wrapped(group.title, styles.cardTitle, primary)
        val label = paint(styles.label, secondary)
        val value = paint(styles.number, primary)
        val widest =
            group.items.maxOf { item ->
                val arrow = if (item.slope == null) 0f else (ARROW_SIZE + ARROW_GAP) * DENSITY
                maxOf(arrow + label.measureText(item.label), value.measureText(item.value))
            }
        val columns =
            (MAX_COLUMNS downTo MIN_COLUMNS).firstOrNull { (contentWidth - (it - 1) * px(COLUMN_GAP)) / it >= widest } ?: MIN_COLUMNS
        val columnWidth = (contentWidth + px(COLUMN_GAP)) / columns
        val valueHeight = lineHeight(styles.number)
        val rowHeight = px(ARROW_SIZE) + valueHeight
        val rows = group.items.chunked(columns)
        val titleHeight = title.height + px(TITLE_GAP)
        return Block(titleHeight + rows.size * (rowHeight + px(ROW_GAP)) - px(ROW_GAP)) { canvas ->
            title.draw(canvas)
            rows.forEachIndexed { row, items ->
                items.forEachIndexed { column, item ->
                    val left = (column * columnWidth).toFloat()
                    val top = (titleHeight + row * (rowHeight + px(ROW_GAP))).toFloat()
                    canvas.withTranslation(left, top) { drawFigure(this, item, label, value, valueHeight) }
                }
            }
        }
    }

    /** 項目名稱在上, 數值在下. */
    private fun drawFigure(
        canvas: Canvas,
        item: StatItem,
        label: TextPaint,
        value: TextPaint,
        valueHeight: Int,
    ) {
        val arrowSize = px(ARROW_SIZE)
        val slope = item.slope
        if (slope != null) {
            arrowOf(slope).run {
                setBounds(0, 0, arrowSize, arrowSize)
                setTint(SlopeScale.color(slope))
                draw(canvas)
            }
        }
        val labelLeft = if (slope == null) 0f else (ARROW_SIZE + ARROW_GAP) * DENSITY
        canvas.drawText(item.label, labelLeft, label.centeredIn(0, arrowSize), label)
        canvas.drawText(item.value, 0f, value.centeredIn(arrowSize, valueHeight), value)
    }

    private fun arrowOf(slope: SlopeClass): Drawable {
        val icon = if (slope == SlopeClass.UP) JiudgeIcons.ARROW_UPWARD else JiudgeIcons.ARROW_DOWNWARD
        val file = icon.resId(IconVariant(filled = false, size = IconSize.SMALL, dark = false))
        return checkNotNull(ContextCompat.getDrawable(context, file)).mutate()
    }

    private fun sources(path: SavedPath): Block {
        val lines = Messages.Sources.lines(ElevationSource.of(path.parts().flatten()))
        val texts = lines.map { wrapped(it, styles.attribution, secondary) }
        val top = px(SOURCES_TOP)
        return Block(top + texts.sumOf { it.height } + px(SOURCES_BOTTOM)) { canvas ->
            canvas.withTranslation(px(SIDE).toFloat(), top.toFloat()) {
                for (text in texts) {
                    text.draw(this)
                    translate(0f, text.height.toFloat())
                }
            }
        }
    }

    /** 由上而下排列, 每一區塊之後有分隔線. */
    private fun stacked(sections: List<Block>): Block {
        val gap = px(STATS_GAP)
        val divider = Paint().apply { color = LightColors.outlineVariant.toArgb() }
        return Block(sections.sumOf { it.height + 2 * gap }) { canvas ->
            canvas.withTranslation(px(SIDE).toFloat(), 0f) {
                for (section in sections) {
                    translate(0f, gap.toFloat())
                    section.draw(this)
                    translate(0f, (section.height + gap).toFloat())
                    drawRect(0f, -DIVIDER * DENSITY, contentWidth.toFloat(), 0f, divider)
                }
            }
        }
    }

    /** 內容的寬度. 兩側為 [SIDE]. */
    private val contentWidth = WIDTH_PX - 2 * px(SIDE)

    /** 超出 [contentWidth] 時換行的文字. 每一列的高度皆為 [style] 的列高. */
    private fun wrapped(
        text: String,
        style: TextStyle,
        color: Int,
    ): Block {
        val paint = paint(style, color)
        val spacing = lineHeight(style) - (paint.fontMetrics.descent - paint.fontMetrics.ascent)
        val layout =
            StaticLayout.Builder
                .obtain(text, 0, text.length, paint, contentWidth)
                .setIncludePad(false)
                .setLineSpacing(spacing, 1f)
                .setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE)
                .build()
        // 列距加在各列之下, 且不含最後一列, 因此下移一半使文字位於列的中央.
        return Block(layout.lineCount * lineHeight(style)) { canvas ->
            canvas.withTranslation(0f, spacing / 2) { layout.draw(this) }
        }
    }

    private fun paint(
        style: TextStyle,
        color: Int,
    ): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).also {
            it.color = color
            it.textSize = sizeOf(style)
            it.letterSpacing = style.letterSpacing.value / style.fontSize.value
            it.fontFeatureSettings = style.fontFeatureSettings
            it.typeface = if ((style.fontWeight ?: FontWeight.Normal) >= FontWeight.Medium) MEDIUM else Typeface.DEFAULT
        }

    private fun Paint.centeredIn(
        top: Int,
        height: Int,
    ): Float = top + (height - fontMetrics.descent - fontMetrics.ascent) / 2

    private fun sizeOf(style: TextStyle): Float = style.fontSize.value * DENSITY

    private fun lineHeight(style: TextStyle): Int = px(style.lineHeight.value)

    private fun px(dp: Float): Int = (dp * DENSITY).roundToInt()

    private companion object {
        val MEDIUM: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
}

private fun SavedPath.painted(parts: List<List<LatLong>>): PaintedPath {
    val isPlan = kind == PathKind.PLAN
    return PaintedPath(
        kind = if (isPlan) PathStyleKind.PLAN else PathStyleKind.TRACK,
        parts = parts,
        points = if (isPlan) waypoints.map { PathPoint(it) } else emptyList(),
        topPass = 1,
    )
}

/** [points] 的路線, 旗幟與總距離在地圖上佔用的範圍. */
private fun extentsOf(points: List<LatLong>): List<Extent> {
    val at = points.map(::unitPoint)

    fun extent(
        x: Double,
        y: Double,
        side: Double,
        top: Double,
        bottom: Double,
    ): Extent {
        val reach = (side + MAP_MARGIN) * DENSITY
        return Extent(x, y, reach, (top + MAP_MARGIN) * DENSITY, reach, (bottom + MAP_MARGIN) * DENSITY)
    }
    return listOf(
        extent(at.minOf { it.x }, at.minOf { it.y }, LINE_REACH, LINE_REACH, LINE_REACH),
        extent(at.maxOf { it.x }, at.maxOf { it.y }, LINE_REACH, LINE_REACH, LINE_REACH),
        extent(at.first().x, at.first().y, FLAG_REACH, FLAG_RISE, LINE_REACH),
        extent(at.last().x, at.last().y, TOTAL_REACH, FLAG_RISE, TOTAL_DROP),
    )
}
