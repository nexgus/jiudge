package io.github.nexgus.jiudge.core.storage

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/** 使用中無法讀取的地圖資料的紀錄 (PIS §2.5). 紀錄跨行程保留, 使下次啟動時重新下載該項. */
object MapDataHealth {
    private const val FORMAT_VERSION = 1

    private data class Entry(
        val id: String,
        val dir: String,
    )

    private val lock = Any()

    /**
     * 記錄 [item] 目前使用的資料夾無法讀取. 寫入失敗時不拋出, 由下次讀取失敗時再記錄.
     *
     * 高程資料不記錄, 因為它無法讀取時只省略海拔, 不要求重新下載.
     */
    fun markUnreadable(item: String) {
        if (item == MapDataManifest.DEM) return
        synchronized(lock) {
            val dir = MapDataManifest.current()?.item(item)?.dir ?: return
            val entries = read()
            val updated = entries.filter { it.id != item } + Entry(item, dir)
            if (updated.toSet() != entries.toSet()) write(updated)
        }
    }

    /** 記錄為無法讀取, 且資料夾與目前地圖資料清單相同的項目. 資料夾不同的紀錄已不適用, 一併刪除. */
    fun unreadableItems(): Set<String> =
        synchronized(lock) {
            val entries = read()
            if (entries.isEmpty()) return emptySet()
            val manifest = MapDataManifest.current()
            val valid = entries.filter { manifest?.item(it.id)?.dir == it.dir }
            if (valid.size != entries.size) write(valid)
            valid.mapTo(mutableSetOf()) { it.id }
        }

    private fun read(): List<Entry> {
        val file = AppPaths.unreadable
        if (!file.isFile) return emptyList()
        return try {
            val json = JSONObject(file.readText())
            if (json.getInt("v") != FORMAT_VERSION) return emptyList()
            json.getJSONArray("items").objects().map { Entry(it.getString("id"), it.getString("dir")) }
        } catch (_: IOException) {
            emptyList()
        } catch (_: JSONException) {
            emptyList()
        }
    }

    private fun write(entries: List<Entry>) {
        val items = JSONArray()
        for (entry in entries) items.put(JSONObject().put("id", entry.id).put("dir", entry.dir))
        val json = JSONObject().put("v", FORMAT_VERSION).put("items", items)
        try {
            SafeWrite.write(AppPaths.unreadable) { it.write(json.toString().toByteArray()) }
        } catch (_: IOException) {
            // 紀錄遺失時, 下次讀取失敗會再記錄.
        }
    }
}
