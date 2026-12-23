package io.github.nexgus.jiudge.service.download

import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.ManifestItem
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.ceil

/** 向網站查詢各項的版本與大小, 並與地圖資料清單比對 (PIS §8.3, §8.4). */
internal class MapUpdateChecker(
    private val catalog: MapDataCatalog = MapDataCatalog(),
    private val remoteFiles: RemoteFiles = RemoteFiles(),
) {
    /** 同時查詢 [items], 結果依傳入的順序. 個別項目失敗時為 `CHECK_FAILED`, 不拋出錯誤. */
    suspend fun check(items: List<String>): List<ItemCheck> =
        withContext(Dispatchers.IO) {
            items.map { id -> async { checkItem(catalog.item(id)) } }.awaitAll()
        }

    private suspend fun checkItem(item: MapDataItem): ItemCheck =
        try {
            val remotes = item.sources.map { it to remoteFiles.head(it.urls) }
            val versions = remotes.filter { (source, _) -> source.versioned }.map { (source, remote) -> source.name to remote.lastModified }
            val (download, unpacked) = sizes(item, remotes)
            ItemCheck(
                item = item.id,
                status = compare(MapDataManifest.current()?.item(item.id), versions),
                remoteDate = versions.mapNotNull { it.second }.maxOrNull(),
                downloadBytes = download,
                unpackedBytes = unpacked,
            )
        } catch (_: JiudgeException) {
            ItemCheck(item.id, ItemStatus.CHECK_FAILED, remoteDate = null, downloadBytes = 0, unpackedBytes = 0)
        }

    /** 網站的版本較已安裝者舊時, 沒有新版可以下載, 因此同為已是最新版. */
    private fun compare(
        installed: ManifestItem?,
        remote: List<Pair<String, Long?>>,
    ): ItemStatus {
        val sources = installed?.sources.orEmpty().map { it.name }
        // 先前的版本安裝的項目可能缺少後來新增的檔案.
        if (sources.isNotEmpty() && remote.any { (name, _) -> name !in sources }) return ItemStatus.NEWER
        val pairs = remote.map { (name, time) -> installed?.sources?.firstOrNull { it.name == name }?.lastModified to time }
        return when {
            pairs.any { (local, site) -> local != null && site != null && site > local } -> ItemStatus.NEWER
            pairs.any { (local, site) -> local == null || site == null } -> ItemStatus.UNKNOWN
            else -> ItemStatus.UP_TO_DATE
        }
    }

    /** 尚待下載的大小與解壓縮後的大小. 網站沒有回應大小的檔案不計入. */
    private suspend fun sizes(
        item: MapDataItem,
        remotes: List<Pair<SourceFile, RemoteFile>>,
    ): Pair<Long, Long> {
        val staged = VersionDirs.staged(item.id)
        val marker = staged?.let { VersionRecords(it).marker() }
        if (marker != null && remotes.all { (source, remote) -> marker.source(source.name)?.matches(remote) == true }) return 0L to 0L
        // 已完成而與網站不同的資料夾不沿用, 須全部重新下載.
        val resumed = staged.takeIf { marker == null }
        val download = remotes.sumOf { (source, remote) -> remainingBytes(item, source, remote, resumed) }
        return download to unpackedBytes(item, remotes.first().second)
    }

    private fun remainingBytes(
        item: MapDataItem,
        source: SourceFile,
        remote: RemoteFile,
        dir: File?,
    ): Long {
        val size = remote.size ?: return 0
        if (dir == null) return size
        val completed = VersionRecords(dir).downloaded(item.sources).firstOrNull { it.name == source.name }
        if (completed?.matches(remote) == true) return 0
        return (size - Downloader.resumableBytes(File(dir, source.path), remote)).coerceAtLeast(0)
    }

    private suspend fun unpackedBytes(
        item: MapDataItem,
        remote: RemoteFile,
    ): Long {
        val archive = item.archive ?: return 0
        return remoteFiles.unpackedSize(remote, archive::keep) ?: ceil((remote.size ?: 0) * archive.unpackRatio).toLong()
    }
}
