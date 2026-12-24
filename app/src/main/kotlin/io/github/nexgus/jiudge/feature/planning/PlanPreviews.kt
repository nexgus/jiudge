package io.github.nexgus.jiudge.feature.planning

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.ui.JiudgeTheme
import io.github.nexgus.jiudge.ui.LightDarkPreview
import io.github.nexgus.jiudge.ui.Messages

private const val LONGEST_NAME = "玉山主峰北峰縱走經排雲山莊與圓峰營地再由塔塔加鞍部下山並順遊麟趾山與鹿林山連峰步道最後回到停車場的規"

@Composable
private fun DialogPreview(dialog: PlanDialog) {
    JiudgeTheme { PlanDialogContent(dialog, {}, {}, {}, {}, {}, {}, {}) }
}

@LightDarkPreview
@Preview(name = "字級最大", widthDp = 320, fontScale = 2f)
@Composable
private fun PlanInfoBarPreview() {
    JiudgeTheme {
        // 兩側為地圖畫面左上角與右側對稱的按鍵寬度.
        Column(
            Modifier.background(Color(0xFFE6EBD8)).padding(horizontal = 52.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PlanInfoBar(PlanMode.EDITING, PlanTotals(12_345.0, 1_234.0, 987.0))
            PlanInfoBar(PlanMode.MEASURE, PlanTotals(12_345.0, 1_234.0, 987.0))
            PlanInfoBar(PlanMode.MEASURE, PlanTotals(0.0, null, null))
            PlanCrosshairProgress()
        }
    }
}

@LightDarkPreview
@Preview(name = "字級最大", widthDp = 320, heightDp = 640, fontScale = 2f)
@Composable
private fun DraftDialogPreview() = DialogPreview(PlanDialog.Draft)

@LightDarkPreview
@Composable
private fun DiscardDialogPreview() = DialogPreview(PlanDialog.Discard)

@LightDarkPreview
@Preview(name = "字級最大", widthDp = 320, heightDp = 640, fontScale = 2f)
@Composable
private fun ChooseDialogPreview() = DialogPreview(PlanDialog.Choose(LONGEST_NAME))

@LightDarkPreview
@Composable
private fun NewPlanDialogPreview() = DialogPreview(PlanDialog.Save(""))

@LightDarkPreview
@Preview(name = "字級最大", widthDp = 320, heightDp = 640, fontScale = 2f)
@Composable
private fun NameTakenDialogPreview() = DialogPreview(PlanDialog.Save(LONGEST_NAME, isNameTaken = true))

@LightDarkPreview
@Composable
private fun UnreadableDialogPreview() =
    DialogPreview(PlanDialog.Failure(Messages.Planning.ROUTING_UNREADABLE_TITLE, Messages.Planning.ROUTING_UNREADABLE_BODY))
