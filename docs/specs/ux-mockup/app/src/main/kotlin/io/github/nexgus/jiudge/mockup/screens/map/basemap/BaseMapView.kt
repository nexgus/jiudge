package io.github.nexgus.jiudge.mockup.screens.map.basemap

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import io.github.nexgus.jiudge.mockup.data.AreaMap
import io.github.nexgus.jiudge.mockup.data.MapPoint
import io.github.nexgus.jiudge.mockup.screens.map.MapCamera
import io.github.nexgus.jiudge.mockup.screens.map.MapProjection

/**
 * 底圖.
 *
 * 繪製 [AreaMap] 的地形圖: 依海拔分層的底色, 光源在西北的地形陰影, 主曲線與計曲線 (計曲線標註海拔),
 * 海與水域, 河流, 鐵路, 三種等級的道路, 三種線型的步道, 階梯符號, 山頭, 地點與聚落. 縮小時省略次要的等高線與文字;
 * 文字大小不隨縮放改變. 涵蓋範圍外為空白 (PES §3.1). 底圖不隨深淺色改變, 依 [MapCamera.bearingDeg] 旋轉.
 * 手勢依 PES §4.1, 不以手勢旋轉 (PES §4.3). 路線與標記等疊圖由呼叫端以 [overlay] 繪製, 畫在底圖之上.
 *
 * @param camera 目前的視角; 手勢以 [onCameraChange] 回報新的視角, 由呼叫端保存.
 * @param gesturesEnabled false 時地圖不能移動 (例如符號卡顯示期間, PES §4.6); 單擊仍立即回報, 長按不回報.
 * @param onTap 單擊, 傳入地圖座標與畫面像素位置; 確認不是雙擊之後才回報.
 * @param onLongPress 長按, 傳入地圖座標與畫面像素位置.
 * @param onGestureEnd 以手勢移動或縮放地圖之後, 手勢結束時回報.
 * @param drawLabels 底圖是否畫地名與圖示 (山頭, 路名, 等高線標註). 地名與圖示須畫在路線之上時, 由疊圖 ([MapOverlays]) 繪製, 此時傳入 false.
 * @param overlay 疊圖, 以 [MapProjection] 換算座標.
 */
@Composable
fun BaseMapView(
    camera: MapCamera,
    onCameraChange: (MapCamera) -> Unit,
    modifier: Modifier = Modifier,
    gesturesEnabled: Boolean = true,
    onTap: (MapPoint, Offset) -> Unit = { _, _ -> },
    onLongPress: (MapPoint, Offset) -> Unit = { _, _ -> },
    onGestureEnd: () -> Unit = {},
    drawLabels: Boolean = true,
    overlay: @Composable (MapProjection) -> Unit = {},
) {
    val density = LocalDensity.current
    var size by remember { mutableStateOf(IntSize.Zero) }
    val data by produceState(BaseMapData.cachedOrNull()) {
        if (value == null) value = BaseMapData.load()
    }
    val callbacks =
        MapGestureCallbacks(
            camera = rememberUpdatedState(camera),
            onCameraChange = rememberUpdatedState(onCameraChange),
            onTap = rememberUpdatedState(onTap),
            onLongPress = rememberUpdatedState(onLongPress),
            onGestureEnd = rememberUpdatedState(onGestureEnd),
        )
    val scope = rememberCoroutineScope()
    val drawer = remember { BaseMapDrawer() }
    val proj = MapProjection(camera, size, density.density)
    val layer by rememberMapLayer(proj, data to drawLabels) { canvas, p -> drawer.draw(canvas, p, data, density.fontScale, drawLabels) }
    Box(
        modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { size = it }
            .mapGestures(gesturesEnabled, callbacks, scope),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(BaseMapPalette.land)
            drawIntoCanvas { layer?.drawTo(it.nativeCanvas, proj) }
        }
        overlay(proj)
    }
}
