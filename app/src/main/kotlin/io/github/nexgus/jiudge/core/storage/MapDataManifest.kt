package io.github.nexgus.jiudge.core.storage

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException

/** 地圖資料清單的內容 (PIS §2.4). 每個項目最多一筆. */
data class Manifest(
    val items: List<ManifestItem>,
) {
    fun item(id: String): ManifestItem? = items.firstOrNull { it.id == id }
}

/**
 * 一項地圖資料的位置, 檔案與版本.
 *
 * [dir] 相對於專屬空間的根目錄, 以 [AppPaths.resolve] 取得實際的位置. [label] 為地圖版本, 只有地圖樣式有.
 */
data class ManifestItem(
    val id: String,
    val dir: String,
    val files: List<ManifestFile>,
    val sources: List<ManifestSource>,
    val label: String? = null,
)

/** 已安裝的一個檔案. [path] 相對於該項的資料夾. */
data class ManifestFile(
    val path: String,
    val size: Long,
)

/** 自網站下載的一個檔案. 網站沒有回應 `Last-Modified` 時 [lastModified] 為 null. */
data class ManifestSource(
    val name: String,
    val lastModified: Long?,
)

/** 地圖資料清單與待套用的清單唯一的讀寫者 (PIS §2.4, §4.2.1). */
object MapDataManifest {
    const val BASEMAP = "basemap"
    const val THEME = "theme"
    const val DEM = "dem"
    const val ROUTING = "routing"

    /** 全部的項目, 依畫面與下載的順序. */
    val ITEMS: List<String> = listOf(BASEMAP, THEME, DEM, ROUTING)

    private const val FORMAT_VERSION = 1

    private val writeLock = Any()
    private val generationFlow = MutableStateFlow(0)

    /** 套用或寫入地圖資料清單時加 1. 讀取地圖資料的模組據以重新開啟檔案. */
    val generation: StateFlow<Int> = generationFlow.asStateFlow()

    /** 地圖資料清單. 不存在或無法解析時為 null. */
    fun current(): Manifest? = readOrNull(AppPaths.manifest)

    /** 待套用的清單. 不存在或無法解析時為 null. */
    fun pending(): Manifest? = readOrNull(AppPaths.pendingManifest)

    /** 把 [item] 加入地圖資料清單, 或取代同一項. 失敗時拋出, 清單維持原狀. */
    fun commitItem(item: ManifestItem) =
        synchronized(writeLock) {
            replaceCurrent(merge(readForUpdate(), listOf(item)))
        }

    /** 寫成待套用的清單, 內容為地圖資料清單以 [items] 取代相同的項目後的結果. 失敗時拋出. */
    fun writePending(items: List<ManifestItem>) =
        synchronized(writeLock) {
            write(AppPaths.pendingManifest, merge(readForUpdate(), items))
        }

    /**
     * 以待套用的清單取代地圖資料清單. 沒有可用的待套用的清單時為 false.
     *
     * 改名失敗時拋出 IO_ERROR, 兩份清單皆維持原狀.
     */
    fun applyPending(): Boolean =
        synchronized(writeLock) {
            // 先確認內容可以解析, 避免以損毀的檔案取代可用的清單.
            if (pending() == null) return false
            if (!AppPaths.pendingManifest.renameTo(AppPaths.manifest)) throw JiudgeException(ErrorCode.IO_ERROR)
            generationFlow.update { it + 1 }
            true
        }

    /** 不在清單中, 檔案不存在或大小不符, 或被 [health] 記錄為無法讀取的項目. */
    fun missingItems(health: MapDataHealth): List<String> {
        val manifest = current()
        val unreadable = health.unreadableItems()
        return ITEMS.filter { id ->
            val item = manifest?.item(id)
            item == null || id in unreadable || !isComplete(item)
        }
    }

    /** 以 [manifest] 取代地圖資料清單, 並通知讀取地圖資料的模組. */
    internal fun replaceCurrent(manifest: Manifest) =
        synchronized(writeLock) {
            write(AppPaths.manifest, manifest)
            generationFlow.update { it + 1 }
        }

    /**
     * 讀取 [file]. 不存在或無法解析時為 null, 讀取失敗時拋出.
     *
     * 依清單決定刪除或改寫的對象時須用本函數, 避免把一時的讀取失敗當成清單不存在.
     */
    @Throws(IOException::class)
    internal fun read(file: File): Manifest? {
        if (!file.exists()) return null
        val text = file.readText()
        return try {
            parse(JSONObject(text))
        } catch (_: JSONException) {
            null
        }
    }

    private fun readOrNull(file: File): Manifest? =
        try {
            read(file)
        } catch (_: IOException) {
            null
        }

    private fun readForUpdate(): Manifest? =
        try {
            read(AppPaths.manifest)
        } catch (e: IOException) {
            throw SafeWrite.toJiudgeException(e)
        }

    private fun isComplete(item: ManifestItem): Boolean {
        val dir = AppPaths.resolve(item.dir)
        return item.files.isNotEmpty() &&
            item.files.all { entry -> File(dir, entry.path).let { it.isFile && it.length() == entry.size } }
    }

    private fun merge(
        base: Manifest?,
        changed: List<ManifestItem>,
    ): Manifest {
        val byId = (base?.items.orEmpty() + changed).associateBy { it.id }
        return Manifest(byId.values.sortedBy { ITEMS.indexOf(it.id) })
    }

    private fun write(
        file: File,
        manifest: Manifest,
    ) = SafeWrite.write(file) { it.write(toJson(manifest).toString().toByteArray()) }

    private fun toJson(manifest: Manifest): JSONObject =
        JSONObject()
            .put("v", FORMAT_VERSION)
            .put("items", JSONArray().apply { manifest.items.forEach { put(toJson(it)) } })

    private fun toJson(item: ManifestItem): JSONObject {
        val files = JSONArray()
        for (file in item.files) files.put(JSONObject().put("path", file.path).put("size", file.size))
        val sources = JSONArray()
        // 值為 null 時 putOpt 不寫入該鍵, 即規格的 "省略".
        for (source in item.sources) {
            sources.put(JSONObject().put("name", source.name).putOpt("lastModified", source.lastModified))
        }
        return JSONObject()
            .put("id", item.id)
            .put("dir", item.dir)
            .put("files", files)
            .put("sources", sources)
            .putOpt("label", item.label)
    }

    private fun parse(json: JSONObject): Manifest {
        if (json.getInt("v") != FORMAT_VERSION) throw JSONException("unsupported version")
        val items = json.getJSONArray("items").objects().map(::parseItem)
        if (items.distinctBy { it.id }.size != items.size) throw JSONException("duplicate item")
        return Manifest(items)
    }

    private fun parseItem(json: JSONObject): ManifestItem =
        ManifestItem(
            id = json.getString("id").also { if (it !in ITEMS) throw JSONException("unknown item") },
            dir = json.getString("dir"),
            files = json.getJSONArray("files").objects().map { ManifestFile(it.getString("path"), it.getLong("size")) },
            sources =
                json.getJSONArray("sources").objects().map { source ->
                    ManifestSource(
                        name = source.getString("name"),
                        lastModified = if (source.has("lastModified")) source.getLong("lastModified") else null,
                    )
                },
            label = if (json.has("label")) json.getString("label") else null,
        )
}

/** 陣列中的全部物件. 任一元素不是物件時拋出 [JSONException]. */
internal fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }
