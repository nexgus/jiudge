package io.github.nexgus.jiudge.mockup.screens.files

import io.github.nexgus.jiudge.mockup.data.SampleData
import io.github.nexgus.jiudge.mockup.nav.Screen
import io.github.nexgus.jiudge.mockup.scene.Scene
import io.github.nexgus.jiudge.mockup.state.Dataset
import io.github.nexgus.jiudge.mockup.state.FailureKind
import io.github.nexgus.jiudge.mockup.state.ImportFailure
import io.github.nexgus.jiudge.mockup.state.RecordingPhase

private val filesStack = listOf(Screen.Map, Screen.Files)

private const val PLAN_ID = "pln-diaoshan"
private const val IMPORTED_PLAN_ID = "pln-river-import"
private const val IMPORTED_TRACK_ID = "trk-imported"
private const val VIDEO_DIALOG = "video:${SampleData.PHOTO_TRACK_ID}"

/**
 * 檔案管理畫面的情境清單. 代號一律以 "files-" 開頭; 由本檔維護, 登錄處 (scene/SceneRegistry.kt) 自動彙整.
 * 局部狀態參數見 [FilesScreen] 的說明.
 */
val filesScenes: List<Scene> =
    listOf(
        Scene("files-tracks", "檔案管理: 錄製軌跡分頁 (預設排序, 依加入時間)", filesStack),
        Scene("files-plans", "檔案管理: 規劃路線分頁 (含匯入的規劃路線)", filesStack) { it.copy(fileTabPlans = true) },
        Scene("files-sort-activity", "檔案管理: 依活動日期排序", filesStack) { it.copy(fileSortByActivity = true) },
        Scene("files-sort-activity-plans", "檔案管理: 規劃路線分頁, 依活動日期排序", filesStack) {
            it.copy(fileSortByActivity = true, fileTabPlans = true)
        },
        Scene("files-search", "檔案管理: 搜尋 \"古道\" (有符合的項目)", filesStack, mapOf("search" to "古道")),
        Scene("files-search-none", "檔案管理: 搜尋沒有符合的項目", filesStack, mapOf("search" to "玉山")),
        Scene("files-empty-tracks", "檔案管理: 錄製軌跡分頁沒有任何項目", filesStack) { it.copy(dataset = Dataset.EMPTY) },
        Scene("files-empty-plans", "檔案管理: 規劃路線分頁沒有任何項目", filesStack) {
            it.copy(dataset = Dataset.EMPTY, fileTabPlans = true)
        },
        Scene("files-unreadable", "檔案管理: 有無法讀取的檔案", filesStack) { it.copy(dataset = Dataset.WITH_UNREADABLE) },
        Scene("files-continuing", "檔案管理: 接續錄製中的列註明 \"錄製中\" (點選該列顯示訊息)", filesStack) {
            it.copy(recording = RecordingPhase.RECORDING, continuingPathId = SampleData.CONTINUING_TRACK_ID)
        },
        Scene("files-menu-track", "檔案管理: 錄製軌跡的 \"更多\" 選單 (未錄製)", filesStack, mapOf("menu" to SampleData.OUT_AND_BACK_TRACK_ID)),
        Scene("files-menu-track-imported", "檔案管理: 匯入的錄製軌跡的 \"更多\" 選單", filesStack, mapOf("menu" to IMPORTED_TRACK_ID)),
        Scene("files-menu-plan", "檔案管理: 規劃路線的 \"更多\" 選單 (沒有接續錄製與製作影片)", filesStack, mapOf("menu" to PLAN_ID)) {
            it.copy(fileTabPlans = true)
        },
        Scene(
            "files-menu-continuing",
            "檔案管理: 接續錄製中的列的選單 (改名與刪除停用, 沒有接續錄製)",
            filesStack,
            mapOf("menu" to SampleData.CONTINUING_TRACK_ID),
        ) { it.copy(recording = RecordingPhase.RECORDING, continuingPathId = SampleData.CONTINUING_TRACK_ID) },
        Scene(
            "files-menu-recording-other",
            "檔案管理: 錄製期間其他軌跡的選單 (沒有接續錄製)",
            filesStack,
            mapOf("menu" to SampleData.OUT_AND_BACK_TRACK_ID),
        ) { it.copy(recording = RecordingPhase.RECORDING) },
        Scene(
            "files-menu-video-busy",
            "檔案管理: 影片製作中, 其他軌跡的 \"製作影片\" 停用",
            filesStack,
            mapOf("menu" to SampleData.OUT_AND_BACK_TRACK_ID),
        ) { it.copy(videoMaking = true, videoPathId = SampleData.PHOTO_TRACK_ID) },
        Scene("files-rename", "檔案管理: 改名對話框", filesStack, mapOf("dialog" to "rename:${SampleData.OUT_AND_BACK_TRACK_ID}")),
        Scene(
            "files-rename-duplicate",
            "檔案管理: 改名時名稱重複 (名稱欄為錯誤樣式, 另有限時訊息)",
            filesStack,
            mapOf("dialog" to "rename:${SampleData.OUT_AND_BACK_TRACK_ID}", "text" to "基隆山步道", "dup" to "1"),
        ),
        Scene(
            "files-rename-failed",
            "檔案管理: 改名失敗的對話框",
            filesStack,
            mapOf("dialog" to "fail:rename"),
        ) { it.copy(failures = setOf(FailureKind.RENAME)) },
        Scene("files-delete", "檔案管理: 刪除確認 (錄製軌跡)", filesStack, mapOf("dialog" to "delete:trk-keelungshan")),
        Scene("files-delete-opened-photos", "檔案管理: 刪除確認 (已開啟, 有照片)", filesStack, mapOf("dialog" to "delete:${SampleData.PHOTO_TRACK_ID}")) {
            it.copy(openedPathIds = listOf(SampleData.PHOTO_TRACK_ID))
        },
        Scene("files-delete-failed", "檔案管理: 刪除失敗的對話框", filesStack, mapOf("dialog" to "fail:delete")) {
            it.copy(failures = setOf(FailureKind.DELETE))
        },
        Scene("files-open-failed", "檔案管理: 開啟失敗 (點選任一列顯示 \"無法開啟\")", filesStack) {
            it.copy(failures = setOf(FailureKind.OPEN))
        },
        Scene("files-export-failed", "檔案管理: 匯出失敗的對話框", filesStack, mapOf("dialog" to "fail:export")) {
            it.copy(failures = setOf(FailureKind.EXPORT))
        },
        Scene("files-export-menu", "檔案管理: 選單開啟, 可選 \"匯出 GPX\" 與 \"存成圖片\" 看完成訊息", filesStack, mapOf("menu" to SampleData.PHOTO_TRACK_ID)),
        Scene("files-share-sheet", "檔案管理: 分享 GPX 的模擬分享選單", filesStack, mapOf("dialog" to "share")),
        Scene("files-picker", "檔案管理: 匯入 GPX 的模擬檔案挑選器", filesStack, mapOf("dialog" to "picker")),
        Scene("files-reading", "檔案管理: 讀取 GPX 檔的處理中標示", filesStack, mapOf("dialog" to "reading:0", "hold" to "1")),
        Scene("files-import-name", "檔案管理: 匯入名稱對話框 (預填 GPX 檔內的名稱)", filesStack, mapOf("dialog" to "name:0")),
        Scene("files-import-name-filename", "檔案管理: 匯入名稱對話框 (GPX 檔沒有名稱, 預填檔名)", filesStack, mapOf("dialog" to "name:1")),
        Scene("files-import-name-long", "檔案管理: 匯入名稱對話框 (名稱超過 50 字只預填前 50 字)", filesStack, mapOf("dialog" to "name:2")),
        Scene(
            "files-import-duplicate",
            "檔案管理: 匯入時名稱重複",
            filesStack,
            mapOf("dialog" to "name:0", "text" to "基隆山步道", "dup" to "1"),
        ),
        Scene("files-import-too-large", "檔案管理: 匯入失敗, 檔案過大 (開啟挑選器選任一檔)", filesStack, mapOf("dialog" to "picker")) {
            it.copy(importFailure = ImportFailure.TOO_LARGE)
        },
        Scene("files-import-invalid", "檔案管理: 匯入失敗, 格式錯誤 (開啟挑選器選任一檔)", filesStack, mapOf("dialog" to "picker")) {
            it.copy(importFailure = ImportFailure.INVALID)
        },
        Scene("files-import-few-points", "檔案管理: 匯入失敗, 點數不足 (開啟挑選器選任一檔)", filesStack, mapOf("dialog" to "picker")) {
            it.copy(importFailure = ImportFailure.TOO_FEW_POINTS)
        },
        Scene("files-import-unreadable", "檔案管理: 匯入失敗, 無法讀取檔案 (開啟挑選器選任一檔)", filesStack, mapOf("dialog" to "picker")) {
            it.copy(importFailure = ImportFailure.UNREADABLE)
        },
        Scene("files-import-write-failed", "檔案管理: 匯入失敗, 寫入失敗 (選檔後按 \"匯入\")", filesStack, mapOf("dialog" to "name:0")) {
            it.copy(importFailure = ImportFailure.WRITE)
        },
        Scene("files-video-start", "檔案管理: 有照片的軌跡 (選單中選 \"製作影片\", 設定長度與選擇照片)", filesStack, mapOf("menu" to SampleData.PHOTO_TRACK_ID)),
        Scene(
            "files-video-no-photos",
            "檔案管理: 沒有照片的軌跡 (選單中選 \"製作影片\", 只設定長度)",
            filesStack,
            mapOf("menu" to "trk-keelungshan"),
        ),
        Scene("files-video-length", "製作影片: 沒有照片, 只設定長度", filesStack, mapOf("dialog" to "video:trk-keelungshan")),
        Scene("files-video-photos", "製作影片: 設定長度與選擇照片 (開啟時全部選取)", filesStack, mapOf("dialog" to VIDEO_DIALOG)),
        Scene("files-video-photos-some", "製作影片: 選取部分照片", filesStack, mapOf("dialog" to VIDEO_DIALOG, "unselected" to "1,3")),
        Scene("files-video-photos-none", "製作影片: 沒有選取任何照片", filesStack, mapOf("dialog" to VIDEO_DIALOG, "unselected" to "all")),
        Scene("files-video-photos-many", "製作影片: 照片很多時 (24 張, 可捲動)", filesStack, mapOf("dialog" to VIDEO_DIALOG, "many" to "1")),
        Scene("files-imported-plan-menu", "檔案管理: 匯入的規劃路線的選單", filesStack, mapOf("menu" to IMPORTED_PLAN_ID)) {
            it.copy(fileTabPlans = true)
        },
    )
