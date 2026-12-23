package io.github.nexgus.jiudge.service.download

import kotlin.random.Random

/** 本機網站上的四項地圖資料, 有兩個 RudyMap 鏡像站. */
internal class MapDataFixture(
    private val site: TestSite,
) {
    val catalog =
        MapDataCatalog(
            rudyMapMirrors = listOf(site.url("m1/"), site.url("m2/")),
            segmentsUrl = site.url("segments/"),
            profilesUrl = site.url("profiles/"),
        )

    fun publishAll() {
        publish(BASEMAP_ZIP, TestSite.zip("MOI_OSM_Taiwan_TOPO_Rudy.map" to ByteArray(9_000) { 7 }, "readme.txt" to ByteArray(10)))
        publish(
            THEME_ZIP,
            TestSite.zip(
                "MOI_OSM.xml" to "<rendertheme>\n<name value=\"Hiking v2025.12.18\"/>\n<!-- v2024.01.01 -->\n</rendertheme>".toByteArray(),
                "moiosmhs_res/peak.svg" to "<svg/>".toByteArray(),
                "MOI_OSM.poi" to ByteArray(500),
            ),
        )
        publish(DEM_ZIP, TestSite.zip("N23E120.hgt" to ByteArray(4_000), "N24E121.hgt" to ByteArray(6_000), "VERSION" to ByteArray(3)))
        site.files["segments/E120_N20.rd5"] = SiteFile(Random(20).nextBytes(300_000), T0)
        site.files["segments/E120_N25.rd5"] = SiteFile(Random(25).nextBytes(280_000), T0)
        site.files["segments/E115_N20.rd5"] = SiteFile(Random(15).nextBytes(270_000), T0)
        site.files["segments/E115_N25.rd5"] = SiteFile(Random(16).nextBytes(290_000), T0)
        site.files["profiles/lookups.dat"] = SiteFile(ByteArray(5_000) { 1 }, lastModified = null)
    }

    /** 發布到兩個鏡像站. */
    fun publish(
        name: String,
        body: ByteArray,
        lastModified: Long? = T0,
    ) {
        for (mirror in listOf("m1", "m2")) site.files["$mirror/$name"] = SiteFile(body, lastModified)
    }

    /** 網站上的檔案改為 [lastModified] 的版本, 內容不變. */
    fun touch(
        path: String,
        lastModified: Long?,
    ) {
        val file = site.files.getValue(path)
        site.files[path] = SiteFile(file.body, lastModified)
    }

    /** 全部的鏡像站皆回應 503. */
    fun fail(vararg paths: String) {
        for (path in paths) site.files[path] = SiteFile(byteArrayOf(), status = 503)
    }

    fun size(path: String): Long =
        site.files
            .getValue(path)
            .body.size
            .toLong()

    companion object {
        const val T0 = 1_766_000_000_000L
        const val BASEMAP_ZIP = "MOI_OSM_Taiwan_TOPO_Rudy.map.zip"
        const val THEME_ZIP = "MOI_OSM_Taiwan_TOPO_Rudy_hs_style.zip"
        const val DEM_ZIP = "hgtmix.zip"
    }
}
