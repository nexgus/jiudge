package io.github.nexgus.jiudge.core.storage

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream

private const val TAG = "ProcessStartup"

/**
 * 行程啟動時的資料轉換與清除 (PIS §7.1 第 1 步).
 *
 * 其他模組第一次讀寫 Jiudge 資料夾與專屬空間之前, 須以 [await] 等待它完成.
 */
object ProcessStartup {
    private val gate = StartupGate()
    private val copies = LegacyPhotoCopies(MediaScan::notify)

    /**
     * 由 JiudgeApp 在背景執行緒呼叫一次. 任何一項失敗皆不拋出, 未完成者於下次行程啟動時重新進行.
     *
     * 照片複本於放行其他模組之後才刪除, 使大量的檔案不延後啟動.
     */
    fun run(context: Context) {
        gate.open {
            StartupWork(
                app = AppPaths.root,
                jiudge = JiudgeDirs.root().takeIf { JiudgeDirs.hasAccess(context) },
                settings = AppSettings(context),
                openAsset = context.assets::open,
            ).run()
        }
        deleteCopies(context)
    }

    /** 等待 [run] 結束, 不論其結果. */
    suspend fun await() = gate.await()

    /**
     * 轉換先前版本的錄製暫存檔, 回傳是否轉換出錄製暫存檔. 失敗時為 false.
     *
     * 行程啟動時沒有所有檔案存取權者, 於主 Activity 進入 onResume 時呼叫. 呼叫者須先確認錄製的狀態為未錄製.
     */
    suspend fun convertLegacyRecording(context: Context): Boolean {
        await()
        return withContext(Dispatchers.IO) {
            JiudgeDirs.hasAccess(context) &&
                attempt { LegacyRecording.convert(JiudgeDirs.root(), AppPaths.journal) } == true
        }
    }

    /**
     * 刪除先前版本的照片複本 (PIS §3.1). 失敗時不告知. 沒有檔案存取權, 資料夾不存在或本行程已嘗試過時沒有作用.
     *
     * 行程啟動時沒有檔案存取權者, 於主 Activity 進入 onResume 時呼叫.
     */
    suspend fun deletePhotoCopies(context: Context) {
        await()
        withContext(Dispatchers.IO) { deleteCopies(context) }
    }

    private fun deleteCopies(context: Context) {
        attempt { copies.delete { JiudgeDirs.legacyPhotos().takeIf { JiudgeDirs.hasAccess(context) } } }
    }
}

/** 使等待者在啟動的工作結束後放行. 工作拋出例外時同樣放行, 例外不再拋出. */
internal class StartupGate {
    private val done = CompletableDeferred<Unit>()

    fun open(work: () -> Unit) {
        try {
            attempt(work)
        } finally {
            done.complete(Unit)
        }
    }

    suspend fun await() = done.await()
}

/**
 * 啟動的各項工作. [app] 為專屬空間的根目錄, 須與 [AppPaths] 的根目錄相同.
 * [jiudge] 為 Jiudge 資料夾, 沒有存取權時為 null, 這時略過它的部分.
 */
internal class StartupWork(
    private val app: File,
    private val jiudge: File?,
    private val settings: AppSettings,
    private val openAsset: (String) -> InputStream,
) {
    /** 依執行的順序. 每一項皆可重複執行, 且不依賴前一項成功. */
    val steps: List<() -> Unit> =
        listOf(
            { LegacyMapData.convert(app) },
            // 狀態檢查只在首次下載完成時自動開啟, 沿用先前版本的地圖資料者沒有首次下載.
            { if (LegacyMapData.isComplete()) settings.preflightAutoShown = true },
            { LegacyMapData.deleteLeftovers(app) },
            { if (jiudge != null) LegacyRecording.convert(jiudge, AppPaths.journal) },
            { if (jiudge != null) StartupCleanup.cleanJiudge(jiudge) },
            { StartupCleanup.cleanApp(app) },
            { StartupCleanup.deleteOldVersions(app) },
            { LegacyMapData.deleteUnusedDirs(app) },
            { ROUTING_PROFILES.forEach(::copyProfile) },
            { settings.failInterruptedVideo() },
        )

    fun run() = steps.forEach { attempt(it) }

    private fun copyProfile(name: String) =
        SafeWrite.write(File(AppPaths.routingProfiles, name)) { out -> openAsset(name).use { it.copyTo(out) } }

    private companion object {
        val ROUTING_PROFILES = listOf("hiking-mountain.brf", "hiking-mountain-tough.brf")
    }
}

/** 執行 [block], 失敗時記錄並回傳 null. 連 Error 一併攔截, 使損毀的資料不致每次啟動皆令行程異常終止. */
private fun <T> attempt(block: () -> T): T? =
    try {
        block()
    } catch (e: Throwable) {
        // 單元測試的環境沒有 Log 的實作.
        runCatching { Log.w(TAG, "startup step failed", e) }
        null
    }
