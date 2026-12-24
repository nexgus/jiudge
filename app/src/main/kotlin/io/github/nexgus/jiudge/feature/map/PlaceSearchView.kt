package io.github.nexgus.jiudge.feature.map

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeIcon
import io.github.nexgus.jiudge.ui.JiudgeIcons
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.monospace

private const val COMPACT_HEIGHT_DP = 500

/** 全螢幕的搜尋檢視 (PES §4.5, UX 表 4-1). 開啟時輸入欄取得焦點, 游標在保留的關鍵字之後. */
@Composable
internal fun PlaceSearchView(
    initialQuery: String,
    content: SearchContent,
    onQuery: (String) -> Unit,
    onPick: (PickedPlace) -> Unit,
    onClose: () -> Unit,
) {
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initialQuery, TextRange(initialQuery.length)))
    }
    val focus = remember { FocusRequester() }
    // 橫式時鍵盤佔去大半的高度, 輸入欄取代標題, 使它不被鍵盤遮住.
    val isCompact = LocalConfiguration.current.screenHeightDp < COMPACT_HEIGHT_DP
    LaunchedEffect(isCompact) { focus.requestFocus() }
    Surface(Modifier.fillMaxSize().semantics { paneTitle = Messages.Search.TITLE }, color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .imePadding(),
        ) {
            val field: @Composable (Modifier) -> Unit = { modifier ->
                SearchField(
                    value,
                    onValueChange = {
                        value = it
                        onQuery(it.text)
                    },
                    modifier.focusRequester(focus),
                )
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) { JiudgeIcon(JiudgeIcons.CLOSE, contentDescription = Messages.Search.CLOSE) }
                if (isCompact) {
                    field(Modifier.weight(1f).padding(end = 12.dp))
                } else {
                    Text(
                        Messages.Search.TITLE,
                        Modifier.semantics { heading() },
                        style = Jiudge.textStyles.appBarTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            if (!isCompact) field(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
            HorizontalDivider(Modifier.padding(top = if (isCompact) 0.dp else 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                items(content.rows) { row -> ResultRow(row) { onPick(row.picked) } }
                content.note?.let { note ->
                    item {
                        Text(
                            note,
                            Modifier.padding(16.dp),
                            style = Jiudge.textStyles.body,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        textStyle = Jiudge.textStyles.body,
        placeholder = { Text(Messages.Search.FIELD_HINT, style = Jiudge.textStyles.body) },
        leadingIcon = { JiudgeIcon(JiudgeIcons.SEARCH, contentDescription = null) },
        trailingIcon =
            if (value.text.isEmpty()) {
                null
            } else {
                {
                    IconButton(
                        onClick = {
                            onValueChange(TextFieldValue())
                            // 鍵盤可能已由搜尋鍵收起.
                            keyboard?.show()
                        },
                    ) { JiudgeIcon(JiudgeIcons.CLOSE, contentDescription = Messages.Accessibility.CLEAR) }
                }
            },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        // 結果隨輸入更新, 搜尋鍵只收起鍵盤.
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        shape = CircleShape,
        colors =
            MaterialTheme.colorScheme.surfaceContainerHigh.let {
                TextFieldDefaults.colors(
                    focusedContainerColor = it,
                    unfocusedContainerColor = it,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                )
            },
    )
}

@Composable
private fun ResultRow(
    row: SearchRow,
    onClick: () -> Unit,
) {
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        when (row) {
            is SearchRow.Coordinate -> {
                Text(row.picked.reading.basis, style = Jiudge.textStyles.label, color = variant)
                Text(
                    row.picked.reading.text,
                    style = Jiudge.textStyles.body.monospace(),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                row.settlement?.let { Text(it, style = Jiudge.textStyles.secondary, color = variant) }
            }
            is SearchRow.Named -> {
                val place = row.picked.place
                Text(
                    place.title,
                    style = Jiudge.textStyles.body,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val detail = listOfNotNull(place.kindName, place.near).filter { it.isNotEmpty() }.joinToString("　")
                Text(detail, style = Jiudge.textStyles.secondary, color = variant)
            }
        }
    }
}
