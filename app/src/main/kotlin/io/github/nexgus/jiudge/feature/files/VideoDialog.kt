package io.github.nexgus.jiudge.feature.files

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.photos.AlbumPhoto
import io.github.nexgus.jiudge.feature.photo.timeText
import io.github.nexgus.jiudge.feature.transfer.VideoPhoto
import io.github.nexgus.jiudge.service.video.VideoTimeline
import io.github.nexgus.jiudge.ui.DialogFilledButton
import io.github.nexgus.jiudge.ui.DialogTextButton
import io.github.nexgus.jiudge.ui.IconSize
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeDialog
import io.github.nexgus.jiudge.ui.JiudgeIcon
import io.github.nexgus.jiudge.ui.JiudgeIcons
import io.github.nexgus.jiudge.ui.JiudgeTheme
import io.github.nexgus.jiudge.ui.LightDarkPreview
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

/** 高度低於此值而寬度足夠時, 設定與照片左右並列 (橫式手機). */
private val COMPACT_HEIGHT = 520.dp
private val WIDE_WIDTH = 600.dp

/** 低於此高度時設定隨照片捲動, 使照片有足夠的空間. */
private val PINNED_MIN_HEIGHT = 640.dp
private const val LARGE_FONT_SCALE = 1.5f
private val SIDE_WIDTH = 320.dp
private val MIN_THUMBNAIL = 140.dp
private val GRID_GAP = 8.dp
private val GRID_PADDING = 16.dp
private val SELECTED_BORDER = 3.dp
private const val UNSELECTED_ALPHA = 0.4f

/** M3 文字按鍵的左右內距. */
private val TEXT_BUTTON_INSET = 12.dp
private val EDIT_ICON_GAP = 8.dp

/** 解碼照片佔用記憶體, 因此限制同時進行的數目. */
private val THUMBNAIL_DISPATCHER = Dispatchers.IO.limitedParallelism(2)

/** "製作影片" 對話框的操作. */
internal class VideoActions(
    val onLength: (Int) -> Unit = {},
    val onToggle: (PhotoKey) -> Unit = {},
    val onSelectAll: () -> Unit = {},
    val onSelectNone: () -> Unit = {},
    val onDescribe: (PhotoKey) -> Unit = {},
    val onStart: () -> Unit = {},
    val onCancel: () -> Unit = {},
)

/**
 * "製作影片" 對話框 (PES §10.4, UX 表 4-1). 有照片時佔滿畫面.
 *
 * @param thumbnail 照片中央的正方形. 在背景執行緒呼叫, 無法讀取時拋出例外.
 */
@Composable
internal fun VideoDialog(
    dialog: FileDialog.Video,
    actions: VideoActions,
    thumbnail: (photo: AlbumPhoto, px: Int) -> Bitmap,
) {
    // 搜尋欄的鍵盤可能尚未收起.
    val focus = LocalFocusManager.current
    LaunchedEffect(Unit) { focus.clearFocus() }
    if (dialog.photos.isEmpty()) {
        JiudgeDialog(
            onDismissRequest = actions.onCancel,
            title = Messages.MakeVideo.TITLE,
            confirmButton = { DialogFilledButton(Messages.MakeVideo.START, actions.onStart) },
            dismissButtons = { DialogTextButton(Messages.MakeVideo.CANCEL, actions.onCancel) },
        ) {
            SearchResult(dialog.found)
            LengthSetting(dialog.lengthSec, actions.onLength)
        }
    } else {
        BackHandler(onBack = actions.onCancel)
        PhotoPicker(dialog, actions, thumbnail)
    }
}

/** 全螢幕對話框. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhotoPicker(
    dialog: FileDialog.Video,
    actions: VideoActions,
    thumbnail: (photo: AlbumPhoto, px: Int) -> Bitmap,
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val isShort = maxHeight < COMPACT_HEIGHT
            val isSideBySide = isShort && maxWidth >= WIDE_WIDTH
            val isPinned = maxHeight >= PINNED_MIN_HEIGHT && LocalDensity.current.fontScale < LARGE_FONT_SCALE
            val buttons = @Composable {
                DialogTextButton(Messages.MakeVideo.CANCEL, actions.onCancel)
                DialogFilledButton(Messages.MakeVideo.START, actions.onStart)
            }
            Column(Modifier.fillMaxSize()) {
                TopAppBar(
                    title = { Text(Messages.MakeVideo.TITLE, style = Jiudge.textStyles.appBarTitle) },
                    actions = {
                        if (isSideBySide) {
                            Row(
                                Modifier.padding(end = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) { buttons() }
                        }
                    },
                    expandedHeight = if (isShort) 56.dp else TopAppBarDefaults.TopAppBarExpandedHeight,
                    windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
                )
                val body =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                if (isSideBySide) {
                    val bottom = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    Row(body.then(bottom)) {
                        val scroll = rememberScrollState()
                        Column(Modifier.width(SIDE_WIDTH).fillMaxHeight()) {
                            Column(
                                Modifier
                                    .weight(1f)
                                    .verticalScroll(scroll)
                                    .padding(start = 16.dp, end = 8.dp, bottom = 16.dp),
                            ) { Settings(dialog, actions) }
                            // 表示內容未完全顯示, 與其他對話框相同.
                            if (scroll.canScrollForward || scroll.canScrollBackward) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                        PhotoGrid(dialog, actions, thumbnail, Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    Column(body) {
                        if (isPinned) {
                            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) { Settings(dialog, actions) }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        PhotoGrid(
                            dialog,
                            actions,
                            thumbnail,
                            Modifier.weight(1f).fillMaxWidth(),
                            header = if (isPinned) null else ({ Settings(dialog, actions) }),
                        )
                    }
                    BottomButtons(buttons)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BottomButtons(buttons: @Composable () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        FlowRow(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) { buttons() }
    }
}

/** 搜尋照片的結果, 見 [FileDialog.Video.found]. 沒有搜尋時不佔空間. */
@Composable
private fun SearchResult(found: Int?) {
    if (found == null) return
    Text(
        Messages.MakeVideo.found(found),
        Modifier.padding(bottom = 16.dp),
        style = Jiudge.textStyles.secondary,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** 搜尋照片的結果, 影片長度, 照片的張數與全長, 以及一次選取的按鍵. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Settings(
    dialog: FileDialog.Video,
    actions: VideoActions,
) {
    Column {
        SearchResult(dialog.found)
        LengthSetting(dialog.lengthSec, actions.onLength)
        Text(Messages.MakeVideo.PICK_PHOTOS, Modifier.padding(top = 16.dp), style = Jiudge.textStyles.body)
        Text(
            Messages.MakeVideo.selected(dialog.selected.size, dialog.photos.size, lengthText(dialog.totalSec)),
            Modifier.padding(top = 4.dp),
            style = Jiudge.textStyles.secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // 按鍵的文字與上方的說明對齊左緣.
        FlowRow(Modifier.offset(x = -TEXT_BUTTON_INSET), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectButton(Messages.MakeVideo.SELECT_ALL, actions.onSelectAll, enabled = dialog.selected.size < dialog.photos.size)
            SelectButton(Messages.MakeVideo.SELECT_NONE, actions.onSelectNone, enabled = dialog.selected.isNotEmpty())
        }
    }
}

/** 右側的內距較大, 使兩字的按鍵也達到 M3 的最小寬度, 文字不因置中而右移. */
@Composable
private fun SelectButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean,
) {
    val padding = PaddingValues(start = TEXT_BUTTON_INSET, end = 18.dp, top = 8.dp, bottom = 8.dp)
    TextButton(onClick = onClick, enabled = enabled, contentPadding = padding) { Text(label, style = Jiudge.textStyles.button) }
}

/** 影片全長的寫法, "分:秒". */
internal fun lengthText(seconds: Int): String = String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LengthSetting(
    seconds: Int,
    onChange: (Int) -> Unit,
) {
    val min = VideoTimeline.MIN_LENGTH_S
    val max = VideoTimeline.MAX_LENGTH_S
    Column {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(Messages.MakeVideo.LENGTH, Modifier.padding(end = 16.dp), style = Jiudge.textStyles.body)
            Text(Messages.MakeVideo.seconds(seconds), style = Jiudge.textStyles.cardTitle)
        }
        Slider(
            value = seconds.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            modifier =
                Modifier.semantics {
                    contentDescription = Messages.MakeVideo.LENGTH
                    stateDescription = Messages.MakeVideo.seconds(seconds)
                },
            valueRange = min.toFloat()..max.toFloat(),
            // 兩端之間的級數.
            steps = (max - min) / VIDEO_LENGTH_STEP_S - 1,
        )
        Row(Modifier.fillMaxWidth()) {
            val variant = MaterialTheme.colorScheme.onSurfaceVariant
            Text(Messages.MakeVideo.seconds(min), style = Jiudge.textStyles.secondary, color = variant)
            Spacer(Modifier.weight(1f))
            Text(Messages.MakeVideo.seconds(max), style = Jiudge.textStyles.secondary, color = variant)
        }
    }
}

/** 照片的方格. 只有看得到的照片解碼. [header] 隨照片捲動. */
@Composable
private fun PhotoGrid(
    dialog: FileDialog.Video,
    actions: VideoActions,
    thumbnail: (photo: AlbumPhoto, px: Int) -> Bitmap,
    modifier: Modifier,
    header: (@Composable () -> Unit)? = null,
) {
    BoxWithConstraints(modifier.widthIn(min = MIN_THUMBNAIL)) {
        val columns = ((maxWidth - GRID_PADDING * 2 + GRID_GAP) / (MIN_THUMBNAIL + GRID_GAP)).toInt().coerceAtLeast(1)
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(start = GRID_PADDING, end = GRID_PADDING, top = if (header == null) 8.dp else 0.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(GRID_GAP),
        ) {
            if (header != null) item { header() }
            items(dialog.photos.chunked(columns), key = { it.first().album.id }) { PhotoRow(it, columns, dialog, actions, thumbnail) }
        }
    }
}

/** 方格的一列. 各格的上緣對齊, "編輯描述" 皆貼齊該列的底部. */
@Composable
private fun PhotoRow(
    photos: List<VideoPhoto>,
    columns: Int,
    dialog: FileDialog.Video,
    actions: VideoActions,
    thumbnail: (photo: AlbumPhoto, px: Int) -> Bitmap,
) {
    Layout(
        content = {
            for (photo in photos) {
                val key = photo.album.key
                Column {
                    Thumbnail(photo.album, key in dialog.selected, { actions.onToggle(key) }, thumbnail)
                    photo.description?.let {
                        Text(
                            it,
                            Modifier.padding(top = 4.dp),
                            style = Jiudge.textStyles.secondary,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                DescribeButton(key.takenAt, dialog.canDescribe) { actions.onDescribe(key) }
            }
        },
    ) { measurables, constraints ->
        val gap = GRID_GAP.roundToPx()
        val cell = Constraints.fixedWidth((constraints.maxWidth - gap * (columns - 1)) / columns)
        // 每張照片依序為縮圖與描述, 以及按鍵.
        val (upper, buttons) = measurables.map { it.measure(cell) }.withIndex().partition { it.index % 2 == 0 }
        val height = upper.maxOf { it.value.height } + buttons.maxOf { it.value.height }
        layout(constraints.maxWidth, height) {
            for ((i, item) in upper) item.placeRelative(i / 2 * (cell.maxWidth + gap), 0)
            for ((i, item) in buttons) item.placeRelative(i / 2 * (cell.maxWidth + gap), height - item.height)
        }
    }
}

/** 照片的 "編輯描述". 寬度不足時依序省略圖示, 把文字分為兩行 (PIS §6.12). */
@Composable
private fun DescribeButton(
    takenAt: Long,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val label = Messages.Photos.EDIT_DESCRIPTION
    val style = Jiudge.textStyles.button
    val measurer = rememberTextMeasurer()
    val spoken = Messages.Accessibility.editDescription(timeText(takenAt, " "))
    BoxWithConstraints {
        val width = maxWidth
        val textWidth =
            with(LocalDensity.current) {
                measurer
                    .measure(label, style, maxLines = 1)
                    .size.width
                    .toDp()
            }
        TextButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = MaterialTheme.shapes.small,
            // 圖示與縮圖對齊左緣.
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (textWidth + IconSize.STANDARD.dp + EDIT_ICON_GAP <= width) {
                    JiudgeIcon(JiudgeIcons.EDIT_NOTE, contentDescription = null)
                    Spacer(Modifier.width(EDIT_ICON_GAP))
                }
                Text(if (textWidth <= width) label else label.chunked(2).joinToString("\n"), style = style)
            }
        }
    }
}

@Composable
private fun Thumbnail(
    photo: AlbumPhoto,
    isSelected: Boolean,
    onToggle: () -> Unit,
    thumbnail: (photo: AlbumPhoto, px: Int) -> Bitmap,
) {
    val shape = MaterialTheme.shapes.medium
    val primary = MaterialTheme.colorScheme.primary
    val description = Messages.Accessibility.photoMark(1, timeText(photo.key.takenAt, " "))
    BoxWithConstraints(
        Modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .then(if (isSelected) Modifier.border(SELECTED_BORDER, primary, shape) else Modifier)
            .selectable(selected = isSelected, onClick = onToggle)
            .semantics { contentDescription = description },
    ) {
        val px = constraints.maxWidth
        val bitmap by produceState<Bitmap?>(null, photo, px) {
            value = withContext(THUMBNAIL_DISPATCHER) { runCatching { thumbnail(photo, px) }.getOrNull() }
        }
        bitmap?.let {
            // 外框畫在照片之外, 使它不被照片蓋住.
            Image(
                it.asImageBitmap(),
                contentDescription = null,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(if (isSelected) SELECTED_BORDER else 0.dp)
                        .clip(shape)
                        .alpha(if (isSelected) 1f else UNSELECTED_ALPHA),
                contentScale = ContentScale.Crop,
            )
        }
        // 襯底使核取方塊在任何照片上皆看得清楚.
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .size(24.dp)
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center,
        ) { Checkbox(checked = isSelected, onCheckedChange = null) }
    }
}

private val PREVIEW_PHOTOS =
    List(5) {
        VideoPhoto(
            AlbumPhoto(PhotoKey("$it.jpg", 1_797_000_000_000L + it * 600_000L), id = it.toLong(), modifiedAt = 0),
            "雲霧剛好散開，看得到淡水河口和整片關渡平原。".takeIf { _ ->
                it %
                    2 ==
                    0
            },
        )
    }

@Composable
private fun VideoPreview(dialog: FileDialog.Video) {
    JiudgeTheme { VideoDialog(dialog, VideoActions()) { _, _ -> error("沒有照片檔") } }
}

@LightDarkPreview
@Preview(name = "橫式", widthDp = 740, heightDp = 360)
@Preview(name = "字級最大", widthDp = 360, heightDp = 720, fontScale = 2f)
@Composable
private fun PhotoPickerPreview() =
    VideoPreview(FileDialog.Video("a", PREVIEW_PHOTOS, selected = setOf(PREVIEW_PHOTOS[0].album.key, PREVIEW_PHOTOS[2].album.key)))

@LightDarkPreview
@Preview(name = "字級最大", widthDp = 360, heightDp = 720, fontScale = 2f)
@Composable
private fun LengthOnlyPreview() = VideoPreview(FileDialog.Video("a", emptyList()))
