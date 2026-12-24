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

/** 完全排除艱難路線. */
private const val PROFILE = "hiking-mountain.brf"

/** 艱難路線與其他路相同. */
private const val ALL_PROFILE = "hiking-mountain-tough.brf"
private const val LOOKUPS = "lookups.dat"
private const val SEGMENT_SUFFIX = ".rd5"

/** 一段路線的全部計算共用的時限. */
private const val TIME_LIMIT_MS = 60_000L
private const val SNAP_OFFSET_M = 1.0
private const val METERS_PER_DEGREE = 111_320.0

/** 艱難路線上的一點與其他路相距在此以內時, 視為在其他路上. */
private const val SAME_PLACE_M = 12.0

private val NO_WAY = setOf(ErrorCode.NO_ROAD_NEARBY, ErrorCode.ROUTE_NOT_FOUND)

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
    private val awaitStartup: suspend () -> Unit,
    private val timeLimitMs: Long,
) {
    constructor() : this(::BRouterRun, { ProcessStartup.await() }, TIME_LIMIT_MS)

    private val mutex = Mutex()
    private val latest = AtomicReference<Job?>()

    /** 把 [p] 移到路網上最接近之處. 移動超過 [maxSnapM] 公尺時為 NO_ROAD_NEARBY. */
    suspend fun snap(
        p: LatLong,
        maxSnapM: Double,
    ): RouteResult =
        exclusive {
            val data = openData() ?: return@exclusive unreadable()
            val limit = TimeLimit(timeLimitMs)
            when (val result = compute(data, p, eastOf(p), ALL_PROFILE, limit)) {
                is Computed.Failed -> RouteResult.Failed(result.error)
                is Computed.Found -> {
                    val at = result.line.points.first()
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
     *
     * 只經過與加在艱難路線上的端點相連的那一段艱難路線. 不經過其他艱難路線即無法到達時為 ROUTE_TOUGH_ONLY.
     */
    suspend fun route(
        from: LatLong,
        to: LatLong,
        newPointMaxSnapM: Double?,
    ): RouteResult =
        exclusive {
            val data = openData() ?: return@exclusive unreadable()
            val limit = TimeLimit(timeLimitMs)
            val shortest =
                when (val result = compute(data, from, to, ALL_PROFILE, limit)) {
                    is Computed.Failed -> return@exclusive RouteResult.Failed(result.error)
                    is Computed.Found -> result.line
                }
            val moved = maxOf(GeoMath.distance(from, shortest.points.first()), GeoMath.distance(to, shortest.points.last()))
            if (newPointMaxSnapM != null && moved > newPointMaxSnapM) {
                return@exclusive RouteResult.Failed(ErrorCode.NO_ROAD_NEARBY)
            }
            avoidTough(data, shortest, limit)
        }

    /** 以不經過艱難路線的路線取代 [shortest] 中不屬於端點所在的艱難路線的部分. */
    private suspend fun avoidTough(
        data: RoutingData,
        shortest: RoadLine,
        limit: TimeLimit,
    ): RouteResult {
        val points = shortest.points
        val tough = shortest.tough
        if (true !in tough) return success(points)
        // 索引 start 之前與 end 之後為端點所在的艱難路線.
        var start = 0
        var end = points.lastIndex
        if (tough.first()) {
            when (val placed = isPlacedOnTough(data, points.first(), limit)) {
                is Placed.Failed -> return RouteResult.Failed(placed.error)
                Placed.Yes -> while (start < tough.size && tough[start]) start++
                Placed.No -> Unit
            }
        }
        if (tough.last()) {
            when (val placed = isPlacedOnTough(data, points.last(), limit)) {
                is Placed.Failed -> return RouteResult.Failed(placed.error)
                Placed.Yes -> while (end > 0 && tough[end - 1]) end--
                Placed.No -> Unit
            }
        }
        if (start >= end || true !in tough.subList(start, end)) return success(points)
        return when (val result = compute(data, points[start], points[end], PROFILE, limit)) {
            is Computed.Failed -> RouteResult.Failed(if (result.error in NO_WAY) ErrorCode.ROUTE_TOUGH_ONLY else result.error)
            is Computed.Found -> {
                val around = result.line.points
                val moved = maxOf(GeoMath.distance(points[start], around.first()), GeoMath.distance(points[end], around.last()))
                // 附近沒有相通的路時, BRouter 把端點移到遠處的路.
                if (moved > SAME_PLACE_M) {
                    RouteResult.Failed(ErrorCode.ROUTE_TOUGH_ONLY)
                } else {
                    success(points.subList(0, start + 1) + around + points.subList(end, points.size))
                }
            }
        }
    }

    private sealed interface Placed {
        data object Yes : Placed

        data object No : Placed

        class Failed(
            val error: ErrorCode,
        ) : Placed
    }

    /** 艱難路線上的端點 [p] 附近沒有其他的步道或道路, 因此是使用者加在艱難路線上的. */
    private suspend fun isPlacedOnTough(
        data: RoutingData,
        p: LatLong,
        limit: TimeLimit,
    ): Placed =
        when (val result = compute(data, p, eastOf(p), PROFILE, limit)) {
            is Computed.Found -> if (GeoMath.distance(p, result.line.points.first()) > SAME_PLACE_M) Placed.Yes else Placed.No
            is Computed.Failed -> if (result.error in NO_WAY) Placed.Yes else Placed.Failed(result.error)
        }

    /** 相接之處的同一點只留下一個. 兩端移到同一處時仍為兩點. */
    private fun success(points: List<LatLong>): RouteResult {
        val line = points.filterIndexed { i, p -> i == 0 || p != points[i - 1] }
        return RouteResult.Success(if (line.size == 1) line + line else line, line.last())
    }

    private fun eastOf(p: LatLong) =
        LatLong(p.latitude, p.longitude + SNAP_OFFSET_M / (METERS_PER_DEGREE * cos(Math.toRadians(p.latitude))))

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

    /** 自建立起 [limitMs] 毫秒的時限. */
    private class TimeLimit(
        private val limitMs: Long,
    ) {
        private val start = System.nanoTime()

        fun remainingMs() = limitMs - (System.nanoTime() - start) / 1_000_000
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

    private suspend fun unreadable(): RouteResult.Failed {
        withContext(Dispatchers.IO) { MapDataHealth.markUnreadable(MapDataManifest.ROUTING) }
        return RouteResult.Failed(ErrorCode.ROUTING_UNREADABLE)
    }

    /** 以一個設定檔計算一次的結果. */
    private sealed interface Computed {
        class Found(
            val line: RoadLine,
        ) : Computed

        class Failed(
            val error: ErrorCode,
        ) : Computed
    }

    private suspend fun compute(
        data: RoutingData,
        from: LatLong,
        to: LatLong,
        profileName: String,
        limit: TimeLimit,
    ): Computed {
        val profile = File(AppPaths.routingProfiles, profileName)
        // 設定檔與 lookups.dat 的複本缺少時, 重新下載路網資料無法解決, 因此不記錄.
        if (!withContext(Dispatchers.IO) { profile.isFile && copyLookups(data.lookups) }) {
            return Computed.Failed(ErrorCode.ROUTING_UNREADABLE)
        }
        val run =
            try {
                withContext(Dispatchers.Default) { createRun.create(from, to, profile, data.segmentDir) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 建立時只解析設定檔與 lookups.dat.
                return Computed.Failed(unreadable().error)
            }
        // BRouter 以 0 表示沒有時限.
        val remainingMs = limit.remainingMs()
        if (remainingMs <= 0) return Computed.Failed(ErrorCode.ROUTE_TIMEOUT)
        val start = System.nanoTime()
        val thrown = execute(run, remainingMs)
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        if (run.terminated) throw CancellationException("route computation terminated")
        val line = run.line
        val error = failureOf(run.errorMessage ?: thrown?.toString(), line != null, elapsedMs, remainingMs, data.segments)
        return when {
            error == ErrorCode.ROUTING_UNREADABLE -> Computed.Failed(unreadable().error)
            error != null -> Computed.Failed(error)
            // 沒有路線時 failureOf 必有錯誤代碼.
            else -> Computed.Found(line!!)
        }
    }

    /** 回傳計算拋出的例外. 呼叫者的協程被取消時中止計算, 並在計算結束後返回. */
    private suspend fun execute(
        run: RoutingRun,
        limitMs: Long,
    ): Throwable? =
        coroutineScope {
            val running = async(Dispatchers.Default) { runCatching { run.run(limitMs) }.exceptionOrNull() }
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
