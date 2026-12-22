package io.github.nexgus.jiudge.mockup.screens.map.basemap

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.data.MapPoint
import io.github.nexgus.jiudge.mockup.data.PathPoint
import io.github.nexgus.jiudge.mockup.data.SamplePhoto
import io.github.nexgus.jiudge.mockup.screens.map.MapCamera
import io.github.nexgus.jiudge.mockup.screens.map.MapProjection
import io.github.nexgus.jiudge.mockup.screens.photo.rememberPhotoThumbnails
import io.github.nexgus.jiudge.mockup.text.Labels
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import io.github.nexgus.jiudge.mockup.theme.Sym
import kotlin.math.roundToInt

/**
 * 地圖疊圖的介面 (主對話訂定的契約).
 *
 * 地圖畫面把要畫的內容整理成 [OverlayScene], 在 [BaseMapView] 的 overlay 中呼叫 [MapOverlays];
 * 底圖元件負責依 UX 規格書第 5 章畫出. 本檔的型別與 [MapOverlays] 的簽章不得更改;
 * 底圖元件可在 basemap/ 內另建檔案實作, 本檔只保留型別與入口.
 */

/** UX 表 5-1 的路線種類. 導引以 [OverlayRoute.guided] 表示, 不另設種類. */
enum class OverlayRouteKind {
    /** 錄製中的錄製軌跡. */
    RECORDING,

    /** 已開啟的錄製軌跡. */
    TRACK,

    /** 已開啟的規劃路線. */
    PLAN,

    /** 編輯中的規劃路線. */
    PLAN_EDITING,

    /** 量測的路線. */
    MEASURE,

    /** 原路返回起點的導引路線 (方向朝向起點). */
    RETURN_TO_START,
}

/** 路線上使用者放下的點 (規劃與量測). */
data class OverlayWaypoint(
    val at: MapPoint,
    /** 匯入的路段兩端的點, 以方形顯示 (UX 表 5-2). */
    val fixed: Boolean = false,
    /** 準心所在的點, 以實心顯示. */
    val selected: Boolean = false,
)

/** 照片標記: 其中最早的一張 (顯示它的縮圖), 它的拍攝時刻 (無障礙名稱使用, UX 表 8-1) 與張數. */
data class OverlayPhoto(
    val photo: SamplePhoto,
    val timeLabel: String,
    val count: Int = 1,
)

/** 一條路線. [parts] 為不相連的部分, 依行進方向排列. */
data class OverlayRoute(
    val id: String,
    val kind: OverlayRouteKind,
    val parts: List<List<PathPoint>>,
    /** 規劃與量測的點; 第一點與最後一點以起點與終點旗幟顯示 (UX 表 5-2), 仍須列入. */
    val waypoints: List<OverlayWaypoint> = emptyList(),
    /** 照片的位置 (錄製軌跡). */
    val photos: List<OverlayPhoto> = emptyList(),
    /** 導引的對象, 下方加導引光帶. */
    val guided: Boolean = false,
    /** 選擇中的路線 (路線卡顯示期間), 畫在全部路線之上, 描邊之外加疊圖黑的外框 (UX §5.1). */
    val selected: Boolean = false,
    /** 編輯或量測時的其他路線, 以及有選擇中的路線時其他已開啟的路線, 降為 40% 不透明. */
    val dimmed: Boolean = false,
    /** 移動中的點的索引 (在 [waypoints] 中), 與它相連的路段降為 40% 不透明. */
    val movingWaypoint: Int? = null,
    /** 坡度尚未算好時為 false, 核心以種類色顯示 (UX §5.2). */
    val slopeReady: Boolean = true,
    /**
     * 已開啟的路線重複經過同一處時, "切換去回程" 按下的次數; 最上面的是第 (次數 mod 最大次數 + 1) 次經過.
     * 錄製中, 編輯中, 量測與原路返回起點的路線一律最後一次經過者在最上面, 不使用本欄位.
     */
    val swapTurn: Int = 0,
)

/** 現在位置標記的狀態 (UX 表 5-3). */
enum class OverlayFix { GPS, NETWORK, STALE }

data class OverlayLocation(
    val at: MapPoint,
    val fix: OverlayFix,
    /** 方向 (方位角, 度); null 表示不顯示方向. */
    val headingDeg: Float?,
    /** 水平精度 (公尺); 位置過舊時不畫精度圓. */
    val accuracyM: Float,
)

/** 準心 (UX §5.6). */
data class OverlayCrosshair(
    /** 準心落在點或路線上. */
    val snapped: Boolean = false,
    /** 路線計算中, 準心中央顯示小型的圓形進度指示器 (UX §4.6). */
    val busy: Boolean = false,
)

/**
 * 一次要畫的全部疊圖. 上下順序依 UX §5.7, 由 [MapOverlays] 負責; [routes] 依開啟的先後排列, 先開啟者在前.
 */
data class OverlayScene(
    val routes: List<OverlayRoute> = emptyList(),
    val slopeOn: Boolean = false,
    val mileageOn: Boolean = false,
    /** 錄製中由最後寫入的點 (或暫定的起點) 連到現在位置的暫定連線 (UX §5.4); null 表示不畫. */
    val provisionalFrom: MapPoint? = null,
    val location: OverlayLocation? = null,
    /** 使用者指定的地點 (搜尋, 座標結果, 長按之處), 以及固定顯示的名稱. */
    val pin: MapPoint? = null,
    val pinLabel: String? = null,
    /** 辨識到的符號. */
    val identified: MapPoint? = null,
    /** 數個候選符號. */
    val candidates: List<MapPoint> = emptyList(),
    /** 準心畫在地圖元件的中央, 與 [MapCamera.center] 一致; null 表示不顯示準心. */
    val crosshair: OverlayCrosshair? = null,
)

/**
 * 依 UX 規格書第 5 章畫出 [scene] 的全部疊圖, 上下順序依 UX §5.7. 路線畫在實際位置上, 底圖的步道, 階梯與道路
 * 浮在路線之上 (坡度開關開啟時除外), 地名與圖示畫在路線之上, 因此疊圖也負責繪製地圖的這兩部分. 路線的幾何 (重取樣, 平滑化, 各次經過的判定)
 * 只在路線或縮放改變時重算; 平移與旋轉只重新換算座標. 實作見 RouteGeometry.kt 與 OverlayDrawing.kt.
 */
@Composable
fun MapOverlays(
    projection: MapProjection,
    scene: OverlayScene,
) {
    val ordered = remember(scene.routes) { scene.routes.sortedBy { it.kind.drawOrder }.map { RawRoute(it) } }
    val density = LocalDensity.current
    val data by produceState(BaseMapData.cachedOrNull()) {
        if (value == null) value = BaseMapData.load()
    }
    val halo = Jiudge.overlay.stroke
    val marksDrawer = remember { BaseMapDrawer() }
    val marks by rememberMapLayer(projection, halo, enabled = scene.routes.isNotEmpty()) { canvas, p -> marksDrawer.drawFloating(canvas, p, halo) }
    val labelsDrawer = remember { BaseMapDrawer() }
    val labels by rememberMapLayer(projection, data) { canvas, p -> labelsDrawer.drawLabels(canvas, p, data, density.fontScale) }
    val mpd = quantizeMetersPerDp(projection.camera.metersPerDp)
    val shapes = remember(ordered, mpd) { buildShapes(ordered, mpd) }
    val textMeasurer = rememberTextMeasurer(cacheSize = 64)
    val labelStyle = Jiudge.type.overlayLabel
    val icons =
        OverlayIcons(
            pin = painterResource(Sym.LOCATION_ON.resId(filled = true, small = false, dark = false)),
        )
    val thumbnails = rememberPhotoThumbnails(scene.routes.flatMap { r -> r.photos.map { it.photo } })
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val xf = ScreenTransform(projection)
            OverlayPainter(
                scope = this,
                xf = xf,
                floatMarks = { marks?.drawTo(it, projection) },
                drawLabels = { labels?.drawTo(it, projection) },
                scene = scene,
                shapes = shapes,
                icons = icons,
                thumbnails = thumbnails,
                textMeasurer = textMeasurer,
                labelStyle = labelStyle,
                bearingDeg = projection.camera.bearingDeg,
            ).draw()
        }
        for (route in scene.routes) {
            for (photo in route.photos) {
                // UX 表 8-1: 照片標記的無障礙名稱 "照片, 拍攝時刻"; 點選行為由地圖畫面處理.
                val at = projection.toScreen(photo.photo.at)
                val half = with(LocalDensity.current) { 24.dp.toPx() }
                Box(
                    Modifier
                        .offset { IntOffset((at.x - half).roundToInt(), (at.y - half).roundToInt()) }
                        .size(48.dp)
                        .semantics { contentDescription = if (photo.count > 1) Labels.A11y.photoGroup(photo.count, photo.timeLabel) else Labels.A11y.photoMarker(photo.timeLabel) },
                )
            }
        }
        scene.location?.let { loc ->
            // UX 表 8-1: 現在位置標記的無障礙名稱; 標記畫在 Canvas 上, 另以不可見的節點提供朗讀.
            val at = projection.toScreen(loc.at)
            val half = with(LocalDensity.current) { 24.dp.toPx() }
            Box(
                Modifier
                    .offset { IntOffset((at.x - half).roundToInt(), (at.y - half).roundToInt()) }
                    .size(48.dp)
                    .semantics { contentDescription = Labels.A11y.CURRENT_LOCATION },
            )
        }
        if (scene.crosshair?.busy == true) {
            // UX §4.6: 路線計算中, 準心中央顯示小型的圓形進度指示器.
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center).size(18.dp),
                color = Jiudge.overlay.overlayBlack,
                strokeWidth = 2.5.dp,
                trackColor = Jiudge.overlay.stroke,
            )
        }
    }
}
