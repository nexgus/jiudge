package io.github.nexgus.jiudge.core.paths

import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeDirs
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.MediaScan
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.PathSummary
import io.github.nexgus.jiudge.core.storage.SafeWrite
import io.github.nexgus.jiudge.core.storage.Summary
import io.github.nexgus.jiudge.core.storage.deleteFile
import io.github.nexgus.jiudge.core.storage.randomHex
import java.io.File
import java.io.IOException

/** 可以讀取的路線檔案的摘要, 與無法讀取的檔案數. */
data class Listing(
    val paths: List<PathSummary>,
    val unreadable: Int,
) {
    companion object {
        /** 由 [PathStore.scan] 的結果產生. */
        fun of(entries: Map<String, Summary>): Listing =
            Listing(entries.values.mapNotNull { it.path }, entries.values.count { it.path == null })
    }
}

/** 已寫成暫存檔而尚未改名的路線檔案. [target] 為正式的檔名. */
data class TempFile(
    val temp: File,
    val target: String,
)

/**
 * 路線子資料夾中的路線檔案 (PIS §4.2.7). 失敗時拋出 [JiudgeException], 錯誤代碼見表 4-4.
 *
 * 路線以檔名指稱. 先前版本的子資料夾中因同名而無法搬移的檔案, 以 `../plans/` 或 `../tracks/` 加上檔名指稱.
 *
 * 鎖定與序列化以行程為範圍, 因此主 Activity 與錄製服務可以各自建立一個. 皆會讀寫檔案, 不可在主執行緒呼叫.
 */
class PathStore {
    /** 全部的路線檔案. 每次重新讀取全部的內容. */
    fun list(): Listing = Listing.of(scan(emptyMap()))

    /**
     * 全部路線檔案的摘要, 以檔名為鍵, 供寫入摘要快取 (PIS §2.9).
     * 大小與修改時刻皆與 [cached] 相符者不讀取檔案.
     */
    fun scan(cached: Map<String, Summary>): Map<String, Summary> =
        buildMap {
            for ((name, file) in files()) {
                // 先取得大小與修改時刻再讀取, 使讀取途中被改寫的檔案於下次重新讀取.
                val size = file.length()
                val mtime = file.lastModified()
                val hit = cached[name]?.takeIf { it.size == size && it.mtime == mtime }
                val summary = hit ?: summarize(name, file, size, mtime)
                if (hit != null || file.exists()) put(name, summary)
            }
        }

    fun load(file: String): SavedPath {
        moveLegacyFiles()
        return read(file)
    }

    /** [name] 是否未被其他路線使用. [except] 為正在改名或取代的檔案. */
    fun isNameAvailable(
        name: String,
        except: String?,
    ): Boolean = isNameAvailable(name, setOfNotNull(except))

    /** 寫成新檔, 回傳檔名. */
    fun saveNew(
        path: SavedPath,
        name: String,
    ): String =
        synchronized(LOCK) {
            moveLegacyFiles()
            checkAvailable(name)
            publishAs(writeContent(path, name, targetFor(name, path.createdAt, null)))
        }

    /** 以 [path] 取代 [file], 回傳新檔名. */
    fun replace(
        file: String,
        path: SavedPath,
        name: String,
    ): String =
        synchronized(LOCK) {
            moveLegacyFiles()
            // 名稱沒有改變時不檢查重複, 使同名的兩個檔案仍可移除地點.
            val current = headerOf(existing(file))?.name
            if (current == null || !PathName.isSame(current, name)) checkAvailable(name, file)
            rewrite(file, path, name)
        }

    /** 回傳新檔名. */
    fun rename(
        file: String,
        newName: String,
    ): String =
        synchronized(LOCK) {
            moveLegacyFiles()
            checkUnlocked(file)
            val path = read(file)
            checkAvailable(newName, file)
            rewrite(file, path, newName)
        }

    /** 仍存在, 且只有 [file] 使用的照片複本. [file] 無法讀取時為空. */
    fun exclusivePhotos(file: String): List<String> {
        val path =
            try {
                load(file)
            } catch (e: JiudgeException) {
                if (e.code == ErrorCode.NO_ACCESS) throw e
                return emptyList()
            }
        val others = otherUsers(file, path.recId ?: return emptyList())
        if (null in others) return emptyList()
        return path.photos
            .map { it.file }
            .distinct()
            .filter { photo -> others.none { photo in it!! } }
    }

    /** 刪除 [file] 與只有它使用的照片複本. 照片複本刪除失敗時不拋出. */
    fun delete(file: String) {
        synchronized(LOCK) {
            moveLegacyFiles()
            checkUnlocked(file)
            val source = resolve(file)
            if (!source.exists()) return
            val parsed = runCatching { source.bufferedReader().use(TraceCodec::read) }.getOrNull()
            val recId = parsed?.header?.recId
            val others = recId?.let { otherUsers(file, it) }.orEmpty()
            deleteFile(source)
            when {
                recId == null || null in others -> Unit
                others.isEmpty() -> PhotoFiles.removeAll(recId)
                else ->
                    parsed
                        .photoFiles()
                        .filter { photo -> others.none { photo in it!! } }
                        .forEach { runCatching { PhotoFiles.remove(recId, it) } }
            }
        }
    }

    /** 從軌跡移除照片 [photo]. 其他路線檔案也使用這份複本時, 只移除紀錄. */
    fun removePhoto(
        file: String,
        photo: String,
    ) {
        synchronized(LOCK) {
            moveLegacyFiles()
            val path = read(file)
            val recId = path.recId
            if (recId == null || path.photos.none { it.file == photo }) return
            if (otherUsers(file, recId).any { it == null || photo in it }) {
                // 名稱沒有改變, 因此不檢查重複, 使同名的兩個檔案仍可移除照片.
                rewrite(file, path.copy(photos = path.photos.filter { it.file != photo }), path.name)
            } else {
                PhotoFiles.remove(recId, photo)
            }
        }
    }

    /** 使 [file] 不得改名或刪除, 直到 [unlock]. 進行中的改名或刪除完成後才回傳. */
    fun lock(file: String) {
        synchronized(LOCK) { locked += file }
    }

    fun unlock(file: String) {
        synchronized(LOCK) { locked -= file }
    }

    /**
     * 以 [name] 儲存時的檔名, 供 [writeTemp] 使用. [source] 為被取代的檔案, 新檔時為 null.
     *
     * 名稱與 [source] 相同 (不分大小寫) 時檔名不變. 公開儲存空間的檔名不分大小寫, 只差大小寫的新檔名
     * 即為原檔, 若當作另一個檔案, 刪除原檔時會刪除新的內容.
     */
    fun targetFor(
        name: String,
        createdAt: Long,
        source: String?,
    ): String {
        val current = source?.takeUnless { it.startsWith(LEGACY_PREFIX) }
        if (current != null && headerOf(resolve(current))?.name?.let { PathName.isSame(it, name) } == true) return current
        return numberedNames(pathBaseName(PathName.trim(name), createdAt), PATH_SUFFIX)
            .map { if (it.equals(current, ignoreCase = true)) current!! else it }
            .first { it == current || !File(JiudgeDirs.paths(), it).exists() }
    }

    /**
     * 把 [path] 寫成 [target] 的暫存檔, 不改名 (PIS §2.2). [target] 由 [targetFor] 取得.
     *
     * 不再繼續時, 由呼叫者刪除 [TempFile.temp].
     */
    fun writeTemp(
        path: SavedPath,
        name: String,
        target: String,
    ): TempFile =
        synchronized(LOCK) {
            checkRecordingName(name, target)
            writeContent(path, name, target)
        }

    /**
     * 把 [writeTemp] 的結果改名為正式的檔名, 並回傳它. 失敗時刪除暫存檔.
     *
     * 正式的檔名與被接續的原檔不同時, 原檔由呼叫者解除鎖定後以 [delete] 刪除.
     */
    fun publish(temp: TempFile): String =
        synchronized(LOCK) {
            try {
                val name = headerOf(temp.temp)?.name ?: throw JiudgeException(ErrorCode.IO_ERROR)
                // 寫成暫存檔之後, 其他儲存可能已使用同一個名稱.
                checkRecordingName(name, temp.target)
            } catch (e: JiudgeException) {
                temp.temp.delete()
                throw e
            }
            publishAs(temp)
        }

    /** 路線子資料夾中 [file] 的檔頭的版次, 包括暫存檔. 檔案不存在或檔頭無效時為 null. */
    fun rev(file: String): String? = headerOf(resolve(file))?.rev

    private fun writeContent(
        path: SavedPath,
        name: String,
        target: String,
    ): TempFile {
        val trimmed = PathName.trim(name)
        require(trimmed.isNotEmpty()) { "blank name" }
        require(if (path.kind == PathKind.PLAN) path.segments.isNotEmpty() else path.sections.any { it.points.isNotEmpty() }) {
            "nothing to save"
        }
        // 呼叫者持有的內容可能早於照片的移除, 因此寫入時再次確認照片複本仍存在.
        val existing =
            path.photos
                .takeIf { it.isNotEmpty() }
                ?.let { photoFiles(path.recId) }
                .orEmpty()
        val records = path.copy(photos = path.photos.filter { it.file in existing }).toRecords()
        val header = path.toHeader(trimmed).copy(rev = randomHex(REV_LENGTH))
        val temp = SafeWrite.writeTemp(File(JiudgeDirs.paths(), target)) { TraceCodec.write(it.bufferedWriter(), header, records) }
        return TempFile(temp, target)
    }

    private fun publishAs(temp: TempFile): String {
        val target = File(JiudgeDirs.paths(), temp.target)
        SafeWrite.publish(temp.temp, target)
        MediaScan.notify(target)
        return temp.target
    }

    /** 以 [path] 取代 [file], 不檢查名稱是否重複. 原檔無法刪除時, 刪除新檔而使原檔維持原狀. */
    private fun rewrite(
        file: String,
        path: SavedPath,
        name: String,
    ): String {
        val target = publishAs(writeContent(path, name, targetFor(name, path.createdAt, file)))
        if (target != file) {
            try {
                deleteFile(resolve(file))
            } catch (e: JiudgeException) {
                File(JiudgeDirs.paths(), target).delete()
                throw e
            }
        }
        return target
    }

    private fun isNameAvailable(
        name: String,
        except: Set<String>,
    ): Boolean = files().none { (key, file) -> key !in except && isNamed(file, name) }

    private fun checkAvailable(
        name: String,
        vararg except: String,
    ) {
        if (!isNameAvailable(name, except.toSet())) throw JiudgeException(ErrorCode.DUPLICATE_NAME)
    }

    /** 接續錄製的原檔不與自己比對. 它位於先前版本的子資料夾時, 檔名與 [target] 不同, 因此以鎖定判定. */
    private fun checkRecordingName(
        name: String,
        target: String,
    ) = checkAvailable(name, target, *locked.toTypedArray())

    private fun checkUnlocked(file: String) {
        if (file in locked) throw JiudgeException(ErrorCode.LOCKED)
    }

    /** [file] 是否為名稱與 [name] 相同, 且可以讀取的路線檔案. 名稱不同者只讀取檔頭. */
    private fun isNamed(
        file: File,
        name: String,
    ): Boolean =
        headerOf(file)?.name?.let { PathName.isSame(it, name) } == true &&
            runCatching { contentOf(file) { emptySet() } }.getOrNull() != null

    /**
     * [file] 以外, 錄製識別碼同為 [recId] 的路線檔案各自列出的照片. 無法讀取而無從得知者為 null.
     */
    private fun otherUsers(
        file: String,
        recId: String,
    ): List<Set<String>?> =
        files()
            .filterKeys { it != file }
            .values
            .filter { runCatching { it.bufferedReader().use(TraceCodec::readRecordingId) }.getOrNull() == recId }
            .map { other ->
                val parsed = runCatching { other.bufferedReader().use(TraceCodec::read) }.getOrNull()
                parsed?.takeIf { it.isPath() }?.photoFiles()
            }

    private fun TraceCodec.Parsed.photoFiles(): Set<String> = records.filterIsInstance<TraceCodec.Record.Photo>().map { it.file }.toSet()

    private fun TraceCodec.Parsed.isPath(): Boolean = records.any { it is TraceCodec.Record.Segment || it is TraceCodec.Record.Point }

    private fun read(file: String): SavedPath {
        val source = existing(file)
        return try {
            contentOf(source, ::photoFiles)
        } catch (e: IOException) {
            if (!source.exists()) throw JiudgeException(ErrorCode.NOT_FOUND, e)
            val code = SafeWrite.toJiudgeException(e).code
            throw JiudgeException(if (code == ErrorCode.NO_ACCESS) code else ErrorCode.UNREADABLE, e)
        } ?: throw JiudgeException(ErrorCode.UNREADABLE)
    }

    /** 不是有效的路線檔案時為 null. [photosOf] 為錄製識別碼的照片複本, 只在檔案列有照片時呼叫. */
    private fun contentOf(
        file: File,
        photosOf: (String?) -> Set<String>,
    ): SavedPath? {
        val parsed = file.bufferedReader().use(TraceCodec::read) ?: return null
        val photos = if (parsed.photoFiles().isEmpty()) emptySet() else photosOf(parsed.header.recId)
        return parsed.toSavedPath(parsed.header.createdAt!!, photos)
    }

    private fun photoFiles(recId: String?): Set<String> = recId?.let { PhotoFiles.list(it).toSet() }.orEmpty()

    private fun summarize(
        name: String,
        file: File,
        size: Long,
        mtime: Long,
    ): Summary =
        try {
            Summary(size, mtime, contentOf(file) { emptySet() }?.toSummary(name))
        } catch (_: IOException) {
            // 讀取的錯誤可能是一時的. 不會相符的大小使它不被快取採用.
            Summary(UNKNOWN_SIZE, mtime, null)
        }

    private fun headerOf(file: File): TraceCodec.Header? =
        try {
            file.bufferedReader().use(TraceCodec::readHeader)
        } catch (_: IOException) {
            null
        }

    private fun existing(file: String): File = resolve(file).takeIf { it.isFile } ?: throw JiudgeException(ErrorCode.NOT_FOUND)

    private fun resolve(file: String): File =
        if (file.startsWith(LEGACY_PREFIX)) File(JiudgeDirs.root(), file.removePrefix(LEGACY_PREFIX)) else File(JiudgeDirs.paths(), file)

    /** 全部的路線檔案, 以指稱它的檔名為鍵. */
    private fun files(): Map<String, File> {
        moveLegacyFiles()
        val current = pathFiles(JiudgeDirs.paths()).associateBy { it.name }
        return current + legacyDirs().flatMap(::pathFiles).associateBy { "$LEGACY_PREFIX${it.parentFile!!.name}/${it.name}" }
    }

    private fun pathFiles(dir: File): List<File> =
        when {
            !dir.isDirectory -> emptyList()
            else -> dir.listFiles(::isPathFile)?.toList() ?: throw JiudgeException(ErrorCode.NO_ACCESS)
        }

    private fun isPathFile(file: File): Boolean = file.name.endsWith(PATH_SUFFIX) && !file.name.startsWith(".") && file.isFile

    private fun legacyDirs(): List<File> = LEGACY_DIRS.map { File(JiudgeDirs.root(), it) }.filter { it.isDirectory }

    /** 把先前版本的子資料夾中的路線檔案搬入路線子資料夾 (PIS §3.1). 同名或搬移失敗者留在原處. */
    private fun moveLegacyFiles() {
        if (legacyDirs().isEmpty()) return
        synchronized(MOVE_LOCK) {
            for (dir in legacyDirs()) {
                for (file in dir.listFiles(::isPathFile).orEmpty()) {
                    val target = File(JiudgeDirs.paths(), file.name)
                    if (target.exists() || runCatching { JiudgeDirs.ensure(target.parentFile!!) }.isFailure) continue
                    if (file.renameTo(target)) MediaScan.notify(target)
                }
                // 只有空的資料夾會被刪除.
                dir.delete()
            }
        }
    }

    private companion object {
        const val LEGACY_PREFIX = "../"
        val LEGACY_DIRS = listOf("plans", "tracks")
        const val REV_LENGTH = 8
        const val UNKNOWN_SIZE = -1L

        val LOCK = Any()

        // list 與 load 不取得 LOCK, 而搬移須避免同時進行.
        val MOVE_LOCK = Any()
        val locked = mutableSetOf<String>()
    }
}
