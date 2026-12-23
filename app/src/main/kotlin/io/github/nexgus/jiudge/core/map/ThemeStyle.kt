package io.github.nexgus.jiudge.core.map

import org.mapsforge.map.rendertheme.XmlRenderThemeMenuCallback
import org.mapsforge.map.rendertheme.XmlRenderThemeStyleMenu

/** 選用地圖樣式預設的樣式與其中預設開啟的附加圖層. 樣式選單沒有預設的樣式時不篩選. */
internal object ThemeStyle : XmlRenderThemeMenuCallback {
    override fun getCategories(menu: XmlRenderThemeStyleMenu): Set<String>? {
        val style = menu.getLayer(menu.defaultValue) ?: return null
        return style.categories + style.overlays.filter { it.isEnabled }.flatMap { it.categories }
    }
}
