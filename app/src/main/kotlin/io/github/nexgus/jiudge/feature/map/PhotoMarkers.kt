package io.github.nexgus.jiudge.feature.map

import android.graphics.Bitmap
import io.github.nexgus.jiudge.core.map.MapProjection
import io.github.nexgus.jiudge.core.overlay.MarkerSize
import io.github.nexgus.jiudge.core.overlay.PhotoGroup
import io.github.nexgus.jiudge.core.overlay.groupPhotos
import io.github.nexgus.jiudge.core.photos.AlbumPhoto
import io.github.nexgus.jiudge.core.photos.PhotoMark
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/** 照片標記點選範圍的邊長, dp (PIS §5.8). */
private const val HIT_DP = 48.0

/** 同時讀取的縮圖數, 限制解碼佔用的記憶體. */
private const val THUMBNAIL_READERS = 2

/**
 * 一條路線的照片.
 *
 * @property file 路線檔案的指稱, 本次錄製時為 null.
 * @property photos 在相簿中找到的照片, 依拍攝時刻排列.
 */
data class PhotoTrack(
    val file: String?,
    val photos: List<PhotoMark>,
)

/** 點選到的照片標記. [file] 為所屬的軌跡, 本次錄製時為 null. */
data class PhotoHit(
    val file: String?,
    val photos: List<PhotoMark>,
)

/**
 * 地圖上的照片標記: 依畫面距離合一, 讀取並保存縮圖, 判定點選 (PIS §5.4.4). 只在負責畫面的執行緒上呼叫.
 *
 * @param thumbnail 讀取邊長為指定像素的縮圖, 於 [io] 呼叫. 無法讀取時拋出例外.
 * @param onThumbnail 有縮圖讀取完成. 呼叫者須再次呼叫 [update] 取得含縮圖的結果並重繪.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PhotoMarkers(
    private val scope: CoroutineScope,
    private val thumbnail: (photo: AlbumPhoto, px: Int) -> Bitmap,
    private val onThumbnail: () -> Unit,
    private val io: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(THUMBNAIL_READERS),
) {
    /** 照片被改寫時修改時刻不同, 因此重新讀取. */
    private data class Key(
        val id: Long,
        val modifiedAt: Long,
    )

    /** 決定合一結果的條件. 平移不在其中. */
    private data class Layout(
        val tracks: List<PhotoTrack>,
        val zoom: Double,
        val rotation: Float,
        val density: Float,
        val tileSize: Int,
    )

    /** 讀取中的項目, 以物件識別區分同一張照片先後的讀取. */
    private class Slot {
        var image: Bitmap? = null
    }

    private val slots = mutableMapOf<Key, Slot>()
    private var layout: Layout? = null
    private var grouped: List<List<List<PhotoMark>>> = emptyList()
    private var result: List<List<PhotoGroup>>? = null
    private var px = 0

    /**
     * [tracks] 由下層到上層. 回傳各軌跡的標記, 順序同 [tracks], 供 PaintedPath.photos 使用.
     * 輸入的軌跡, 縮放, 旋轉與密度皆未改變且沒有新的縮圖時, 回傳同一個清單.
     *
     * 不在 [tracks] 中的照片, 其縮圖隨之捨棄.
     */
    fun update(
        tracks: List<PhotoTrack>,
        projection: MapProjection,
        density: Float,
    ): List<List<PhotoGroup>> {
        val size = (2 * MarkerSize.PHOTO_HALF * density).roundToInt()
        if (size != px) {
            px = size
            slots.clear()
            result = null
        }
        val next = Layout(tracks, projection.camera.zoom, projection.camera.rotation, density, projection.tileSize)
        if (next != layout) {
            layout = next
            grouped = tracks.map { groupPhotos(it.photos, projection, density) }
            result = null
            val present = tracks.flatMapTo(mutableSetOf()) { track -> track.photos.map { keyOf(it.album) } }
            slots.keys.retainAll(present)
        }
        return result ?: build().also { result = it }
    }

    /**
     * 畫面座標 ([x], [y]) 所點到的標記, 依最近一次 [update] 的合一結果與目前的 [projection].
     * 數個標記皆在範圍內時取中心最近者, 距離相同時取上層的軌跡.
     */
    fun hit(
        x: Double,
        y: Double,
        projection: MapProjection,
        density: Float,
    ): PhotoHit? {
        val reach = HIT_DP / 2 * density
        val tracks = layout?.tracks ?: return null
        var best: PhotoHit? = null
        var bestDistance = Double.MAX_VALUE
        tracks.zip(grouped).forEach { (track, groups) ->
            for (photos in groups) {
                val center = projection.toScreen(photos.first().at)
                val dx = center.x - x
                val dy = center.y - y
                val distance = hypot(dx, dy)
                if (abs(dx) <= reach && abs(dy) <= reach && distance <= bestDistance) {
                    best = PhotoHit(track.file, photos)
                    bestDistance = distance
                }
            }
        }
        return best
    }

    /** 捨棄全部的標記與縮圖. 讀取中的結果不再通知. */
    fun clear() {
        slots.clear()
        layout = null
        grouped = emptyList()
        result = null
    }

    private fun build(): List<List<PhotoGroup>> =
        grouped.map { groups -> groups.map { photos -> PhotoGroup(photos, imageOf(photos.first().album)) } }

    private fun keyOf(photo: AlbumPhoto) = Key(photo.id, photo.modifiedAt)

    /** 已讀取的縮圖. 尚未讀取時開始讀取並回傳 null. 無法讀取者不重試. */
    private fun imageOf(photo: AlbumPhoto): Bitmap? {
        val key = keyOf(photo)
        slots[key]?.let { return it.image }
        val slot = Slot()
        slots[key] = slot
        val size = px
        scope.launch {
            val image = withContext(io) { runCatching { thumbnail(photo, size) }.getOrNull() }
            // 讀取期間照片已移除或軌跡已移出地圖時, 結果捨棄.
            if (image != null && slots[key] === slot) {
                slot.image = image
                result = null
                onThumbnail()
            }
        }
        return slot.image
    }
}
