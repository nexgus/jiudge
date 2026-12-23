package io.github.nexgus.jiudge.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

private const val INTERVAL_MS = 1_000L

// 最小距離為 0, 使靜止時仍持續收到定位, 不致被判定為位置過舊.
private const val MIN_DISTANCE_M = 0f
private const val FIXES_BUFFER = 64

/**
 * 行程內唯一的定位來源 (PIS §4.2.8).
 *
 * [request] 與 [release] 不帶 context, 因此行程中須先呼叫過一次 [refreshPermissionState] 才會開始訂閱;
 * 在此之前提出的要求保留到那時生效. 函數可以在任何執行緒呼叫, 定位在主執行緒接收.
 */
object GpsSource {
    enum class Holder { MAP, RECORDING }

    private val holders = mutableSetOf<Holder>()
    private var appContext: Context? = null

    /** 已向系統訂閱的來源. 各來源用各自的接收者, 使增減一個來源不中斷另一個. */
    private val subscribed = mutableMapOf<String, LocationListener>()
    private var gnssRegistered = false

    private var current: TimedFix? = null
    private var lastReceivedMs: Long? = null

    private val mutableFix = MutableStateFlow<LocationFix?>(null)
    private val mutableFixes =
        MutableSharedFlow<LocationFix>(
            replay = 0,
            extraBufferCapacity = FIXES_BUFFER,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
    private val mutableFixStale = MutableStateFlow(true)
    private val mutableGnss = MutableStateFlow<GnssSummary?>(null)
    private val mutableServiceEnabled = MutableStateFlow(false)
    private val mutableFineGranted = MutableStateFlow(false)

    /** 地圖顯示用的現在位置. 停止訂閱後保留最後的值. */
    val fix: StateFlow<LocationFix?> = mutableFix.asStateFlow()

    /** 兩種來源的每一個定位, 依收到的順序. */
    val fixes: SharedFlow<LocationFix> = mutableFixes.asSharedFlow()
    val fixStale: StateFlow<Boolean> = mutableFixStale.asStateFlow()
    val gnss: StateFlow<GnssSummary?> = mutableGnss.asStateFlow()
    val serviceEnabled: StateFlow<Boolean> = mutableServiceEnabled.asStateFlow()
    val fineLocationGranted: StateFlow<Boolean> = mutableFineGranted.asStateFlow()

    private val handler by lazy { Handler(Looper.getMainLooper()) }
    private val becomeStale = Runnable { updateStale() }

    private val gnssCallback =
        object : GnssStatus.Callback() {
            override fun onSatelliteStatusChanged(status: GnssStatus) {
                synchronized(GpsSource) {
                    if (gnssRegistered) {
                        mutableGnss.value = summarizeGnss(status.satelliteCount, status::usedInFix, status::getCn0DbHz)
                    }
                }
            }

            override fun onStopped() {
                mutableGnss.value = null
            }
        }

    private val providersChanged =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) = refreshPermissionState(context)
        }

    @Synchronized
    fun request(holder: Holder) {
        if (holders.add(holder)) sync()
    }

    @Synchronized
    fun release(holder: Holder) {
        if (holders.remove(holder)) sync()
    }

    /** 權限或手機的定位功能改變後重新判斷, 必要時開始或取消訂閱. */
    @Synchronized
    fun refreshPermissionState(context: Context) {
        if (appContext == null) {
            val application = context.applicationContext
            appContext = application
            ContextCompat.registerReceiver(
                application,
                providersChanged,
                IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
        sync()
    }

    /** 使訂閱的內容符合持有者與權限, 只增減有差異的部分. */
    private fun sync() {
        val context = appContext ?: return
        val manager = context.getSystemService(LocationManager::class.java)
        val fine = isGranted(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = isGranted(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        mutableFineGranted.value = fine
        mutableServiceEnabled.value = LocationManagerCompat.isLocationEnabled(manager)

        val plan = subscriptionPlan(holders.isNotEmpty(), fine, coarse, manager.allProviders)
        (subscribed.keys - plan.providers).forEach { unsubscribe(manager, it) }
        (plan.providers - subscribed.keys).forEach { subscribe(manager, it) }
        if (plan.gnss && !gnssRegistered) registerGnss(manager)
        if (!plan.gnss && gnssRegistered) unregisterGnss(manager)
        if (!mutableServiceEnabled.value) mutableGnss.value = null
        // 計時器在裝置休眠時不前進, 因此每次重新判斷.
        updateStale()
    }

    private fun isGranted(
        context: Context,
        permission: String,
    ): Boolean = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    // 權限由呼叫端檢查. 檢查之後權限被收回或來源消失時, 系統拋出例外, 該來源保持未訂閱.
    @SuppressLint("MissingPermission")
    private fun subscribe(
        manager: LocationManager,
        provider: String,
    ) {
        val listener = Listener()
        try {
            manager.requestLocationUpdates(provider, INTERVAL_MS, MIN_DISTANCE_M, listener, Looper.getMainLooper())
            subscribed[provider] = listener
        } catch (_: SecurityException) {
        } catch (_: IllegalArgumentException) {
        }
    }

    private fun unsubscribe(
        manager: LocationManager,
        provider: String,
    ) {
        subscribed.remove(provider)?.let(manager::removeUpdates)
    }

    // 帶 Handler 的多載在 API 30 起標示為過時, 替代的多載在 minSdk 26 上不存在.
    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private fun registerGnss(manager: LocationManager) {
        gnssRegistered =
            try {
                manager.registerGnssStatusCallback(gnssCallback, handler)
            } catch (_: SecurityException) {
                false
            }
    }

    private fun unregisterGnss(manager: LocationManager) {
        manager.unregisterGnssStatusCallback(gnssCallback)
        gnssRegistered = false
        mutableGnss.value = null
    }

    @Synchronized
    private fun onLocation(location: Location) {
        val timed = TimedFix(toFix(location), location.elapsedRealtimeNanos / 1_000_000)
        mutableFixes.tryEmit(timed.fix)
        // 未被採用的定位同樣表示仍收得到定位.
        lastReceivedMs = maxOf(lastReceivedMs ?: timed.elapsedMs, timed.elapsedMs)
        if (replacesCurrent(current, timed)) {
            current = timed
            mutableFix.value = timed.fix
        }
        updateStale()
    }

    @Synchronized
    private fun updateStale() {
        handler.removeCallbacks(becomeStale)
        val remaining = freshForMs(lastReceivedMs, SystemClock.elapsedRealtime())
        mutableFixStale.value = remaining == 0L
        if (remaining > 0) handler.postDelayed(becomeStale, remaining)
    }

    private fun toFix(location: Location): LocationFix {
        val speed = if (location.hasSpeed()) location.speed else null
        return LocationFix(
            lat = location.latitude,
            lon = location.longitude,
            timeMs = location.time,
            fromGps = location.provider == LocationManager.GPS_PROVIDER,
            accuracyM = if (location.hasAccuracy()) location.accuracy else null,
            speedMps = speed,
            bearingDeg = movementBearing(if (location.hasBearing()) location.bearing else null, speed),
            altitudeM = if (location.hasAltitude()) location.altitude else null,
            verticalAccuracyM = if (location.hasVerticalAccuracy()) location.verticalAccuracyMeters else null,
        )
    }

    /** Android 10 以下的三個狀態函數沒有預設實作, 未覆寫時系統呼叫它們會使行程異常終止. */
    private class Listener : LocationListener {
        override fun onLocationChanged(location: Location) = onLocation(location)

        override fun onProviderEnabled(provider: String) = Unit

        override fun onProviderDisabled(provider: String) = Unit

        @Deprecated("Android 10 以下仍會呼叫.")
        override fun onStatusChanged(
            provider: String?,
            status: Int,
            extras: Bundle?,
        ) = Unit
    }
}
