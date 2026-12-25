package io.github.nexgus.jiudge.service.video

import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.photos.AlbumPhoto
import io.github.nexgus.jiudge.core.photos.PhotoAlbum
import io.github.nexgus.jiudge.core.photos.PhotoReader
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeDirs
import io.github.nexgus.jiudge.core.storage.JiudgeException
import java.io.File

/**
 * 開始製作時的錄製軌跡, 照片與照片的描述. 之後使用者改名, 刪除軌跡, 移除照片或編輯描述, 皆不影響製作中的影片 (AD-15).
 *
 * @property path 全部的錄製區段皆至少有一點.
 * @property photos 依拍攝的先後排列.
 */
internal class VideoSnapshot(
    val path: SavedPath,
    val photos: List<Photo>,
) {
    /**
     * @property file 照原樣複製的照片檔, 尚未轉正.
     * @property description 沒有描述時為 null.
     */
    class Photo(
        val file: File,
        val takenAt: Long,
        val description: String?,
    )

    companion object {
        /**
         * 讀取錄製軌跡 [file], 並把相簿中的 [selected] 複製到 [dir]. 已不在手機上或無法讀取的照片略過.
         *
         * @throws JiudgeException 錄製軌跡無法讀取, 相簿無法查詢, 或空間不足.
         */
        fun take(
            file: String,
            selected: Set<PhotoKey>,
            dir: File,
            album: PhotoAlbum,
            reader: PhotoReader,
        ): VideoSnapshot {
            val loaded = PathStore().load(file)
            val path = loaded.copy(sections = loaded.sections.filter { it.points.isNotEmpty() })
            if (path.sections.isEmpty()) throw JiudgeException(ErrorCode.UNREADABLE)
            JiudgeDirs.ensure(dir)
            val wanted = loaded.photos.filter { it.key in selected }.sortedBy { it.key.takenAt }
            val found = album.find(wanted.map { it.key })
            val photos =
                wanted.mapIndexedNotNull { i, photo ->
                    val copy = File(dir, "photo-$i")
                    val isCopied = found[photo.key]?.let { reader.isReadable(it) && copy(reader, it, copy) } == true
                    if (isCopied) Photo(copy, photo.key.takenAt, photo.description) else null
                }
            return VideoSnapshot(path, photos)
        }

        /** 照片無法讀取時為 false. 寫入的錯誤原樣拋出. */
        private fun copy(
            reader: PhotoReader,
            photo: AlbumPhoto,
            target: File,
        ): Boolean =
            try {
                reader.copyTo(photo, target)
                true
            } catch (e: JiudgeException) {
                if (e.code != ErrorCode.NOT_FOUND && e.code != ErrorCode.SOURCE_UNREADABLE) throw e
                false
            }
    }
}
