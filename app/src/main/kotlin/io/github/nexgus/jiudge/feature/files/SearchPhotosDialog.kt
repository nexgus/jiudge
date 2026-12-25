package io.github.nexgus.jiudge.feature.files

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.ui.DialogTextButton
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeDialog
import io.github.nexgus.jiudge.ui.JiudgeTheme
import io.github.nexgus.jiudge.ui.LightDarkPreview
import io.github.nexgus.jiudge.ui.Messages

/** "搜尋照片" 對話框 (PES §10.4). 搜尋中不能關閉, 兩個按鍵停用. */
@Composable
internal fun SearchPhotosDialog(
    isSearching: Boolean,
    onSearch: () -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
) {
    JiudgeDialog(
        onDismissRequest = onDismiss,
        title = Messages.MakeVideo.SEARCH_TITLE,
        confirmButton = { SearchButton(isSearching, onSearch) },
        dismissButtons = { DialogTextButton(Messages.MakeVideo.SKIP_SEARCH, onSkip, enabled = !isSearching) },
        canDismiss = !isSearching,
    ) {
        // 佔滿寬度, 使對話框的寬度不因文字更換而改變.
        Text(
            if (isSearching) Messages.MakeVideo.SEARCHING else Messages.MakeVideo.SEARCH_BODY,
            Modifier.fillMaxWidth(),
            style = Jiudge.textStyles.body,
        )
    }
}

/** 搜尋中以進度指示取代文字. 文字仍佔有原來的位置並供朗讀, 使按鍵的寬度不變. */
@Composable
private fun SearchButton(
    isSearching: Boolean,
    onClick: () -> Unit,
) {
    Button(onClick = onClick, enabled = !isSearching) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                Messages.MakeVideo.SEARCH,
                Modifier.drawWithContent { if (!isSearching) drawContent() },
                style = Jiudge.textStyles.button,
            )
            if (isSearching) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.5.dp)
        }
    }
}

@LightDarkPreview
@Preview(name = "字級最大", widthDp = 360, heightDp = 720, fontScale = 2f)
@Composable
private fun AskingPreview() = JiudgeTheme { SearchPhotosDialog(isSearching = false, {}, {}, {}) }

@LightDarkPreview
@Composable
private fun SearchingPreview() = JiudgeTheme { SearchPhotosDialog(isSearching = true, {}, {}, {}) }
