package io.github.nexgus.jiudge.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicLong

/** 附於限時訊息的按鍵. */
class SnackbarAction(
    val label: String,
    val onClick: () -> Unit,
)

class SnackbarMessage internal constructor(
    val id: Long,
    val text: String,
    val action: SnackbarAction?,
) {
    /** 顯示的時間 (PIS §6.9). */
    val durationMillis: Long
        get() = if (action == null) DURATION_MILLIS else DURATION_WITH_ACTION_MILLIS

    companion object {
        const val DURATION_MILLIS = 4_000L
        const val DURATION_WITH_ACTION_MILLIS = 8_000L
    }
}

/**
 * 待顯示的限時訊息, 依呼叫順序逐一顯示, 同 M3 `SnackbarHostState` 的排隊行為. 可由任何執行緒呼叫.
 * 沒有按鍵而文字與佇列中最後一則相同者不再加入, 使連續的相同操作只告知一次.
 * 由 [JiudgeSnackbarHost] 顯示; 沒有畫面顯示它時訊息留在佇列中.
 */
class SnackbarQueue {
    private val nextId = AtomicLong()
    private val pending = MutableStateFlow(emptyList<SnackbarMessage>())

    /** 第一則為目前應顯示者. */
    val messages: StateFlow<List<SnackbarMessage>> = pending.asStateFlow()

    fun show(
        text: String,
        action: SnackbarAction? = null,
    ) {
        val message = SnackbarMessage(nextId.getAndIncrement(), text, action)
        pending.update { list ->
            val last = list.lastOrNull()
            if (action == null && last?.action == null && last?.text == text) list else list + message
        }
    }

    /** 顯示時間屆滿或使用者滑掉. */
    fun dismiss(id: Long) {
        pending.update { list -> list.filterNot { it.id == id } }
    }

    /** 使用者按下按鍵. 同一則只執行一次. */
    fun performAction(id: Long) {
        val before = pending.getAndUpdate { list -> list.filterNot { it.id == id } }
        before
            .firstOrNull { it.id == id }
            ?.action
            ?.onClick
            ?.invoke()
    }
}

/** 畫面下方的限時訊息. 位置由呼叫端以 [modifier] 決定. */
@Composable
fun JiudgeSnackbarHost(
    queue: SnackbarQueue,
    modifier: Modifier = Modifier,
) {
    val hostState = remember { SnackbarHostState() }
    val messages by queue.messages.collectAsState()
    val current = messages.firstOrNull()
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(current?.id, lifecycleOwner) {
        val message = current ?: return@LaunchedEffect
        // 只在畫面上時計時, 離開後回來重新顯示, 訊息不會在使用者看不到時消失.
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (queue.messages.value.none { it.id == message.id }) return@repeatOnLifecycle
            val result =
                withTimeoutOrNull(message.durationMillis) {
                    hostState.showSnackbar(
                        message = message.text,
                        actionLabel = message.action?.label,
                        duration = SnackbarDuration.Indefinite,
                    )
                }
            if (result == SnackbarResult.ActionPerformed) {
                queue.performAction(message.id)
            } else {
                queue.dismiss(message.id)
            }
        }
    }
    SnackbarHost(hostState, modifier) { data ->
        TimedSnackbar(data.visuals.message, data.visuals.actionLabel, data::performAction)
    }
}

@Composable
private fun TimedSnackbar(
    text: String,
    actionLabel: String?,
    onAction: () -> Unit,
) {
    Snackbar(
        modifier = Modifier.padding(12.dp),
        action =
            actionLabel?.let {
                {
                    TextButton(
                        onClick = onAction,
                        colors = ButtonDefaults.textButtonColors(contentColor = SnackbarDefaults.actionColor),
                    ) { Text(it, style = Jiudge.textStyles.button) }
                }
            },
    ) {
        // UX 表 3-5 的訊息字級為內文大, M3 的預設為內文中.
        Text(text, style = Jiudge.textStyles.body)
    }
}

@LightDarkPreview
@Composable
private fun SnackbarPreview() {
    JiudgeTheme {
        Column {
            TimedSnackbar(Messages.Common.NAME_TAKEN, null) {}
            TimedSnackbar("已移除「大屯山」。", "復原") {}
        }
    }
}
