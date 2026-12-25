package io.github.nexgus.jiudge.service.recording

import io.github.nexgus.jiudge.core.paths.TrackPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.mapsforge.core.model.LatLong

/** 錄製服務的共享狀態 (PIS §4.1.2). 只由錄製服務寫入. */
object RecordingStatus {
    internal val mutableState = MutableStateFlow(RecState.IDLE)
    internal val mutableRecoveryChecked = MutableStateFlow(false)
    internal val mutableForeground = MutableStateFlow(false)
    internal val mutableName = MutableStateFlow("")
    internal val mutableSourceFile = MutableStateFlow<String?>(null)
    internal val mutableParts = MutableStateFlow<List<List<TrackPoint>>>(emptyList())
    internal val mutableEnds = MutableStateFlow<List<Long?>>(emptyList())
    internal val mutableSourcePoints = MutableStateFlow(0)
    internal val mutableProvisional = MutableStateFlow<LatLong?>(null)
    internal val mutableAccuracyM = MutableStateFlow<Float?>(null)
    internal val mutableIsLocating = MutableStateFlow(false)
    internal val mutableInfo = MutableStateFlow(RecInfo())
    internal val mutablePhotos = MutableStateFlow<List<RecordedPhoto>>(emptyList())
    internal val mutablePhotoEdit = MutableStateFlow<PhotoEdit?>(null)
    internal val mutableAlerts = MutableStateFlow<Set<RecAlert>>(emptySet())
    internal val mutableRecovered = MutableStateFlow<RecoveryInfo?>(null)
    internal val mutableIsJournalBroken = MutableStateFlow(false)
    internal val mutableOutcome = MutableStateFlow<RecOutcome?>(null)

    val state: StateFlow<RecState> = mutableState.asStateFlow()

    /** 本行程是否已檢查過上一個行程留下的錄製. 為 true 時, [state] 與 [recovered] 已反映檢查的結果. */
    val recoveryChecked: StateFlow<Boolean> = mutableRecoveryChecked.asStateFlow()

    /** 錄製服務是否為前景服務 (PIS §7.3). 未錄製時為 false. */
    val foreground: StateFlow<Boolean> = mutableForeground.asStateFlow()

    /** "結束錄製" 對話框預填的名稱, 接續錄製時為原名 (PES §9.3). 未錄製時為空字串. */
    val name: StateFlow<String> = mutableName.asStateFlow()

    /** 接續錄製的原檔的指稱. */
    val sourceFile: StateFlow<String?> = mutableSourceFile.asStateFlow()

    /** 本次錄製的各錄製區段, 接續錄製時含原檔. 沒有點的區段不列入. */
    val parts: StateFlow<List<List<TrackPoint>>> = mutableParts.asStateFlow()

    /** [parts] 各區段結束的時刻. 進行中, 或恢復前未記錄結束者為 null. */
    val ends: StateFlow<List<Long?>> = mutableEnds.asStateFlow()

    /** [parts] 中屬於原檔的點數. */
    val sourcePoints: StateFlow<Int> = mutableSourcePoints.asStateFlow()

    /** 目前的錄製區段寫入第一點之前的暫定起點 (PES 表 9-3). */
    val provisional: StateFlow<LatLong?> = mutableProvisional.asStateFlow()

    /** [isLocating] 為 true 時最近一個定位的精度. 其餘情形為 null. */
    val accuracyM: StateFlow<Float?> = mutableAccuracyM.asStateFlow()

    /**
     * 錄製中而仍在等待精度足夠的定位. 尚無任何點時, 等待到寫入第一點為止; 已有點而繼續或接續錄製時,
     * 收到精度足夠的定位即結束, 因為停留在原地時不會寫入點.
     */
    val isLocating: StateFlow<Boolean> = mutableIsLocating.asStateFlow()

    val info: StateFlow<RecInfo> = mutableInfo.asStateFlow()

    /** 全部的照片紀錄, 不論照片是否仍在相簿中. 依拍攝時刻排列. */
    val photos: StateFlow<List<RecordedPhoto>> = mutablePhotos.asStateFlow()

    /** 編輯描述或移除照片的命令的結果, 尚未處理時不為 null. */
    val photoEdit: StateFlow<PhotoEdit?> = mutablePhotoEdit.asStateFlow()

    val alerts: StateFlow<Set<RecAlert>> = mutableAlerts.asStateFlow()

    /** 恢復為已暫停而 "未儲存的錄製" 對話框尚未處理時有值. */
    val recovered: StateFlow<RecoveryInfo?> = mutableRecovered.asStateFlow()

    /** 上一個行程留下的錄製無法讀取, 而尚未告知使用者. */
    val isJournalBroken: StateFlow<Boolean> = mutableIsJournalBroken.asStateFlow()

    /** 尚未處理的結果. 只保存最近一個. */
    val outcome: StateFlow<RecOutcome?> = mutableOutcome.asStateFlow()

    /** 畫面已處理 [outcome]. 已有較新的結果時沒有作用. */
    fun consume(outcome: RecOutcome) {
        mutableOutcome.compareAndSet(outcome, null)
    }

    fun consumeRecovered() {
        mutableRecovered.value = null
    }

    fun consumeJournalBroken() {
        mutableIsJournalBroken.value = false
    }

    fun consumePhotoEdit() {
        mutablePhotoEdit.value = null
    }
}
