package io.github.nexgus.jiudge.core.map

import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.Manifest
import io.github.nexgus.jiudge.core.storage.ManifestItem
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import java.io.File

/** 地圖資料清單中, 繪製地圖所需檔案的實際位置. 清單沒有該項時為 null. */
internal class InstalledMap(
    manifest: Manifest?,
) {
    /** 用於判斷更換清單後是否須重新開啟. */
    val items: List<ManifestItem?> =
        listOf(MapDataManifest.BASEMAP, MapDataManifest.THEME, MapDataManifest.DEM).map { manifest?.item(it) }

    /** 底圖與地圖樣式皆已安裝. 首次下載完成之前為 false. */
    val isInstalled: Boolean get() = items[0] != null && items[1] != null

    val basemap: File? = manifest?.item(MapDataManifest.BASEMAP)?.find { it.endsWith(".map") }

    private val themeItem = manifest?.item(MapDataManifest.THEME)

    // 樣式的圖檔中也可能有 XML 檔, 樣式本身在最上層.
    val theme: File? = themeItem?.find { it.endsWith(".xml") && '/' !in it }

    /** 高程資料檔所在的資料夾. */
    val dem: File? = manifest?.item(MapDataManifest.DEM)?.find { it.endsWith(".hgt", ignoreCase = true) }?.parentFile

    /** 地圖樣式中檔名為 [name] 的圖檔. */
    fun symbol(name: String): File? = themeItem?.find { it.substringAfterLast('/') == name }

    private fun ManifestItem.find(matches: (String) -> Boolean): File? =
        files.firstOrNull { matches(it.path) }?.let { File(AppPaths.resolve(dir), it.path) }
}
