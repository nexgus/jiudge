package io.github.nexgus.jiudge.app

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred

/** 以 [activity] 實作的 [PermissionPlatform]. 須在 [activity] 的 `onCreate` 中建立, 因為 launcher 須在啟動前登記. */
class AndroidPermissionPlatform(
    private val activity: ComponentActivity,
) : PermissionPlatform {
    private var permissionResult: CompletableDeferred<Unit>? = null
    private var returned: CompletableDeferred<Unit>? = null

    private val launcher =
        activity.registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            permissionResult?.complete(Unit)
            permissionResult = null
        }

    /** 主 Activity 進入 `onResume` 時呼叫, 表示使用者已自設定頁返回. */
    fun onResume() {
        returned?.complete(Unit)
        returned = null
    }

    override val sdkInt: Int get() = Build.VERSION.SDK_INT

    override fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED

    override fun shouldShowRationale(permission: String): Boolean =
        ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)

    @RequiresApi(Build.VERSION_CODES.R)
    override fun isAllFilesGranted(): Boolean = Environment.isExternalStorageManager()

    override fun areNotificationsEnabled(): Boolean = NotificationManagerCompat.from(activity).areNotificationsEnabled()

    override fun isBatteryUnrestricted(): Boolean =
        activity
            .getSystemService(PowerManager::class.java)
            .isIgnoringBatteryOptimizations(activity.packageName)

    override suspend fun requestPermissions(permissions: List<String>) {
        val result = CompletableDeferred<Unit>()
        permissionResult = result
        launcher.launch(permissions.toTypedArray())
        result.await()
    }

    @RequiresApi(Build.VERSION_CODES.R)
    override suspend fun openAllFilesSettings() {
        // 部分手機沒有單一 App 的設定頁, 改開列出全部 App 的設定頁.
        openAndAwaitReturn(
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, packageUri()),
            Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
        )
    }

    override suspend fun openAppSettings() {
        openAndAwaitReturn(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri()))
    }

    // Jiudge 不上架 Google Play, 不受該商店對此對話框的限制.
    @SuppressLint("BatteryLife")
    override suspend fun openBatteryDialog() {
        openAndAwaitReturn(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri()))
    }

    private fun packageUri(): Uri = Uri.fromParts("package", activity.packageName, null)

    /** 依序嘗試開啟 [intents], 開啟成功即等待使用者返回. 全部無法開啟時立即返回. */
    private suspend fun openAndAwaitReturn(vararg intents: Intent) {
        for (intent in intents) {
            val signal = CompletableDeferred<Unit>()
            returned = signal
            try {
                activity.startActivity(intent)
            } catch (_: ActivityNotFoundException) {
                returned = null
                continue
            }
            signal.await()
            return
        }
    }
}
