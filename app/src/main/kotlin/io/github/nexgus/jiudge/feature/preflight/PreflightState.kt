package io.github.nexgus.jiudge.feature.preflight

import io.github.nexgus.jiudge.app.PermissionCoordinator
import io.github.nexgus.jiudge.app.PermissionStatus
import io.github.nexgus.jiudge.core.location.GpsSource
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 出發前檢查畫面的狀態持有者 (PIS §1.1, §6.1).
 *
 * [scope] 須在主執行緒執行, 且比畫面長, 使畫面關閉時進行中的權限要求不被取消.
 */
class PreflightState(
    private val coordinator: PermissionCoordinator,
    private val scope: CoroutineScope,
    val serviceEnabled: StateFlow<Boolean> = GpsSource.serviceEnabled,
    private val readMapLabel: () -> String? = ::installedMapLabel,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    manifestGeneration: StateFlow<Int> = MapDataManifest.generation,
) {
    private val mutableMapLabel = MutableStateFlow<String?>(null)
    private var request: Job? = null

    val permissions: StateFlow<PermissionStatus> = coordinator.status

    /** 地圖版本. 讀不到或尚未讀取時為 null. */
    val mapLabel: StateFlow<String?> = mutableMapLabel.asStateFlow()

    // 建立時即讀取並隨地圖資料更換更新, 使畫面開啟時不先顯示無法讀取.
    init {
        scope.launch { manifestGeneration.collect { loadMapLabel() } }
    }

    /** 重新檢查權限與地圖版本. 開啟畫面與回到 Jiudge 時呼叫. */
    fun refresh() {
        coordinator.refresh()
        scope.launch { loadMapLabel() }
    }

    private suspend fun loadMapLabel() {
        mutableMapLabel.value = withContext(ioDispatcher) { readMapLabel() }
    }

    /**
     * 要求 [item] 對應的權限. 手機的定位功能與地圖版本不是權限, 由畫面處理.
     *
     * 要求進行中時忽略, 避免連續點選使同一個對話框在關閉後再次出現.
     */
    fun allow(item: PreflightItemId) {
        if (request?.isActive == true) return
        request =
            scope.launch {
                when (item) {
                    PreflightItemId.FILES -> coordinator.requestFiles()
                    PreflightItemId.PRECISE_LOCATION -> coordinator.requestPreciseLocation()
                    PreflightItemId.BACKGROUND_LOCATION -> coordinator.requestBackgroundLocation()
                    PreflightItemId.NOTIFICATIONS -> coordinator.requestNotifications()
                    PreflightItemId.BATTERY -> coordinator.requestBatteryUnrestricted()
                    PreflightItemId.LOCATION_SERVICE, PreflightItemId.MAP_VERSION -> Unit
                }
            }
    }
}

/** 版本由地圖樣式的項目提供 (PIS §2.4). */
private fun installedMapLabel(): String? = MapDataManifest.current()?.item(MapDataManifest.THEME)?.label
