package io.github.nexgus.jiudge.core.routing

import io.github.nexgus.jiudge.core.geo.GeoMath
import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.MapDataHealth
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import io.github.nexgus.jiudge.core.storage.ProcessStartup
import io.github.nexgus.jiudge.core.storage.SafeWrite
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.mapsforge.core.model.LatLong
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.cos

private const val PROFILE = "hiking-mountain.brf"
private const val TOUGH_PROFILE = "hiking-mountain-tough.brf"
private const val LOOKUPS = "lookups.dat"
private const val SEGMENT_SUFFIX = ".rd5"
private const val TIME_LIMIT_MS = 60_000L
private const val SNAP_OFFSET_M = 1.0
private const val METERS_PER_DEGREE = 111_320.0

/** 路線計算的結果 (PIS §4.2.4). */
sealed interface RouteResult {
    /**
     * @property points 路網上的路線, 由起端到終端. [RouteCalculator.snap] 的結果只有移入後的一點,
     * [RouteCalculator.route] 的結果至少兩點.
     * @property snappedTo [points] 的最後一點. 新的點在起端時, 移入後的位置為 [points] 的第一點.
     */
    data class Success(
        val points: List<LatLong>,
        val snappedTo: LatLong,
    ) : RouteResult

    data class Failed(
        val error: ErrorCode,
    ) : RouteResult
}

/**
 * 以 BRouter 沿步道與道路計算路線 (PIS §4.2.4, §5.3).
 *
 * 同一個物件同時只執行一段計算, 新的呼叫使前一段以 [CancellationException] 結束.
 */
class RouteCalculator internal constructor(
    private val createRun: RoutingRunFactory,
    private val isOnToughPath: (LatLong) -> Boolean,
    private val awaitStartup: suspend () -> Unit,
    private val timeLimitMs: Long,
) {
    constructor() : this(::BRouterRun, ToughPathDetector::isOnToughPath, { ProcessStartup.await() }, TIME_LIMIT_MS)

    private val mutex = Mutex()
    private val latest = AtomicReference<Job?>()

    /** 把 [p] 移到路網上最接近之處. 移動超過 [maxSnapM] 公尺時為 NO_ROAD_NEARBY. */
    suspend fun snap(
        p: LatLong,
        maxSnapM: Double,
    ): RouteResult =
        exclusive {
            val east = SNAP_OFFSET_M / (METERS_PER_DEGREE * cos(Math.toRadians(p.latitude)))
            val data = openData() ?: return@exclusive unreadable()
            when (val result = compute(data, p, LatLong(p.latitude, p.longitude + east), PROFILE)) {
                is RouteResult.Failed -> result
                is RouteResult.Success -> {
                    val at = result.points.first()
                    if (GeoMath.distance(p, at) > maxSnapM) {
                        RouteResult.Failed(ErrorCode.NO_ROAD_NEARBY)
                    } else {
                        RouteResult.Success(listOf(at), at)
                    }
                }
            }
        }

    /**
     * 計算 [from] 到 [to] 的一段路線. [newPointMaxSnapM] 不為 null 時, 任一端移入路網超過該距離即為
     * NO_ROAD_NEARBY; 已在路網上的一端幾乎不移動, 因此不需指明哪一端是新點.
     */
    suspend fun route(
        from: LatLong,
        to: LatLong,
        newPointMaxSnapM: Double?,
    ): RouteResult =
        exclusive {
            val data = openData() ?: return@exclusive unreadable()
            val tough = withContext(Dispatchers.IO) { isOnToughPath(from) || isOnToughPath(to) }
            var result = compute(data, from, to, if (tough) TOUGH_PROFILE else PROFILE)
            // 新點可能放在離路較遠之處, 移入之後才落在艱難路線上.
            if (!tough && newPointMaxSnapM != null && result is RouteResult.Success) {
                val ends = listOf(result.points.first(), result.points.last())
                if (withContext(Dispatchers.IO) { ends.any(isOnToughPath) }) {
                    result = compute(data, from, to, TOUGH_PROFILE)
                }
            }
            val found = result as? RouteResult.Success ?: return@exclusive result
            val moved = maxOf(GeoMath.distance(from, found.points.first()), GeoMath.distance(to, found.points.last()))
            if (newPointMaxSnapM != null && moved > newPointMaxSnapM) {
                return@exclusive RouteResult.Failed(ErrorCode.NO_ROAD_NEARBY)
            }
            // 兩端移到同一處時 BRouter 只回傳一點.
            if (found.points.size == 1) found.copy(points = found.points + found.points) else found
        }

    private suspend fun <T> exclusive(block: suspend () -> T): T =
        coroutineScope {
            val work =
                async(start = CoroutineStart.LAZY) {
                    mutex.withLock {
                        awaitStartup()
                        block()
                    }
                }
            latest.getAndSet(work)?.cancel()
            work.await()
        }

    private class RoutingData(
        val segmentDir: File,
        val segments: Set<String>,
        val lookups: File,
    )

    /** 地圖資料清單中的路網資料. 清單沒有它, 或任一檔案不存在或大小不符時為 null. */
    private suspend fun openData(): RoutingData? =
        withContext(Dispatchers.IO) {
            val item = MapDataManifest.current()?.item(MapDataManifest.ROUTING) ?: return@withContext null
            val dir = AppPaths.resolve(item.dir)
            val files = item.files.map { File(dir, it.path) to it.size }
            if (files.any { (file, size) -> !file.isFile || file.length() != size }) return@withContext null
            val segments = files.map { it.first }.filter { it.name.endsWith(SEGMENT_SUFFIX) }
            val lookups = files.map { it.first }.firstOrNull { it.name == LOOKUPS }
            if (segments.isEmpty() || lookups == null) return@withContext null
            RoutingData(segments.first().parentFile!!, segments.mapTo(mutableSetOf()) { it.name }, lookups)
        }

    private suspend fun unreadable(): RouteResult {
        withContext(Dispatchers.IO) { MapDataHealth.markUnreadable(MapDataManifest.ROUTING) }
        return RouteResult.Failed(ErrorCode.ROUTING_UNREADABLE)
    }

    private suspend fun compute(
        data: RoutingData,
        from: LatLong,
        to: LatLong,
        profileName: String,
    ): RouteResult {
        val profile = File(AppPaths.routingProfiles, profileName)
        // 設定檔與 lookups.dat 的複本缺少時, 重新下載路網資料無法解決, 因此不記錄.
        if (!withContext(Dispatchers.IO) { profile.isFile && copyLookups(data.lookups) }) {
            return RouteResult.Failed(ErrorCode.ROUTING_UNREADABLE)
        }
        val run =
            try {
                withContext(Dispatchers.Default) { createRun.create(from, to, profile, data.segmentDir) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 建立時只解析設定檔與 lookups.dat.
                return unreadable()
            }
        val start = System.nanoTime()
        val thrown = execute(run)
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        if (run.terminated) throw CancellationException("route computation terminated")
        val points = run.points
        val error =
            failureOf(run.errorMessage ?: thrown?.toString(), points.isNotEmpty(), elapsedMs, timeLimitMs, data.segments)
        return when (error) {
            null -> RouteResult.Success(points, points.last())
            ErrorCode.ROUTING_UNREADABLE -> unreadable()
            else -> RouteResult.Failed(error)
        }
    }

    /** 回傳計算拋出的例外. 呼叫者的協程被取消時中止計算, 並在計算結束後返回. */
    private suspend fun execute(run: RoutingRun): Throwable? =
        coroutineScope {
            val running = async(Dispatchers.Default) { runCatching { run.run(timeLimitMs) }.exceptionOrNull() }
            try {
                running.await()
            } catch (e: CancellationException) {
                run.terminate()
                throw e
            }
        }

    private fun copyLookups(source: File): Boolean {
        val target = File(AppPaths.routingProfiles, LOOKUPS)
        if (target.isFile && target.length() == source.length()) return true
        return try {
            SafeWrite.write(target) { out -> source.inputStream().use { it.copyTo(out) } }
            true
        } catch (_: IOException) {
            false
        }
    }
}
