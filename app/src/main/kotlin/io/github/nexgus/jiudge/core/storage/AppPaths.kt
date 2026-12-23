package io.github.nexgus.jiudge.core.storage

import android.content.Context
import java.io.File

/**
 * 專屬空間各資料夾與檔案的位置 (PIS §3.4 表 3-2). 只提供位置, 不建立資料夾.
 *
 * 由 JiudgeApp 在行程啟動時初始化, 早於任何其他模組.
 */
object AppPaths {
    /** 版本資料夾所在的資料夾, 也是地圖資料清單中 `dir` 的第一段. */
    internal const val MAP_DATA_DIR = "mapdata"

    @Volatile
    private var rootDir: File? = null

    fun init(context: Context) = setRoot(context.getExternalFilesDir(null) ?: File(context.filesDir, "external"))

    internal fun setRoot(dir: File) {
        rootDir = dir
    }

    val root: File get() = checkNotNull(rootDir) { "AppPaths is not initialised" }

    val mapData: File get() = File(root, MAP_DATA_DIR)
    val manifest: File get() = File(mapData, "manifest.json")
    val pendingManifest: File get() = File(mapData, "manifest.pending.json")
    val unreadable: File get() = File(mapData, "unreadable.json")

    /** [item] 於 [startedAt] 開始下載的版本資料夾. */
    fun versionDir(
        item: String,
        startedAt: Long,
    ): File = File(mapData, "$item-$startedAt")

    /** 地圖資料清單中以相對路徑 [dir] 記錄的資料夾. */
    fun resolve(dir: String): File = File(root, dir)

    val routingProfiles: File get() = File(root, "routing-profiles")
    val placesIndex: File get() = File(root, "places/places.index")
    val journal: File get() = File(root, "recording/journal.jsonl")
    val brokenJournal: File get() = File(root, "recording/journal.broken.jsonl")
    val draft: File get() = File(root, "planning/draft.jsonl")
    val openedPaths: File get() = File(root, "state/opened.json")
    val pathSummaries: File get() = File(root, "state/path_summaries.json")
    val pendingGpx: File get() = File(root, "import/pending.gpx")
    val pendingGpxInfo: File get() = File(root, "import/pending.json")
    val share: File get() = File(root, "share")
    val video: File get() = File(root, "video")
}
