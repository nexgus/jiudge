package io.github.nexgus.jiudge.feature.planning

import io.github.nexgus.jiudge.core.paths.PlanDraft
import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.SafeWrite
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

/** 規劃草稿的檔案 (PIS §2.3). */
internal class DraftFile(
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher,
) {
    sealed interface Content {
        data object None : Content

        data object Unreadable : Content

        data class Valid(
            val draft: PlanDraft,
        ) : Content
    }

    private val writing = Mutex()

    @Volatile
    private var latest: PlanDraft? = null

    /** 以 [draft] 取代草稿, 為 null 時刪除. 在背景寫入. */
    fun put(draft: PlanDraft?) {
        latest = draft
        // 寫入時才取得內容, 使較早的寫入不會蓋過較晚的.
        scope.launch(io) { writing.withLock { store(latest) } }
    }

    suspend fun read(): Content =
        withContext(io) {
            val file = AppPaths.draft
            if (!file.exists()) return@withContext Content.None
            try {
                file.bufferedReader().use(PlanDraft::read)?.let(Content::Valid) ?: Content.Unreadable
            } catch (_: IOException) {
                Content.Unreadable
            }
        }

    /** 失敗時不告知, 因為編輯的內容仍在, 下一次變更時再寫入. */
    private fun store(draft: PlanDraft?) {
        if (draft == null) {
            AppPaths.draft.delete()
            return
        }
        try {
            SafeWrite.write(AppPaths.draft) { draft.write(it.bufferedWriter()) }
        } catch (_: IOException) {
            return
        }
    }
}
