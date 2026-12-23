package io.github.nexgus.jiudge.core.places

/**
 * 剖面圖上的一個地點 (PIS §4.2.11).
 *
 * @property sample 最接近的取樣點的索引.
 * @property addedId 自行加入的地點的識別碼. 自動標示的地點為 null.
 * @property place 自動標示的地點. 自行加入的地點為 null.
 */
data class ProfileMark(
    val name: String,
    val sample: Int,
    val addedId: String?,
    val place: Place?,
)
