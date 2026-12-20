package io.github.nexgus.jiudge.mockup.scene

import io.github.nexgus.jiudge.mockup.nav.Screen
import io.github.nexgus.jiudge.mockup.state.MockState

/**
 * 情境: 一組全域狀態, 起始畫面與該畫面的局部狀態參數, 用於截圖與客戶快速切換.
 *
 * 以啟動參數指定: `adb shell am start -n io.github.nexgus.jiudge.mockup/.MainActivity --es scene <id> [--es theme light|dark] [--ez panel false]`,
 * 也可在狀態面板中選擇.
 *
 * @param id 情境代號, 英文小寫與連字號. 各畫面檔的情境以該畫面的前綴開頭 (見 [SceneRegistry]).
 * @param title 狀態面板上顯示的中文說明.
 * @param stack 畫面堆疊, 由底而上; 最後一個為顯示的畫面. 返回鍵依此堆疊返回.
 * @param args 最上層畫面的局部狀態參數, 由該畫面自行解讀 (例如 "card" to "route"), 以畫面函數的 args 參數傳入.
 * @param state 由預設的 [MockState] 產生本情境的全域狀態.
 */
class Scene(
    val id: String,
    val title: String,
    val stack: List<Screen>,
    val args: Map<String, String> = emptyMap(),
    val state: (MockState) -> MockState = { it },
)
