package io.github.nexgus.jiudge.feature.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import io.github.nexgus.jiudge.feature.planning.PlanKey
import io.github.nexgus.jiudge.feature.transfer.MapMode
import io.github.nexgus.jiudge.ui.IconSize
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeIcon
import io.github.nexgus.jiudge.ui.JiudgeIcons
import io.github.nexgus.jiudge.ui.Messages

/** 按鍵列的一個項目. [spoken] 為與畫面上的文字不同的朗讀文字. */
private class BarItem(
    val icon: JiudgeIcons,
    val label: String,
    val isEnabled: Boolean = true,
    val isBusy: Boolean = false,
    val isRecord: Boolean = false,
    val spoken: String? = null,
    val onClick: () -> Unit,
)

private val MIN_KEY_WIDTH = 48.dp

/** 相鄰兩個按鍵的文字之間至少留下的空隙. */
private val LABEL_GAP = 8.dp

private val MAP_LABELS = with(Messages.Bar) { listOf(listOf(RECORD, PLAN, MEASURE, FILES, ROUTES)) }
private val SYMBOL_LABELS = with(Messages.Bar) { listOf(listOf(QUERY, CANCEL)) }
private val MOVING_KEYS = listOf(PlanKey.CONFIRM_MOVE, PlanKey.CANCEL_MOVE)
private val CROSSHAIR_KEYS = listOf(listOf(PlanKey.ADD), listOf(PlanKey.MOVE_POINT, PlanKey.REMOVE_POINT), listOf(PlanKey.INSERT_POINT))
private val EDITING_LABELS = planLabels(PlanKey.REMOVE_LAST, PlanKey.STATS, PlanKey.SAVE, PlanKey.CANCEL)
private val MEASURE_LABELS = planLabels(PlanKey.REMOVE_LAST, PlanKey.END_MEASURE)

private fun planLabels(vararg others: PlanKey) =
    (CROSSHAIR_KEYS.map { it + others } + listOf(MOVING_KEYS)).map { keys -> keys.map(PlanKey::label) }

/** 按鍵列在 [mode] 中可能出現的各組文字. 列高依全部的組合決定, 使切換時高度不變. */
private fun barLabels(mode: MapMode): List<List<String>> =
    when (mode) {
        MapMode.MAP -> MAP_LABELS
        MapMode.EDITING -> EDITING_LABELS
        MapMode.MEASURE -> MEASURE_LABELS
        MapMode.SYMBOL -> SYMBOL_LABELS
    }

/** 把 [label] 分為兩行, 使較寬的一行最窄. 只有一個字時不分行. */
internal fun inTwoLines(
    label: String,
    widthOf: (String) -> Float,
): List<String> =
    if (label.length < 2) {
        listOf(label)
    } else {
        (1 until label.length).map { listOf(label.take(it), label.drop(it)) }.minBy { it.maxOf(widthOf) }
    }

/** 各組按鍵平均分配 [width] 時所需的列數. [needed] 為各組中每個按鍵所需的寬度. */
internal fun barRows(
    width: Float,
    needed: List<List<Float>>,
): Int = if (needed.all { keys -> width / keys.size >= keys.max() }) 1 else 2

/** 把 [items] 分為 [rows] 列. 不能均分時第二列較多, 使編輯中固定的按鍵不隨準心換列. 只有兩個時不分列. */
internal fun <T> inRows(
    items: List<T>,
    rows: Int,
): List<List<T>> = if (rows == 1 || items.size <= 2) listOf(items) else listOf(items.take(items.size / 2), items.drop(items.size / 2))

/**
 * 按鍵列的排列. 由 [labels] 的全部組合決定, 使同一個狀態中切換按鍵時高度不變.
 *
 * @param width 可用的寬度, 像素.
 * @param widthOf 一行文字的寬度, 像素.
 */
private class BarLayout(
    labels: List<List<String>>,
    private val width: Float,
    private val gap: Float,
    minKeyWidth: Float,
    private val widthOf: (String) -> Float,
) {
    val rows: Int = barRows(width, labels.map { set -> set.map { maxOf(minKeyWidth, inTwoLines(it, widthOf).maxOf(widthOf) + gap) } })

    /** 每個按鍵的文字保留的行數. */
    val lines: Int = if (labels.all { set -> inRows(set, rows).all { row -> row.all { fits(it, row.size) } } }) 1 else 2

    /** 一列有 [columns] 個按鍵時 [label] 的文字, 放不下時分為兩行. */
    fun textOf(
        label: String,
        columns: Int,
    ): String = if (fits(label, columns)) label else inTwoLines(label, widthOf).joinToString("\n")

    private fun fits(
        label: String,
        columns: Int,
    ) = widthOf(label) + gap <= width / columns
}

/**
 * 下方的按鍵列 (PES 表 11-3). 一列放不下時分為兩列, 使字級放大時文字仍完整.
 *
 * @param isCompact 橫式較矮的排列.
 */
@Composable
internal fun MapBar(
    model: MapScreenModel,
    actions: MapActions,
    isCompact: Boolean,
    modifier: Modifier = Modifier,
) {
    val style = Jiudge.textStyles.label
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer) {
        BoxWithConstraints(
            Modifier
                .windowInsetsPadding(mapInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(horizontal = 8.dp),
        ) {
            val layout =
                remember(model.mode, maxWidth, style, density, measurer) {
                    with(density) {
                        BarLayout(barLabels(model.mode), maxWidth.toPx(), LABEL_GAP.toPx(), MIN_KEY_WIDTH.toPx()) {
                            val size = measurer.measure(it, style, softWrap = false).size
                            size.width.toFloat()
                        }
                    }
                }
            val keyHeight =
                remember(layout, isCompact) {
                    val sample = List(layout.lines) { "字" }.joinToString("\n")
                    val textHeight =
                        with(density) {
                            measurer
                                .measure(sample, style)
                                .size.height
                                .toDp()
                        }
                    val padding = if (isCompact) 2.dp else 8.dp
                    max(if (isCompact) 48.dp else 64.dp, IconSize.STANDARD.dp + keySpacing(isCompact) + textHeight + padding * 2)
                }
            Column(
                Modifier.height(max(if (isCompact) 56.dp else 80.dp, keyHeight * layout.rows)),
                verticalArrangement = Arrangement.Center,
            ) {
                for (row in inRows(barItems(model, actions), layout.rows)) {
                    Row {
                        for (item in row) {
                            BarKey(
                                item,
                                layout.textOf(item.label, row.size),
                                layout.lines,
                                isCompact,
                                Modifier.weight(1f).height(keyHeight),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun keySpacing(isCompact: Boolean) = if (isCompact) 0.dp else 4.dp

private fun barItems(
    model: MapScreenModel,
    actions: MapActions,
): List<BarItem> {
    val plan = model.plan
    return when (model.mode) {
        MapMode.MAP -> {
            val canStart = !model.isStarting
            listOfNotNull(
                // 錄製尚未實作, 因此停用.
                BarItem(JiudgeIcons.FIBER_MANUAL_RECORD, Messages.Bar.RECORD, isEnabled = false, isRecord = true) {},
                BarItem(JiudgeIcons.EDIT_ROAD, Messages.Bar.PLAN, canStart, onClick = actions::startPlan),
                BarItem(JiudgeIcons.STRAIGHTEN, Messages.Bar.MEASURE, canStart, onClick = actions::startMeasure),
                BarItem(JiudgeIcons.FOLDER, Messages.Bar.FILES, onClick = actions::openFiles),
                BarItem(JiudgeIcons.LAYERS, Messages.Bar.ROUTES, onClick = actions::onRoutesKey).takeIf { model.routes.isNotEmpty() },
            )
        }
        MapMode.SYMBOL ->
            listOf(
                BarItem(JiudgeIcons.HELP, Messages.Bar.QUERY, isEnabled = model.ui.symbol == null, onClick = actions::identify),
                BarItem(JiudgeIcons.CLOSE, Messages.Bar.CANCEL, onClick = actions::onIdentifyKey),
            )
        MapMode.EDITING, MapMode.MEASURE ->
            plan?.keys.orEmpty().map { item ->
                BarItem(
                    item.key.icon,
                    item.key.label,
                    item.isEnabled,
                    item.isBusy,
                    spoken =
                        when (item.key) {
                            PlanKey.ADD -> Messages.Accessibility.ADD_POINT
                            PlanKey.REMOVE_LAST -> Messages.Accessibility.REMOVE_LAST_POINT
                            else -> null
                        },
                ) { actions.onPlanKey(item.key) }
            }
    }
}

/** 文字放不下時分為兩行 (UX §4.11), 因此不使用高度固定的 M3 導覽列項目. */
@Composable
private fun BarKey(
    item: BarItem,
    text: String,
    lines: Int,
    isCompact: Boolean,
    modifier: Modifier,
) {
    val content = MaterialTheme.colorScheme.onSurface
    val alpha = if (item.isEnabled) 1f else DISABLED_ALPHA
    Surface(
        onClick = item.onClick,
        enabled = item.isEnabled,
        modifier = modifier.semantics { role = Role.Button },
        shape = MaterialTheme.shapes.medium,
        color = Color.Transparent,
        contentColor = content.copy(alpha = alpha),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(keySpacing(isCompact), Alignment.CenterVertically),
        ) {
            if (item.isBusy) {
                CircularProgressIndicator(Modifier.size(IconSize.STANDARD.dp).padding(2.dp), color = content, strokeWidth = 2.5.dp)
            } else {
                JiudgeIcon(
                    item.icon,
                    contentDescription = null,
                    filled = item.isRecord,
                    tint = (if (item.isRecord) Jiudge.extendedColors.record else content).copy(alpha = alpha),
                )
            }
            val spoken = Modifier.clearAndSetSemantics { contentDescription = item.spoken ?: item.label }
            Text(text, spoken, style = Jiudge.textStyles.label, textAlign = TextAlign.Center, minLines = lines, maxLines = lines)
        }
    }
}
