package io.github.nexgus.jiudge.feature.photo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.nexgus.jiudge.core.paths.PhotoFiles
import io.github.nexgus.jiudge.core.paths.sampleSize
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.ui.DangerConfirmDialog
import io.github.nexgus.jiudge.ui.FailureDialog
import io.github.nexgus.jiudge.ui.IconSize
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeIcon
import io.github.nexgus.jiudge.ui.JiudgeIcons
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** 黑色底上的文字與圖示 (UX §4.1). */
private val OnScrim = Color.White

private const val DISABLED_CONTENT_ALPHA = 0.38f
private const val DISABLED_CONTAINER_ALPHA = 0.12f

private val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ROOT)
private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

/** 讀取照片, 長邊取樣至不低於 `maxSide` 像素. 無法讀取時為 null. 在背景執行緒呼叫. */
internal typealias PhotoLoader = (recId: String, file: String, maxSide: Int) -> Bitmap?

/** 照片檢視畫面的操作. */
internal class PhotoViewerActions(
    val onClose: () -> Unit,
    val onShow: (String) -> Unit,
    val onRemove: (String) -> Unit,
    val onConfirmRemove: () -> Unit,
    val onCancelRemove: () -> Unit,
    val onDismissFailure: () -> Unit,
)

/** 照片檢視畫面 (PES §11.7). */
@Composable
fun PhotoViewerScreen(
    state: PhotoViewerState,
    onClose: () -> Unit,
) {
    val ui by state.ui.collectAsStateWithLifecycle()
    val actions =
        remember(state, onClose) {
            PhotoViewerActions(
                onClose = onClose,
                onShow = state::showPhoto,
                onRemove = state::requestRemove,
                onConfirmRemove = state::confirmRemove,
                onCancelRemove = state::cancelRemove,
                onDismissFailure = state::dismissFailure,
            )
        }
    PhotoViewerContent(ui, actions, ::loadPhoto)
    PhotoViewerDialogs(ui, actions)
}

private fun loadPhoto(
    recId: String,
    file: String,
    maxSide: Int,
): Bitmap? =
    try {
        val path = File(PhotoFiles.dir(recId), file).path
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(maxOf(bounds.outWidth, bounds.outHeight), maxSide) }
        BitmapFactory.decodeFile(path, options)
    } catch (_: OutOfMemoryError) {
        null
    }

@Composable
private fun PhotoViewerDialogs(
    ui: PhotoViewerUi,
    actions: PhotoViewerActions,
) {
    if (ui.confirming != null) {
        DangerConfirmDialog(
            title = Messages.Photos.REMOVE_TITLE,
            message = Messages.Photos.REMOVE_BODY,
            confirmLabel = Messages.Photos.REMOVE_CONFIRM,
            dismissLabel = Messages.Photos.CANCEL,
            onConfirm = actions.onConfirmRemove,
            onDismiss = actions.onCancelRemove,
        )
    }
    ui.failure?.let { FailureDialog(title = it.title, message = it.reason, onDismiss = actions.onDismissFailure) }
}

/**
 * 直式由上而下為關閉鍵與拍攝時刻及第幾張, 照片, "從軌跡移除"; 橫式照片在左, 其餘在右側的窄欄.
 */
@Composable
internal fun PhotoViewerContent(
    ui: PhotoViewerUi,
    actions: PhotoViewerActions,
    load: PhotoLoader,
) {
    val count = ui.photos.size
    val pager = rememberPagerState(initialPage = ui.index) { count }
    val photos by rememberUpdatedState(ui.photos)
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { page -> photos.getOrNull(page)?.let { actions.onShow(it.file) } }
    }
    // 清單在讀取完成前為空, 之後須移到所點選的照片; 移除照片後亦同.
    LaunchedEffect(count) { if (ui.index < count && pager.currentPage != ui.index) pager.scrollToPage(ui.index) }

    val page = pager.currentPage.coerceIn(0, maxOf(count - 1, 0))
    val current = ui.photos.getOrNull(page)
    // 只保存目前照片的縮放, 切換照片後自然回到完整顯示.
    var zoom by remember(ui.photos.getOrNull(pager.settledPage)?.file) { mutableStateOf(PhotoZoom()) }

    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim)) {
        val isWide = constraints.maxWidth > constraints.maxHeight
        val photoPager: @Composable (Modifier) -> Unit = { modifier ->
            // 以螢幕長邊取樣, 旋轉時不必重新讀取.
            val maxSide = longerSide(constraints)
            HorizontalPager(
                state = pager,
                modifier = modifier,
                beyondViewportPageCount = 1,
                userScrollEnabled = !zoom.isZoomed,
                key = { ui.photos.getOrNull(it)?.file ?: it },
            ) { index ->
                val photo = ui.photos.getOrNull(index) ?: return@HorizontalPager
                val isShown = index == pager.settledPage
                ZoomablePhoto(
                    recId = ui.recId,
                    photo = photo,
                    maxSide = maxSide,
                    load = load,
                    zoom = if (isShown) zoom else PhotoZoom(),
                    onZoom = { change ->
                        // 頁面停在兩張之間時不縮放, 否則停用滑動後會停在該處.
                        if (isShown && abs(pager.currentPageOffsetFraction) < PAGE_SETTLED) zoom = change(zoom)
                    },
                )
            }
            if (count == 0 && ui.failure == null) Loading(modifier)
        }
        // 直橫式切換時移到另一個位置而不重建, 使照片不重新讀取.
        val latestPager by rememberUpdatedState(photoPager)
        val movablePager = remember { movableContentOf { latestPager(Modifier.fillMaxSize()) } }
        val removeButton: @Composable () -> Unit = {
            if (current != null) {
                RemoveButton(enabled = current.removable && !ui.isRemoving, onClick = { actions.onRemove(current.file) })
            }
        }
        val counter = if (count > 1) Messages.Photos.position(page + 1, count) else null

        if (isWide) {
            Row(Modifier.fillMaxSize().safeDrawingPadding()) {
                Box(Modifier.weight(1f).fillMaxHeight()) { movablePager() }
                // 寬度隨內容, 字級放大時日期不在中途換行.
                Column(
                    Modifier
                        .widthIn(min = 184.dp)
                        .width(IntrinsicSize.Max)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                ) {
                    CloseButton(actions.onClose)
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        if (current != null) {
                            Text(timeText(current.takenAt, "\n"), style = Jiudge.textStyles.cardTitle, color = OnScrim)
                        }
                        if (counter != null) Text(counter, style = Jiudge.textStyles.secondary, color = OnScrim)
                    }
                    Spacer(Modifier.weight(1f))
                    removeButton()
                }
            }
        } else {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                TopBar(current?.let { timeText(it.takenAt, " ") }, counter, actions.onClose)
                Box(Modifier.weight(1f).fillMaxWidth()) { movablePager() }
                Box(Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(16.dp), contentAlignment = Alignment.Center) {
                    removeButton()
                }
            }
        }
    }
}

private const val PAGE_SETTLED = 0.01f

private fun longerSide(constraints: Constraints): Int = maxOf(constraints.maxWidth, constraints.maxHeight)

private fun timeText(
    takenAt: Long,
    separator: String,
): String {
    val time = Instant.ofEpochMilli(takenAt).atZone(ZoneId.systemDefault())
    return DATE.format(time) + separator + TIME.format(time)
}

/** 透明的頂端應用程式列. 放不下時第幾張移到拍攝時刻之下. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopBar(
    time: String?,
    counter: String?,
    onClose: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 4.dp, top = 8.dp, end = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CloseButton(onClose)
        FlowRow(Modifier.weight(1f).padding(start = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            if (time != null) {
                Text(
                    time,
                    style = Jiudge.textStyles.appBarTitle,
                    color = OnScrim,
                    modifier = Modifier.align(Alignment.CenterVertically).padding(end = 12.dp),
                )
            }
            if (counter != null) {
                Text(counter, style = Jiudge.textStyles.appBarTitle, color = OnScrim, modifier = Modifier.align(Alignment.CenterVertically))
            }
        }
    }
}

@Composable
private fun CloseButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        JiudgeIcon(JiudgeIcons.CLOSE, contentDescription = Messages.Accessibility.CLOSE, dark = true, tint = OnScrim)
    }
}

@Composable
private fun RemoveButton(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    // 底色為黑色, 停用樣式以白色取代表面上的文字色.
    val colors =
        ButtonDefaults.filledTonalButtonColors(
            disabledContainerColor = OnScrim.copy(alpha = DISABLED_CONTAINER_ALPHA),
            disabledContentColor = OnScrim.copy(alpha = DISABLED_CONTENT_ALPHA),
        )
    FilledTonalButton(onClick = onClick, enabled = enabled, colors = colors) {
        JiudgeIcon(
            JiudgeIcons.DELETE,
            contentDescription = null,
            modifier = Modifier.size(IconSize.STANDARD.dp),
            dark = !enabled || Jiudge.isDarkTheme,
            tint = if (enabled) MaterialTheme.colorScheme.error else LocalContentColor.current,
        )
        Text(Messages.Photos.REMOVE, style = Jiudge.textStyles.button, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun Loading(modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) { CircularProgressIndicator(color = OnScrim) }
}

/** 讀取一張照片的結果. [image] 為 null 時無法讀取. */
private class Decoded(
    val image: Bitmap?,
)

/** 單指滑動交給外層切換照片; 雙指縮放, 放大時單指拖曳. */
@Composable
private fun ZoomablePhoto(
    recId: String?,
    photo: ViewedPhoto,
    maxSide: Int,
    load: PhotoLoader,
    zoom: PhotoZoom,
    onZoom: ((PhotoZoom) -> PhotoZoom) -> Unit,
) {
    val isPreview = LocalInspectionMode.current

    fun decode() = Decoded(recId?.let { load(it, photo.file, maxSide) })
    val decoded by produceState(if (isPreview) decode() else null, recId, photo.file, maxSide) {
        if (!isPreview) value = withContext(Dispatchers.IO) { decode() }
    }
    val image = decoded?.image
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val width = with(LocalDensity.current) { maxWidth.toPx() }
        val height = with(LocalDensity.current) { maxHeight.toPx() }
        val area = PhotoArea.fit(width, height, image?.width ?: 0, image?.height ?: 0)
        val currentArea by rememberUpdatedState(area)
        val currentZoom by rememberUpdatedState(zoom)
        val currentOnZoom by rememberUpdatedState(onZoom)
        val description = Messages.Accessibility.photoMark(1, timeText(photo.takenAt, " "))
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        // 用過兩指的手勢到放開為止都不交給外層, 避免縮回原大小後剩下的手指切換照片.
                        var isPinch = false
                        do {
                            val event = awaitPointerEvent()
                            if (event.changes.count { it.pressed } > 1) isPinch = true
                            if (isPinch || currentZoom.isZoomed) {
                                val centroid = event.calculateCentroid(useCurrent = false)
                                val factor = event.calculateZoom()
                                val pan = event.calculatePan()
                                if (centroid.x.isFinite() && centroid.y.isFinite()) {
                                    currentOnZoom {
                                        it.transformed(
                                            factor,
                                            pan.x,
                                            pan.y,
                                            centroid.x - size.width / 2f,
                                            centroid.y - size.height / 2f,
                                            currentArea,
                                        )
                                    }
                                }
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }.semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            when {
                image != null -> {
                    val shown = zoom.fitted(area)
                    Image(
                        bitmap = remember(image) { image.asImageBitmap() },
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier =
                            Modifier.fillMaxSize().graphicsLayer {
                                scaleX = shown.scale
                                scaleY = shown.scale
                                translationX = shown.x
                                translationY = shown.y
                            },
                    )
                }
                decoded == null -> CircularProgressIndicator(color = OnScrim)
                else -> Unreadable()
            }
        }
    }
}

@Composable
private fun Unreadable() {
    Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        JiudgeIcon(JiudgeIcons.ERROR, contentDescription = null, size = IconSize.STANDARD, dark = true, tint = OnScrim)
        Text(
            ErrorCode.SOURCE_UNREADABLE.reason,
            style = Jiudge.textStyles.body,
            color = OnScrim,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
