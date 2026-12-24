package io.github.nexgus.jiudge.service.recording

import io.github.nexgus.jiudge.core.elevation.RunningTotals
import io.github.nexgus.jiudge.core.elevation.timedRange
import io.github.nexgus.jiudge.core.location.LocationFix
import io.github.nexgus.jiudge.core.paths.PathName
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PhotoMark
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.TraceCodec.Header
import io.github.nexgus.jiudge.core.paths.TraceCodec.Parsed
import io.github.nexgus.jiudge.core.paths.TraceCodec.Record
import io.github.nexgus.jiudge.core.paths.TrackPoint
import io.github.nexgus.jiudge.core.paths.TrackSection
import io.github.nexgus.jiudge.core.paths.photoPosition
import io.github.nexgus.jiudge.core.paths.toRecords
import io.github.nexgus.jiudge.core.paths.toSavedPath
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.RecordingId
import kotlinx.coroutines.flow.update
import org.mapsforge.core.model.LatLong
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 錄製的狀態機與本次錄製的內容 (PES 表 9-1, 表 9-2, PIS §2.2). 結果寫入 [RecordingStatus].
 *
 * 全部的函數須在同一個執行緒依序呼叫, 且會讀寫檔案. 狀態不符的呼叫沒有作用.
 *
 * @param newTotals 每次錄製開始時建立一個.
 * @param listPhotos 錄製識別碼的照片複本. 沒有檔案存取權時須拋出 [JiudgeException], 使照片不致被誤認為已移除.
 * @param removePhoto 刪除錄製識別碼的一張照片複本.
 * @param onWriteFailed 錄製中或繼續錄製時寫入失敗. 呼叫時狀態已為已暫停.
 */
class RecordingSession(
    private val store: PathStore,
    private val newTotals: () -> RunningTotals,
    private val listPhotos: (recId: String) -> List<String>,
    private val removePhoto: (recId: String, file: String) -> Unit,
    private val onWriteFailed: () -> Unit,
    private val journal: RecordingJournal = RecordingJournal(),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val gate = FixGate()
    private val intervals = mutableListOf<LongRange>()

    // 未錄製時為 null.
    private var track: Track? = null

    /** 錄製識別碼, 供寫入照片複本. 未錄製時為 null. */
    val recId: String? get() = track?.recId

    /**
     * 本次錄製於本行程中錄製中的期間 (PIS §5.4), 含兩端. 進行中的期間以 [Long.MAX_VALUE] 結束.
     * 開始時刻未捨去不足一秒的部分.
     */
    val recordingIntervals: List<LongRange> get() = intervals.toList()

    /** 開始新錄製. 失敗時結果為 [RecOutcome.StartFailed]. */
    fun startNew() {
        if (!isIdle()) return
        val now = clock()
        val header =
            Header(
                name = NAME_TIME.format(Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())),
                origin = SavedPath.ORIGIN_JIUDGE,
                recId = RecordingId.create(now),
                startedAt = now,
            )
        try {
            journal.create(header, listOf(Record.Section))
        } catch (e: JiudgeException) {
            RecordingStatus.mutableOutcome.value = RecOutcome.StartFailed(e.code)
            return
        }
        begin(Track(header, null, newTotals()))
        startSection(now)
        publishAll(RecState.RECORDING)
    }

    /** 接續 [file]. 失敗時結果為 [RecOutcome.StartFailed]. */
    fun startContinuation(file: String) {
        if (!isIdle()) return
        val now = clock()
        store.lock(file)
        val started =
            try {
                val source = store.load(file)
                if (source.kind != PathKind.TRACK) throw JiudgeException(ErrorCode.UNREADABLE)
                val header =
                    Header(
                        name = source.name,
                        createdAt = source.createdAt,
                        origin = source.origin,
                        recId = source.recId ?: RecordingId.create(now),
                        startedAt = now,
                        source = file,
                        sourcePoints = source.sections.sumOf { it.points.size },
                    )
                journal.create(header, source.toRecords() + Record.Section)
                Track(header, source, newTotals()).apply {
                    source.photos.forEach { add(Photo(it.file, it.takenAt, fromSource = true)) }
                }
            } catch (e: JiudgeException) {
                store.unlock(file)
                RecordingStatus.mutableOutcome.value = RecOutcome.StartFailed(e.code)
                return
            }
        begin(started)
        startSection(now)
        publishAll(RecState.RECORDING)
    }

    /**
     * 檢查上一個行程留下的錄製暫存檔, 可恢復時轉為已暫停 (PIS §2.2).
     *
     * 同一個行程中可以重複呼叫, 因為先前版本的錄製暫存檔可能在第一次檢查之後才轉換完成 (PIS §3.4).
     */
    fun recover() {
        if (track != null) return
        when (val restored = journal.restore(::findSaved)) {
            RecordingJournal.Restored.Nothing -> Unit
            RecordingJournal.Restored.Broken -> RecordingStatus.mutableIsJournalBroken.value = true
            is RecordingJournal.Restored.Saved -> {
                // 儲存在改名之後, 刪除原檔之前中斷時, 原檔仍存在. 先前保存的指稱可能指到另一個同名的檔案,
                // 因此加入時間須相符.
                val source = restored.source?.let { store.referenceOf(it) }?.takeIf { it != restored.file }
                if (source != null && restored.createdAt != null && store.createdAt(source) == restored.createdAt) {
                    runCatching { store.delete(source) }
                }
                journal.delete()
            }
            is RecordingJournal.Restored.Unfinished -> {
                val restoredTrack = trackOf(restored.content)
                restoredTrack.source?.let(store::lock)
                begin(restoredTrack)
                publishAll(RecState.PAUSED)
                RecordingStatus.mutableRecovered.value = RecoveryInfo(restoredTrack.startedAt, restoredTrack.totals.distanceM)
            }
        }
    }

    fun pause() {
        if (state != RecState.RECORDING) return
        stopRecording()?.let(::reportWriteFailed)
    }

    /** 先重寫保留於記憶體的內容. 失敗時維持已暫停, 結果為 [RecOutcome.WriteFailed]. */
    fun resume() {
        val track = track ?: return
        if (state != RecState.PAUSED) return
        try {
            journal.beginSection()
        } catch (e: JiudgeException) {
            reportWriteFailed(e.code)
            return
        }
        RecordingStatus.mutableRecovered.value = null
        // 先前的寫入失敗已排除, 不再告知.
        RecordingStatus.mutableOutcome.update { if (it is RecOutcome.WriteFailed) null else it }
        startSection(clock())
        publishInfo(track)
        RecordingStatus.mutableState.value = RecState.RECORDING
    }

    /** 收到一個定位. 非錄製中時忽略. */
    fun onFix(fix: LocationFix) {
        val track = track ?: return
        if (state != RecState.RECORDING) return
        val points = gate.offer(fix).map { TrackPoint(it.lat, it.lon, it.timeMs, network = !it.fromGps) }
        if (points.isNotEmpty()) {
            points.forEach(track::add)
            publishPoints(track)
            try {
                journal.append(points.map(Record::Point))
            } catch (e: JiudgeException) {
                stopRecording()
                reportWriteFailed(e.code)
                return
            }
        }
        // 停留在原地時不寫入點, 因此已有點時以精度判定.
        if (track.current.isEmpty() && (track.lastPoint == null || !gate.hasAccurateFix)) {
            RecordingStatus.mutableProvisional.value = gate.provisional?.let { LatLong(it.lat, it.lon) }
            RecordingStatus.mutableAccuracyM.value = gate.latest?.accuracyM
        } else {
            clearWaiting()
        }
    }

    /** 加入已寫入照片複本的照片. 錄製期間皆可呼叫, 因為照片可能在暫停之後才處理完成. */
    fun addPhoto(
        file: String,
        takenAt: Long,
    ) {
        val track = track ?: return
        track.add(Photo(file, takenAt, fromSource = false))
        RecordingStatus.mutablePhotos.value = track.marks()
        try {
            journal.append(Record.Photo(file, takenAt))
        } catch (e: JiudgeException) {
            // 已暫停時, 寫入失敗不改變狀態也不告知 (PES 表 9-2). 紀錄保留於記憶體.
            if (state != RecState.RECORDING) return
            stopRecording()
            reportWriteFailed(e.code)
        }
    }

    /** 照片複本 [file] 已刪除. */
    fun photoRemoved(file: String) {
        val track = track ?: return
        track.photos.removeAll { it.file == file }
        RecordingStatus.mutablePhotos.value = track.marks()
    }

    /**
     * 以 [name] 儲存 (PIS §2.2). 結果為 [RecOutcome.Saved] 或 [RecOutcome.SaveFailed], 後者的狀態不變.
     *
     * 呼叫者須先等待照片處理完成. 少於 2 點時沒有作用, 這時畫面上的 "儲存" 已停用.
     */
    fun save(name: String) {
        val track = track ?: return
        if (track.pointCount < MIN_POINTS) return
        val file =
            try {
                write(track, name)
            } catch (e: JiudgeException) {
                RecordingStatus.mutableOutcome.value = RecOutcome.SaveFailed(e.code, name)
                return
            }
        finish(RecOutcome.Saved(file, PathName.trim(name), track.source))
    }

    /** 不儲存. 刪除本次新增的照片複本與錄製暫存檔, 刪除失敗時仍轉為未錄製. 呼叫者須先停止照片的監看. */
    fun discard() {
        val track = track ?: return
        for (photo in track.photos) if (!photo.fromSource) runCatching { removePhoto(track.recId, photo.file) }
        finish(RecOutcome.Discarded(track.source))
    }

    private val state: RecState get() = RecordingStatus.mutableState.value

    /** 有未儲存的錄製時先恢復它, 避免被新的錄製取代. */
    private fun isIdle(): Boolean {
        recover()
        return track == null
    }

    private fun begin(started: Track) {
        track = started
        intervals.clear()
    }

    private fun startSection(now: Long) {
        val track = track ?: return
        track.startSection()
        // 沒有時刻的點視為很久以前, 使移動的速度必定合理, 只依間距判定.
        gate.reset(track.lastPoint?.let { LocationFix(it.lat, it.lon, it.timeMs ?: 0, !it.network, null, null, null, null, null) })
        RecordingStatus.mutableIsLocating.value = true
        intervals += now..Long.MAX_VALUE
    }

    /** 結束目前的錄製區段並轉為已暫停. 回傳附加 `end` 失敗的原因, 這時它保留於記憶體. */
    private fun stopRecording(): ErrorCode? {
        val track = track ?: return null
        val now = clock()
        track.endSection(now)
        intervals += intervals.removeAt(intervals.lastIndex).first..now
        val error =
            try {
                journal.append(Record.SectionEnd(now))
                null
            } catch (e: JiudgeException) {
                e.code
            }
        publishInfo(track)
        clearWaiting()
        RecordingStatus.mutableState.value = RecState.PAUSED
        return error
    }

    private fun reportWriteFailed(error: ErrorCode) {
        RecordingStatus.mutableOutcome.value = RecOutcome.WriteFailed(error)
        onWriteFailed()
    }

    /** 儲存的四個步驟之中, 刪除錄製暫存檔以外的部分. 回傳檔案的指稱. */
    private fun write(
        track: Track,
        name: String,
    ): String {
        val now = clock()
        val path = track.toSavedPath(name, createdAt = track.createdAt ?: now, endedAt = now)
        val temp = store.writeTemp(path, name, store.targetFor(path, name, track.source))
        try {
            journal.commit(temp.target, temp.rev)
        } catch (e: JiudgeException) {
            temp.temp.delete()
            throw e
        }
        val file = store.publish(temp)
        if (track.source != null) removeSource(track.source, file)
        return file
    }

    /** 名稱改變時刪除原檔 [source]. 無法刪除時刪除新的 [file] 而使原檔維持原狀, 與編輯後儲存相同 (PIS 表 4-4). */
    private fun removeSource(
        source: String,
        file: String,
    ) {
        store.unlock(source)
        if (source == file) return
        try {
            store.delete(source)
        } catch (e: JiudgeException) {
            store.lock(source)
            // 不經 PathStore.delete, 它會一併刪除本次新增的照片複本.
            store.withdraw(file)
            throw e
        }
    }

    private fun finish(outcome: RecOutcome) {
        journal.delete()
        track?.source?.let(store::unlock)
        track = null
        intervals.clear()
        gate.reset(null)
        // 先轉為未錄製, 使畫面不會在錄製期間看到已清空的內容.
        RecordingStatus.mutableState.value = RecState.IDLE
        RecordingStatus.mutableRecovered.value = null
        RecordingStatus.mutableName.value = ""
        RecordingStatus.mutableSourceFile.value = null
        RecordingStatus.mutableSourcePoints.value = 0
        RecordingStatus.mutableParts.value = emptyList()
        RecordingStatus.mutableEnds.value = emptyList()
        RecordingStatus.mutablePhotos.value = emptyList()
        RecordingStatus.mutableRecId.value = null
        RecordingStatus.mutableInfo.value = RecInfo()
        clearWaiting()
        RecordingStatus.mutableOutcome.value = outcome
    }

    /** 沒有檔案存取權時無從得知, 視為尚未儲存. */
    private fun findSaved(
        file: String,
        rev: String,
    ): String? =
        try {
            store.findRev(file, rev)
        } catch (_: JiudgeException) {
            null
        }

    private fun trackOf(content: Parsed): Track {
        val header = content.header.copy(source = content.header.source?.let { store.referenceOf(it) })
        val path = content.toSavedPath(PathKind.TRACK, header.createdAt ?: 0, emptySet())
        val track = Track(header, path, newTotals())
        val records = content.records
        val copies =
            if (records.any { it is Record.Photo }) {
                try {
                    listPhotos(track.recId).toSet()
                } catch (_: JiudgeException) {
                    // 無從得知時全部保留. 寫成路線檔案時, PathStore 再次確認照片複本是否存在.
                    null
                }
            } else {
                null
            }
        // 原檔的紀錄止於它最後一點之後的第一個 sec.
        var points = 0
        var fromSource = track.sourcePoints > 0
        for (record in records) {
            when (record) {
                is Record.Point -> points++
                Record.Section -> if (points >= track.sourcePoints) fromSource = false
                is Record.Photo -> if (copies == null || record.file in copies) track.add(Photo(record.file, record.takenAt, fromSource))
                else -> Unit
            }
        }
        return track
    }

    /** 內容先於狀態, 使畫面看到錄製期間的狀態時內容已備妥. */
    private fun publishAll(state: RecState) {
        val track = track ?: return
        RecordingStatus.mutableRecId.value = track.recId
        RecordingStatus.mutableName.value = track.name
        RecordingStatus.mutableSourceFile.value = track.source
        RecordingStatus.mutableSourcePoints.value = track.sourcePoints
        publishPoints(track)
        RecordingStatus.mutableState.value = state
    }

    private fun publishPoints(track: Track) {
        RecordingStatus.mutableParts.value = track.parts()
        RecordingStatus.mutablePhotos.value = track.marks()
        publishInfo(track)
    }

    private fun publishInfo(track: Track) {
        RecordingStatus.mutableEnds.value = track.ends()
        RecordingStatus.mutableInfo.value =
            RecInfo(
                distanceM = track.totals.distanceM,
                finishedMs = track.finishedMs,
                runningSince = track.current.firstOrNull()?.timeMs,
                ascentM = track.totals.ascentM,
            )
    }

    private fun clearWaiting() {
        RecordingStatus.mutableProvisional.value = null
        RecordingStatus.mutableAccuracyM.value = null
        RecordingStatus.mutableIsLocating.value = false
    }

    private class Photo(
        val file: String,
        val takenAt: Long,
        val fromSource: Boolean,
    ) {
        /** 尚無任何點時為 null. */
        var at: LatLong? = null
    }

    /** 本次錄製的內容. [base] 為原檔或恢復的內容, 其錄製區段皆已結束. */
    private class Track(
        private val header: Header,
        private val base: SavedPath?,
        val totals: RunningTotals,
    ) {
        val name: String = header.name.orEmpty()
        val recId: String = header.recId!!
        val startedAt: Long = header.startedAt!!
        val createdAt: Long? = header.createdAt
        val source: String? = header.source
        val sourcePoints: Int = header.sourcePoints ?: 0

        /** 依拍攝時刻排列. */
        val photos = mutableListOf<Photo>()

        /** 目前的錄製區段的點. 已暫停時為空. */
        var current = mutableListOf<TrackPoint>()
            private set

        private val finished = mutableListOf<TrackSection>()

        var finishedMs = 0L
            private set
        var pointCount = 0
            private set
        var lastPoint: TrackPoint? = null
            private set

        // 最後一個有時刻的點的時刻.
        private var lastTimeMs: Long? = null

        init {
            for (section in base?.sections.orEmpty()) {
                startSection()
                section.points.forEach(::add)
                endSection(section.endedAt)
            }
        }

        fun startSection() = totals.startPart()

        fun add(point: TrackPoint) {
            // 只有不早於最後一個時刻的照片, 位置會因新的一點而改變. 尚無任何時刻時為全部的照片.
            val changedFrom = lastTimeMs?.let { minOf(it, point.timeMs ?: it) } ?: Long.MIN_VALUE
            lastTimeMs = point.timeMs ?: lastTimeMs
            current += point
            lastPoint = point
            pointCount++
            totals.add(LatLong(point.lat, point.lon))
            for (photo in photos) if (photo.takenAt >= changedFrom) locate(photo)
        }

        /** [endedAt] 為 null 時, 該區段止於最後一點. */
        fun endSection(endedAt: Long?) {
            if (current.isEmpty()) return
            val section = TrackSection(current, endedAt)
            finished += section
            finishedMs += durationMs(section)
            current = mutableListOf()
        }

        fun add(photo: Photo) {
            locate(photo)
            photos.add(photos.indexOfLast { it.takenAt <= photo.takenAt } + 1, photo)
        }

        /** 只複製進行中的區段, 已結束者不再改變. */
        fun parts(): List<List<TrackPoint>> = finished.map { it.points } + listOfNotNull(current.toList().takeIf { it.isNotEmpty() })

        /** [parts] 各區段結束的時刻. */
        fun ends(): List<Long?> = finished.map { it.endedAt } + listOfNotNull(current.takeIf { it.isNotEmpty() }).map { null }

        /** 尚無任何點時為空 (PES §9.8). */
        fun marks(): List<PhotoMark> =
            photos.mapNotNull { photo ->
                photo.at?.let { PhotoMark(photo.file, photo.takenAt, it, photo.fromSource) }
            }

        /**
         * 儲存的內容. [endedAt] 為進行中的錄製區段的結束時刻.
         *
         * 恢復的錄製區段沒有結束時刻時不補, 使行程結束期間的時間不計入總時間 (PES 表 8-1).
         */
        fun toSavedPath(
            name: String,
            createdAt: Long,
            endedAt: Long?,
        ) = SavedPath(
            name = name,
            kind = PathKind.TRACK,
            createdAt = createdAt,
            origin = base?.origin ?: SavedPath.ORIGIN_JIUDGE,
            recId = recId,
            sections = sections(endedAt),
            photos = marks(),
            hidden = base?.hidden.orEmpty(),
            unknown = base?.unknown.orEmpty(),
        )

        private fun sections(endedAt: Long? = null): List<TrackSection> =
            if (current.isEmpty()) finished else finished + TrackSection(current, endedAt)

        private fun locate(photo: Photo) {
            photo.at = photoPosition(sections(), photo.takenAt)
        }

        /** 與統計的總時間相同. */
        private fun durationMs(section: TrackSection): Long =
            timedRange(section.points.map { it.timeMs }, section.endedAt)?.let { it.last - it.first } ?: 0
    }

    private companion object {
        const val MIN_POINTS = 2
        val NAME_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss", Locale.ROOT)
    }
}
