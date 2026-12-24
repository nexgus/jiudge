package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.map.MapCamera

/**
 * 錄製中, 看得到現在位置時使它留在畫面上的判定 (PIS §5.15). 只決定是否移動, 不操作地圖.
 */
internal class LocationFollow {
    /** 上次判定時地圖的位置. 尚未判定時為 null. */
    private var camera: MapCamera? = null
    private var wasVisible = false

    /** 地圖移動後, 現在位置即在邊緣附近, 且之後沒有離開. */
    private var wasNearEdge = false

    /** 不沿用先前的判定, 供開始與繼續錄製時使用. */
    fun reset() {
        camera = null
    }

    /**
     * 記住目前的情形而不移動地圖.
     *
     * @param isNearEdge 看不到現在位置時為 true, 使它進入可見範圍後, 離開過邊緣附近才會再次移動地圖.
     */
    fun remember(
        camera: MapCamera,
        isVisible: Boolean,
        isNearEdge: Boolean,
    ) {
        this.camera = camera
        wasVisible = isVisible
        wasNearEdge = isNearEdge
    }

    /**
     * 地圖以現在位置為軸心旋轉為 [camera]. 旋轉不改變現在位置在畫面上的位置, 因此其餘兩項留待判定.
     * 旋轉期間收到的定位不會遺漏.
     */
    fun rotated(camera: MapCamera) {
        if (this.camera != null) this.camera = camera
    }

    /** 判定一次. 為 true 時須把現在位置移到定位鍵的目的位置, 完成後呼叫 [remember]. */
    fun judge(
        camera: MapCamera,
        isVisible: Boolean,
        isNearEdge: Boolean,
    ): Boolean {
        if (camera != this.camera) {
            remember(camera, isVisible, isNearEdge)
            return false
        }
        if (wasVisible && (!isVisible || isNearEdge && !wasNearEdge)) return true
        wasVisible = isVisible
        if (!isNearEdge) wasNearEdge = false
        return false
    }
}
