package io.github.nexgus.jiudge.mockup.screens.photo

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.components.DangerConfirmDialog
import io.github.nexgus.jiudge.mockup.data.SampleData
import io.github.nexgus.jiudge.mockup.data.SamplePhoto
import io.github.nexgus.jiudge.mockup.nav.Screen
import io.github.nexgus.jiudge.mockup.scene.Scene
import io.github.nexgus.jiudge.mockup.state.LocalMock
import io.github.nexgus.jiudge.mockup.state.MockState
import io.github.nexgus.jiudge.mockup.state.RecordingPhase
import io.github.nexgus.jiudge.mockup.text.Format
import io.github.nexgus.jiudge.mockup.text.Labels
import io.github.nexgus.jiudge.mockup.text.Msg
import io.github.nexgus.jiudge.mockup.theme.JIcon
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import io.github.nexgus.jiudge.mockup.theme.Sym
import kotlin.math.max

/** 情境使用的照片標記: 有照片的錄製軌跡中最早的 3 張. */
internal val samplePhotoGroup: List<String> =
    SampleData.paths.first { it.id == SampleData.PHOTO_TRACK_ID }.photos.sortedBy { it.time }.take(3).map { it.id }

private val livePhotoGroup: List<String> = SampleData.livePhotos.map { it.id }

private fun photoScene(
    id: String,
    title: String,
    pathId: String,
    photoIds: List<String>,
    index: Int = 0,
    args: Map<String, String> = emptyMap(),
    state: (MockState) -> MockState = { it },
) = Scene("photo-$id", title, listOf(Screen.Map, Screen.Photo(pathId, photoIds, index)), args, state)

private val openedPhotoTrack: (MockState) -> MockState = { it.copy(openedPathIds = listOf(SampleData.PHOTO_TRACK_ID)) }

private val recordingWithPhotos: (MockState) -> MockState = { it.copy(recording = RecordingPhase.RECORDING) }

/**
 * 照片檢視畫面的情境清單. 代號一律以 "photo-" 開頭; 由本檔維護, 登錄處 (scene/SceneRegistry.kt) 自動彙整.
 * 局部狀態參數 dialog 為 "remove" 時, 一開啟即顯示移除的確認對話框.
 */
val photoScenes: List<Scene> =
    listOf(
        photoScene("first", "照片: 合一的標記, 第一張 (共 3 張)", SampleData.PHOTO_TRACK_ID, samplePhotoGroup, state = openedPhotoTrack),
        photoScene("middle", "照片: 合一的標記, 中間一張 (第 2 張)", SampleData.PHOTO_TRACK_ID, samplePhotoGroup, 1, state = openedPhotoTrack),
        photoScene("last", "照片: 合一的標記, 最後一張 (第 3 張)", SampleData.PHOTO_TRACK_ID, samplePhotoGroup, 2, state = openedPhotoTrack),
        photoScene("single", "照片: 標記只代表一張照片 (不顯示第幾張)", SampleData.PHOTO_TRACK_ID, samplePhotoGroup.take(1), state = openedPhotoTrack),
        photoScene("remove-confirm", "照片: 移除的確認對話框", SampleData.PHOTO_TRACK_ID, samplePhotoGroup, 1, mapOf("dialog" to "remove"), openedPhotoTrack),
        photoScene("live", "照片: 本次錄製的照片 (第 1 張, 共 2 張)", Screen.CURRENT_RECORDING, livePhotoGroup, state = recordingWithPhotos),
        photoScene("live-last", "照片: 本次錄製的最後一張", Screen.CURRENT_RECORDING, livePhotoGroup, 1, state = recordingWithPhotos),
        photoScene("continuing-original", "照片: 接續錄製中檢視原錄製軌跡的照片 (從軌跡移除停用)", Screen.CURRENT_RECORDING, samplePhotoGroup) {
            it.copy(recording = RecordingPhase.RECORDING, continuingPathId = SampleData.PHOTO_TRACK_ID)
        },
        photoScene("only-one", "照片: 標記的照片移除到只剩一張 (再移除後回到地圖畫面)", Screen.CURRENT_RECORDING, livePhotoGroup) {
            it.copy(recording = RecordingPhase.RECORDING, removedPhotoIds = setOf(SampleData.livePhotos.first().id))
        },
    )

/**
 * 照片檢視畫面 (PES §11.7, §9.9). 全畫面顯示一張照片與拍攝時刻.
 *
 * 排列: 底色為遮罩色, 頂端應用程式列透明. 直式由上而下為關閉鍵, 拍攝時刻與第幾張, 照片, "從軌跡移除";
 * 橫式照片佔滿左側整個高度, 右側為窄欄, 由上而下為關閉鍵, 拍攝時刻與第幾張, "從軌跡移除".
 * 本次錄製的照片以示意圖代替 (見 PhotoSketch.kt).
 *
 * 只檢視所點選的照片標記代表的照片; 標記只代表一張時不顯示第幾張, 全部移除後回到地圖畫面.
 *
 * @param screen 照片所屬的錄製軌跡, 可檢視的照片與起始的照片.
 * @param args 情境指定的局部狀態參數; dialog 為 "remove" 時顯示移除的確認對話框.
 */
@Composable
fun PhotoScreen(
    screen: Screen.Photo,
    args: Map<String, String>,
) {
    val mock = LocalMock.current
    val s = mock.state
    val source = if (screen.pathId == Screen.CURRENT_RECORDING) s.recordingPhotos else s.path(screen.pathId)?.photos.orEmpty()
    val photos: List<SamplePhoto> = source.filter { it.id in screen.photoIds }.sortedBy { it.time }
    var confirming by rememberSaveable { mutableStateOf(args["dialog"] == "remove") }
    var zoomed by remember { mutableStateOf(false) }
    val pager = rememberPagerState(initialPage = screen.index.coerceIn(0, max(photos.lastIndex, 0))) { photos.size }

    LaunchedEffect(photos.isEmpty()) { if (photos.isEmpty()) mock.backToMap() }

    val white = Jiudge.overlay.stroke
    val index = pager.currentPage.coerceIn(0, max(photos.lastIndex, 0))
    val current = photos.getOrNull(index)
    val timeText = current?.let { Format.dateTime(it.time) }.orEmpty()
    val counterText = if (photos.size <= 1) "" else "${index + 1}／${photos.size}"

    val close: @Composable () -> Unit = {
        IconButton(onClick = { mock.back() }) {
            JIcon(Sym.CLOSE, contentDescription = Labels.A11y.CLOSE, tint = white)
        }
    }
    val removeButton: @Composable () -> Unit = {
        val canRemove = current != null && s.canRemovePhoto(current)
        // 底色為遮罩色, 停用樣式以白色呈現, 不使用表面上的文字色.
        val colors = ButtonDefaults.filledTonalButtonColors(disabledContainerColor = white.copy(alpha = 0.12f), disabledContentColor = white.copy(alpha = 0.38f))
        FilledTonalButton(onClick = { confirming = true }, enabled = canRemove, colors = colors) {
            val tint = if (canRemove) MaterialTheme.colorScheme.error else LocalContentColor.current
            JIcon(Sym.DELETE, contentDescription = null, small = true, tint = tint)
            Text(Labels.Photo.REMOVE, style = Jiudge.type.button, modifier = Modifier.padding(start = 8.dp))
        }
    }
    val pagerContent: @Composable (Modifier) -> Unit = { modifier ->
        HorizontalPager(state = pager, modifier = modifier, userScrollEnabled = !zoomed) { page ->
            val photo = photos.getOrNull(page)
            if (photo != null) ZoomablePhoto(photo, onZoomChanged = { zoomed = it })
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim)) {
        val wide = maxWidth > maxHeight
        if (wide) {
            Row(Modifier.fillMaxSize().safeDrawingPadding()) {
                pagerContent(Modifier.weight(1f).fillMaxHeight())
                Column(
                    Modifier.width(184.dp).fillMaxHeight().padding(end = 8.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        close()
                        Column(Modifier.padding(start = 12.dp, top = 8.dp)) {
                            Text(timeText, style = Jiudge.type.cardTitle, color = white)
                            Text(counterText, style = Jiudge.type.secondary, color = white)
                        }
                    }
                    removeButton()
                }
            }
        } else {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth().padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    close()
                    Text(timeText, style = Jiudge.type.appBarTitle, color = white, modifier = Modifier.weight(1f))
                    Text(counterText, style = Jiudge.type.secondary, color = white)
                }
                pagerContent(Modifier.weight(1f).fillMaxWidth())
                Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.Center) {
                    removeButton()
                }
            }
        }
    }

    if (confirming && current != null) {
        DangerConfirmDialog(
            text = Msg.Photo.removeConfirm,
            onConfirm = {
                confirming = false
                mock.update { it.copy(removedPhotoIds = it.removedPhotoIds + current.id) }
                if (photos.size <= 1) mock.backToMap()
            },
            onDismiss = { confirming = false },
        )
    }
}

/** 單指滑動切換照片, 雙指縮放與平移; 放大期間單指平移照片, 不切換. */
@Composable
private fun ZoomablePhoto(
    photo: SamplePhoto,
    onZoomChanged: (Boolean) -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(scale > 1f) { onZoomChanged(scale > 1f) }
    DisposableEffect(Unit) { onDispose { onZoomChanged(false) } }

    androidx.compose.foundation.layout.Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        if (event.changes.size > 1 || scale > 1f) {
                            val newScale = (scale * event.calculateZoom()).coerceIn(1f, MAX_ZOOM)
                            val limitX = size.width * (newScale - 1f) / 2f
                            val limitY = size.height * (newScale - 1f) / 2f
                            val pan = event.calculatePan()
                            offset =
                                if (newScale <= 1f) {
                                    Offset.Zero
                                } else {
                                    Offset((offset.x + pan.x).coerceIn(-limitX, limitX), (offset.y + pan.y).coerceIn(-limitY, limitY))
                                }
                            scale = newScale
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }.graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            }.semantics { contentDescription = Labels.A11y.photoMarker(Format.dateTime(photo.time)) },
    ) {
        PhotoSketch(photo, Modifier.fillMaxSize())
    }
}

private const val MAX_ZOOM = 5f
