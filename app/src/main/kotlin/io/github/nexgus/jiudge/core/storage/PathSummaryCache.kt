package io.github.nexgus.jiudge.core.storage

import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/** 檔案清單的摘要快取 (PIS §2.9), 以指稱路線檔案的路徑為鍵. 不是資料的來源, 遺失時由路線檔案重建. */
object PathSummaryCache {
    private const val VERSION = 2

    /** 無法讀取或解析時為空的對照表. 欄位有誤的一筆略過. */
    fun load(): Map<String, Summary> {
        val json =
            try {
                JSONObject(AppPaths.pathSummaries.readText())
            } catch (_: IOException) {
                return emptyMap()
            } catch (_: JSONException) {
                return emptyMap()
            }
        val entries = json.optJSONObject("entries")
        if (json.optInt("v") != VERSION || entries == null) return emptyMap()
        return buildMap {
            for (file in entries.keys()) {
                try {
                    put(file, summaryOf(file, entries.getJSONObject(file)))
                } catch (_: JSONException) {
                    continue
                } catch (_: IllegalArgumentException) {
                    continue
                }
            }
        }
    }

    /** 失敗時不拋出, 下次掃描時重建. */
    fun save(entries: Map<String, Summary>) {
        val json = JSONObject()
        for ((file, summary) in entries) json.put(file, jsonOf(summary))
        val text = JSONObject().put("v", VERSION).put("entries", json).toString()
        try {
            SafeWrite.write(AppPaths.pathSummaries) { it.write(text.toByteArray()) }
        } catch (_: IOException) {
            return
        }
    }

    private fun summaryOf(
        file: String,
        json: JSONObject,
    ): Summary =
        Summary(
            size = json.getLong("size"),
            mtime = json.getLong("mtime"),
            path =
                if (json.getBoolean("readable")) {
                    PathSummary(
                        file = file,
                        name = json.getString("name"),
                        kind = PathKind.valueOf(json.getString("kind")),
                        origin = json.getString("origin"),
                        createdAt = json.getLong("createdAt"),
                        activityAt = json.getLong("activityAt"),
                        distanceM = json.getDouble("distanceM"),
                    )
                } else {
                    null
                },
        )

    private fun jsonOf(summary: Summary): JSONObject {
        val json =
            JSONObject()
                .put("size", summary.size)
                .put("mtime", summary.mtime)
                .put("readable", summary.path != null)
        val path = summary.path ?: return json
        return json
            .put("name", path.name)
            .put("kind", path.kind.name)
            .put("origin", path.origin)
            .put("createdAt", path.createdAt)
            .put("activityAt", path.activityAt)
            .put("distanceM", path.distanceM)
    }
}
