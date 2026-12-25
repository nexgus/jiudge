package io.github.nexgus.jiudge.core.storage

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption

/**
 * 刪除先前版本存入 Jiudge 資料夾的照片複本 (PIS §3.1). 有存取權時只嘗試一次.
 *
 * @param notify 通知媒體資料庫資料夾已刪除.
 */
internal class LegacyPhotoCopies(
    private val notify: (File) -> Unit,
) {
    private var isAttempted = false

    /**
     * 刪除 [folder] 與其全部的內容. 個別檔案無法刪除時繼續刪除其餘, 不拋出.
     *
     * @param folder 沒有存取權時為 null, 這時不視為已嘗試.
     */
    @Synchronized
    fun delete(folder: () -> File?) {
        if (isAttempted) return
        val photos = folder() ?: return
        isAttempted = true
        if (!isFolder(photos)) return
        val deleted = mutableListOf<File>()
        deleteTree(photos, deleted)
        // 部分無法刪除時, 其餘的複本仍須自相簿消失.
        (deleted + photos).distinct().forEach(notify)
    }

    /** 刪除成功的資料夾加入 [deleted]. */
    private fun deleteTree(
        folder: File,
        deleted: MutableList<File>,
    ) {
        for (file in folder.listFiles().orEmpty()) if (isFolder(file)) deleteTree(file, deleted) else file.delete()
        if (folder.delete()) deleted += folder
    }

    /** 符號連結不視為資料夾, 使刪除不及於它所指的位置. */
    private fun isFolder(file: File): Boolean = Files.isDirectory(file.toPath(), LinkOption.NOFOLLOW_LINKS)
}
