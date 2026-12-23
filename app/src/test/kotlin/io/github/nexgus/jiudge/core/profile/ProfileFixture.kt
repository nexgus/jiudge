package io.github.nexgus.jiudge.core.profile

import io.github.nexgus.jiudge.core.elevation.Profile
import io.github.nexgus.jiudge.core.elevation.ProfileSample
import org.mapsforge.core.model.LatLong

/** 一個取樣點. 坡度以分級的代表值 [slopeDeg] 表示. */
internal fun sample(
    distanceM: Int,
    elevationM: Int?,
    slopeDeg: Int? = 0,
    elapsedMin: Int? = null,
) = ProfileSample(
    distanceM = distanceM.toDouble(),
    elapsedMs = elapsedMin?.let { it * 60_000L },
    timeMs = null,
    elevationM = elevationM?.toFloat(),
    slopeDeg = if (elevationM == null) null else slopeDeg?.toFloat(),
    at = LatLong(24.0, 121.0),
)

internal fun profile(
    vararg samples: ProfileSample,
    breaks: List<Int> = emptyList(),
) = Profile(samples.toList(), breaks)
