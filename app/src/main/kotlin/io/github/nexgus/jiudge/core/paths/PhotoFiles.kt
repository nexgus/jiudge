package io.github.nexgus.jiudge.core.paths

import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeDirs
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.MediaScan
import io.github.nexgus.jiudge.core.storage.RecordingId
import io.github.nexgus.jiudge.core.storage.deleteFile
import java.io.File

/** [PhotoStore] 中不涉及圖片內容的部分. 與它分開, 使 [PathStore] 不需要 Context. */
internal object PhotoFiles {
    fun dir(recId: String): File {
        // 識別碼有誤時, 刪除的對象會是照片子資料夾以外的資料夾.
        require(RecordingId.isValid(recId)) { "invalid recording id" }
        return File(JiudgeDirs.photos(), recId)
    }

    /** 資料夾不存在時為空. 存在而無法列出時拋出 NO_ACCESS, 避免照片被誤認為已移除. */
    fun list(recId: String): List<String> {
        val dir = dir(recId)
        if (!dir.isDirectory) return emptyList()
        val files = dir.listFiles() ?: throw JiudgeException(ErrorCode.NO_ACCESS)
        return files.filter { it.isFile && !it.name.startsWith(".") }.map { it.name }.sorted()
    }

    /** 移除最後一張時, 資料夾一併刪除. */
    fun remove(
        recId: String,
        file: String,
    ) {
        val dir = dir(recId)
        deleteFile(File(dir, file))
        // 仍有其他檔案時, 系統不刪除資料夾.
        dir.delete()
    }

    fun removeAll(recId: String) {
        val dir = dir(recId)
        if (!dir.exists()) return
        dir.deleteRecursively()
        MediaScan.notify(dir)
    }
}
