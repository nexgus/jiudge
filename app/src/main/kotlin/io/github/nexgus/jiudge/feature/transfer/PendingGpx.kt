package io.github.nexgus.jiudge.feature.transfer

import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.SafeWrite
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

private const val VERSION = 1

/** 待匯入的 GPX 副本 (PIS §2.12). 同一時間只有一份. 皆會讀寫檔案, 不可在主執行緒呼叫. */
internal class PendingGpx {
    /** 一份副本. [id] 用於區分先後的副本, 使處理完較早的一份時不刪除較晚的. */
    class Copy(
        val id: Long,
        val source: GpxSource,
    )

    private var id = 0L

    /** 以 [source] 的內容取代副本. 失敗時沒有任何副本. 取消時 ([ensureActive] 擲出例外) 原有的副本不變. */
    fun replace(
        source: GpxSource,
        ensureActive: () -> Unit,
    ) {
        try {
            val name = source.displayName()
            val temp = SafeWrite.writeTemp(AppPaths.pendingGpx) { out -> source.openLimited(ensureActive).use { it.copyTo(out) } }
            synchronized(this) {
                try {
                    // 等待期間可能已收到更新的檔案.
                    ensureActive()
                } catch (e: RuntimeException) {
                    temp.delete()
                    throw e
                }
                // 說明最後才寫入, 使中斷時不會以舊的檔名搭配新的內容.
                AppPaths.pendingGpxInfo.delete()
                SafeWrite.publish(temp, AppPaths.pendingGpx)
                val info = JSONObject().put("v", VERSION).put("displayName", name.orEmpty())
                SafeWrite.write(AppPaths.pendingGpxInfo) { it.write(info.toString().toByteArray()) }
                id++
            }
        } catch (e: IOException) {
            synchronized(this) {
                ensureActive()
                delete()
            }
            throw e
        }
    }

    /** 沒有完整的副本時為 null, 並刪除殘留的部分. */
    fun load(): Copy? =
        synchronized(this) {
            val name = readName()
            if (name == null || !AppPaths.pendingGpx.isFile) {
                delete()
                return null
            }
            Copy(id, FileGpxSource(AppPaths.pendingGpx, name.ifEmpty { null }))
        }

    /** 刪除 [copy]. 已由另一份取代時沒有作用. */
    fun delete(copy: Copy) = synchronized(this) { if (copy.id == id) delete() }

    fun delete() =
        synchronized(this) {
            AppPaths.pendingGpxInfo.delete()
            AppPaths.pendingGpx.delete()
            Unit
        }

    private fun readName(): String? =
        try {
            JSONObject(AppPaths.pendingGpxInfo.readText()).takeIf { it.optInt("v") == VERSION }?.optString("displayName")
        } catch (_: IOException) {
            null
        } catch (_: JSONException) {
            null
        }
}
