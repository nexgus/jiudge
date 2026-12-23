package io.github.nexgus.jiudge.service.download

import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.ManifestFile
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import io.github.nexgus.jiudge.core.storage.SafeWrite
import io.github.nexgus.jiudge.core.storage.objects
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException

/** 各項目的版本資料夾 (PIS §3.4). */
internal object VersionDirs {
    /**
     * 項目 [id] 可以續傳或重用的版本資料夾, 即未被任何清單引用, 且比使用中的版本新者之中最新的一個.
     *
     * 清單讀取失敗時拋出, 避免把使用中的資料夾當成可以寫入的資料夾.
     */
    fun staged(id: String): File? {
        val newestUsed = usedVersions(id).maxOrNull()
        return versions(id)
            .filter { (_, version) -> newestUsed == null || version > newestUsed }
            .maxByOrNull { it.second }
            ?.first
    }

    /** [now] 開始下載的新資料夾的位置. 手機的時刻曾被調整時, 仍大於既有的版本. */
    fun create(
        id: String,
        now: Long,
    ): File {
        val newest = (versions(id).map { it.second } + usedVersions(id)).maxOrNull()
        return AppPaths.versionDir(id, if (newest == null) now else maxOf(now, newest + 1))
    }

    /** 使用中與待套用的版本. 先前版本的資料夾沒有版本, 不列入. */
    private fun usedVersions(id: String): List<Long> =
        try {
            listOf(AppPaths.manifest, AppPaths.pendingManifest)
                .mapNotNull(MapDataManifest::read)
                .mapNotNull { it.item(id) }
                .mapNotNull { versionOf(id, AppPaths.resolve(it.dir)) }
        } catch (e: IOException) {
            throw SafeWrite.toJiudgeException(e)
        }

    private fun versions(id: String): List<Pair<File, Long>> =
        AppPaths.mapData
            .listFiles()
            .orEmpty()
            .filter { it.isDirectory }
            .mapNotNull { dir -> versionOf(id, dir)?.let { dir to it } }

    /** 不是項目 [id] 的版本資料夾時為 null, 包括先前版本的資料夾. */
    private fun versionOf(
        id: String,
        dir: File,
    ): Long? {
        val prefix = "$id-"
        if (dir.parentFile != AppPaths.mapData || !dir.name.startsWith(prefix)) return null
        return dir.name.removePrefix(prefix).toLongOrNull()
    }
}

/** 已下載的一個來源檔. */
internal data class SourceRecord(
    val name: String,
    val lastModified: Long?,
    val size: Long,
) {
    /** 是否與網站上的檔案相同. 網站沒有回應大小時只比對版本. */
    fun matches(remote: RemoteFile): Boolean = lastModified == remote.lastModified && (remote.size == null || size == remote.size)
}

/** 完成標記的內容. */
internal data class CompletionMarker(
    val sources: List<SourceRecord>,
    val files: List<ManifestFile>,
) {
    fun source(name: String): SourceRecord? = sources.firstOrNull { it.name == name }
}

/** 版本資料夾 [dir] 中的完成標記與下載的紀錄. */
internal class VersionRecords(
    private val dir: File,
) {
    private val markerFile = File(dir, ".complete.json")
    private val downloadedFile = File(dir, ".downloaded.json")

    /** 完成標記. 沒有標記, 無法解析, 或任一檔案與標記不符時為 null. */
    fun marker(): CompletionMarker? =
        read(markerFile) { json ->
            CompletionMarker(
                parseSources(json),
                json.getJSONArray("files").objects().map { ManifestFile(it.getString("path"), it.getLong("size")) },
            )
        }?.takeIf { marker ->
            marker.files.isNotEmpty() &&
                marker.files.all { file -> File(dir, file.path).let { it.isFile && it.length() == file.size } }
        }

    fun writeMarker(marker: CompletionMarker) {
        val files = JSONArray()
        for (file in marker.files) files.put(JSONObject().put("path", file.path).put("size", file.size))
        write(markerFile, toJson(marker.sources).put("files", files))
        downloadedFile.delete()
    }

    /**
     * 已下載完成, 而該項目尚未安裝完成的來源檔. 檔案已不存在或大小不符者不列入.
     *
     * 下載完成後續傳紀錄即刪除, 因此另以本紀錄保存版本, 使中斷後不必重新下載已完成的檔案.
     */
    fun downloaded(sources: List<SourceFile>): List<SourceRecord> {
        val records = read(downloadedFile, ::parseSources).orEmpty()
        return records.filter { record ->
            val path = sources.firstOrNull { it.name == record.name }?.path
            path != null && File(dir, path).let { it.isFile && it.length() == record.size }
        }
    }

    fun writeDownloaded(records: List<SourceRecord>) = write(downloadedFile, toJson(records))

    private fun toJson(records: List<SourceRecord>): JSONObject {
        val sources = JSONArray()
        for (record in records) {
            sources.put(
                JSONObject()
                    .put("name", record.name)
                    .putOpt("lastModified", record.lastModified)
                    .put("size", record.size),
            )
        }
        return JSONObject().put("v", FORMAT_VERSION).put("sources", sources)
    }

    private fun parseSources(json: JSONObject): List<SourceRecord> =
        json.getJSONArray("sources").objects().map { source ->
            SourceRecord(
                name = source.getString("name"),
                lastModified = if (source.has("lastModified")) source.getLong("lastModified") else null,
                size = source.getLong("size"),
            )
        }

    private fun write(
        file: File,
        json: JSONObject,
    ) = SafeWrite.write(file) { it.write(json.toString().toByteArray()) }

    private fun <T> read(
        file: File,
        parse: (JSONObject) -> T,
    ): T? {
        if (!file.isFile) return null
        return try {
            val json = JSONObject(file.readText())
            if (json.getInt("v") == FORMAT_VERSION) parse(json) else null
        } catch (_: IOException) {
            null
        } catch (_: JSONException) {
            null
        }
    }

    private companion object {
        const val FORMAT_VERSION = 1
    }
}
