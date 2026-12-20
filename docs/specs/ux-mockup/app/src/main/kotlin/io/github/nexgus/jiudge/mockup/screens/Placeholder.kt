package io.github.nexgus.jiudge.mockup.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.theme.Jiudge

/** 第一階段的佔位畫面: 標題加 "建置中". 第二階段各畫面檔整檔改寫後即不再使用. */
@Composable
fun ScreenPlaceholder(title: String) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier.safeDrawingPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = Jiudge.type.appBarTitle)
            Text("建置中", style = Jiudge.type.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
