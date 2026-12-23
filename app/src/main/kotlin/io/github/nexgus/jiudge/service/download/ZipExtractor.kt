package io.github.nexgus.jiudge.service.download

import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.ManifestFile
import io.github.nexgus.jiudge.core.storage.SafeWrite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/** 解壓縮壓縮檔中指定的項目. */
internal object ZipExtractor {
    private const val BUFFER_SIZE = 64 * 1024

    /**
     * 把 [zip] 中 [keep] 選取的檔案解壓縮到 [dir], 回傳相對於 [dir] 的路徑與大小. 已存在的檔案被取代.
     *
     * 壓縮檔損毀, CRC 不符, 或項目的位置在 [dir] 之外時拋出 `FILE_CORRUPT`. 寫入的失敗依其原因拋出.
     */
    suspend fun extract(
        zip: File,
        dir: File,
        keep: (String) -> Boolean,
        progress: Progress,
    ): List<ManifestFile> =
        withContext(Dispatchers.IO) {
            val context = currentCoroutineContext()
            reading { ZipFile(zip) }.use { archive ->
                val entries =
                    archive
                        .entries()
                        .asSequence()
                        .filter { !it.isDirectory && keep(it.name) }
                        .toList()
                val total = entries.sumOf { it.size.coerceAtLeast(0) }
                var written = 0L
                progress.onProgress(0, total)
                entries.map { entry ->
                    val target = resolve(dir, entry)
                    val crc = CRC32()
                    SafeWrite.write(target) { output ->
                        reading { archive.getInputStream(entry) }.use { input ->
                            val buffer = ByteArray(BUFFER_SIZE)
                            while (true) {
                                context.ensureActive()
                                val count = reading { input.read(buffer) }
                                if (count < 0) break
                                output.write(buffer, 0, count)
                                crc.update(buffer, 0, count)
                                written += count
                                progress.onProgress(written, total)
                            }
                        }
                        // ZipFile 不檢查 CRC. 在此拋出使損毀的內容不取代目標.
                        if (crc.value != entry.crc) throw JiudgeException(ErrorCode.FILE_CORRUPT)
                    }
                    ManifestFile(entry.name, target.length())
                }
            }
        }

    private fun resolve(
        dir: File,
        entry: ZipEntry,
    ): File {
        val root = dir.canonicalFile
        val target = File(root, entry.name).canonicalFile
        if (!target.path.startsWith(root.path + File.separator)) throw JiudgeException(ErrorCode.FILE_CORRUPT)
        return target
    }

    /** 讀取壓縮檔的失敗, 與寫入檔案的失敗分開. */
    private inline fun <T> reading(block: () -> T): T =
        try {
            block()
        } catch (e: IOException) {
            throw JiudgeException(ErrorCode.FILE_CORRUPT, e)
        }
}
