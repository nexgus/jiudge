package io.github.nexgus.jiudge.service.recording

import io.github.nexgus.jiudge.core.elevation.Elevation
import io.github.nexgus.jiudge.core.elevation.RunningTotals
import io.github.nexgus.jiudge.core.location.LocationFix
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PhotoFiles
import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeDirs
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.StartupCleanup
import org.junit.Assert.assertThrows
import java.io.RandomAccessFile
import kotlin.math.sin

/** 時刻的起點. */
internal const val T0 = 1_766_112_000_000L

/** 模擬行程被結束. 不是 IOException, 因此不會被當作寫入失敗. */
internal class Killed : RuntimeException()

/** 起伏的地形, 使累計爬升不為零. */
internal fun hills(
    lat: Double,
    @Suppress("UNUSED_PARAMETER") lon: Double,
): Elevation = Elevation.Value((500 + 60 * sin(lat * 4000)).toFloat())

/** 以可控制的時鐘與寫入端建立錄製, 並模擬行程重新執行. */
internal class RecordingSessionHarness {
    /** 時鐘, 自 [T0] 起的秒數. */
    var second = 0

    /** 取代錄製暫存檔的寫入. */
    var writing: ((RandomAccessFile, ByteArray) -> Unit)? = null
    var writeFailures = 0
    var photosReadable = true
    val store = PathStore()

    init {
        resetStatus()
    }

    var session = newSession()
        private set

    private fun newSession() =
        RecordingSession(
            store = store,
            newTotals = { RunningTotals(::hills) },
            listPhotos = { if (photosReadable) PhotoFiles.list(it) else throw JiudgeException(ErrorCode.NO_ACCESS) },
            removePhoto = PhotoFiles::remove,
            onWriteFailed = { writeFailures++ },
            journal = RecordingJournal { file, bytes -> writing?.invoke(file, bytes) ?: file.write(bytes) },
            clock = { T0 + second * 1000L },
        )

    /** 行程結束後重新執行, 依實際的順序先清除暫存再檢查錄製暫存檔. */
    fun restart(recover: Boolean = true) {
        RecordingStatus.sourceFile.value?.let(store::unlock)
        resetStatus()
        writing = null
        StartupCleanup.cleanJiudge(JiudgeDirs.root())
        StartupCleanup.cleanApp(AppPaths.root)
        session = newSession()
        if (recover) session.recover()
    }

    /** 走到第 [seconds] 秒處, 每次皆寫入一點. */
    fun walk(vararg seconds: Int) =
        seconds.forEach {
            second = it
            session.onFix(fixAt(it))
        }

    fun failWrites(code: ErrorCode = ErrorCode.NO_SPACE) {
        writing = { _, _ -> throw JiudgeException(code) }
    }

    fun killDuring(block: () -> Unit) {
        assertThrows(Killed::class.java, block)
    }

    /** 本次錄製各區段的點的秒數. */
    fun seconds(): List<List<Int>> = RecordingStatus.parts.value.map { part -> part.map { ((it.timeMs!! - T0) / 1000).toInt() } }

    fun journal(): List<String> = AppPaths.journal.readLines()

    /** 路線的各子資料夾中全部的檔案, 以相對於 Jiudge 資料夾的路徑表示. */
    fun files(): List<String> =
        listOf(JiudgeDirs.plans(), JiudgeDirs.tracks(), JiudgeDirs.paths())
            .flatMap { dir ->
                dir
                    .list()
                    .orEmpty()
                    .sorted()
                    .map { "${dir.name}/$it" }
            }

    companion object {
        fun fixAt(second: Int) = LocationFix(24 + second * 2e-5, 121.0, T0 + second * 1000L, true, 5f, 2f, null, null, null)

        fun resetStatus() {
            RecordingStatus.mutableState.value = RecState.IDLE
            RecordingStatus.mutableRecId.value = null
            RecordingStatus.mutableName.value = ""
            RecordingStatus.mutableSourceFile.value = null
            RecordingStatus.mutableParts.value = emptyList()
            RecordingStatus.mutableEnds.value = emptyList()
            RecordingStatus.mutableSourcePoints.value = 0
            RecordingStatus.mutableProvisional.value = null
            RecordingStatus.mutableAccuracyM.value = null
            RecordingStatus.mutableIsLocating.value = false
            RecordingStatus.mutableIsJournalBroken.value = false
            RecordingStatus.mutableInfo.value = RecInfo()
            RecordingStatus.mutablePhotos.value = emptyList()
            RecordingStatus.mutableRecovered.value = null
            RecordingStatus.mutableOutcome.value = null
        }
    }
}
