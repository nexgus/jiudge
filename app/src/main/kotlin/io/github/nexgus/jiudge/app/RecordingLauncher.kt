package io.github.nexgus.jiudge.app

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import io.github.nexgus.jiudge.service.recording.RecordingService

/** 錄製的通知要求主 Activity 取得權限後繼續錄製 (PIS §4.3.1). */
const val ACTION_RESUME_RECORDING = "io.github.nexgus.jiudge.action.RESUME_RECORDING"

/** 主 Activity 的各時機對錄製服務的操作 (PIS §4.1.2, §7.3). */
interface RecordingLauncher {
    /** 恢復上一個行程留下的錄製. 服務尚未成為前景服務時, 重試成為前景服務, 已是時重新發出通知. */
    fun recover()

    fun checkPhotos()

    /** 維持尚未成為前景服務的錄製服務. 重複以相同的值呼叫時沒有作用. */
    fun setBound(bound: Boolean)
}

class ServiceRecordingLauncher(
    private val context: Context,
) : RecordingLauncher {
    override fun recover() = RecordingService.recover(context)

    override fun checkPhotos() = RecordingService.checkPhotos(context)

    override fun setBound(bound: Boolean) {
        if (isBound == bound) return
        isBound = bound
        val app = context.applicationContext
        if (bound) {
            app.bindService(Intent(app, RecordingService::class.java), connection, Activity.BIND_AUTO_CREATE)
        } else {
            app.unbindService(connection)
        }
    }

    // 主 Activity 重建後綁定仍存在, 因此由整個行程共用.
    private companion object {
        var isBound = false

        val connection =
            object : ServiceConnection {
                override fun onServiceConnected(
                    name: ComponentName,
                    binder: IBinder,
                ) = Unit

                override fun onServiceDisconnected(name: ComponentName) = Unit
            }
    }
}
