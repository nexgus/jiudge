package io.github.nexgus.jiudge.feature.map

import android.content.Context
import io.github.nexgus.jiudge.core.location.GnssSummary
import io.github.nexgus.jiudge.core.location.GpsSource
import io.github.nexgus.jiudge.core.location.HeadingProvider
import io.github.nexgus.jiudge.core.location.LocationFix
import kotlinx.coroutines.flow.StateFlow

/** 地圖畫面使用的定位與手機朝向. 只在 [start] 與 [stop] 之間更新. */
internal interface MapDevice {
    val fix: StateFlow<LocationFix?>
    val fixStale: StateFlow<Boolean>
    val gnss: StateFlow<GnssSummary?>
    val serviceEnabled: StateFlow<Boolean>
    val hasCompass: Boolean
    val heading: StateFlow<Float?>
    val headingAccuracyDeg: StateFlow<Float?>

    fun start()

    fun stop()
}

internal class PhoneMapDevice(
    context: Context,
) : MapDevice {
    private val headings = HeadingProvider(context)

    override val fix get() = GpsSource.fix
    override val fixStale get() = GpsSource.fixStale
    override val gnss get() = GpsSource.gnss
    override val serviceEnabled get() = GpsSource.serviceEnabled
    override val hasCompass get() = headings.hasCompass
    override val heading get() = headings.heading
    override val headingAccuracyDeg get() = headings.headingAccuracyDeg

    override fun start() {
        GpsSource.request(GpsSource.Holder.MAP)
        headings.start()
    }

    override fun stop() {
        GpsSource.release(GpsSource.Holder.MAP)
        headings.stop()
    }
}
