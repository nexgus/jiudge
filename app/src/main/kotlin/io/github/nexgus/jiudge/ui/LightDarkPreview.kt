package io.github.nexgus.jiudge.ui

import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview

/** 淺色與深色各一的預覽. */
@Preview(name = "淺色")
@Preview(name = "深色", uiMode = Configuration.UI_MODE_NIGHT_YES)
annotation class LightDarkPreview
