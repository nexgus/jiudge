package io.github.nexgus.jiudge.core.overlay

import android.graphics.DashPathEffect
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.createBitmap
import io.github.nexgus.jiudge.core.elevation.SlopeProfile
import io.github.nexgus.jiudge.core.elevation.SlopeSample
import io.github.nexgus.jiudge.core.map.MapCamera
import io.github.nexgus.jiudge.core.map.MapProjection
import io.github.nexgus.jiudge.core.paths.PathPhoto
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.photos.AlbumPhoto
import io.github.nexgus.jiudge.core.photos.PhotoMark
import org.mapsforge.core.model.LatLong
import kotlin.math.PI
import kotlin.math.sin

private const val PANEL_HEIGHT_DP = 190
private const val SAMPLE_M = 30.0

/** 把畫面上的位置 (dp) 換為座標. */
private class Sketch(
    private val projection: MapProjection,
    private val density: Float,
) {
    fun at(
        x: Double,
        y: Double,
    ): LatLong = projection.toLatLong(x * density, y * density)

    /** 由 ([x0], [y0]) 至 ([x1], [y1]) 的曲線, [sway] 為左右擺動的幅度. */
    fun curve(
        x0: Double,
        y0: Double,
        x1: Double,
        y1: Double,
        sway: Double = 10.0,
    ): List<LatLong> =
        (0..60).map { i ->
            val t = i / 60.0
            at(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t + sway * sin(t * 3 * PI))
        }

    fun photo(
        x: Double,
        y: Double,
        count: Int,
        color: Int?,
    ) = PhotoGroup(
        photos =
            List(count) {
                val key = PhotoKey("$it", it.toLong())
                PhotoMark(PathPhoto(key), AlbumPhoto(key, id = it.toLong(), modifiedAt = 0), at(x, y))
            },
        thumbnail = color?.let { createBitmap(120, 90).apply { eraseColor(it) } },
    )
}

/** 坡度沿線起伏, 中間有一段沒有高程資料. */
private val SLOPES =
    SlopeSource { part, _ ->
        val count = (PathLine.of(listOf(part)).totalM / SAMPLE_M).toInt()
        SlopeProfile(
            List(count + 1) { i ->
                val t = i.toDouble() / count
                val elevation = (500 + 160 * sin(t * 7)).toFloat().takeIf { t !in 0.45..0.52 }
                SlopeSample(i * SAMPLE_M, elevation, elevation?.let { (28 * sin(t * 7 + PI / 2)).toFloat() })
            },
        )
    }

private fun allKinds(sketch: Sketch): List<PaintedPath> =
    listOf(
        PaintedPath(PathStyleKind.TRACK, listOf(sketch.curve(20.0, 60.0, 190.0, 45.0)), topPass = 1),
        PaintedPath(
            PathStyleKind.PLAN,
            listOf(sketch.curve(215.0, 60.0, 340.0, 60.0)),
            points = listOf(215.0 to 60.0, 257.0 to 60.0, 298.0 to 60.0, 340.0 to 60.0).map { PathPoint(sketch.at(it.first, it.second)) },
            topPass = 1,
        ),
        PaintedPath(PathStyleKind.RECORDING, listOf(sketch.curve(20.0, 120.0, 190.0, 115.0))),
    )

private fun thereAndBack(
    sketch: Sketch,
    topPass: Int,
): List<PaintedPath> {
    val out = sketch.curve(30.0, 130.0, 185.0, 60.0, sway = 14.0)
    return listOf(
        PaintedPath(PathStyleKind.PLAN, listOf(sketch.curve(120.0, 175.0, 150.0, 20.0)), topPass = 1),
        PaintedPath(PathStyleKind.TRACK, listOf(out + out.reversed().drop(1)), isSelected = true, topPass = topPass),
    )
}

private fun editing(sketch: Sketch): List<PaintedPath> {
    val places = listOf(20.0 to 60.0, 70.0 to 100.0, 98.0 to 95.0, 135.0 to 130.0, 140.0 to 60.0)
    return listOf(
        PaintedPath(PathStyleKind.TRACK, listOf(sketch.curve(20.0, 160.0, 125.0, 170.0)), topPass = 1),
        PaintedPath(
            PathStyleKind.EDITING,
            listOf(places.map { sketch.at(it.first, it.second) }),
            points = places.mapIndexed { i, (x, y) -> PathPoint(sketch.at(x, y), isImported = i == 3) },
        ),
    )
}

private fun measure(sketch: Sketch): List<PaintedPath> {
    val places = listOf(20.0 to 50.0, 100.0 to 95.0, 185.0 to 70.0, 150.0 to 140.0, 40.0 to 140.0)
    return listOf(
        PaintedPath(
            PathStyleKind.MEASURE,
            listOf(places.map { sketch.at(it.first, it.second) }),
            points = places.map { (x, y) -> PathPoint(sketch.at(x, y)) },
        ),
    )
}

private fun photos(sketch: Sketch): List<PaintedPath> =
    listOf(
        PaintedPath(
            PathStyleKind.TRACK,
            listOf(sketch.curve(20.0, 120.0, 180.0, 120.0), sketch.curve(230.0, 120.0, 345.0, 60.0)),
            photos =
                listOf(
                    sketch.photo(75.0, 120.0, 1, 0xFF7FA37A.toInt()),
                    sketch.photo(135.0, 118.0, 12, 0xFF6F8FB0.toInt()),
                    sketch.photo(280.0, 110.0, 1, null),
                ),
            topPass = 1,
        ),
        PaintedPath(PathStyleKind.PLAN, listOf(listOf(sketch.at(205.0, 60.0))), topPass = 1),
    )

@Composable
private fun Panel(
    title: String,
    modifier: Modifier = Modifier,
    options: PaintOptions = PaintOptions(),
    rotation: Float = 0f,
    provisional: Boolean = false,
    paths: (Sketch) -> List<PaintedPath>,
) {
    Column(modifier) {
        BasicText(title, Modifier.padding(4.dp), TextStyle(fontSize = 12.sp))
        val marking =
            remember {
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = 0xFF000000.toInt()
                }
            }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(PANEL_HEIGHT_DP.dp)
                .clipToBounds()
                .background(Color(0xFFE7EFD9)),
        ) {
            val camera = MapCamera(LatLong(25.17, 121.55), 15.0, rotation)
            val projection = MapProjection(camera, size.width.toInt(), size.height.toInt(), 512)
            val sketch =
                Sketch(MapProjection(camera.copy(rotation = 0f), projection.width, projection.height, projection.tileSize), density)
            val shown =
                if (provisional) options.copy(provisional = ProvisionalLink(sketch.at(190.0, 115.0), sketch.at(196.0, 160.0))) else options
            marking.strokeWidth = 1.5f * density
            marking.pathEffect = DashPathEffect(floatArrayOf(5 * density, 3 * density), 0f)
            PathPainter(density, 12.sp.toPx()).draw(
                canvas = drawContext.canvas.nativeCanvas,
                projection = projection,
                scene = PathScene.of(paths(sketch), projection, density, SLOPES),
                options = shown,
                drawMarkings = { canvas ->
                    for (i in 0..20) canvas.drawLine(i * 24 * density, 0f, (i * 24 - 60) * density, size.height, marking)
                },
                drawLabels = {},
            )
        }
    }
}

/** 各種類, 步道在上開關, 坡度開關, 選擇中, 去回程, 編輯, 量測與全部的標記. 斜的虛線為假的標示層. */
@Preview(widthDp = 412, heightDp = 1540, showBackground = true)
@Composable
internal fun PathOverlayPreview() {
    val halves = Arrangement.spacedBy(4.dp)
    Column(Modifier.background(Color.White)) {
        Panel("錄製軌跡, 規劃路線, 錄製中", provisional = true, paths = ::allKinds)
        Panel("同上, 步道在上", options = PaintOptions(trailsOnTop = true), provisional = true, paths = ::allKinds)
        Panel("同上, 步道在上, 坡度開啟", options = PaintOptions(slope = true, trailsOnTop = true), provisional = true, paths = ::allKinds)
        Row(horizontalArrangement = halves) {
            Panel("選擇中, 去程在上", Modifier.weight(1f)) { thereAndBack(it, 1) }
            Panel("選擇中, 回程在上", Modifier.weight(1f)) { thereAndBack(it, 2) }
        }
        Row(horizontalArrangement = halves) {
            Panel("去程在上, 坡度開啟", Modifier.weight(1f), PaintOptions(slope = true)) { thereAndBack(it, 1) }
            Panel("旋轉 40 度", Modifier.weight(1f), rotation = 40f) { thereAndBack(it, 2) }
        }
        Row(horizontalArrangement = halves) {
            Panel("編輯中", Modifier.weight(1f), paths = ::editing)
            Panel("量測", Modifier.weight(1f), paths = ::measure)
        }
        Panel("照片標記, 只有一點的路線", options = PaintOptions(photoMarkers = true), paths = ::photos)
    }
}
