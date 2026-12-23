package io.github.nexgus.jiudge.service.download

import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.ManifestFile
import io.github.nexgus.jiudge.core.storage.ManifestItem
import io.github.nexgus.jiudge.core.storage.ManifestSource
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** 一個項目的進度. [total] 為 0 時大小未知. */
data class InstallProgress(
    val phase: Phase,
    val done: Long,
    val total: Long,
)

/** 把一個項目下載並安裝到版本資料夾 (PIS §3.4, §8.2). */
internal class MapDataInstaller(
    private val downloader: Downloader = Downloader(),
    private val remoteFiles: RemoteFiles = RemoteFiles(),
    private val now: () -> Long = System::currentTimeMillis,
) {
    /**
     * [item] 本次使用的版本資料夾. 未安裝完成者用於續傳, 已完成且與網站相同者用於重用, 其餘為新的資料夾.
     *
     * 須與網站比對而無法查詢時拋出網路的錯誤.
     */
    suspend fun versionDir(item: MapDataItem): File =
        withContext(Dispatchers.IO) {
            val staged = VersionDirs.staged(item.id)
            val marker = staged?.let { VersionRecords(it).marker() }
            if (staged != null && (marker == null || isCurrent(item, marker))) {
                staged
            } else {
                VersionDirs.create(item.id, now())
            }
        }

    private suspend fun isCurrent(
        item: MapDataItem,
        marker: CompletionMarker,
    ): Boolean = item.sources.all { source -> marker.source(source.name)?.matches(remoteFiles.head(source.urls)) == true }

    /** 在 [versionDir] 下載並安裝 [item], 回傳地圖資料清單的一筆. 已有完成標記時不下載. */
    suspend fun install(
        item: MapDataItem,
        versionDir: File,
        onProgress: (InstallProgress) -> Unit,
    ): ManifestItem =
        withContext(Dispatchers.IO) {
            val records = VersionRecords(versionDir)
            val marker = records.marker() ?: installFiles(item, versionDir, records, onProgress)
            // 上次在寫入標記之後, 刪除壓縮檔之前被結束時, 於此補做.
            if (item.archive != null) item.sources.forEach { File(versionDir, it.path).delete() }
            manifestItem(item, versionDir, marker)
        }

    private suspend fun installFiles(
        item: MapDataItem,
        dir: File,
        records: VersionRecords,
        onProgress: (InstallProgress) -> Unit,
    ): CompletionMarker {
        val sources = download(item, dir, records, onProgress)
        val archive = item.archive
        val files =
            if (archive == null) {
                item.sources.map { ManifestFile(it.path, File(dir, it.path).length()) }
            } else {
                extract(File(dir, item.sources.single().path), dir, archive, onProgress)
            }
        return CompletionMarker(sources, files).also(records::writeMarker)
    }

    private suspend fun download(
        item: MapDataItem,
        dir: File,
        records: VersionRecords,
        onProgress: (InstallProgress) -> Unit,
    ): List<SourceRecord> {
        val completed = records.downloaded(item.sources).associateByTo(mutableMapOf()) { it.name }
        // 查詢用於確認已下載的檔案仍是網站上的版本, 以及計算數個檔案合計的進度.
        val remotes =
            if (completed.isEmpty() && item.sources.size == 1) emptyMap() else item.sources.associate { it.name to headOrNull(it) }
        val sizes = item.sources.map { remotes[it.name]?.size }
        val knownTotal = if (null in sizes) 0 else sizes.filterNotNull().sum()
        var before = 0L
        for (source in item.sources) {
            val previous = completed[source.name]
            val remote = remotes[source.name]
            // 無法查詢時沿用已下載的檔案, 使只差解壓縮的項目在沒有網路時也能完成.
            if (previous == null || (remote != null && !previous.matches(remote))) {
                val base = before
                val result =
                    downloader.download(
                        source.urls,
                        File(dir, source.path),
                        { done, total ->
                            val overall = if (item.sources.size == 1) total else knownTotal
                            onProgress(InstallProgress(Phase.DOWNLOADING, base + done, overall))
                        },
                        source.verifier,
                    )
                completed[source.name] = SourceRecord(source.name, result.lastModified, result.size)
                records.writeDownloaded(completed.values.toList())
            }
            before += completed.getValue(source.name).size
        }
        return item.sources.map { completed.getValue(it.name) }
    }

    private suspend fun headOrNull(source: SourceFile): RemoteFile? =
        try {
            remoteFiles.head(source.urls)
        } catch (_: JiudgeException) {
            null
        }

    private suspend fun extract(
        zip: File,
        dir: File,
        archive: ArchiveContent,
        onProgress: (InstallProgress) -> Unit,
    ): List<ManifestFile> =
        try {
            val files =
                ZipExtractor.extract(zip, dir, archive::keep) { done, total ->
                    onProgress(InstallProgress(Phase.INSTALLING, done, total))
                }
            if (!archive.isComplete(files.map { it.path })) throw JiudgeException(ErrorCode.FILE_CORRUPT)
            files
        } catch (e: JiudgeException) {
            // 壓縮檔損毀時整個資料夾皆不可用, 重試時重新下載.
            if (e.code == ErrorCode.FILE_CORRUPT) dir.deleteRecursively()
            throw e
        }

    private fun manifestItem(
        item: MapDataItem,
        dir: File,
        marker: CompletionMarker,
    ): ManifestItem =
        ManifestItem(
            id = item.id,
            dir = "${checkNotNull(dir.parentFile).name}/${dir.name}",
            files = marker.files,
            sources =
                item.sources.filter { it.versioned }.map { ManifestSource(it.name, marker.source(it.name)?.lastModified) },
            label = if (item.id == MapDataManifest.THEME) readMapVersion(File(dir, MapDataCatalog.THEME_FILE)) else null,
        )

    /** 地圖樣式檔中的地圖版本. 找不到或無法讀取時為 null. */
    private fun readMapVersion(theme: File): String? =
        try {
            theme.useLines { lines -> lines.firstNotNullOfOrNull { MAP_VERSION.find(it)?.value } }
        } catch (_: IOException) {
            null
        }

    private companion object {
        val MAP_VERSION = Regex("""v\d{4}\.\d{2}\.\d{2}""")
    }
}
