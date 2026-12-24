package io.github.nexgus.jiudge.core.storage

import java.io.File

/** 行程啟動時清除殘留的暫存與不再使用的版本資料夾 (PIS §3.3, §3.4). 個別檔案刪除失敗時略過. */
internal object StartupCleanup {
    private const val LEGACY_TEMP_SUFFIX = ".jsonl.tmp"

    /** 清除 Jiudge 資料夾 [jiudge] 中的暫存, 包括先前版本留下的. */
    fun cleanJiudge(jiudge: File) {
        publishLegacyTemps(JiudgeDirs.pathsIn(jiudge))
        deleteFiles(JiudgeDirs.pathsIn(jiudge)) {
            SafeWrite.isTempName(it) || it.endsWith(LEGACY_TEMP_SUFFIX) || it.endsWith(".migrating")
        }
        for (dir in listOf(JiudgeDirs.plansIn(jiudge), JiudgeDirs.tracksIn(jiudge), JiudgeDirs.exportsIn(jiudge))) {
            deleteFiles(dir, SafeWrite::isTempName)
        }
        for (dir in children(JiudgeDirs.photosIn(jiudge))) deleteFiles(dir, SafeWrite::isTempName)
    }

    /**
     * 先前版本取代路線檔案時, 先刪除原檔才把暫存檔改名. 在兩步之間被結束時, 暫存檔是該路線唯一的內容,
     * 因此正式的檔案不存在而暫存檔已寫完時, 補做改名. 讀取失敗時拋出, 避免之後被刪除.
     */
    private fun publishLegacyTemps(paths: File) {
        for (temp in children(paths)) {
            if (!temp.name.endsWith(LEGACY_TEMP_SUFFIX) || SafeWrite.isTempName(temp.name) || !temp.isFile) continue
            val target = File(paths, temp.name.removeSuffix(".tmp"))
            if (!target.exists() && LegacyRecording.isCompletePath(temp) && !temp.renameTo(target)) {
                throw JiudgeException(ErrorCode.IO_ERROR)
            }
        }
    }

    /** 清除專屬空間 [app] 中分享與影片製作的暫存, 以及各資料夾中的暫存名稱. */
    fun cleanApp(app: File) {
        for (name in listOf("share", "video")) children(File(app, name)).forEach { it.deleteRecursively() }
        app
            .walk()
            .filter { SafeWrite.isTempName(it.name) && it.isFile }
            .toList()
            .forEach { it.delete() }
    }

    /**
     * 刪除被取代的版本資料夾. 每個項目只保留被清單引用者, 以及未被引用而較使用中版本新的最新一份, 後者供續傳.
     *
     * 清單讀取失敗時拋出而不刪除, 避免刪除使用中的版本.
     */
    fun deleteOldVersions(app: File) {
        val manifests = listOf(AppPaths.manifest, AppPaths.pendingManifest).mapNotNull(MapDataManifest::read)
        val used = manifests.flatMap { it.items }.map { it.dir }.toSet()
        val dirs = children(File(app, AppPaths.MAP_DATA_DIR)).filter { it.isDirectory }
        for (id in MapDataManifest.ITEMS) {
            val newestUsed = used.mapNotNull { versionOf(id, it.removePrefix("${AppPaths.MAP_DATA_DIR}/")) }.maxOrNull()
            val unused =
                dirs
                    .filter { "${AppPaths.MAP_DATA_DIR}/${it.name}" !in used }
                    .mapNotNull { dir -> versionOf(id, dir.name)?.let { dir to it } }
            val kept = unused.maxByOrNull { it.second }?.takeIf { newestUsed == null || it.second > newestUsed }
            for (version in unused) if (version != kept) version.first.deleteRecursively()
        }
    }

    /** 版本資料夾 [name] 開始下載的時刻. 不是項目 [id] 的版本資料夾時為 null. */
    private fun versionOf(
        id: String,
        name: String,
    ): Long? = if (name.startsWith("$id-")) name.removePrefix("$id-").toLongOrNull() else null

    private fun deleteFiles(
        dir: File,
        matches: (String) -> Boolean,
    ) = children(dir).filter { matches(it.name) && it.isFile }.forEach { it.delete() }

    /** 資料夾不存在時為空的清單. */
    private fun children(dir: File): List<File> = dir.listFiles().orEmpty().toList()
}
