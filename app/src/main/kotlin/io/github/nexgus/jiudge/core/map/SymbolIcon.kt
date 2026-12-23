package io.github.nexgus.jiudge.core.map

import android.graphics.Bitmap
import android.graphics.Canvas
import com.caverock.androidsvg.RenderOptions
import com.caverock.androidsvg.SVG
import com.caverock.androidsvg.SVGParseException
import java.io.File
import java.io.IOException

/** 地圖樣式中的符號圖示, 供符號卡與候選清單顯示 (PES §4.6). */
object SymbolIcon {
    /**
     * 把 [svg] 繪製成邊長 [sizePx] 像素, 背景透明的圖片. 無法讀取時為 null, 畫面只顯示名稱.
     *
     * 繪製會讀取檔案, 不可在主執行緒呼叫.
     */
    fun render(
        svg: File,
        sizePx: Int,
    ): Bitmap? =
        try {
            val image = svg.inputStream().use(SVG::getFromInputStream)
            // 部分圖檔只宣告寬高, 沒有 viewBox 時不會隨目的尺寸縮放.
            if (image.documentViewBox == null && image.documentWidth > 0 && image.documentHeight > 0) {
                image.setDocumentViewBox(0f, 0f, image.documentWidth, image.documentHeight)
            }
            // 宣告的寬高優先於目的尺寸, 不改為百分比時以原尺寸繪製, 只露出左上角.
            image.setDocumentWidth("100%")
            image.setDocumentHeight("100%")
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            image.renderToCanvas(Canvas(bitmap), RenderOptions.create().viewPort(0f, 0f, sizePx.toFloat(), sizePx.toFloat()))
            bitmap
        } catch (_: IOException) {
            null
        } catch (_: SVGParseException) {
            null
        }
}
