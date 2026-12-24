package io.github.nexgus.jiudge.core.map

import org.json.JSONObject

/** 地圖樣式所畫的一種符號. 沒有圖示者 (線條與色塊) [svg] 為 null. */
internal data class SymbolInfo(
    val name: String,
    val svg: String?,
)

/** 地物的標籤與符號中文名稱的對照, 取自隨 App 安裝的 `symbols.json` (PIS §5.6). */
internal class SymbolTable private constructor(
    private val symbols: Map<String, SymbolInfo>,
    private val keyPriority: List<String>,
    private val surfaces: Map<String, String>,
    private val adminLevels: Map<String, String>,
) {
    /** [tags] 所代表的符號. 沒有對照時為 null. */
    fun lookup(tags: Map<String, String>): SymbolInfo? {
        for (key in keyPriority) {
            val value = tags[key] ?: continue
            symbols["$key=$value"]?.let { return it }
        }
        if (tags["boundary"] == "administrative") {
            adminLevels[tags["admin_level"]]?.let { return SymbolInfo(it, null) }
        }
        // 地圖樣式以萬用的規則畫出全部的建築物, 對照中只有另有圖示的種類.
        return if ("building" in tags) SymbolInfo("建築物", null) else null
    }

    /** 路面種類的中文名稱. 沒有路面資料或沒有對照時為 null. */
    fun surface(tags: Map<String, String>): String? = surfaces[tags["surface"]]

    companion object {
        const val ASSET = "symbols.json"

        fun parse(text: String): SymbolTable {
            val root = JSONObject(text)
            val symbols = root.getJSONObject("symbols")
            val priority = root.getJSONArray("keyPriority")
            return SymbolTable(
                symbols =
                    symbols.keys().asSequence().associateWith { tag ->
                        val symbol = symbols.getJSONObject(tag)
                        SymbolInfo(symbol.getString("name"), if (symbol.isNull("svg")) null else symbol.getString("svg"))
                    },
                keyPriority = List(priority.length()) { priority.getString(it) },
                surfaces = root.getJSONObject("surface").strings(),
                adminLevels = root.getJSONObject("adminLevel").strings(),
            )
        }

        private fun JSONObject.strings(): Map<String, String> = keys().asSequence().associateWith { getString(it) }
    }
}
