package io.github.nexgus.jiudge.feature.photo

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.photos.AlbumPhoto
import io.github.nexgus.jiudge.core.photos.PhotoReader
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.ui.DangerConfirmDialog
import io.github.nexgus.jiudge.ui.FailureDialog
import io.github.nexgus.jiudge.ui.IconSize
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeIcon
import io.github.nexgus.jiudge.ui.JiudgeIcons
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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

/** 讀取轉正的照片, 長邊取樣至不低於 `maxSide` 像素, 見 `PhotoReader.load`. 無法讀取時拋出 [JiudgeException]. 在背景執行緒呼叫. */
internal typealias PhotoLoader = (photo: AlbumPhoto, maxSide: Int) -> Bitmap

/** 照片檢視畫面的操作. */
internal class PhotoViewerActions(
    val onClose: () -> Unit,
    val onShow: (PhotoKey) -> Unit,
    val onDescribe: (PhotoKey) -> Unit,
    val onRemove: (PhotoKey) -> Unit,
    val onConfirmRemove: () -> Unit,
    val onCancelRemove: () -> Unit,
    val onDismissFailure: () -> Unit,
)

/** 照片檢視畫面 (PES §11.7). */
@Composable
fun PhotoViewerScreen(
    state: PhotoViewerState,
    reader: PhotoReader,
    onClose: () -> Unit,
) {
    val ui by state.ui.collectAsStateWithLifecycle()
    val actions =
        remember(state, onClose) {
            PhotoViewerActions(
                onClose = onClose,
                onShow = state::showPhoto,
                onDescribe = state::describe,
                onRemove = state::requestRemove,
                onConfirmRemove = state::confirmRemove,
                onCancelRemove = state::cancelRemove,
                onDismissFailure = state::dismissFailure,
            )
        }
    PhotoViewerContent(ui, actions, reader::load)
    PhotoViewerDialogs(ui, actions)
}

@Composable
internal fun PhotoViewerDialogs(
    ui: PhotoViewerUi,
    actions: PhotoViewerActions,
) {
    if (ui.confirming != null) {
        DangerConfirmDialog(
            title = Messages.Photos.REMOVE_TITLE,
            message =
                if (ui.photos.any { it.key == ui.confirming && it.description != null }) {
                    Messages.Photos.REMOVE_BODY + Messages.Photos.REMOVE_DESCRIPTION
                } else {
                    Messages.Photos.REMOVE_BODY
                },
            confirmLabel = Messages.Photos.REMOVE_CONFIRM,
            dismissLabel = Messages.Photos.CANCEL,
            onConfirm = actions.onConfirmRemove,
            onDismiss = actions.onCancelRemove,
        )
    }
    ui.failure?.let { FailureDialog(title = Messages.Photos.REMOVE_FAILED_TITLE, message = it, onDismiss = actions.onDismissFailure) }
}

/**
 * 直式由上而下為關閉鍵與拍攝時刻及第幾張, 照片, 描述, "編輯描述" 與 "從軌跡移除"; 橫式照片在左, 其餘在右側的窄欄
 * (PIS §6.12). 描述在照片之外, 不遮住照片.
 */
@OptIn(ExperimentalLayoutApi::class)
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
        snapshotFlow { pager.settledPage }.collect { page -> photos.getOrNull(page)?.let { actions.onShow(it.key) } }
    }
    // 清單在讀取完成前為空, 之後須移到所點選的照片; 移除照片後亦同.
    LaunchedEffect(count) { if (ui.index < count && pager.currentPage != ui.index) pager.scrollToPage(ui.index) }

    val page = pager.currentPage.coerceIn(0, maxOf(count - 1, 0))
    val current = ui.photos.getOrNull(page)
    // 只保存目前照片的縮放, 切換照片後自然回到完整顯示.
    var zoom by remember(ui.photos.getOrNull(pager.settledPage)?.key) { mutableStateOf(PhotoZoom()) }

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
                key = { page -> ui.photos.getOrNull(page)?.let { "${it.key.takenAt}/${it.key.file}" } ?: page },
            ) { index ->
                val photo = ui.photos.getOrNull(index) ?: return@HorizontalPager
                val isShown = index == pager.settledPage
                ZoomablePhoto(
                    photo = photo.album,
                    maxSide = maxSide,
                    load = load,
                    zoom = if (isShown) zoom else PhotoZoom(),
                    onZoom = { change ->
                        // 頁面停在兩張之間時不縮放, 否則停用滑動後會停在該處.
                        if (isShown && abs(pager.currentPageOffsetFraction) < PAGE_SETTLED) zoom = change(zoom)
                    },
                )
            }
            if (count == 0) Loading(modifier)
        }
        // 直橫式切換時移到另一個位置而不重建, 使照片不重新讀取.
        val latestPager by rememberUpdatedState(photoPager)
        val movablePager = remember { movableContentOf { latestPager(Modifier.fillMaxSize()) } }
        val editButton: @Composable (Modifier) -> Unit = { modifier ->
            if (current != null) {
                EditButton(current.isEditable && !ui.isRemoving, { actions.onDescribe(current.key) }, modifier)
            }
        }
        val removeButton: @Composable (Modifier) -> Unit = { modifier ->
            if (current != null) {
                RemoveButton(current.isEditable && !ui.isRemoving, { actions.onRemove(current.key) }, modifier)
            }
        }
        val counter = if (count > 1) Messages.Photos.position(page + 1, count) else null

        if (isWide) {
            Row(Modifier.fillMaxSize().safeDrawingPadding()) {
                Box(Modifier.weight(1f).fillMaxHeight()) { movablePager() }
                BoxWithConstraints(Modifier.fillMaxHeight()) {
                    SideBar(
                        height = constraints.maxHeight,
                        header = {
                            Column {
                                CloseButton(actions.onClose)
                                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    if (current != null) {
                                        Text(timeText(current.key.takenAt, "\n"), style = Jiudge.textStyles.cardTitle, color = OnScrim)
                                    }
                                    if (counter != null) Text(counter, style = Jiudge.textStyles.secondary, color = OnScrim)
                                }
                            }
                        },
                        description = {
                            current?.description?.let {
                                Description(current.key, it, TextAlign.Start, Modifier)
                            }
                        },
                        buttons = {
                            Column {
                                editButton(Modifier.fillMaxWidth())
                                removeButton(Modifier.fillMaxWidth().padding(top = 8.dp))
                            }
                        },
                    )
                }
            }
        } else {
            val maxDescription = maxHeight / 4
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                TopBar(current?.let { timeText(it.key.takenAt, " ") }, counter, actions.onClose)
                Box(Modifier.weight(1f).fillMaxWidth()) { movablePager() }
                current?.description?.let {
                    Description(current.key, it, TextAlign.Center, Modifier.fillMaxWidth().heightIn(max = maxDescription))
                }
                FlowRow(
                    Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                ) {
                    editButton(Modifier)
                    removeButton(Modifier)
                }
            }
        }
    }
}

/** 目前照片的描述, 超過可用的高度時捲動, 下緣以分隔線表示還有內容. 在此捲動不切換照片. */
@Composable
private fun Description(
    photo: PhotoKey,
    text: String,
    align: TextAlign,
    modifier: Modifier,
) {
    val scroll = key(photo) { rememberScrollState() }
    Column(modifier) {
        Text(
            text,
            style = Jiudge.textStyles.body,
            color = OnScrim,
            textAlign = align,
            modifier =
                Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
        )
        if (scroll.canScrollForward || scroll.canScrollBackward) {
            HorizontalDivider(color = OnScrim.copy(alpha = DISABLED_CONTENT_ALPHA))
        }
    }
}

/**
 * 橫式的側欄. [header] 在上, [description] 其下, [buttons] 在底部. 寬度只依 [header] 與 [buttons] 決定, 描述在其中換行.
 * 按鍵以上可供描述的高度不足 72 dp 時, 整個側欄一起捲動, 下緣以分隔線表示還有內容.
 *
 * @param height 側欄可見的高度, 像素.
 */
@Composable
private fun SideBar(
    height: Int,
    header: @Composable () -> Unit,
    description: @Composable () -> Unit,
    buttons: @Composable () -> Unit,
) {
    val scroll = rememberScrollState()
    Layout(
        contents = listOf(header, description, buttons),
        modifier =
            Modifier
                .fillMaxHeight()
                .drawWithContent {
                    drawContent()
                    if (scroll.canScrollForward) {
                        val y = size.height - 0.5.dp.toPx()
                        drawLine(OnScrim.copy(alpha = DISABLED_CONTENT_ALPHA), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                    }
                }.verticalScroll(scroll)
                .padding(horizontal = 8.dp),
    ) { (headers, descriptions, buttonRows), constraints ->
        val top = headers.single()
        val bottom = buttonRows.single()
        // 寬度隨內容, 字級放大時日期不在中途換行.
        val width =
            maxOf(168.dp.roundToPx(), top.maxIntrinsicWidth(Constraints.Infinity), bottom.maxIntrinsicWidth(Constraints.Infinity))
                .coerceAtMost(constraints.maxWidth)
        val fixedWidth = Constraints(minWidth = width, maxWidth = width)
        val placedTop = top.measure(fixedWidth)
        val placedBottom = bottom.measure(fixedWidth)
        val margin = 8.dp.roundToPx()
        val room = height - placedTop.height - placedBottom.height - margin
        val middle =
            descriptions.firstOrNull()?.let {
                val limit = if (room >= 72.dp.roundToPx()) room else it.maxIntrinsicHeight(width)
                it.measure(fixedWidth.copy(maxHeight = limit))
            }
        val total = maxOf(height, placedTop.height + (middle?.height ?: 0) + placedBottom.height + margin)
        layout(width, total) {
            placedTop.place(0, 0)
            middle?.place(0, placedTop.height)
            placedBottom.place(0, total - margin - placedBottom.height)
        }
    }
}

private const val PAGE_SETTLED = 0.01f

private fun longerSide(constraints: Constraints): Int = maxOf(constraints.maxWidth, constraints.maxHeight)

internal fun timeText(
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
private fun EditButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    FilledTonalButton(onClick = onClick, modifier = modifier, enabled = enabled, colors = buttonColors()) {
        JiudgeIcon(
            JiudgeIcons.EDIT_NOTE,
            contentDescription = null,
            modifier = Modifier.size(IconSize.STANDARD.dp),
            dark = !enabled || Jiudge.isDarkTheme,
        )
        Text(Messages.Photos.EDIT_DESCRIPTION, style = Jiudge.textStyles.button, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun RemoveButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    FilledTonalButton(onClick = onClick, modifier = modifier, enabled = enabled, colors = buttonColors()) {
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

/** 底色為黑色, 停用樣式以白色取代表面上的文字色. */
@Composable
private fun buttonColors() =
    ButtonDefaults.filledTonalButtonColors(
        disabledContainerColor = OnScrim.copy(alpha = DISABLED_CONTAINER_ALPHA),
        disabledContentColor = OnScrim.copy(alpha = DISABLED_CONTENT_ALPHA),
    )

@Composable
private fun Loading(modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) { CircularProgressIndicator(color = OnScrim) }
}

/** 讀取一張照片的結果. [image] 為 null 時無法讀取, 原因為 [error]. */
private class Decoded(
    val image: Bitmap?,
    val error: ErrorCode? = null,
)

private fun decode(
    load: PhotoLoader,
    photo: AlbumPhoto,
    maxSide: Int,
): Decoded =
    try {
        Decoded(load(photo, maxSide))
    } catch (e: JiudgeException) {
        Decoded(null, e.code)
    }

/** 單指滑動交給外層切換照片; 雙指縮放, 放大時單指拖曳. */
@Composable
private fun ZoomablePhoto(
    photo: AlbumPhoto,
    maxSide: Int,
    load: PhotoLoader,
    zoom: PhotoZoom,
    onZoom: ((PhotoZoom) -> PhotoZoom) -> Unit,
) {
    val isPreview = LocalInspectionMode.current

    val decoded by produceState(if (isPreview) decode(load, photo, maxSide) else null, photo, maxSide) {
        if (!isPreview) value = withContext(Dispatchers.IO) { decode(load, photo, maxSide) }
    }
    val image = decoded?.image
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val width = with(LocalDensity.current) { maxWidth.toPx() }
        val height = with(LocalDensity.current) { maxHeight.toPx() }
        val area = PhotoArea.fit(width, height, image?.width ?: 0, image?.height ?: 0)
        val currentArea by rememberUpdatedState(area)
        val currentZoom by rememberUpdatedState(zoom)
        val currentOnZoom by rememberUpdatedState(onZoom)
        val description = Messages.Accessibility.photoMark(1, timeText(photo.key.takenAt, " "))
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
                else -> Unreadable(decoded?.error ?: ErrorCode.SOURCE_UNREADABLE)
            }
        }
    }
}

@Composable
private fun Unreadable(error: ErrorCode) {
    Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        JiudgeIcon(JiudgeIcons.ERROR, contentDescription = null, size = IconSize.STANDARD, dark = true, tint = OnScrim)
        Text(
            Messages.Photos.unreadable(error.reason),
            style = Jiudge.textStyles.body,
            color = OnScrim,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
