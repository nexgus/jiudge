package io.github.nexgus.jiudge.mockup.state

import io.github.nexgus.jiudge.mockup.data.PathKind
import io.github.nexgus.jiudge.mockup.data.PathPoint
import io.github.nexgus.jiudge.mockup.data.PathRecord
import io.github.nexgus.jiudge.mockup.data.PathStats
import io.github.nexgus.jiudge.mockup.data.PlaceEdits
import io.github.nexgus.jiudge.mockup.data.SampleData
import io.github.nexgus.jiudge.mockup.data.SamplePhoto
import java.io.Serializable

/**
 * 空殼的全域狀態, 單一來源. 以 [MockController.state] 讀取, 以 [MockController.update] 修改.
 *
 * 內容分為兩類:
 * - 產品狀態: 使用者無法在空殼中自然觸發, 由狀態面板切換的情形 (錄製, 定位, 權限, 地圖資料, 失敗模擬等).
 * - 工作階段: 跨畫面共用的資料 (已開啟的路線, 改名與刪除, 使用者設定), 由各畫面的操作修改.
 *
 * 各畫面的局部 UI 狀態 (開啟中的卡片, 對話框, 輸入的文字) 不放在這裡, 由各畫面以 rememberSaveable 自行管理.
 * 全部欄位皆可序列化, 旋轉與程序重建時保留; 只可使用列舉, 基本型別, 字串與其清單, 集合與對照表.
 */
data class MockState(
    // 外觀.

    /** 深淺色覆蓋. */
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    // 地圖資料 (PES 第 3 章).

    /** 四項地圖資料是否齊全. false 時啟動即顯示下載畫面 (PES §3.2). */
    val mapDataInstalled: Boolean = true,
    /** 是否為首次下載. 首次下載完成後先開啟狀態檢查畫面, 補下載完成後直接進入地圖畫面 (PES §11.1). */
    val firstDownload: Boolean = true,
    /** 下載畫面的時機 (PES 表 11-2). */
    val downloadPhase: DownloadPhase = DownloadPhase.NOT_STARTED,
    /** 下載失敗的原因 (下載畫面為失敗時). */
    val downloadFailure: DownloadFailure = DownloadFailure.CANNOT_CONNECT,
    /** 下載中的項目, 0 至 3, 對應 Labels.MapData.ALL. */
    val downloadItem: Int = 0,
    /** 下載中的百分比. */
    val downloadPercent: Int = 42,
    /** 下載中的項目正在安裝 (解壓縮) 而非下載. */
    val downloadInstalling: Boolean = false,
    /** 高程資料可讀取. false 時坡度, 爬升, 海拔與剖面圖顯示 "--" 或不顯示 (PES §7, §8). */
    val demAvailable: Boolean = true,
    /** 路網資料可讀取. false 時不能進入規劃路線的編輯或量測 (PES §5.1). */
    val routingDataReadable: Boolean = true,
    /** 底圖或地圖樣式在使用中無法讀取. 地圖畫面顯示對話框後設回 false (PES §3.1). */
    val mapDataUnreadable: Boolean = false,
    /** 讀得到地圖版本 (地圖更新對話框的首行, PIS 表 6-3). */
    val mapVersionReadable: Boolean = true,
    /** 地點索引 (PES §4.5). */
    val placeIndex: PlaceIndexState = PlaceIndexState.READY,
    /** 地點索引準備中的百分比. */
    val placeIndexPercent: Int = 37,
    /** 下次開啟 "地圖更新" 對話框時的檢查結果. */
    val mapUpdateCheck: MapUpdateCheck = MapUpdateCheck.HAS_UPDATE,
    /** 目前的地圖是否已檢查過. 套用新版後須再次檢查, 才得知是否為最新版. */
    val mapVersionChecked: Boolean = true,
    /** 背景中的地圖更新 (PES 表 3-3). */
    val mapUpdateProgress: MapUpdateProgress = MapUpdateProgress.NONE,
    /** 地圖更新下載中的項目, 0 至 3. */
    val mapUpdateItem: Int = 0,
    /** 地圖更新下載中的百分比. */
    val mapUpdatePercent: Int = 42,
    // 影片 (PES §10.4).

    /** 影片製作中. */
    val videoMaking: Boolean = false,
    /** 影片製作的百分比. */
    val videoPercent: Int = 35,
    /** 製作中的錄製軌跡. */
    val videoPathId: String? = null,
    // 定位 (PES §4.2).

    /** 最近一次定位的來源. 實際顯示的狀態見 [effectiveFix]. */
    val fix: FixSource = FixSource.GPS,
    /** 手機有方向感測器. */
    val hasCompass: Boolean = true,
    // 權限與手機設定 (PES 表 2-2, 表 11-8).

    /** 所有檔案存取權. */
    val fileAccess: Boolean = true,
    /** 位置權限. */
    val locationPermission: LocationPermission = LocationPermission.GRANTED,
    /** 背景定位 ("一律允許"). */
    val backgroundLocation: Boolean = true,
    /** 通知. */
    val notifications: Boolean = true,
    /** 已解除電池用量限制. */
    val batteryUnrestricted: Boolean = true,
    /** 手機的定位功能. */
    val locationService: Boolean = true,
    /** Android 9 以下: 背景定位隨精確定位一併授予, 狀態檢查不顯示背景定位的按鍵 (PES §11.8). */
    val legacyAndroid: Boolean = false,
    /** 使用者先前拒絕權限, Android 不再顯示系統的對話框 (PES §2.3). */
    val permissionsDeniedForever: Boolean = false,
    // 錄製 (PES 第 9 章).

    /** 錄製的狀態. */
    val recording: RecordingPhase = RecordingPhase.IDLE,
    /** 接續錄製的對象; null 為新錄製. */
    val continuingPathId: String? = null,
    /** 定位中的精度 (公尺); null 表示尚未收到任何定位, 狀態列只顯示 "定位中". */
    val locatingAccuracyM: Int? = 48,
    /** 錄製中定位訊號中斷 (PES 表 9-4). */
    val signalLost: Boolean = false,
    /** 收不到定位訊號的分鐘數. */
    val signalLostMinutes: Int = 7,
    // 導引 (PES §9.8).

    /** 導引的情形. */
    val guidance: GuidancePhase = GuidancePhase.NONE,
    /** 導引的對象: 路線的 id, 或 [RETURN_TO_START]. */
    val guidanceTarget: String? = null,
    /** 依反方向導引. */
    val guidanceReversed: Boolean = false,
    /** 剩餘距離 (公尺). */
    val guidanceRemainingM: Int = 2350,
    /** 偏離路線的距離 (公尺). */
    val offRouteM: Int = 86,
    // 失敗模擬.

    /** 開啟中的失敗模擬; 對應的操作改為失敗. */
    val failures: Set<FailureKind> = emptySet(),
    /** 匯入 GPX 失敗的原因; null 為成功. */
    val importFailure: ImportFailure? = null,
    /** 路線計算失敗的原因; null 為成功. */
    val routeFailure: RouteFailure? = null,
    // 事件.

    /** 其他 App 以 Jiudge 開啟或分享了 GPX 檔, 尚待地圖畫面處理 (PES §6.4). 地圖畫面處理後設回 false. */
    val incomingGpx: Boolean = false,
    /**
     * 請地圖畫面框住這條路線 (開啟, 匯入, 在檔案管理畫面點選已開啟者, PES §6.2).
     * 由 MockController.openPath 與 addImported 設定; 地圖畫面處理後設回 null.
     */
    val frameRequestPathId: String? = null,
    /**
     * 有上次未儲存的規劃草稿 (Jiudge 在編輯中被結束, PES §5.2). 地圖畫面進入時顯示 "未儲存的規劃" 對話框,
     * 處理後設回 false. 同時有未儲存的錄製時, 先顯示未儲存的錄製的對話框.
     */
    val planDraftPending: Boolean = false,
    /** 上次未儲存的規劃草稿無法讀取. 地圖畫面進入時以限時訊息告知, 不顯示 "未儲存的規劃" 對話框, 處理後設回 false (PES §5.2). */
    val planDraftUnreadable: Boolean = false,
    /** 草稿所編輯的既有規劃路線; 新規劃為 null. "放棄" 時該規劃路線以原內容恢復為已開啟. */
    val planDraftOriginalId: String? = null,
    // 範例資料與工作階段.

    /** 範例資料的變化. */
    val dataset: Dataset = Dataset.NORMAL,
    /** 已開啟的路線, 先開啟者在前, 最後開啟者 (最上層) 在後 (PES §6.2). */
    val openedPathIds: List<String> = emptyList(),
    /**
     * 路線 id 對 "切換去回程" 按下的次數; 路線重複經過同一處時, 最上面的是第 (次數 mod 最大次數 + 1) 次經過.
     * 路線移出地圖後項目移除, 再開啟時回到第 1 次 ([MockController.update] 負責).
     */
    val routeSwaps: Map<String, Int> = emptyMap(),
    /** 已刪除的範例路線. */
    val deletedPathIds: Set<String> = emptySet(),
    /** 改名: 路線 id 對新名稱. */
    val renamedPaths: Map<String, String> = emptyMap(),
    /** 空殼中新儲存或匯入的路線. */
    val addedPaths: List<PathRecord> = emptyList(),
    /** 已從軌跡移除的照片. */
    val removedPhotoIds: Set<String> = emptySet(),
    // 統計畫面 (PES §8.3, §8.4).

    /** 剖面圖的橫軸為時間; Jiudge 記住最後選擇的橫軸, 預設為距離 (PES §8.3). 空殼只在 App 執行期間記住. */
    val profileAxisTime: Boolean = false,
    /** 剖面圖上地點的增減, 依路線 id; 空殼只在 App 執行期間保存 (PES §8.4). */
    val placeEdits: Map<String, PlaceEdits> = emptyMap(),
    // 使用者設定, Jiudge 記住其值 (PES §4.3, §7, §9.8, §11.2, §11.5).

    /** 坡度開關. */
    val slopeOn: Boolean = false,
    /** 里程開關. */
    val mileageOn: Boolean = true,
    /** 照片開關: 地圖上的錄製軌跡顯示照片標記. */
    val photosOn: Boolean = false,
    /** 地圖方向為行進方向朝上; false 為北方朝上. */
    val headingUp: Boolean = false,
    /** 導引的 "偏離時提醒". */
    val offRouteAlert: Boolean = true,
    /** 設定的 "畫面方向". */
    val orientation: OrientationSetting = OrientationSetting.AUTO,
    /** 設定的 "錄製時螢幕保持開啟". */
    val keepScreenOn: Boolean = false,
    /** 檔案管理畫面的排序為 "依活動日期"; false 為 "依加入時間". */
    val fileSortByActivity: Boolean = false,
    /** 檔案管理畫面目前的分頁為 "規劃路線"; false 為 "錄製軌跡". */
    val fileTabPlans: Boolean = false,
    /** 第一次開啟路線時的坡度提示已出現過 (只出現一次). */
    val slopeTipShown: Boolean = false,
    /** 第一次隱藏按鍵的說明已出現過 (只出現一次). */
    val hideTipShown: Boolean = false,
) : Serializable {
    /** 檔案管理畫面與地圖使用的全部路線: 範例資料依 [dataset], 扣除刪除, 套用改名, 加上新增. */
    val paths: List<PathRecord>
        get() {
            val base = if (dataset == Dataset.EMPTY) emptyList() else SampleData.paths
            return (base + addedPaths)
                .filter { it.id !in deletedPathIds }
                .map { p ->
                    val renamed = renamedPaths[p.id]?.let { p.copy(name = it) } ?: p
                    if (removedPhotoIds.isEmpty()) renamed else renamed.copy(photos = renamed.photos.filter { it.id !in removedPhotoIds })
                }
        }

    fun path(id: String?): PathRecord? = if (id == null) null else paths.firstOrNull { it.id == id }

    /** 已開啟的路線, 先開啟者在前. */
    val openedPaths: List<PathRecord> get() = openedPathIds.mapNotNull { path(it) }

    /** 檔案管理畫面顯示的無法讀取檔案數. */
    val unreadableFileCount: Int get() = if (dataset == Dataset.WITH_UNREADABLE) SampleData.UNREADABLE_FILE_COUNT else 0

    fun failing(kind: FailureKind): Boolean = kind in failures

    /** 接續錄製中 (清單中註明 "錄製中" 的對象). */
    val continuingId: String? get() = if (recording.isRecordingPeriod || recording == RecordingPhase.UNSAVED) continuingPathId else null

    /** 現在位置標記實際的狀態: 定位功能關閉時為位置過舊, 沒有位置權限時沒有標記 (NONE). */
    val effectiveFix: FixSource
        get() =
            when {
                locationPermission == LocationPermission.DENIED -> FixSource.NONE
                !locationService -> if (fix == FixSource.NONE) FixSource.NONE else FixSource.STALE
                else -> fix
            }

    /** 定位鍵為無法定位 (定位功能關閉或沒有位置權限, UX §4.3). */
    val locationUnavailable: Boolean
        get() = !locationService || locationPermission == LocationPermission.DENIED

    /** 已取得可用的定位 (不是位置過舊, 也不是尚未取得定位); "量測到此" 以此決定是否停用. */
    val hasUsableFix: Boolean get() = effectiveFix == FixSource.GPS || effectiveFix == FixSource.NETWORK

    /** 本次錄製目前的點列 (接續錄製時包含原錄製軌跡). 定位中尚未寫入新點. */
    val liveParts: List<List<PathPoint>>
        get() =
            when {
                !recording.isRecordingPeriod && recording != RecordingPhase.UNSAVED -> emptyList()
                recording == RecordingPhase.LOCATING ->
                    if (continuingPathId != null) path(continuingPathId)?.parts.orEmpty() else emptyList()
                else -> SampleData.liveRecording(continuingPathId != null)
            }

    /** 本次錄製的照片 (已移除者除外); 定位中尚未寫入點時沒有照片 (PES §9.9). */
    val livePhotos: List<SamplePhoto>
        get() =
            if (recording == RecordingPhase.RECORDING || recording == RecordingPhase.PAUSED || recording == RecordingPhase.UNSAVED) {
                SampleData.livePhotos.filter { it.id !in removedPhotoIds }
            } else {
                emptyList()
            }

    /** 錄製中的錄製軌跡的全部照片, 依拍攝時間排列; 接續錄製時包括原錄製軌跡的照片. */
    val recordingPhotos: List<SamplePhoto>
        get() = (livePhotos + path(continuingPathId)?.photos.orEmpty()).sortedBy { it.time }

    /** 照片是否可以從軌跡移除: 接續錄製期間, 原錄製軌跡的照片不能移除 (PES §9.9). */
    fun canRemovePhoto(photo: SamplePhoto): Boolean = path(continuingPathId)?.photos.orEmpty().none { it.id == photo.id }

    /** 本次錄製的統計 (距離, 爬升, 經過時間). */
    val liveStats: PathStats?
        get() = liveParts.takeIf { it.isNotEmpty() }?.let { PathStats.of(it, isTrack = true, demAvailable = demAvailable) }

    /** 本次錄製的點數 (少於 2 點時 "本次統計" 與結束錄製的 "儲存" 停用). */
    val livePointCount: Int get() = liveParts.sumOf { it.size }

    /** 名稱是否與既有的規劃路線或錄製軌跡重複 (PES §6.1, 不分種類與英文大小寫). [selfId] 為改名或以原名儲存的對象. */
    fun isDuplicateName(
        name: String,
        selfId: String? = null,
    ): Boolean = paths.any { it.id != selfId && it.name.trim().equals(name.trim(), ignoreCase = true) }

    /** 錄製軌跡與規劃路線的數量 (檔案管理畫面的分頁名稱). */
    fun count(kind: PathKind): Int = paths.count { it.kind == kind }

    companion object {
        /** [guidanceTarget] 為原路返回起點. */
        const val RETURN_TO_START = "return-to-start"
    }
}
