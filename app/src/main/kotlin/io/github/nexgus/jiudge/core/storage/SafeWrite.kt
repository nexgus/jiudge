package io.github.nexgus.jiudge.core.storage

import android.system.ErrnoException
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.nio.file.AccessDeniedException
import java.nio.file.Files
import kotlin.random.Random

/** 以暫存名稱寫入, 同步後以改名方式取代目標 (PIS §3.3). */
object SafeWrite {
    // Linux 的 errno, Android 各處理器架構皆相同. 不引用 OsConstants, 因為它的值在單元測試中皆為 0.
    private const val EPERM = 1
    private const val EACCES = 13
    private const val ENOSPC = 28

    /**
     * 以 [body] 的輸出取代 [target]. 失敗時刪除暫存名稱的檔案並拋出, [target] 維持原狀.
     *
     * [body] 可以關閉傳入的串流, 同步與改名不受影響. [body] 拋出的例外不是 [IOException] 時原樣拋出.
     */
    fun write(
        target: File,
        body: (OutputStream) -> Unit,
    ) = publish(writeTemp(target, body), target)

    /** 符合者可能是寫入中的檔案, 不列出, 並於行程啟動時刪除. */
    fun isTempName(name: String): Boolean = name.startsWith(".") && name.endsWith(".tmp")

    /** 只寫成 [target] 的暫存檔並同步, 不改名. 供須在改名之前先寫入其他紀錄的呼叫者使用. */
    internal fun writeTemp(
        target: File,
        body: (OutputStream) -> Unit,
    ): File {
        val dir = target.absoluteFile.parentFile ?: throw JiudgeException(ErrorCode.DIR_CREATE_FAILED)
        JiudgeDirs.ensure(dir)
        val temp = File(dir, tempName(target.name))
        try {
            FileOutputStream(temp).use { file ->
                val out = KeepOpenStream(file)
                body(out)
                out.flush()
                file.fd.sync()
            }
        } catch (e: Throwable) {
            temp.delete()
            throw if (e is IOException) toJiudgeException(e) else e
        }
        return temp
    }

    /** 把 [writeTemp] 的結果改名為 [target]. 失敗時刪除 [temp]. */
    internal fun publish(
        temp: File,
        target: File,
    ) {
        if (!temp.renameTo(target)) {
            temp.delete()
            throw JiudgeException(ErrorCode.IO_ERROR)
        }
    }

    internal fun toJiudgeException(e: IOException): JiudgeException {
        if (e is JiudgeException) return e
        val errno = generateSequence<Throwable>(e) { it.cause }.filterIsInstance<ErrnoException>().firstOrNull()?.errno
        return JiudgeException(codeOf(errno), e)
    }

    internal fun codeOf(errno: Int?): ErrorCode =
        when (errno) {
            ENOSPC -> ErrorCode.NO_SPACE
            EACCES, EPERM -> ErrorCode.NO_ACCESS
            else -> ErrorCode.IO_ERROR
        }

    private fun tempName(name: String): String = ".$name.${randomHex(8)}.tmp"

    /** 關閉時只送出緩衝的內容, 使寫入的函數關閉串流之後仍能同步檔案. */
    private class KeepOpenStream(
        out: OutputStream,
    ) : BufferedOutputStream(out) {
        override fun close() = flush()
    }
}

/** 刪除 [file], 已不存在時沒有作用. 不使用 [File.delete], 因為它不回報失敗的原因. */
internal fun deleteFile(file: File) {
    try {
        Files.deleteIfExists(file.toPath())
    } catch (e: AccessDeniedException) {
        throw JiudgeException(ErrorCode.NO_ACCESS, e)
    } catch (e: IOException) {
        throw JiudgeException(ErrorCode.IO_ERROR, e)
    }
}

/** [length] 個隨機的小寫十六進位字元. */
internal fun randomHex(
    length: Int,
    random: Random = Random.Default,
): String = buildString { repeat(length) { append("0123456789abcdef"[random.nextInt(16)]) } }
