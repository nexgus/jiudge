package io.github.nexgus.jiudge.app

import android.Manifest
import android.os.Build
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 位置權限的狀態. */
enum class LocationAccess { DENIED, APPROXIMATE, PRECISE }

/** 各權限目前的狀態. */
data class PermissionStatus(
    val files: Boolean,
    val location: LocationAccess,
    val background: Boolean,
    val notifications: Boolean,
    val batteryUnrestricted: Boolean,
)

/** 以系統的對話框要求, 因此可能被拒且系統不再詢問的權限. */
enum class RuntimePermission { STORAGE, PRECISE_LOCATION, BACKGROUND_LOCATION, NOTIFICATIONS }

/** 要求權限的過程中顯示的說明對話框. 文字由畫面依種類取得. */
sealed interface PermissionDialog {
    data object AllFiles : PermissionDialog

    data object BackgroundLocation : PermissionDialog

    data object Battery : PermissionDialog

    /** 權限被拒且系統不再詢問. */
    data class Blocked(
        val permission: RuntimePermission,
    ) : PermissionDialog
}

/** 使操作無法進行的缺少的權限, 用於顯示限時訊息. */
enum class MissingPermission { FILES, PRECISE_LOCATION, BACKGROUND_LOCATION }

/** 已以系統的對話框要求過的權限的紀錄 (設定項 `perm_asked`). */
interface AskedPermissions {
    fun contains(permission: String): Boolean

    fun add(permission: String)
}

/**
 * 全部權限的檢查與要求 (PIS 第 9 章). 只在負責畫面的執行緒上呼叫.
 *
 * 同一時間只進行一項要求, 後到者等待前一項結束. [onMissing] 於操作因缺少權限而不進行時呼叫.
 */
class PermissionCoordinator(
    private val platform: PermissionPlatform,
    private val asked: AskedPermissions,
    private val onMissing: (MissingPermission) -> Unit,
) {
    private val mutex = Mutex()
    private val _status = MutableStateFlow(readStatus())
    private val _dialog = MutableStateFlow<PermissionDialog?>(null)
    private var pendingAnswer: CompletableDeferred<Boolean>? = null

    val status: StateFlow<PermissionStatus> = _status.asStateFlow()

    /** 目前須顯示的說明對話框, 沒有時為 null. 使用者回應後呼叫 [answer]. */
    val dialog: StateFlow<PermissionDialog?> = _dialog.asStateFlow()

    /** 重新檢查全部權限. 主 Activity 每次進入 `onResume` 時呼叫. */
    fun refresh() {
        _status.value = readStatus()
    }

    /** 使用者對 [dialog] 的回應. 以返回鍵關閉時 [confirmed] 為 false. */
    fun answer(confirmed: Boolean) {
        pendingAnswer?.complete(confirmed)
    }

    /** 讀寫 Jiudge 資料夾的操作開始前呼叫. 未授予時顯示訊息並回傳 false, 該操作不進行. */
    suspend fun requireFiles(): Boolean =
        mutex.withLock {
            val granted = requestFilesLocked()
            if (!granted) onMissing(MissingPermission.FILES)
            granted
        }

    suspend fun requestFiles(): Boolean = mutex.withLock { requestFilesLocked() }

    suspend fun requestPreciseLocation(): Boolean = mutex.withLock { requestPreciseLocked() }

    /** 精確定位未授予時不要求, 因為 Android 須先允許精確定位. */
    suspend fun requestBackgroundLocation(): Boolean = mutex.withLock { requestBackgroundLocked() }

    /** 未授予時由呼叫者照常進行操作. */
    suspend fun requestNotifications(): Boolean = mutex.withLock { requestNotificationsLocked() }

    suspend fun requestBatteryUnrestricted(): Boolean = mutex.withLock { requestBatteryLocked() }

    /** 開始錄製與接續錄製之前的要求 (PES §9.2). 回傳 false 時不開始. */
    suspend fun requestForRecording(): Boolean =
        mutex.withLock {
            if (!requestFilesLocked()) return@withLock missing(MissingPermission.FILES)
            if (!requestPreciseLocked()) return@withLock missing(MissingPermission.PRECISE_LOCATION)
            requestNotificationsLocked()
            if (!requestBackgroundLocked()) return@withLock missing(MissingPermission.BACKGROUND_LOCATION)
            requestBatteryLocked()
            true
        }

    /** 繼續錄製之前的要求 (PES §9.3). 回傳 false 時維持已暫停. */
    suspend fun requestForResuming(): Boolean =
        mutex.withLock {
            if (!requestPreciseLocked()) return@withLock missing(MissingPermission.PRECISE_LOCATION)
            if (!requestBackgroundLocked()) return@withLock missing(MissingPermission.BACKGROUND_LOCATION)
            true
        }

    private fun missing(permission: MissingPermission): Boolean {
        onMissing(permission)
        return false
    }

    private suspend fun requestFilesLocked(): Boolean {
        refresh()
        if (status.value.files) return true
        if (platform.sdkInt >= Build.VERSION_CODES.R) {
            if (ask(PermissionDialog.AllFiles)) platform.openAllFilesSettings()
        } else {
            requestRuntime(
                RuntimePermission.STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
                Manifest.permission.READ_EXTERNAL_STORAGE,
            )
        }
        refresh()
        return status.value.files
    }

    private suspend fun requestPreciseLocked(): Boolean {
        refresh()
        if (status.value.location == LocationAccess.PRECISE) return true
        requestRuntime(
            RuntimePermission.PRECISE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )
        refresh()
        return status.value.location == LocationAccess.PRECISE
    }

    private suspend fun requestBackgroundLocked(): Boolean {
        refresh()
        if (status.value.background) return true
        if (status.value.location != LocationAccess.PRECISE) return false
        val permission = Manifest.permission.ACCESS_BACKGROUND_LOCATION
        if (platform.sdkInt == Build.VERSION_CODES.Q && isBlocked(permission)) {
            requestRuntime(RuntimePermission.BACKGROUND_LOCATION, permission)
        } else if (ask(PermissionDialog.BackgroundLocation)) {
            if (isBlocked(permission)) {
                // Android 11 以上. 系統不再開啟定位權限頁, 改由應用程式資訊頁進入. 用途已說明, 不另顯示對話框.
                platform.openAppSettings()
            } else {
                // Android 11 以上時, 系統直接開啟 Jiudge 的定位權限頁.
                requestRuntime(RuntimePermission.BACKGROUND_LOCATION, permission)
            }
        }
        refresh()
        return status.value.background
    }

    private suspend fun requestNotificationsLocked(): Boolean {
        refresh()
        if (status.value.notifications) return true
        if (platform.sdkInt >= Build.VERSION_CODES.TIRAMISU) {
            requestRuntime(RuntimePermission.NOTIFICATIONS, Manifest.permission.POST_NOTIFICATIONS)
            refresh()
        }
        return status.value.notifications
    }

    private suspend fun requestBatteryLocked(): Boolean {
        refresh()
        if (status.value.batteryUnrestricted) return true
        if (ask(PermissionDialog.Battery)) platform.openBatteryDialog()
        refresh()
        return status.value.batteryUnrestricted
    }

    /** [permissions] 的第一項為判定的對象, 其餘與它一併要求. */
    private suspend fun requestRuntime(
        kind: RuntimePermission,
        vararg permissions: String,
    ) {
        val main = permissions.first()
        if (isBlocked(main)) {
            if (ask(PermissionDialog.Blocked(kind))) platform.openAppSettings()
            return
        }
        platform.requestPermissions(permissions.toList())
        asked.add(main)
    }

    /** 被拒且系統不再詢問. Android 不直接回報, 因此由要求過的紀錄推定 (PIS §9.2). */
    private fun isBlocked(permission: String): Boolean =
        !platform.isGranted(permission) &&
            asked.contains(permission) &&
            !platform.shouldShowRationale(permission)

    private suspend fun ask(dialog: PermissionDialog): Boolean {
        val pending = CompletableDeferred<Boolean>()
        pendingAnswer = pending
        _dialog.value = dialog
        try {
            return pending.await()
        } finally {
            pendingAnswer = null
            _dialog.value = null
        }
    }

    private fun readStatus(): PermissionStatus {
        val location =
            when {
                platform.isGranted(Manifest.permission.ACCESS_FINE_LOCATION) -> LocationAccess.PRECISE
                platform.isGranted(Manifest.permission.ACCESS_COARSE_LOCATION) -> LocationAccess.APPROXIMATE
                else -> LocationAccess.DENIED
            }
        return PermissionStatus(
            files =
                if (platform.sdkInt >= Build.VERSION_CODES.R) {
                    platform.isAllFilesGranted()
                } else {
                    platform.isGranted(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                },
            location = location,
            background =
                if (platform.sdkInt >= Build.VERSION_CODES.Q) {
                    platform.isGranted(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                } else {
                    location == LocationAccess.PRECISE
                },
            notifications = platform.areNotificationsEnabled(),
            batteryUnrestricted = platform.isBatteryUnrestricted(),
        )
    }
}
