# Jiudge 空殼 App

本目錄是 Jiudge 圖形介面的空殼 App, 版本 v0.4, 與 Jiudge 產品外部規格 (PES) v0.6 及 UX 規格書 v0.5 對應, 圖形的尺寸與訊息的逐字文字與產品內部規格 (PIS) v0.2 對應. 空殼呈現 Jiudge 全部六個畫面的排列, 外觀與操作流程, 沒有後端. 地圖是自繪的假地形圖, 路線與地點是範例資料, 定位, 權限與各種失敗以狀態面板模擬.

空殼的排列經確認後作為前端實作的排列依據. 外觀以 UX 規格書為準, 圖形的尺寸以 PIS 為準, 前端實作不以空殼的程式碼為準, 因為空殼沒有後端與錯誤處理.

## 建置與安裝

空殼是獨立的 Gradle 專案, 以 repo 根目錄的 Gradle wrapper 建置:

```bash
./gradlew -p docs/specs/ux-mockup assembleRelease
```

安裝檔位於 `docs/specs/ux-mockup/app/build/outputs/apk/release/app-release.apk`, 約 2 MB. release 版縮減了程式碼與資源, 以 debug 金鑰簽署.

```bash
adb install -r docs/specs/ux-mockup/app/build/outputs/apk/release/app-release.apk
```

- 空殼的套件識別碼為 `io.github.nexgus.jiudge.mockup`, App 名稱為 "Jiudge 空殼", 與正式版不同, 安裝時不會覆蓋正式版.
- 空殼不要求任何權限.
- 模擬器的資料分割區過小時安裝會失敗; 本機的虛擬裝置 `Jiudge_Mockup` (Pixel 3a 尺寸, Android 12, 資料分割區 4 GB) 是為空殼建立的.

## 狀態面板

畫面右側邊緣中央的黑黃斜紋把手開啟狀態面板. 面板不是產品的一部分, 用來切換由產品狀態造成的情形, 包括:

- 錄製, 定位, 導引的狀態與錄製中的異常.
- 各則 banner 的觸發條件, 地圖資料, 地點搜尋的準備與地圖更新.
- 出發前檢查的每一項權限.
- 各種操作的失敗.
- 淺色與深色 (覆蓋手機的深色模式設定).
- 情境與跳到指定畫面.

把手可以上下拖曳, 以免遮住畫面.

## 情境

一個情境是一組狀態加上起始畫面, 可直接開到某個卡片, 對話框或狀態. 除了在狀態面板中選擇, 也可以用 adb 啟動:

```bash
adb shell am start -n io.github.nexgus.jiudge.mockup/.MainActivity --es scene map-rec-panel --es theme dark --ez panel false
```

- `scene`: 情境代號. 各畫面的情境依序以 `download-`, `map-`, `files-`, `stats-`, `photo-`, `preflight-` 開頭; 不帶前綴者為跨畫面的全域情境.
- `theme`: `light` 或 `dark`, 省略時依手機設定.
- `panel`: `false` 時隱藏狀態面板的把手, 供截圖使用.
- `list_scenes`: `true` 時把全部情境代號逐行寫入系統記錄, 標籤為 `SceneList`, 以 `adb logcat -d -s SceneList:I` 讀取.

情境的定義在各畫面目錄的情境清單中, 例如 `app/src/main/kotlin/io/github/nexgus/jiudge/mockup/screens/map/MapScenes.kt`.

## 目錄

程式位於 `app/src/main/kotlin/io/github/nexgus/jiudge/mockup/`:

- `theme/`: 配色, 字級與圖示, 色值完全取自 UX 規格書.
- `data/`: 假地形圖, 範例路線, 地點與統計的計算.
- `text/`: 畫面上的訊息與名稱, 訊息的文字照 PIS 表 6-3.
- `state/`, `scene/`, `panel/`: 空殼的狀態模型, 情境與狀態面板.
- `components/`, `flows/`: 各畫面共用的元件與流程.
- `screens/`: 六個畫面, 每個畫面一個目錄.

圖示為 Google Material Symbols 的圓角樣式向量檔 (Apache License 2.0), 位於 `app/src/main/res/drawable/`, 檔名為 `ms_<圖示名稱>[_fill1][_20][_dark].xml`, 其中 `_fill1` 為實心, `_20` 為光學尺寸 20, `_dark` 為深色畫面用的等級 -25.
