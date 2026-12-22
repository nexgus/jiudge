package io.github.nexgus.jiudge.mockup.screens.files

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.data.SamplePhoto
import io.github.nexgus.jiudge.mockup.screens.photo.PhotoSketch
import io.github.nexgus.jiudge.mockup.screens.photo.SKETCH_ASPECT
import io.github.nexgus.jiudge.mockup.text.Format
import io.github.nexgus.jiudge.mockup.text.Labels
import io.github.nexgus.jiudge.mockup.text.Msg
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import kotlin.math.roundToInt

/** 影片長度的範圍, 每級的間隔與預設值, 以及每張照片另加的長度 (秒, PIS §5.13.1). */
private const val MIN_SECONDS = 30
private const val MAX_SECONDS = 60
private const val STEP_SECONDS = 5
private const val DEFAULT_SECONDS = 45
private const val PHOTO_SECONDS = 2

/** 未選取的照片的不透明度 (PIS §6.7). */
private const val UNSELECTED_ALPHA = 0.4f

/** 寬度達此值時, 說明與按鍵排成一列. */
private val ONE_ROW_WIDTH = 600.dp

/**
 * "製作影片" 對話框 (PES §10.4, UX 表 4-1). 有照片時為全螢幕對話框, 設定影片長度並選擇照片;
 * 沒有照片時為一般的對話框, 只設定影片長度. 每次開啟時, 長度恢復為預設值.
 *
 * @param initiallyUnselected 供情境指定開啟時未選取的照片; 產品開啟時一律全部選取.
 */
@Composable
internal fun MakeVideoView(
    photos: List<SamplePhoto>,
    initiallyUnselected: Set<String>,
    onStart: () -> Unit,
    onCancel: () -> Unit,
) {
    var unselected by rememberSaveable { mutableStateOf(ArrayList(initiallyUnselected)) }
    val selectedCount = photos.count { it.id !in unselected }
    var length by rememberSaveable { mutableIntStateOf(DEFAULT_SECONDS) }
    if (photos.isEmpty()) {
        AlertDialog(
            onDismissRequest = onCancel,
            title = { Text(Msg.Video.CHOOSE_TITLE) },
            text = { LengthSetting(length, { length = it }) },
            confirmButton = { Button(onClick = onStart) { Text(Msg.Video.START, style = Jiudge.type.button) } },
            dismissButton = { TextButton(onClick = onCancel) { Text(Msg.Video.CANCEL, style = Jiudge.type.button) } },
        )
        return
    }
    BackHandler { onCancel() }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        BoxWithConstraints(Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
            val oneRow = maxWidth >= ONE_ROW_WIDTH
            Column {
                if (oneRow) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(Msg.Video.CHOOSE_TITLE, style = Jiudge.type.appBarTitle)
                        Spacer(Modifier.width(24.dp))
                        LengthSetting(length, { length = it }, Modifier.weight(1f).padding(end = 8.dp), oneRow = true)
                    }
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Guide(Modifier.weight(1f))
                        SelectButtons(selectedCount, photos.size, onAll = { unselected = ArrayList() }, onNone = { unselected = ArrayList(photos.map { it.id }) })
                    }
                } else {
                    Text(Msg.Video.CHOOSE_TITLE, style = Jiudge.type.appBarTitle, modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 12.dp))
                    LengthSetting(length, { length = it }, Modifier.padding(horizontal = 16.dp))
                    Spacer(Modifier.height(12.dp))
                    Guide(Modifier.padding(horizontal = 16.dp))
                    Row(Modifier.padding(horizontal = 4.dp)) {
                        SelectButtons(selectedCount, photos.size, onAll = { unselected = ArrayList() }, onNone = { unselected = ArrayList(photos.map { it.id }) })
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 140.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(photos, key = { it.id }) { photo ->
                        PhotoTile(photo, selected = photo.id !in unselected) { on ->
                            unselected = ArrayList(if (on) unselected - photo.id else unselected + photo.id)
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                val seconds = length + PHOTO_SECONDS * selectedCount
                val summary = Msg.Video.chosen(selectedCount, photos.size, "%d:%02d".format(seconds / 60, seconds % 60))
                if (oneRow) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(summary, style = Jiudge.type.body, modifier = Modifier.weight(1f))
                        EndButtons(onStart, onCancel)
                    }
                } else {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(summary, style = Jiudge.type.body)
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) { EndButtons(onStart, onCancel) }
                    }
                }
            }
        }
    }
}

/** 影片長度的滑桿. 寬度足夠時, 名稱, 滑桿與目前的值排成一列; 否則名稱與值在上, 滑桿與兩端的標示在下. */
@Composable
private fun LengthSetting(
    seconds: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    oneRow: Boolean = false,
) {
    val slider: @Composable (Modifier) -> Unit = { m ->
        Slider(
            value = seconds.toFloat(),
            onValueChange = { onChange((it / STEP_SECONDS).roundToInt() * STEP_SECONDS) },
            valueRange = MIN_SECONDS.toFloat()..MAX_SECONDS.toFloat(),
            steps = (MAX_SECONDS - MIN_SECONDS) / STEP_SECONDS - 1,
            modifier =
                m.semantics {
                    contentDescription = Msg.Video.LENGTH
                    stateDescription = Msg.Video.seconds(seconds)
                },
        )
    }
    val end: @Composable (Int) -> Unit = {
        Text(Msg.Video.seconds(it), style = Jiudge.type.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (oneRow) {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            Text(Msg.Video.LENGTH, style = Jiudge.type.body)
            Spacer(Modifier.width(16.dp))
            end(MIN_SECONDS)
            slider(Modifier.weight(1f).padding(horizontal = 8.dp))
            end(MAX_SECONDS)
            Spacer(Modifier.width(16.dp))
            Text(Msg.Video.seconds(seconds), style = Jiudge.type.button, color = MaterialTheme.colorScheme.primary)
        }
    } else {
        Column(modifier) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(Msg.Video.LENGTH, style = Jiudge.type.body)
                Text(Msg.Video.seconds(seconds), style = Jiudge.type.button, color = MaterialTheme.colorScheme.primary)
            }
            slider(Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                end(MIN_SECONDS)
                end(MAX_SECONDS)
            }
        }
    }
}

@Composable
private fun Guide(modifier: Modifier) {
    Text(Msg.Video.CHOOSE_GUIDE, style = Jiudge.type.secondary, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}

@Composable
private fun SelectButtons(
    selectedCount: Int,
    total: Int,
    onAll: () -> Unit,
    onNone: () -> Unit,
) {
    TextButton(onClick = onAll, enabled = selectedCount < total) { Text(Msg.Video.SELECT_ALL, style = Jiudge.type.button) }
    TextButton(onClick = onNone, enabled = selectedCount > 0) { Text(Msg.Video.SELECT_NONE, style = Jiudge.type.button) }
}

@Composable
private fun EndButtons(
    onStart: () -> Unit,
    onCancel: () -> Unit,
) {
    TextButton(onClick = onCancel) { Text(Msg.Video.CANCEL, style = Jiudge.type.button) }
    Spacer(Modifier.width(8.dp))
    Button(onClick = onStart) { Text(Msg.Video.START, style = Jiudge.type.button) }
}

/** 一張照片的縮圖, 整張皆為點選範圍 (UX 表 2-2, 表 4-1). 縮圖下方為拍攝時刻. */
@Composable
private fun PhotoTile(
    photo: SamplePhoto,
    selected: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val shape = MaterialTheme.shapes.medium
    val time = Format.clock(photo.time).take(5)
    Column(
        Modifier
            .clip(shape)
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = onToggle)
            .semantics(mergeDescendants = true) {
                contentDescription = Labels.A11y.photoMarker(time)
                stateDescription = if (selected) Labels.A11y.SELECTED else Labels.A11y.UNSELECTED
            },
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(SKETCH_ASPECT)
                .clip(shape)
                .border(3.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, shape),
        ) {
            PhotoSketch(photo, Modifier.fillMaxSize().padding(3.dp).clip(shape).alpha(if (selected) 1f else UNSELECTED_ALPHA), thumbnail = true)
            Surface(
                Modifier.align(Alignment.TopEnd).padding(8.dp),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Checkbox(checked = selected, onCheckedChange = null, modifier = Modifier.padding(4.dp))
            }
        }
        Text(time, style = Jiudge.type.label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(4.dp))
    }
}
