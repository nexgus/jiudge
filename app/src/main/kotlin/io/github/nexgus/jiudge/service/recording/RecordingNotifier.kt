package io.github.nexgus.jiudge.service.recording

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import io.github.nexgus.jiudge.ui.Messages

private const val MAIN_ACTIVITY = "io.github.nexgus.jiudge.MainActivity"

/**
 * 以 [RecordingNotifContent] 建立並發出通知. 可以在任何執行緒呼叫.
 *
 * @param resume "繼續錄製" 的 intent. 對象為錄製服務, action 另供主 Activity 使用 (PIS 表 4-5).
 */
internal class RecordingNotifier(
    private val context: Context,
    private val resume: Intent,
) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun show(content: RecordingNotifContent) = manager.notify(content.kind.id, build(content))

    fun cancel(kind: RecordingNotif) = manager.cancel(kind.id)

    fun build(content: RecordingNotifContent): Notification {
        val isOngoing = content.kind == RecordingNotif.RECORDING
        val builder =
            NotificationCompat
                .Builder(context, content.kind.channel)
                .setSmallIcon(content.icon)
                .setColor(content.color)
                .setContentTitle(content.title)
                .setContentText(content.text)
                .setContentIntent(openApp())
                .setOngoing(isOngoing)
                .setOnlyAlertOnce(isOngoing)
                .setAutoCancel(!isOngoing)
                // 錄製的通知持續更新, 發出的時刻沒有意義.
                .setShowWhen(!isOngoing)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        when (content.resumeKey) {
            ResumeKey.NONE -> Unit
            ResumeKey.COMMAND ->
                builder.addAction(0, Messages.Recording.RESUME, PendingIntent.getService(context, 0, resume, PendingIntent.FLAG_IMMUTABLE))
            ResumeKey.ACTIVITY -> builder.addAction(0, Messages.Recording.RESUME, activity(Intent(resume.action)))
        }
        return builder.build()
    }

    private fun openApp() = activity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER))

    private fun activity(intent: Intent): PendingIntent =
        PendingIntent.getActivity(context, 0, intent.setClassName(context, MAIN_ACTIVITY), PendingIntent.FLAG_IMMUTABLE)
}
