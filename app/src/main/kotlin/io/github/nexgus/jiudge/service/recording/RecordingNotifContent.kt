package io.github.nexgus.jiudge.service.recording

import androidx.annotation.DrawableRes
import io.github.nexgus.jiudge.R
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.distanceText
import io.github.nexgus.jiudge.ui.durationText

// 各強調色的淺色值 (UX 表 3-2). 通知不隨深淺色改變.
private const val ERROR_LIGHT = 0xFFBA1A1A.toInt()
private const val RECORD_LIGHT = 0xFFB90C55.toInt()

/** 錄製服務的兩種通知 (PIS 表 4-6). 每種最多顯示一則. */
internal enum class RecordingNotif(
    val id: Int,
    val channel: String,
) {
    RECORDING(2001, "recording"),
    ALERT(2002, "recording_alert"),
}

/** 錄製的通知上的 "繼續錄製" 鍵 (PIS §4.3.2). */
internal enum class ResumeKey {
    NONE,

    /** 直接送出繼續錄製的命令. */
    COMMAND,

    /** 開啟主 Activity 要求權限. */
    ACTIVITY,
}

/** 一則通知的內容 (PIS 表 6-3, UX 表 7-1). 內容相同時不必重新發出. */
internal data class RecordingNotifContent(
    val kind: RecordingNotif,
    val title: String,
    val text: String,
    @param:DrawableRes val icon: Int,
    val color: Int,
    val resumeKey: ResumeKey = ResumeKey.NONE,
)

/**
 * 錄製中與已暫停的常駐通知.
 *
 * 定位功能關閉必然收不到定位, 因此兩者同時存在時顯示前者.
 *
 * @param canResume 已取得精確定位與背景定位.
 */
internal fun recordingNotif(
    isPaused: Boolean,
    info: RecInfo,
    alerts: Set<RecAlert>,
    guidance: GuidanceState?,
    now: Long,
    canResume: Boolean,
): RecordingNotifContent {
    val elapsed = durationText(info.elapsedMs(now))
    val distance = distanceText(info.distanceM)
    if (isPaused) {
        return RecordingNotifContent(
            RecordingNotif.RECORDING,
            Messages.Recording.PAUSED,
            Messages.Recording.notification(elapsed, distance, null),
            R.drawable.ms_pause,
            RECORD_LIGHT,
            if (canResume) ResumeKey.COMMAND else ResumeKey.ACTIVITY,
        )
    }
    val noFix = alerts.firstNotNullOfOrNull { it as? RecAlert.NoFix }
    val text =
        when {
            RecAlert.LocationOff in alerts -> Messages.Recording.NOTIFICATION_LOCATION_OFF
            noFix != null -> Messages.Recording.notificationNoFix(noFix.minutes)
            else -> Messages.Recording.notification(elapsed, distance, guidance?.let(::guidanceText))
        }
    return RecordingNotifContent(
        RecordingNotif.RECORDING,
        Messages.Recording.RECORDING,
        text,
        // 錄製中為實心的圓點, 空心表示定位中 (UX §2.2).
        R.drawable.ms_fiber_manual_record_fill1,
        RECORD_LIGHT,
    )
}

private fun guidanceText(state: GuidanceState): String =
    if (state.arrived) Messages.Recording.ARRIVED else Messages.Recording.remaining(distanceText(state.remainingM))

internal fun alertNotif(alert: RecAlert) =
    RecordingNotifContent(
        RecordingNotif.ALERT,
        Messages.Recording.ALERT_TITLE,
        when (alert) {
            RecAlert.LocationOff -> Messages.Recording.ALERT_LOCATION_OFF
            is RecAlert.NoFix -> Messages.Recording.alertNoFix(alert.minutes)
            RecAlert.WriteFailed -> Messages.Recording.ALERT_WRITE_FAILED
        },
        R.drawable.ms_error,
        ERROR_LIGHT,
    )
