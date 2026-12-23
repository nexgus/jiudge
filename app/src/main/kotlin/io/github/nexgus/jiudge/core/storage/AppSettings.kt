package io.github.nexgus.jiudge.core.storage

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import org.json.JSONException
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode

/** 以 [key] 保存的列舉值. */
interface SettingValue {
    val key: String
}

/** 地圖方向的模式. */
enum class MapOrientation(
    override val key: String,
) : SettingValue {
    NORTH_UP("north_up"),
    HEADING_UP("heading_up"),
}

/** 畫面方向. */
enum class ScreenOrientation(
    override val key: String,
) : SettingValue {
    AUTO("auto"),
    PORTRAIT("portrait"),
    LANDSCAPE("landscape"),
}

/** 檔案管理畫面的排序, 依加入時間或依活動日期. */
enum class ManagerSort(
    override val key: String,
) : SettingValue {
    ADDED("added"),
    ACTIVITY("activity"),
}

/** 錄製軌跡的統計畫面的橫軸. */
enum class StatsAxis(
    override val key: String,
) : SettingValue {
    DISTANCE("distance"),
    TIME("time"),
}

/**
 * 設定項 (PIS §2.7) 與待告知的結果 (PIS §2.11) 的讀寫.
 *
 * 保存的值不在值域內, 或型別不符時, 讀取的結果為預設值.
 */
class AppSettings internal constructor(
    private val prefs: SharedPreferences,
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE),
    )

    /** 上次結束時地圖中心的緯度. 沒有紀錄時為 null. */
    var mapLat: Double?
        get() = decimal("map_lat", -90.0..90.0)
        set(value) = putDecimal("map_lat", value)

    /** 上次結束時地圖中心的經度. 沒有紀錄時為 null. */
    var mapLon: Double?
        get() = decimal("map_lon", -180.0..180.0)
        set(value) = putDecimal("map_lon", value)

    /** 上次結束時的縮放等級. 沒有紀錄時為 null. */
    var mapZoom: Double?
        get() = decimal("map_zoom", 0.0..MAX_ZOOM)
        set(value) = putDecimal("map_zoom", value)

    var mapOrientation: MapOrientation
        get() = choice("map_orientation", MapOrientation.NORTH_UP)
        set(value) = putString("map_orientation", value.key)

    var showSlope: Boolean
        get() = boolean("show_slope", false)
        set(value) = putBoolean("show_slope", value)

    var showDistanceMarkers: Boolean
        get() = boolean("show_distance_markers", true)
        set(value) = putBoolean("show_distance_markers", value)

    var showPhotoMarkers: Boolean
        get() = boolean("show_photo_markers", false)
        set(value) = putBoolean("show_photo_markers", value)

    var screenOrientation: ScreenOrientation
        get() = choice("screen_orientation", ScreenOrientation.AUTO)
        set(value) = putString("screen_orientation", value.key)

    /** 錄製時螢幕保持開啟. */
    var keepScreenOn: Boolean
        get() = boolean("keep_screen_on", false)
        set(value) = putBoolean("keep_screen_on", value)

    /** 檔案管理畫面最後選擇的分頁. */
    var managerKind: PathKind
        get() = string("manager_kind").let { stored -> PathKind.entries.firstOrNull { it.name == stored } } ?: PathKind.TRACK
        set(value) = putString("manager_kind", value.name)

    var managerSort: ManagerSort
        get() = choice("manager_sort", ManagerSort.ADDED)
        set(value) = putString("manager_sort", value.key)

    var statsAxis: StatsAxis
        get() = choice("stats_axis", StatsAxis.DISTANCE)
        set(value) = putString("stats_axis", value.key)

    /** 導引的 "偏離時提醒". */
    var deviationAlert: Boolean
        get() = boolean("deviation_alert", true)
        set(value) = putBoolean("deviation_alert", value)

    var hintSlopeShown: Boolean
        get() = boolean("hint_slope_shown", false)
        set(value) = putBoolean("hint_slope_shown", value)

    var hintHideButtonsShown: Boolean
        get() = boolean("hint_hide_buttons_shown", false)
        set(value) = putBoolean("hint_hide_buttons_shown", value)

    var preflightAutoShown: Boolean
        get() = boolean("preflight_auto_shown", false)
        set(value) = putBoolean("preflight_auto_shown", value)

    /** 已以系統的對話框要求過的權限的名稱. */
    var permAsked: Set<String>
        // 系統回傳的集合不可修改, 且可能隨之後的寫入改變, 因此回傳複本.
        get() = read { prefs.getStringSet("perm_asked", null)?.toSet() }.orEmpty()
        set(value) = prefs.edit().putStringSet("perm_asked", value.toSet()).apply()

    /** 未能加入的照片數加 1, 並記錄最近一次的原因. */
    fun addPhotoFailure(reason: ErrorCode) =
        synchronized(PHOTO_LOCK) {
            commit {
                putInt(KEY_PHOTO_COUNT, photoFailedCount() + 1)
                putString(KEY_PHOTO_REASON, reason.name)
            }
        }

    /** 讀出尚未告知的未能加入的照片數與最近一次的原因, 並歸零. */
    fun takePhotoFailures(): Pair<Int, ErrorCode?> =
        synchronized(PHOTO_LOCK) {
            val count = photoFailedCount()
            if (count == 0) return 0 to null
            val reason = ErrorCode.fromName(string(KEY_PHOTO_REASON))
            commit {
                remove(KEY_PHOTO_COUNT)
                remove(KEY_PHOTO_REASON)
            }
            count to reason
        }

    /** 製作中的錄製軌跡的檔名. 沒有製作中的影片時為空字串. */
    val videoActive: String get() = string(KEY_VIDEO_ACTIVE).orEmpty()

    /** 尚未告知的影片製作結果. 沒有時為 null. */
    val videoResult: VideoResult? get() = string(KEY_VIDEO_RESULT)?.let(::parseVideoResult)

    /** 記錄錄製軌跡 [file] 的影片開始製作. 須早於建立任何暫存. */
    fun beginVideo(file: String) = commit { putString(KEY_VIDEO_ACTIVE, file) }

    /** 記錄製作結束. [result] 為 null 表示取消, 這時不改變尚未告知的結果. */
    fun endVideo(result: VideoResult?) =
        commit {
            if (result != null) putString(KEY_VIDEO_RESULT, toJson(result))
            remove(KEY_VIDEO_ACTIVE)
        }

    /** 結果已告知使用者. */
    fun clearVideoResult() = commit { remove(KEY_VIDEO_RESULT) }

    /** 上一個行程在製作途中被結束時, 記為失敗. 只在行程啟動時呼叫. */
    internal fun failInterruptedVideo() {
        if (videoActive.isNotEmpty()) endVideo(VideoResult.Failed(ErrorCode.INTERRUPTED))
    }

    private fun photoFailedCount(): Int = (read { prefs.getInt(KEY_PHOTO_COUNT, 0) } ?: 0).coerceAtLeast(0)

    private fun toJson(result: VideoResult): String {
        val json = JSONObject().put("v", 1)
        when (result) {
            is VideoResult.Done -> json.put("file", result.file)
            is VideoResult.Failed -> json.put("error", result.error.name)
        }
        return json.toString()
    }

    private fun parseVideoResult(text: String): VideoResult? =
        try {
            val json = JSONObject(text)
            when {
                json.getInt("v") != 1 -> null
                json.has("file") -> VideoResult.Done(json.getString("file"))
                else -> ErrorCode.fromName(json.getString("error"))?.let { VideoResult.Failed(it) }
            }
        } catch (_: JSONException) {
            null
        }

    /** 保存的型別不符時為 null. */
    private fun <T> read(block: () -> T?): T? =
        try {
            block()
        } catch (_: ClassCastException) {
            null
        }

    private fun string(key: String): String? = read { prefs.getString(key, null) }

    private fun boolean(
        key: String,
        default: Boolean,
    ): Boolean = read { prefs.getBoolean(key, default) } ?: default

    private inline fun <reified T> choice(
        key: String,
        default: T,
    ): T where T : Enum<T>, T : SettingValue {
        val stored = string(key)
        return enumValues<T>().firstOrNull { it.key == stored } ?: default
    }

    private fun decimal(
        key: String,
        range: ClosedFloatingPointRange<Double>,
    ): Double? = string(key)?.toDoubleOrNull()?.takeIf { it in range }

    private fun putBoolean(
        key: String,
        value: Boolean,
    ) = prefs.edit().putBoolean(key, value).apply()

    private fun putString(
        key: String,
        value: String,
    ) = prefs.edit().putString(key, value).apply()

    /** 四捨五入至小數 7 位後寫入. null 或不是有限的數值時移除該鍵. */
    private fun putDecimal(
        key: String,
        value: Double?,
    ) {
        val text =
            value?.takeIf { it.isFinite() }?.let {
                BigDecimal(
                    it,
                ).setScale(7, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
            }
        prefs.edit().putString(key, text).apply()
    }

    /** 立即寫入儲存裝置. 用於行程隨時可能被結束, 而結果不得遺失的鍵. */
    @SuppressLint("ApplySharedPref")
    private fun commit(change: SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(change).commit()
    }

    companion object {
        /** 與先前版本相同, 使更新安裝後各項設定維持不變. */
        internal const val FILE_NAME = "display_prefs"

        private const val KEY_PHOTO_COUNT = "photo_failed_count"
        private const val KEY_PHOTO_REASON = "photo_failed_reason"
        private const val KEY_VIDEO_ACTIVE = "video_active"
        private const val KEY_VIDEO_RESULT = "video_result"
        private const val MAX_ZOOM = 30.0

        /** 錄製服務與主 Activity 各有自己的實例, 因此鎖由全部的實例共用. */
        private val PHOTO_LOCK = Any()
    }
}
