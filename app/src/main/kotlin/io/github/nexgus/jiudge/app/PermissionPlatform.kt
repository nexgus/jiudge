package io.github.nexgus.jiudge.app

/** `PermissionCoordinator` 對 Android 的呼叫. 分開為介面, 使要求的順序可以在單元測試中驗證. */
interface PermissionPlatform {
    val sdkInt: Int

    fun isGranted(permission: String): Boolean

    fun shouldShowRationale(permission: String): Boolean

    /** Android 11 以上的所有檔案存取權. */
    fun isAllFilesGranted(): Boolean

    fun areNotificationsEnabled(): Boolean

    fun isBatteryUnrestricted(): Boolean

    /** 顯示系統的權限對話框, 使用者回應後返回. Android 11 以上的背景定位則為定位權限頁, 使用者離開後返回. */
    suspend fun requestPermissions(permissions: List<String>)

    /** 開啟所有檔案存取權的設定頁, 使用者回到 Jiudge 時返回. */
    suspend fun openAllFilesSettings()

    /** 開啟 Jiudge 在系統設定中的應用程式資訊頁, 使用者回到 Jiudge 時返回. */
    suspend fun openAppSettings()

    /** 開啟解除電池用量限制的系統對話框, 使用者回到 Jiudge 時返回. */
    suspend fun openBatteryDialog()
}
