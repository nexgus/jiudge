package io.github.nexgus.jiudge.core.map

import android.graphics.Canvas

/** 疊在地圖上, 以畫面座標繪製的內容. */
fun interface MapOverlay {
    /**
     * 畫到地圖檢視的 [canvas], 座標與檢視相同, 沒有隨地圖旋轉或縮放. 地圖每次移動皆在主執行緒呼叫.
     * 內容改變時以 [RudyMapView.invalidate] 要求重繪.
     */
    fun draw(
        canvas: Canvas,
        projection: MapProjection,
    )
}
