package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.location.GnssSummary
import io.github.nexgus.jiudge.core.location.LocationFix
import io.github.nexgus.jiudge.core.location.SignalRating
import io.github.nexgus.jiudge.core.location.rating
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.metersText
import kotlin.math.roundToInt

/** "定位資訊" 對話框中座標以外的一列. [rating] 為訊號的等級, 只用於平均訊號強度. */
internal data class LocationInfoRow(
    val label: String,
    val value: String,
    val rating: SignalRating? = null,
)

/**
 * "定位資訊" 對話框中座標以外的各列 (PES §4.2).
 *
 * @param demElevationM 高程資料中現在位置的海拔.
 */
internal fun locationInfoRows(
    fix: LocationFix,
    isStale: Boolean,
    isServiceEnabled: Boolean,
    gnss: GnssSummary?,
    demElevationM: Float?,
): List<LocationInfoRow> {
    val text = Messages.Location
    val status =
        when {
            !isServiceEnabled -> text.STATUS_SERVICE_OFF
            isStale -> text.STATUS_STALE
            fix.fromGps -> text.STATUS_SATELLITE
            else -> text.STATUS_NETWORK
        }
    // 位置過舊時, 最後一次定位的精度與速度已不代表目前的情形.
    val current = fix.takeIf { isServiceEnabled && !isStale }
    return buildList {
        demElevationM?.let { add(LocationInfoRow(text.ELEVATION_DEM, metersText(it))) }
        fix.altitudeM?.let { add(LocationInfoRow(text.ELEVATION_GNSS, metersText(it))) }
        if (isEmpty()) add(LocationInfoRow(Messages.Coordinate.ELEVATION, Messages.Common.NO_DATA))
        add(LocationInfoRow(text.STATUS, status))
        add(LocationInfoRow(text.SATELLITES, gnss?.let { "${it.used}／${it.visible}" } ?: Messages.Common.NO_DATA))
        val signal = gnss?.averageCn0?.let { "${it.roundToInt()} dB-Hz" } ?: Messages.Common.NO_DATA
        add(LocationInfoRow(text.SIGNAL, signal, gnss?.rating))
        add(LocationInfoRow(text.HORIZONTAL_ACCURACY, metersText(current?.accuracyM)))
        add(LocationInfoRow(text.VERTICAL_ACCURACY, metersText(current?.verticalAccuracyM)))
        add(LocationInfoRow(text.SPEED, speedText(current?.speedMps)))
    }
}
