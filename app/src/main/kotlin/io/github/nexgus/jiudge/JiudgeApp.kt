package io.github.nexgus.jiudge

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.MediaScan
import io.github.nexgus.jiudge.core.storage.ProcessStartup
import org.mapsforge.map.android.graphics.AndroidGraphicFactory
import kotlin.concurrent.thread

/** 行程啟動時第一個執行的程式 (PIS §7.1 第 1 步). */
class JiudgeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // mapsforge 建立任何地圖檢視之前須先初始化圖形工廠.
        AndroidGraphicFactory.createInstance(this)
        AppPaths.init(this)
        MediaScan.init(this)
        createNotificationChannels()
        thread(name = "process-startup") { ProcessStartup.run(this) }
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java)
        LEGACY_CHANNELS.forEach(manager::deleteNotificationChannel)
        manager.createNotificationChannels(
            listOf(
                silentChannel("map_data_download", "地圖資料下載"),
                silentChannel("recording", "錄製狀態"),
                alertChannel("recording_alert", "錄製異常"),
                alertChannel("guidance_alert", "偏離路線"),
                NotificationChannel("guidance_back", "回到路線", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    setSound(null, null)
                    vibrationPattern = SHORT_VIBRATION
                },
                silentChannel("video_progress", "影片製作進度"),
                NotificationChannel("video_result", "影片製作結果", NotificationManager.IMPORTANCE_DEFAULT),
            ),
        )
    }

    private fun silentChannel(
        id: String,
        name: String,
    ) = NotificationChannel(id, name, NotificationManager.IMPORTANCE_LOW).apply {
        setSound(null, null)
        enableVibration(false)
    }

    /** 提示音為系統預設的通知音. */
    private fun alertChannel(
        id: String,
        name: String,
    ) = NotificationChannel(id, name, NotificationManager.IMPORTANCE_HIGH).apply { enableVibration(true) }

    private companion object {
        /** 先前版本的錄製通知的頻道. */
        val LEGACY_CHANNELS = listOf("recording_session", "recording_session_v2")

        /** 等待與震動的毫秒數. */
        val SHORT_VIBRATION = longArrayOf(0, 200)
    }
}
