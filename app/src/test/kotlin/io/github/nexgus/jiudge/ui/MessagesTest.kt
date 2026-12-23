package io.github.nexgus.jiudge.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class MessagesTest {
    @Test
    fun variablesAreSubstituted() {
        assertEquals("需要通知權限", Messages.Permission.deniedTitle("通知權限"))
        assertEquals(
            "用於顯示錄製狀態。請按「前往設定」，在 Jiudge 的權限設定中開啟。",
            Messages.Permission.deniedBody("用於顯示錄製狀態"),
        )
        assertEquals("儲存空間不足", Messages.Common.saveFailedBody("儲存空間不足"))
    }
}
