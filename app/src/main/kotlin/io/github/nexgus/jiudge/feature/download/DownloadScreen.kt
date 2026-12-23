package io.github.nexgus.jiudge.feature.download

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import io.github.nexgus.jiudge.service.download.DownloadSpace
import io.github.nexgus.jiudge.service.download.JobState
import io.github.nexgus.jiudge.service.download.Phase
import io.github.nexgus.jiudge.service.download.mapDataItemName
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeIcon
import io.github.nexgus.jiudge.ui.JiudgeIcons
import io.github.nexgus.jiudge.ui.JiudgeTheme
import io.github.nexgus.jiudge.ui.LightDarkPreview
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.tabular

private val EDGE_PADDING = PaddingValues(horizontal = 24.dp, vertical = 16.dp)
private val BUTTON_HEIGHT = 56.dp

/** 下載畫面 (PES §11.3). */
@Composable
fun DownloadScreen(state: DownloadScreenState) {
    val ui by state.ui.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(state) { state.run() }
    LaunchedEffect(state, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { state.onShown() }
    }
    DownloadContent(ui, onStart = state::start, onCancel = state::cancel, onRetry = state::retry)
}

/** 直式為單欄, 按鍵固定於下方; 橫式左欄為說明, 右欄為項目與按鍵. 內容皆可捲動, 字級放大時不被截斷. */
@Composable
private fun DownloadContent(
    ui: DownloadUiState,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
) {
    val action = @Composable { ActionArea(ui.phase, onStart, onCancel, onRetry) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        BoxWithConstraints(Modifier.safeDrawingPadding().fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            if (maxWidth > maxHeight && maxWidth >= 560.dp) {
                Row(
                    Modifier.widthIn(max = 920.dp).fillMaxSize().padding(EDGE_PADDING),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                ) {
                    ScrollingColumn(Modifier.weight(1f).fillMaxHeight(), Arrangement.Center) { Introduction(ui.totalBytes) }
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        ScrollingColumn(Modifier.weight(1f), Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) { Details(ui) }
                        action()
                    }
                }
            } else {
                Column(
                    Modifier.widthIn(max = 480.dp).fillMaxSize().padding(EDGE_PADDING),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ScrollingColumn(Modifier.weight(1f), Arrangement.spacedBy(16.dp)) {
                        Introduction(ui.totalBytes, Modifier.padding(bottom = 8.dp))
                        Details(ui)
                    }
                    action()
                }
            }
        }
    }
}

@Composable
private fun ScrollingColumn(
    modifier: Modifier,
    arrangement: Arrangement.Vertical,
    content: @Composable () -> Unit,
) {
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = arrangement) { content() }
}

/** 標題與說明. 說明含下載總量, 因此尚未查得時只有標題. */
@Composable
private fun Introduction(
    totalBytes: Long?,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            Messages.Download.TITLE,
            style = Jiudge.textStyles.appBarTitle,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        if (totalBytes != null) {
            Text(
                Messages.Download.description(DownloadSpace.format(totalBytes)),
                style = Jiudge.textStyles.body,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Details(ui: DownloadUiState) {
    // 按鍵停用的原因排在清單之前, 使高度不足時仍看得到.
    when (val phase = ui.phase) {
        is DownloadPhase.Running ->
            Text(
                progressText(phase.job),
                style = Jiudge.textStyles.body,
                color = MaterialTheme.colorScheme.onSurface,
            )
        is DownloadPhase.Failed -> ErrorMessage(Messages.Download.failed(phase.reason))
        is DownloadPhase.Ready ->
            if (!phase.hasSpace) {
                ErrorMessage(
                    Messages.Download.noSpace(
                        DownloadSpace.format(phase.requiredBytes),
                        DownloadSpace.formatAvailable(phase.availableBytes),
                    ),
                )
            }
        DownloadPhase.Preparing -> Unit
    }
    ItemList(ui.items)
}

private fun progressText(job: JobState.Running): String {
    val item = mapDataItemName(job.item)
    val percent = percentText(job.percent)
    return when (job.phase) {
        Phase.DOWNLOADING -> Messages.Download.downloading(item, percent, job.index, job.total)
        Phase.INSTALLING -> Messages.Download.installing(item, percent, job.index, job.total)
    }
}

private fun percentText(percent: Int): String = "$percent%"

@Composable
private fun ErrorMessage(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        JiudgeIcon(JiudgeIcons.ERROR, contentDescription = null, filled = true, tint = MaterialTheme.colorScheme.error)
        Text(text, style = Jiudge.textStyles.body, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun ItemList(items: List<Pair<String, DownloadItemState>>) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            for ((id, state) in items) ItemRow(mapDataItemName(id), state)
        }
    }
}

@Composable
private fun ItemRow(
    name: String,
    state: DownloadItemState,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, Modifier.weight(1f), style = Jiudge.textStyles.body, color = MaterialTheme.colorScheme.onSurface)
        when (state) {
            is DownloadItemState.Pending ->
                Text(
                    state.bytes?.let(DownloadSpace::format).orEmpty(),
                    style = Jiudge.textStyles.body,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

            is DownloadItemState.Current ->
                Text(percentText(state.percent), style = Jiudge.textStyles.body.tabular(), color = MaterialTheme.colorScheme.onSurface)

            DownloadItemState.Installed ->
                JiudgeIcon(JiudgeIcons.CHECK_CIRCLE, contentDescription = null, filled = true, tint = MaterialTheme.colorScheme.primary)

            DownloadItemState.Failed ->
                JiudgeIcon(JiudgeIcons.ERROR, contentDescription = null, filled = true, tint = MaterialTheme.colorScheme.error)
        }
    }
    if (state is DownloadItemState.Current) {
        LinearProgressIndicator({ state.percent / 100f }, Modifier.fillMaxWidth().padding(bottom = 12.dp))
    }
}

@Composable
private fun ActionArea(
    phase: DownloadPhase,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
) {
    val modifier = Modifier.fillMaxWidth().heightIn(min = BUTTON_HEIGHT)
    when (phase) {
        DownloadPhase.Preparing -> Box(modifier, contentAlignment = Alignment.Center) { CircularProgressIndicator() }

        is DownloadPhase.Ready ->
            Button(onStart, modifier, enabled = phase.hasSpace) {
                Text(Messages.Download.start(DownloadSpace.format(phase.totalBytes)), style = Jiudge.textStyles.button)
            }

        is DownloadPhase.Running ->
            OutlinedButton(onCancel, modifier) { Text(Messages.Download.CANCEL, style = Jiudge.textStyles.button) }

        is DownloadPhase.Failed ->
            Button(onRetry, modifier) { Text(Messages.Download.RETRY, style = Jiudge.textStyles.button) }
    }
}

private fun previewItems(vararg states: DownloadItemState) = MapDataManifest.ITEMS.zip(states)

private val PENDING =
    previewItems(
        DownloadItemState.Pending(363_941_143),
        DownloadItemState.Pending(16_963_300),
        DownloadItemState.Pending(45_741_162),
        DownloadItemState.Pending(34_670_000),
    )

@LightDarkPreview
@Composable
private fun NoSpacePreview() {
    JiudgeTheme {
        DownloadContent(DownloadUiState(DownloadPhase.Ready(461_000_000, 1_120_000_000, 820_000_000), 461_000_000, PENDING), {}, {}, {})
    }
}

@Preview(name = "橫式", widthDp = 800, heightDp = 360)
@Preview(name = "字級放大", fontScale = 2f)
@Composable
private fun RunningPreview() {
    JiudgeTheme {
        val items =
            previewItems(
                DownloadItemState.Installed,
                DownloadItemState.Current(42),
                DownloadItemState.Pending(45_741_162),
                DownloadItemState.Pending(34_670_000),
            )
        val job = JobState.Running(MapDataManifest.THEME, Phase.DOWNLOADING, 42, 2, 4)
        DownloadContent(DownloadUiState(DownloadPhase.Running(job), 461_000_000, items), {}, {}, {})
    }
}

@LightDarkPreview
@Composable
private fun FailedPreview() {
    JiudgeTheme {
        val items =
            previewItems(
                DownloadItemState.Installed,
                DownloadItemState.Failed,
                DownloadItemState.Pending(45_741_162),
                DownloadItemState.Pending(34_670_000),
            )
        DownloadContent(DownloadUiState(DownloadPhase.Failed(Messages.Download.REASON_INTERRUPTED), null, items), {}, {}, {})
    }
}
