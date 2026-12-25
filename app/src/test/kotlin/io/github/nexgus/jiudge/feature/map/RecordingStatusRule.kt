package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.paths.TrackPoint
import io.github.nexgus.jiudge.service.recording.RecInfo
import io.github.nexgus.jiudge.service.recording.RecState
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import org.junit.rules.ExternalResource

/** 使共享的 [RecordingStatus] 於每個測試前後皆為未錄製. */
internal class RecordingStatusRule : ExternalResource() {
    override fun before() = reset()

    override fun after() = reset()

    private fun reset() =
        with(RecordingStatus) {
            mutableState.value = RecState.IDLE
            mutableForeground.value = false
            mutableRecoveryChecked.value = false
            mutableName.value = ""
            mutableSourceFile.value = null
            mutableParts.value = emptyList()
            mutableEnds.value = emptyList()
            mutableSourcePoints.value = 0
            mutableProvisional.value = null
            mutableAccuracyM.value = null
            mutableIsLocating.value = false
            mutableInfo.value = RecInfo()
            mutablePhotos.value = emptyList()
            mutablePhotoEdit.value = null
            mutableAlerts.value = emptySet()
            mutableRecovered.value = null
            mutableIsJournalBroken.value = false
            mutableOutcome.value = null
        }
}

/** 由 (緯度, 經度) 建立的一個錄製區段, 相鄰兩點間隔 1 秒. */
internal fun section(vararg at: Pair<Double, Double>): List<TrackPoint> =
    at.mapIndexed { i, (lat, lon) ->
        TrackPoint(
            lat,
            lon,
            timeMs =
                i * 1000L,
        )
    }
