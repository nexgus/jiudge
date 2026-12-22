# Jiudge 空殼 App

本目錄是 Jiudge 圖形介面的空殼 App, 版本 v0.12, 與 Jiudge 產品外部規格 (PES) v0.15 及 UX 規格書 v0.14 對應, 圖形的尺寸與訊息的逐字文字與產品內部規格 (PIS) v0.11 對應. 空殼呈現 Jiudge 全部六個畫面的排列, 外觀與操作流程, 沒有後端. 地圖, 地點與兩條錄製軌跡為真實資料 ([地圖與範例資料](#地圖與範例資料)), 定位, 權限與各種失敗以狀態面板模擬.

空殼的排列經確認後作為前端實作的排列依據. 外觀以 UX 規格書為準, 圖形的尺寸以 PIS 為準, 前端實作不以空殼的程式碼為準, 因為空殼沒有後端與錯誤處理.

## 建置與安裝

空殼是獨立的 Gradle 專案, 以 repo 根目錄的 Gradle wrapper 建置:

```bash
./gradlew -p docs/specs/ux-mockup assembleRelease
```

安裝檔位於 `docs/specs/ux-mockup/app/build/outputs/apk/release/app-release.apk`, 約 6 MB. release 版縮減了程式碼與資源, 以 debug 金鑰簽署.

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
- `panel`: `false` 時隱藏狀態面板的把手, 供截圖使用. 此時螢幕保持開啟, 使逐一截圖的途中不會鎖定.
- `list_scenes`: `true` 時把全部情境代號逐行寫入系統記錄, 標籤為 `SceneList`, 以 `adb logcat -d -s SceneList:I` 讀取.

情境的定義在各畫面目錄的情境清單中, 例如 `app/src/main/kotlin/io/github/nexgus/jiudge/mockup/screens/map/MapScenes.kt`.

## 地圖與範例資料

地圖為新北市瑞芳, 雙溪與貢寮交界 12 km 見方的區域. 步道, 道路, 溪流, 海岸, 山頭, 地點與地形皆為真實資料.

- 步道, 階梯, 健行路線與道路的顏色, 線寬與虛線取自魯地圖 (RudyMap) 的樣式檔 `MOI_OSM.xml`, 使看慣魯地圖的使用者不需重新辨認. 該樣式以 Tobias Kühn 的 OpenAndroMaps Elevate 樣式為基礎, 採用創用 CC 姓名標示-非商業性-相同方式分享 3.0 授權, 取自該樣式的部分不得用於商業用途. 等高線, 分層底色與其他圖形由空殼自行繪製, 與正式產品顯示的魯地圖不同.
- 錄製軌跡 "燦光寮古道-本山-貂山古道" 與 "2026-10-10 南子吝步道" 為實際錄製的位置與時刻, 並附當時拍攝的照片. 空殼啟動時, 地圖上開啟這兩條. 後者大部分為原路來回, 用於 "切換去回程".
- 其餘的範例路線沿該區域的真實步道與道路產生, 只有匯入的溯溪路線例外. 本次錄製的照片為示意圖.

資料檔位於 `app/src/main/resources/realmap/`:

- `map.txt`: 線狀地物, 地點, 聚落, 範例路線與兩條錄製軌跡. 檔案開頭載明來源與座標的定義.
- `dem.bin`, `water.png`, `district.txt`: 高程, 海與水域, 行政區的格網.
- `photos/`: 照片, 已縮小並移除拍攝資訊.

資料檔由 `tools/` 的程式自魯地圖的地圖檔與高程檔產生, 執行順序見 `tools/build.py` 的開頭. 依魯地圖的地圖檔所載, 地圖資料來自 OpenStreetMap 貢獻者, 高程資料來自內政部. OpenStreetMap 的資料採用 Open Database License 1.0.

## 目錄

程式位於 `app/src/main/kotlin/io/github/nexgus/jiudge/mockup/`:

- `theme/`: 配色, 字級與圖示, 色值完全取自 UX 規格書. 底圖的顏色不屬於 UX 規格書, 位於 `screens/map/basemap/`.
- `data/`: 地圖資料的讀取, 範例路線與統計的計算.
- `text/`: 畫面上的訊息與名稱, 訊息的文字照 PIS 表 6-3.
- `state/`, `scene/`, `panel/`: 空殼的狀態模型, 情境與狀態面板.
- `components/`, `flows/`: 各畫面共用的元件與流程.
- `screens/`: 六個畫面, 每個畫面一個目錄.

圖示為 Google Material Symbols 的圓角樣式向量檔 (Apache License 2.0), 位於 `app/src/main/res/drawable/`, 檔名為 `ms_<圖示名稱>[_fill1][_20][_dark].xml`, 其中 `_fill1` 為實心, `_20` 為光學尺寸 20, `_dark` 為深色畫面用的等級 -25. 其中 `swap_vert` 取自 Material Icons 的同名圖示 (Apache License 2.0), 各變體的圖形相同. `ic_slope.xml` 為自行繪製的坡度圖示.
