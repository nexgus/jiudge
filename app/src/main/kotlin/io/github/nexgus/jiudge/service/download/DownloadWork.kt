package io.github.nexgus.jiudge.service.download

import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.ManifestItem
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 系統通知前景服務的執行時間已達上限, 因此停止工作 (PIS §7.2). */
internal class TimeLimitException : CancellationException("foreground service time limit")

/** 下載服務的四項工作, 進度與結果寫入 [DownloadStatus]. 不依賴 Android, 供單元測試使用. */
internal class DownloadWork(
    private val catalog: MapDataCatalog = MapDataCatalog(),
    private val installer: MapDataInstaller = MapDataInstaller(),
    private val checker: MapUpdateChecker = MapUpdateChecker(),
) {
    /** 每項完成即寫入地圖資料清單, 因此失敗或取消時已完成的項目保留. */
    suspend fun install(items: List<String>) =
        transfer(items, DownloadStatus::setInstall, JobState.Done, onInstalled = MapDataManifest::commitItem)

    /** 全部完成後才寫入待套用的清單, 使用中的地圖資料不受影響. */
    suspend fun update(items: List<String>) =
        transfer(items, DownloadStatus::setUpdate, JobState.ReadyToApply, onFinished = MapDataManifest::writePending)

    suspend fun measure(items: List<String>) =
        query {
            val checks = checker.check(items)
            if (checks.any { it.status == ItemStatus.CHECK_FAILED }) {
                CheckState.Failed(
                    ErrorCode.NET_UNREACHABLE,
                )
            } else {
                CheckState.Checked(checks)
            }
        }

    /** 已有待套用的清單時不檢查. */
    suspend fun checkUpdate() {
        if (withContext(Dispatchers.IO) { MapDataManifest.pending() } != null) return
        DownloadStatus.consumeUpdate(JobState.ReadyToApply)
        query {
            val checks = checker.check(MapDataManifest.ITEMS)
            if (checks.all { it.status == ItemStatus.CHECK_FAILED }) {
                CheckState.Failed(
                    ErrorCode.NET_UNREACHABLE,
                )
            } else {
                CheckState.Checked(checks)
            }
        }
    }

    private suspend fun query(check: suspend () -> CheckState) {
        DownloadStatus.setCheck(CheckState.Checking)
        try {
            DownloadStatus.setCheck(check())
        } catch (e: CancellationException) {
            DownloadStatus.setCheck(if (e.isTimeLimit()) CheckState.Failed(ErrorCode.NET_INTERRUPTED) else CheckState.Idle)
            throw e
        }
    }

    private suspend fun transfer(
        ids: List<String>,
        publish: (JobState) -> Unit,
        finished: JobState,
        onInstalled: (ManifestItem) -> Unit = {},
        onFinished: (List<ManifestItem>) -> Unit = {},
    ) {
        val items = catalog.items.filter { it.id in ids }
        var current: String? = null
        try {
            withContext(Dispatchers.IO) {
                val installed =
                    items.mapIndexed { index, item ->
                        current = item.id
                        var last: JobState.Running? = null
                        val report = { progress: InstallProgress ->
                            val state = JobState.Running(item.id, progress.phase, percent(progress), index + 1, items.size)
                            // 每變動 1% 才更新, 使下載不佔用過多的處理器時間.
                            if (state != last) {
                                last = state
                                publish(state)
                            }
                        }
                        report(InstallProgress(Phase.DOWNLOADING, 0, 0))
                        installer.install(item, installer.versionDir(item), report).also(onInstalled)
                    }
                onFinished(installed)
            }
            publish(finished)
        } catch (e: CancellationException) {
            publish(if (e.isTimeLimit()) JobState.Failed(current, ErrorCode.NET_INTERRUPTED, null) else JobState.Idle)
            throw e
        } catch (e: JiudgeException) {
            publish(JobState.Failed(current, e.code, e.httpStatus))
        }
    }

    private fun CancellationException.isTimeLimit(): Boolean =
        generateSequence<Throwable>(this) { it.cause }.any { it is TimeLimitException }

    private fun percent(progress: InstallProgress): Int =
        if (progress.total <= 0) 0 else (progress.done * 100 / progress.total).toInt().coerceIn(0, 100)
}
