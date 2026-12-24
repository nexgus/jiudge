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
import java.util.concurrent.ConcurrentHashMap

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

/** 已寫成暫存檔而尚未改名的路線檔案. [target] 指稱正式的檔案, [rev] 為檔頭的版次. */
data class TempFile(
    val temp: File,
    val target: String,
    val rev: String,
)

/**
 * 規劃路線與錄製軌跡兩個子資料夾中的路線檔案 (PIS §4.2.7). 失敗時拋出 [JiudgeException], 錯誤代碼見表 4-4.
 *
 * 檔案以相對於 Jiudge 資料夾的路徑指稱, 即 `plans/` 或 `tracks/` 加上檔名. 先前版本的 `paths/` 中無法搬移的檔案以
 * `paths/` 加上檔名指稱.
 *
 * 鎖定與序列化以行程為範圍, 因此主 Activity 與錄製服務可以各自建立一個. 皆會讀寫檔案, 不可在主執行緒呼叫.
 */
class PathStore {
    /** 全部的路線檔案. 每次重新讀取全部的內容. */
    fun list(): Listing = Listing.of(scan(emptyMap()))

    /**
     * 全部路線檔案的摘要, 以指稱檔案的路徑為鍵, 供寫入摘要快取 (PIS §2.9).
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

    fun load(file: String): SavedPath = read(current(file))

    /**
     * 先前保存的指稱 [stored] 換為現行的指稱. 先前的版本只保存檔名, 或在兩個子資料夾之前加上 `../`.
     *
     * 只有檔名時先在 [preferred] 的子資料夾中尋找. 檔案不存在時, 結果指稱不存在的檔案.
     */
    fun referenceOf(
        stored: String,
        preferred: PathKind = PathKind.TRACK,
    ): String {
        moveLegacyFiles()
        val relative = stored.removePrefix("../")
        val name = relative.removePrefix(OLD_PREFIX)
        // `paths/` 中的檔案可能已於之後搬移, 因此與只有檔名者相同.
        if ('/' in name || (name != relative && resolve(relative).isFile)) return relative
        val places = (listOf(preferred) + PathKind.entries).distinct().map { "${dirOf(it).name}/$name" } + "$OLD_PREFIX$name"
        return places.firstOrNull { resolve(it).isFile } ?: places.first()
    }

    /** 版次為 [rev] 的檔案, 沒有時為 null. 使用者複製過檔案而有數個時, 以 [stored] 所指者優先. */
    fun findRev(
        stored: String,
        rev: String,
    ): String? {
        val preferred = referenceOf(stored)
        if (headerOf(resolve(preferred))?.rev == rev) return preferred
        return files().entries.firstOrNull { (_, file) -> headerOf(file)?.rev == rev }?.key
    }

    fun exists(file: String): Boolean = resolve(current(file)).isFile

    /** [file] 的加入時間. 檔案不存在或檔頭無效時為 null. */
    fun createdAt(file: String): Long? = headerOf(resolve(file))?.createdAt

    /** [name] 是否未被其他路線使用. [except] 為正在改名或取代的檔案. */
    fun isNameAvailable(
        name: String,
        except: String?,
    ): Boolean = isNameAvailable(name, setOfNotNull(except))

    /** 在 [path] 的種類的子資料夾中寫成新檔, 回傳它的指稱. */
    fun saveNew(
        path: SavedPath,
        name: String,
    ): String =
        synchronized(LOCK) {
            moveLegacyFiles()
            checkAvailable(name)
            publishAs(writeContent(path, name, targetFor(path, name, null)))
        }

    /** 以 [path] 取代 [file], 回傳新的指稱. 子資料夾不變. */
    fun replace(
        file: String,
        path: SavedPath,
        name: String,
    ): String =
        synchronized(LOCK) {
            val source = current(file)
            // 名稱沒有改變時不檢查重複, 使同名的兩個檔案仍可移除地點.
            val oldName = headerOf(existing(source))?.name
            if (oldName == null || !PathName.isSame(oldName, name)) checkAvailable(name, source)
            rewrite(source, path, name)
        }

    /** 回傳新的指稱. 子資料夾不變. */
    fun rename(
        file: String,
        newName: String,
    ): String =
        synchronized(LOCK) {
            val source = current(file)
            checkUnlocked(source)
            val path = read(source)
            checkAvailable(newName, source)
            rewrite(source, path, newName)
        }

    /** 刪除 [file] 時一併刪除的照片複本. [file] 無法讀取時為空. */
    fun exclusivePhotos(file: String): List<String> {
        val path =
            try {
                load(file)
            } catch (e: JiudgeException) {
                if (e.code == ErrorCode.NO_ACCESS) throw e
                return emptyList()
            }
        val recId = path.recId ?: return emptyList()
        val others = otherUsers(current(file), recId)
        if (null in others) return emptyList()
        // 資料夾整個刪除, 其中可能有軌跡沒有列出的照片.
        if (others.isEmpty()) return PhotoFiles.list(recId)
        return path.photos
            .map { it.file }
            .distinct()
            .filter { photo -> others.none { photo in it!! } }
    }

    /** 刪除 [file] 與只有它使用的照片複本. 照片複本刪除失敗時不拋出. */
    fun delete(file: String) {
        synchronized(LOCK) {
            val reference = current(file)
            checkUnlocked(reference)
            val source = resolve(reference)
            if (!source.exists()) return
            val parsed = runCatching { source.bufferedReader().use(TraceCodec::read) }.getOrNull()
            val recId = parsed?.header?.recId
            val others = recId?.let { otherUsers(reference, it) }.orEmpty()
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

    /** 從路線移除照片 [photo]. 其他路線檔案也使用這份複本時, 只移除紀錄. */
    fun removePhoto(
        file: String,
        photo: String,
    ) {
        synchronized(LOCK) {
            val source = current(file)
            val path = read(source)
            val recId = path.recId
            if (recId == null || path.photos.none { it.file == photo }) return
            if (otherUsers(source, recId).any { it == null || photo in it }) {
                // 名稱沒有改變, 因此不檢查重複, 使同名的兩個檔案仍可移除照片.
                rewrite(source, path.copy(photos = path.photos.filter { it.file != photo }), path.name)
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
     * 以 [name] 儲存 [path] 時的指稱, 供 [writeTemp] 使用. [source] 為被取代的檔案, 新檔時為 null.
     *
     * 取代時位於 [source] 的子資料夾, 新檔位於 [path] 的種類的子資料夾. 名稱與 [source] 相同 (不分大小寫)
     * 時檔名不變. 公開儲存空間的檔名不分大小寫, 只差大小寫的新檔名即為原檔, 若當作另一個檔案, 刪除原檔時會刪除新的內容.
     */
    fun targetFor(
        path: SavedPath,
        name: String,
        source: String?,
    ): String {
        val current = source?.takeUnless { it.startsWith(OLD_PREFIX) }
        if (current != null && headerOf(resolve(current))?.name?.let { PathName.isSame(it, name) } == true) return current
        val dir = current?.substringBefore('/') ?: dirOf(path.kind).name
        return numberedNames("$dir/${pathBaseName(PathName.trim(name), path.createdAt)}", PATH_SUFFIX)
            .map { if (it.equals(current, ignoreCase = true)) current!! else it }
            .first { it == current || !resolve(it).exists() }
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
     * 把 [writeTemp] 的結果改名為正式的檔名, 並回傳它的指稱. 失敗時刪除暫存檔.
     *
     * 結果與被接續的原檔不同時, 原檔由呼叫者解除鎖定後以 [delete] 刪除.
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

    /** 刪除剛寫成的 [file] 而保留照片複本, 供無法刪除原檔時恢復原狀. */
    fun withdraw(file: String) {
        resolve(file).delete()
    }

    private fun writeContent(
        path: SavedPath,
        name: String,
        target: String,
    ): TempFile {
        val trimmed = PathName.trim(name)
        require(trimmed.isNotEmpty()) { "blank name" }
        require(path.sections.any { it.points.isNotEmpty() }) { "nothing to save" }
        // 呼叫者持有的內容可能早於照片的移除, 因此寫入時再次確認照片複本仍存在.
        val existing =
            path.photos
                .takeIf { it.isNotEmpty() }
                ?.let { photoFiles(path.recId) }
                .orEmpty()
        val records = path.copy(photos = path.photos.filter { it.file in existing }).toRecords()
        val rev = randomHex(REV_LENGTH)
        val header = path.toHeader(trimmed).copy(rev = rev)
        val temp = SafeWrite.writeTemp(resolve(target)) { TraceCodec.write(it.bufferedWriter(), header, records) }
        return TempFile(temp, target, rev)
    }

    private fun publishAs(temp: TempFile): String {
        val target = resolve(temp.target)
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
        val target = publishAs(writeContent(path, name, targetFor(path, name, file)))
        if (target != file) {
            try {
                deleteFile(resolve(file))
            } catch (e: JiudgeException) {
                withdraw(target)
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

    /** 接續錄製的原檔不與自己比對. 它可能與 [target] 不同, 因此以鎖定判定. */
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
                parsed?.takeIf { it.contentKind() != null }?.photoFiles()
            }

    private fun TraceCodec.Parsed.photoFiles(): Set<String> = records.filterIsInstance<TraceCodec.Record.Photo>().map { it.file }.toSet()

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
        val kind = PathKind.entries.firstOrNull { dirOf(it).name == file.parentFile!!.name } ?: parsed.contentKind() ?: return null
        return parsed.toSavedPath(kind, parsed.header.createdAt!!, photos)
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

    private fun resolve(file: String): File = File(JiudgeDirs.root(), file)

    /** 搬移先前版本的檔案, 並把 [file] 換為搬移後的指稱. 呼叫者可能在搬移之前取得它. */
    private fun current(file: String): String {
        moveLegacyFiles()
        val source = resolve(file)
        return moved[source.path]?.takeUnless { source.exists() } ?: file
    }

    private fun dirOf(kind: PathKind): File =
        when (kind) {
            PathKind.PLAN -> JiudgeDirs.plans()
            PathKind.TRACK -> JiudgeDirs.tracks()
        }

    /** 全部的路線檔案, 以指稱它的路徑為鍵. */
    private fun files(): Map<String, File> {
        moveLegacyFiles()
        return (PathKind.entries.map(::dirOf) + JiudgeDirs.paths()).flatMap(::pathFiles).associateBy(::referenceTo)
    }

    private fun referenceTo(file: File): String = "${file.parentFile!!.name}/${file.name}"

    private fun pathFiles(dir: File): List<File> =
        when {
            !dir.isDirectory -> emptyList()
            else -> dir.listFiles(::isPathFile)?.toList() ?: throw JiudgeException(ErrorCode.NO_ACCESS)
        }

    private fun isPathFile(file: File): Boolean = file.name.endsWith(PATH_SUFFIX) && !file.name.startsWith(".") && file.isFile

    /**
     * 把先前版本的 `paths/` 中的路線檔案依內容分配到兩個子資料夾 (PIS §3.1). 使用者可能把備份複製回來,
     * 因此每次皆檢查. 無法判定種類, 鎖定中或搬移失敗者留在原處.
     */
    private fun moveLegacyFiles() {
        val dir = JiudgeDirs.paths()
        if (!dir.isDirectory) return
        synchronized(MOVE_LOCK) {
            for (file in dir.listFiles(::isPathFile).orEmpty()) {
                if (referenceTo(file) in locked) continue
                try {
                    kindOf(file)?.let { moveInto(dirOf(it), file) }
                } catch (_: IOException) {
                    continue
                }
            }
            // 只有空的資料夾會被刪除.
            dir.delete()
        }
    }

    /** `paths/` 中的 [file] 依內容判定的種類. 不是有效的路線檔案時為 null. */
    private fun kindOf(file: File): PathKind? {
        // 無法判定者每次皆留在原處, 內容沒有改變時不重新讀取.
        val stamp = Triple(file.path, file.length(), file.lastModified())
        if (stamp in unsortable) return null
        return file.bufferedReader().use(TraceCodec::read)?.contentKind() ?: null.also { unsortable += stamp }
    }

    /** 以改名搬移 [file]. [dir] 已有相同的檔案時只刪除 [file], 同名而內容不同時以編號的檔名搬移. */
    private fun moveInto(
        dir: File,
        file: File,
    ) {
        JiudgeDirs.ensure(dir)
        for (name in numberedNames(file.name.removeSuffix(PATH_SUFFIX), PATH_SUFFIX)) {
            val target = File(dir, name)
            if (!target.exists()) {
                if (file.renameTo(target)) {
                    moved[file.path] = referenceTo(target)
                    MediaScan.notify(target)
                }
                return
            }
            if (hasSameContent(file, target)) {
                if (file.delete()) moved[file.path] = referenceTo(target)
                return
            }
        }
    }

    private fun hasSameContent(
        a: File,
        b: File,
    ): Boolean = a.length() == b.length() && a.readBytes().contentEquals(b.readBytes())

    private companion object {
        const val OLD_PREFIX = "paths/"
        const val REV_LENGTH = 8
        const val UNKNOWN_SIZE = -1L

        val LOCK = Any()

        // list 與 load 不取得 LOCK, 而搬移須避免同時進行.
        val MOVE_LOCK = Any()

        // 鎖定與搬移由不同的執行緒進行.
        val locked: MutableSet<String> = ConcurrentHashMap.newKeySet()

        /** 本行程中由 `paths/` 搬移的檔案, 以原本的位置對照搬移後的指稱. */
        val moved = ConcurrentHashMap<String, String>()

        /** `paths/` 中無法判定種類的檔案的路徑, 大小與修改時刻. 只在取得 [MOVE_LOCK] 時存取. */
        val unsortable = mutableSetOf<Triple<String, Long, Long>>()
    }
}
