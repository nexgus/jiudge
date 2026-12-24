package io.github.nexgus.jiudge.core.places

/**
 * 剖面圖上的一個地點 (PIS §4.2.11).
 *
 * @property sample 最接近的取樣點的索引.
 */
data class ProfileMark(
    val sample: Int,
    val place: Place,
) {
    val name: String get() = place.name
}
