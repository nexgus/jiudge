package io.github.nexgus.jiudge.core.overlay

import org.mapsforge.core.model.LatLong
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot

/** 沿線相距大於判定距離的此倍數, 才是另一次經過. */
private const val MIN_SEPARATION = 6

/** 沿線短於判定距離的此倍數的段併入前一段. */
private const val MIN_RUN = 3

/**
 * 次數相同的一段, 位於部分 [part] 沿畫出的線 [from] 至 [to] 處.
 *
 * @property first 第一點的索引.
 * @property last 最後一點的索引. 與下一段的第一點相同, 使兩段相連.
 * @property pass 第幾次經過, 自 1 起算.
 */
internal class PassRun(
    val part: Int,
    val first: Int,
    val last: Int,
    val from: Double,
    val to: Double,
    val pass: Int,
)

/**
 * 以方格索引畫出的線的各點, 判定各點是第幾次經過同一處 (PIS §5.9).
 *
 * 內容隨 [update] 改變, 不可由多個執行緒同時使用.
 */
internal class PassIndex {
    private val heads = HashMap<Long, Int>()

    // 同一方格中的前一點, 沒有時為 -1.
    private var next = IntArray(0)
    private var passes = IntArray(0)
    private var count = 0
    private var shape: PathShape? = null

    private fun cell(value: Double) = floor(value / shape!!.sampling.reach).toLong()

    private fun key(
        cellX: Long,
        cellY: Long,
    ) = (cellX shl 32) xor (cellY and 0xFFFFFFFFL)

    /** 改為索引 [to]. 前 [kept] 點與先前的內容相同. 回傳依 [MIN_RUN] 合併後的各段. */
    fun update(
        to: PathShape,
        kept: Int,
    ): List<PassRun> {
        shape?.let { old ->
            for (i in count - 1 downTo kept) {
                val key = key(cell(old.x[i]), cell(old.y[i]))
                if (next[i] < 0) heads.remove(key) else heads[key] = next[i]
            }
        }
        shape = to
        next = next.copyOf(to.size)
        passes = passes.copyOf(to.size)
        val reach = to.sampling.reach
        for (i in kept until to.size) {
            var earlier = 0
            forNear(to.x[i], to.y[i]) { j ->
                if (passes[j] > earlier &&
                    to.length[i] - to.length[j] > MIN_SEPARATION * reach &&
                    hypot(to.x[j] - to.x[i], to.y[j] - to.y[i]) <= reach
                ) {
                    earlier = passes[j]
                }
            }
            passes[i] = earlier + 1
            val key = key(cell(to.x[i]), cell(to.y[i]))
            next[i] = heads.put(key, i) ?: -1
        }
        count = to.size
        return (0 until to.partCount).flatMap { runsOf(to, it) }
    }

    /** ([x], [y]) 所在與相鄰的方格中的各點. 判定距離以內的點皆在其中. */
    inline fun forNear(
        x: Double,
        y: Double,
        action: (Int) -> Unit,
    ) {
        val cellX = cell(x)
        val cellY = cell(y)
        for (dx in -1L..1L) {
            for (dy in -1L..1L) {
                var i = heads[key(cellX + dx, cellY + dy)] ?: -1
                while (i >= 0) {
                    action(i)
                    i = next[i]
                }
            }
        }
    }

    private fun runsOf(
        shape: PathShape,
        part: Int,
    ): List<PassRun> {
        val end = shape.starts[part + 1]
        val firsts = mutableListOf(shape.starts[part])
        val merged = mutableListOf(passes[firsts[0]])
        var i = firsts[0]
        while (i < end) {
            var stop = i + 1
            while (stop < end && passes[stop] == passes[i]) stop++
            val isShort = shape.length[stop - 1] - shape.length[i] < MIN_RUN * shape.sampling.reach
            if (i > firsts[0] && passes[i] != merged.last() && !isShort) {
                firsts += if (passes[i] > merged.last()) turnBefore(shape, i, firsts.last()) else i
                merged += passes[i]
            }
            i = stop
        }
        return firsts.indices.map { k ->
            val last = firsts.getOrElse(k + 1) { end - 1 }
            PassRun(part, firsts[k], last, shape.length[firsts[k]], shape.length[last], merged[k])
        }
    }

    /**
     * 由原路折返而使次數增加時, 回傳折返的點, 否則回傳 [at]. [at] 為判定為另一次經過的第一點, [after] 為前一段的第一點.
     *
     * 折返處的前後沿線太近, 逐點判定時仍為同一次經過. 由 [at] 往回, 並由它先前經過的同一處往前, 兩者沿途相鄰而會合之處即折返的點.
     */
    private fun turnBefore(
        shape: PathShape,
        at: Int,
        after: Int,
    ): Int {
        val reach = shape.sampling.reach

        fun gap(
            i: Int,
            j: Int,
        ) = hypot(shape.x[i] - shape.x[j], shape.y[i] - shape.y[j])
        var out = -1
        forNear(shape.x[at], shape.y[at]) { j ->
            if (j in (out + 1)..<at && isAnotherPass(shape.length[at] - shape.length[j], reach) && gap(at, j) <= reach) out = j
        }
        if (out <= after) return at
        var back = at
        while (back - out > 1) {
            val both = gap(out + 1, back - 1)
            val outOnly = gap(out + 1, back)
            val backOnly = gap(out, back - 1)
            if (minOf(both, outOnly, backOnly) > reach) return at
            if (both <= outOnly && both <= backOnly) {
                out++
                back--
            } else if (outOnly <= backOnly) {
                out++
            } else {
                back--
            }
        }
        return back
    }
}

/**
 * 路線卡的 "切換去回程" 可以切換的次數, 即經過同一處的最大次數. 為 1 時沒有重複經過, 不顯示此鍵.
 * 以 15 m 判定, 不隨縮放改變 (PIS §5.9). 不可在主執行緒呼叫.
 */
fun countPasses(parts: List<List<LatLong>>): Int {
    val first = parts.firstOrNull { it.isNotEmpty() }?.first() ?: return 1
    val shape = PathShape.of(PathLine.of(parts), Sampling.onGround(first.latitude))
    return PassIndex().update(shape, 0).maxOf { it.pass }
}

/** 次數 [pass] 的上下順序, 大者在上. [topPass] 為最上層的次數, 其餘以次數小者在上. 為 0 時一律以次數大者在上. */
internal fun passRank(
    pass: Int,
    topPass: Int,
): Int =
    when (topPass) {
        0 -> pass
        pass -> Int.MAX_VALUE
        else -> -pass
    }

/** 沿線 [distance] 是否足以視為另一次經過. */
internal fun isAnotherPass(
    distance: Double,
    reach: Double,
): Boolean = abs(distance) > MIN_SEPARATION * reach
