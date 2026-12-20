package io.github.nexgus.jiudge.mockup.screens.map

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.data.FakeMap
import io.github.nexgus.jiudge.mockup.data.MapPoint
import io.github.nexgus.jiudge.mockup.data.Place
import io.github.nexgus.jiudge.mockup.data.PlaceCategory
import io.github.nexgus.jiudge.mockup.data.SampleData
import io.github.nexgus.jiudge.mockup.state.PlaceIndexState
import io.github.nexgus.jiudge.mockup.text.Labels
import io.github.nexgus.jiudge.mockup.text.Msg
import io.github.nexgus.jiudge.mockup.theme.JIcon
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import io.github.nexgus.jiudge.mockup.theme.Sym

/** 一次搜尋的結果 (PES §4.5). [message] 為清單位置顯示的說明; [tooMany] 時清單末尾提示輸入更精確的關鍵字. */
internal data class SearchOutcome(
    val coords: List<CoordResult>,
    val places: List<Place>,
    val tooMany: Boolean,
    val message: String?,
)

internal object PlaceSearch {
    private const val LIMIT = 50

    /**
     * 補充的範例地點: 沿台14甲線的 54 處 "越嶺古道遺址", 只供地點搜尋呈現符合的地點超過 50 個的情形
     * (SampleData 只有 31 筆). 以 "遺址" 或 "古道" 搜尋即可看到.
     */
    private val extraPlaces: List<Place> by lazy {
        // 只取核心區域內的原有路段, 延伸到涵蓋範圍邊緣的部分不放地點.
        val road = FakeMap.line("r1").points.filter { it.x in 0.0..FakeMap.WIDTH_M }
        val lens = (1 until road.size).map { road[it - 1].distanceTo(road[it]) }
        val total = lens.sum()
        (1..54).map { n ->
            var d = total * n / 55.0
            var i = 0
            while (i < lens.size - 1 && d > lens[i]) {
                d -= lens[i]
                i++
            }
            val a = road[i]
            val b = road[i + 1]
            val f = (d / lens[i]).coerceIn(0.0, 1.0)
            val p = MapPoint(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f + 40)
            Place("越嶺古道遺址 $n", PlaceCategory.RUIN, p, null, Coordinates.district(p) ?: "")
        }
    }

    private val allPlaces: List<Place> by lazy { SampleData.places + extraPlaces }

    fun run(
        query: String,
        index: PlaceIndexState,
    ): SearchOutcome {
        val q = query.trim()
        if (q.isEmpty()) return SearchOutcome(emptyList(), emptyList(), false, Msg.Search.EMPTY_HINT)
        val coords = Coordinates.parse(q)
        if (coords.isNotEmpty()) return SearchOutcome(coords, emptyList(), false, null)
        when (index) {
            PlaceIndexState.BUILDING -> return SearchOutcome(emptyList(), emptyList(), false, Msg.Search.NOT_READY_COORDINATES_ONLY)
            PlaceIndexState.FAILED -> return SearchOutcome(emptyList(), emptyList(), false, Msg.Search.FAILED_COORDINATES_ONLY)
            PlaceIndexState.READY -> Unit
        }
        val matched =
            allPlaces
                .filter { it.name.contains(q, ignoreCase = true) }
                .fold(ArrayList<Place>()) { acc, p ->
                    if (acc.none { it.name == p.name && it.category == p.category && it.at.distanceTo(p.at) <= 5.0 }) acc += p
                    acc
                }.sortedWith(
                    compareBy<Place> { if (it.name.startsWith(q, ignoreCase = true)) 0 else 1 }
                        .thenBy { if (it.ele == null) 1 else 0 }
                        .thenByDescending { it.ele ?: 0 }
                        .thenBy { it.name },
                )
        if (matched.isEmpty()) return SearchOutcome(emptyList(), emptyList(), false, Msg.Search.NO_RESULT)
        return SearchOutcome(emptyList(), matched.take(LIMIT), matched.size > LIMIT, null)
    }
}

/**
 * "搜尋地點" 對話框 (PES 表 4-7, UX 表 4-1): 搜尋列展開為全螢幕的搜尋檢視.
 * 頂端為關閉鍵與標題, 其下為輸入欄, 再下為即時更新的結果清單. 輸入欄開啟時取得焦點並顯示鍵盤.
 */
@Composable
internal fun SearchView(
    initialQuery: String,
    index: PlaceIndexState,
    onQueryChange: (String) -> Unit,
    onPick: (PlaceHit) -> Unit,
    onClose: () -> Unit,
) {
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        androidx.compose.runtime.mutableStateOf(TextFieldValue(initialQuery, TextRange(initialQuery.length)))
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BackHandler { onClose() }
    val outcome = remember(value.text, index) { PlaceSearch.run(value.text, index) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .imePadding(),
        ) {
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { JIcon(Sym.CLOSE, Labels.A11y.CLOSE) }
                Spacer(Modifier.width(4.dp))
                Text(Msg.Search.dialog.title.orEmpty(), style = Jiudge.type.appBarTitle, color = MaterialTheme.colorScheme.onSurface)
            }
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                TextField(
                    value = value,
                    onValueChange = {
                        value = it
                        onQueryChange(it.text)
                    },
                    placeholder = { Text(Msg.Search.dialog.field.orEmpty()) },
                    leadingIcon = { JIcon(Sym.SEARCH, null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    colors =
                        TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
            HorizontalDivider(Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
            LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp)) {
                items(outcome.coords) { c ->
                    ResultRow(
                        overline = c.basisText,
                        headline = c.text,
                        supporting = Coordinates.district(c.at),
                        mono = true,
                    ) { onPick(PlaceHit.of(c)) }
                }
                items(outcome.places) { p ->
                    val title = if (p.category == PlaceCategory.PEAK && p.ele != null) "${p.name}　${p.ele} m" else p.name
                    ResultRow(overline = null, headline = title, supporting = "${p.category.label}　${p.district}", mono = false) {
                        onPick(PlaceHit.of(p))
                    }
                }
                val tail = outcome.message ?: if (outcome.tooMany) Msg.Search.TOO_MANY else null
                if (tail != null) {
                    item {
                        Text(
                            tail,
                            style = Jiudge.type.body,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                        )
                    }
                }
                item { Spacer(Modifier.navigationBarsPadding()) }
            }
        }
    }
}

@Composable
private fun ResultRow(
    overline: String?,
    headline: String,
    supporting: String?,
    mono: Boolean,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        if (overline != null) Text(overline, style = Jiudge.type.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            headline,
            style = if (mono) Jiudge.type.body.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace) else Jiudge.type.body,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (!supporting.isNullOrEmpty()) {
            Text(supporting, style = Jiudge.type.secondary, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}
