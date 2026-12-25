package io.github.nexgus.jiudge.service.recording

import io.github.nexgus.jiudge.core.elevation.TraceStatsCalculator
import io.github.nexgus.jiudge.core.location.LocationFix
import io.github.nexgus.jiudge.core.paths.HiddenPlace
import io.github.nexgus.jiudge.core.paths.PathPhoto
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.paths.SavedPath
import io.github.nexgus.jiudge.core.paths.TrackPoint
import io.github.nexgus.jiudge.core.paths.TrackSection
import io.github.nexgus.jiudge.core.paths.everything
import io.github.nexgus.jiudge.core.paths.parts
import io.github.nexgus.jiudge.core.paths.photoPosition
import io.github.nexgus.jiudge.core.paths.track
import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.StorageRule
import io.github.nexgus.jiudge.core.storage.put
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mapsforge.core.model.LatLong
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId

class RecordingSessionTest {
    @get:Rule
    val dirs = StorageRule()

    private val h by lazy { RecordingSessionHarness() }
    private val session get() = h.session
    private val state get() = RecordingStatus.state.value
    private val outcome get() = RecordingStatus.outcome.value
    private val info get() = RecordingStatus.info.value

    @After
    fun tearDown() {
        RecordingStatus.sourceFile.value?.let(h.store::unlock)
        RecordingSessionHarness.resetStatus()
    }

    private fun time(second: Int) = T0 + second * 1000L

    private fun saved(): SavedPath = h.store.load((outcome as RecOutcome.Saved).file)

    private fun seconds(path: SavedPath) = path.sections.map { section -> section.points.map { ((it.timeMs!! - T0) / 1000).toInt() } }

    private fun key(
        file: String,
        second: Int,
    ) = PhotoKey(file, time(second))

    private fun photo(
        file: String,
        second: Int,
    ) = session.addPhotos(listOf(key(file, second)))

    private fun photoFiles() = RecordingStatus.photos.value.map { it.photo.key.file }

    private fun descriptions() = RecordingStatus.photos.value.associate { it.photo.key.file to it.photo.description }

    /** 最近一次編輯或移除的結果, 取得後清除. */
    private fun edit(): PhotoEdit? = RecordingStatus.photoEdit.value.also { RecordingStatus.consumePhotoEdit() }

    /** 自 -100 與 -50 秒起各 10 秒的兩個區段, 含一張照片與一個已移除的地點. */
    private fun installSource(name: String = "原檔"): String =
        h.store.saveNew(
            SavedPath(
                name = name,
                kind = PathKind.TRACK,
                createdAt = time(-500),
                origin = SavedPath.ORIGIN_IMPORT,
                sections =
                    listOf(-100, -50).map { start ->
                        TrackSection(listOf(start, start + 10).map { TrackPoint(24 + it * 2e-5, 121.0, time(it)) }, time(start + 20))
                    },
                photos = listOf(PathPhoto(key("old.jpg", -45), "舊描述")),
                hidden = listOf(HiddenPlace("某山", "peak", LatLong(24.0, 121.0))),
                unknown = listOf("""{"k":"future","x":1}"""),
            ),
            name,
        )

    private fun assertIdle() {
        assertEquals(RecState.IDLE, state)
        assertFalse(AppPaths.journal.exists())
        assertFalse(session.isActive)
        assertEquals(listOf("", null, 0), RecordingStatus.run { listOf(name.value, sourceFile.value, sourcePoints.value) })
        assertEquals(List(3) { emptyList<Any>() }, RecordingStatus.run { listOf(parts.value, ends.value, photos.value) })
        assertEquals(RecInfo(), info)
        assertNull(RecordingStatus.recovered.value)
    }

    @Test
    fun `a new recording from start to save`() {
        session.startNew()
        assertEquals(RecState.RECORDING, state)
        val started = LocalDateTime.parse(RecordingStatus.name.value.replace(NAME, "$1T$2:$3:$4"))
        assertEquals(T0, started.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
        assertTrue(session.isActive)
        assertEquals(emptyList<List<Int>>(), h.seconds())

        h.walk(0, 10)
        h.second = 20
        session.pause()
        assertEquals(RecState.PAUSED, state)
        assertNull(info.runningSince)
        assertEquals(20_000, info.elapsedMs(time(1000)))
        assertEquals(listOf(time(20)), RecordingStatus.ends.value)
        h.walk(50)
        h.second = 100
        session.resume()
        h.walk(110)
        assertEquals(listOf(listOf(0, 10), listOf(110)), h.seconds())
        assertEquals(25_000, info.elapsedMs(time(115)))
        assertEquals(listOf(time(20), null), RecordingStatus.ends.value)

        h.second = 130
        session.save(" 上山 ")
        assertIdle()
        val path = saved()
        assertEquals(RecOutcome.Saved("tracks/上山-${time(130)}.jsonl", "上山", null), outcome)
        assertEquals(listOf(listOf(0, 10), listOf(110)), seconds(path))
        assertEquals(listOf(time(20), time(130)), path.sections.map { it.endedAt })
        assertEquals(listOf("上山", time(130), "jiudge"), listOf(path.name, path.createdAt, path.origin))
        assertEquals(40_000, totalMs(path))
    }

    @Test
    fun `a continuation replaces the source and keeps its content`() {
        val source = installSource()
        session.startContinuation(source)
        assertEquals(listOf("原檔", source, 4), RecordingStatus.run { listOf(name.value, sourceFile.value, sourcePoints.value) })
        assertEquals(listOf(listOf(-100, -90), listOf(-50, -40)), h.seconds())
        assertEquals(40_000, info.finishedMs)
        assertEquals(ErrorCode.LOCKED, assertThrows(JiudgeException::class.java) { h.store.delete(source) }.code)
        h.walk(0, 10)
        photo("new.jpg", 5)
        assertEquals(listOf(true, false), RecordingStatus.photos.value.map { it.photo.fromSource })
        val old = h.store.load(source)

        session.save("改名")
        assertIdle()
        val path = saved()
        assertEquals(source, (outcome as RecOutcome.Saved).source)
        assertEquals(listOf("tracks/改名-${time(-500)}.jsonl"), h.files())
        assertEquals(old.sections, path.sections.take(2))
        assertEquals(listOf(0, 10), seconds(path).last())
        assertEquals(listOf(PathPhoto(key("old.jpg", -45), "舊描述"), PathPhoto(key("new.jpg", 5))), path.photos)
        assertEquals(
            old.copy(name = "", sections = emptyList(), photos = emptyList()),
            path.copy(name = "", sections = emptyList(), photos = emptyList()),
        )
        h.store.delete(h.files().single())
    }

    @Test
    fun `a continuation saved under the same name keeps the file name and is unlocked`() {
        val source = installSource()
        session.startContinuation(source)
        h.walk(0, 10)
        session.save("原檔")
        assertEquals(RecOutcome.Saved(source, "原檔", source), outcome)
        assertEquals(
            3,
            h.store
                .load(source)
                .sections.size,
        )
        h.store.rename(source, "可改名")
    }

    @Test
    fun `continuing keeps everything, also after an interruption`() {
        for (isInterrupted in listOf(false, true)) {
            dirs.reset()
            h.restart()
            val source = h.store.saveNew(everything(PathKind.TRACK), "全部")
            val before = h.store.load(source)
            session.startContinuation(source)
            h.walk(1000, 1010)
            if (isInterrupted) h.restart()
            session.save("全部")
            val path = h.store.load(source)
            assertEquals(before, path.copy(sections = path.sections.dropLast(1)))
            assertEquals(listOf(1000, 1010), seconds(path.copy(sections = path.sections.takeLast(1))).single())
        }
    }

    @Test
    fun `a track without times can be continued`() {
        val untimed = TrackSection(listOf(TrackPoint(23.9, 121.0, null), TrackPoint(23.95, 121.0, null)))
        val source = h.store.saveNew(track().copy(sections = listOf(untimed)), "無時間")
        session.startContinuation(source)
        assertEquals(0, info.finishedMs)
        h.walk(10, 20)
        session.save("無時間")
        val path = h.store.load(source)
        assertEquals(untimed, path.sections.first())
        assertEquals(
            2,
            path.sections
                .last()
                .points.size,
        )
        assertEquals(PathKind.TRACK, path.kind)
    }

    @Test
    fun `starting fails without leaving anything behind`() {
        val source = installSource()
        session.startContinuation("tracks/none.jsonl")
        assertEquals(RecOutcome.StartFailed(ErrorCode.NOT_FOUND), outcome)
        dirs.jiudge.put("tracks/bad.jsonl", "x")
        session.startContinuation("tracks/bad.jsonl")
        assertEquals(RecOutcome.StartFailed(ErrorCode.UNREADABLE), outcome)
        dirs.app.put("recording", "not a folder")
        session.startContinuation(source)
        assertEquals(RecOutcome.StartFailed(ErrorCode.DIR_CREATE_FAILED), outcome)
        h.store.rename(source, "未鎖定")
        RecordingStatus.mutableOutcome.value = null
        session.startNew()
        assertEquals(RecOutcome.StartFailed(ErrorCode.DIR_CREATE_FAILED), outcome)
        assertEquals(RecState.IDLE, state)
        assertFalse(session.isActive)
    }

    @Test
    fun `calls that do not fit the state are ignored`() {
        session.pause()
        session.resume()
        session.save("x")
        session.discard()
        photo("a.jpg", 0)
        session.describePhoto(key("a.jpg", 0), "x")
        session.removePhoto(key("a.jpg", 0))
        assertNull(edit())
        session.onFix(RecordingSessionHarness.fixAt(0))
        assertIdle()
        assertNull(outcome)

        val source = installSource()
        session.startNew()
        h.walk(0)
        val journal = h.journal()
        session.resume()
        session.startNew()
        session.startContinuation(source)
        session.recover()
        session.save("只有一點")
        assertEquals(journal, h.journal())
        session.pause()
        val paused = h.journal()
        session.pause()
        assertEquals(paused, h.journal())
        assertNull(outcome)
    }

    @Test
    fun `accuracy and the provisional start are shown while locating`() {
        fun waiting() = RecordingStatus.accuracyM.value to (RecordingStatus.provisional.value != null)
        val base = RecordingSessionHarness.fixAt(0)
        session.startNew()
        assertEquals(null to false, waiting())
        session.onFix(base.copy(accuracyM = 60f))
        assertEquals(60f to true, waiting())
        session.pause()
        assertEquals(null to false, waiting())
        session.resume()
        session.onFix(base.copy(accuracyM = 45f))
        assertEquals(45f to true, waiting())
        h.walk(0)
        assertEquals(null to false, waiting())
        session.pause()
        session.resume()
        assertTrue(RecordingStatus.isLocating.value)
        session.onFix(base.copy(accuracyM = 60f))
        assertEquals(60f to false, waiting())
        assertTrue(RecordingStatus.isLocating.value)
        // 停留在原地而沒有寫入點.
        session.onFix(base.copy(accuracyM = 4f))
        assertEquals(null to false, waiting())
        assertFalse(RecordingStatus.isLocating.value)
        assertEquals(listOf(listOf(0)), h.seconds())
        session.onFix(base.copy(accuracyM = 60f))
        assertFalse("stays located", RecordingStatus.isLocating.value)
    }

    @Test
    fun `resuming withdraws the write failure not yet told`() {
        session.startNew()
        h.walk(0)
        h.failWrites()
        h.walk(10)
        assertEquals(RecOutcome.WriteFailed(ErrorCode.NO_SPACE), outcome)
        h.writing = null
        session.resume()
        assertEquals(RecState.RECORDING, state)
        assertNull(outcome)
    }

    @Test
    fun `an unreadable journal is told`() {
        AppPaths.journal.parentFile!!.mkdirs()
        AppPaths.journal.writeText("{")
        h.restart()
        assertEquals(RecState.IDLE, state)
        assertTrue(RecordingStatus.isJournalBroken.value)
        RecordingStatus.consumeJournalBroken()
        h.restart()
        assertFalse("only once", RecordingStatus.isJournalBroken.value)
    }

    @Test
    fun `totals equal those of the statistics after saving`() {
        session.startContinuation(installSource())
        // 定位的時刻倒退, 以及暫停的時刻早於最後一點.
        for ((i, times) in listOf(listOf(0, 10, 30, 25, 40), listOf(100), listOf(200, 260)).withIndex()) {
            if (i > 0) session.resume()
            for (t in times) session.onFix(RecordingSessionHarness.fixAt(t).copy(speedMps = 100f))
            h.second = times.last() - 5
            if (i < 2) session.pause()
        }
        h.second = 280
        val shown = info
        session.save("a")
        val path = saved()
        val stats = stats(path)
        assertEquals(listOf(0, 10, 30, 25, 40), seconds(path)[2])
        assertEquals(stats.time!!.totalMs, shown.elapsedMs(time(280)))
        assertEquals(stats.distanceM, shown.distanceM, 0.01)
        assertEquals(stats.ascentM!!, shown.ascentM!!, 0.1)
        assertTrue(shown.ascentM > 0)
    }

    @Test
    fun `saving a recovered recording does not count the time it was dead`() {
        session.startNew()
        h.walk(0, 10)
        h.restart()
        h.second = 30_000
        assertEquals(10_000, info.elapsedMs(time(30_000)))
        session.save("a")
        assertEquals(10_000, totalMs(saved()))
    }

    @Test
    fun `sections without points do not shift the ends`() {
        val source = installSource()
        session.startContinuation(source)
        h.second = 5
        session.pause()
        session.resume()
        h.walk(10, 20)
        h.second = 30
        session.pause()
        session.resume()
        h.second = 40
        session.pause()
        session.resume()
        h.walk(50, 60)
        val expected = listOf(time(-80), time(-30), time(30), null)
        assertEquals(expected, RecordingStatus.ends.value)
        assertEquals(expected.size, RecordingStatus.parts.value.size)
        h.second = 70
        session.save("原檔")
        assertEquals(expected.dropLast(1) + time(70), saved().sections.map { it.endedAt })
    }

    @Test
    fun `photos are placed as if computed from the whole track`() {
        session.startNew()
        val photos = listOf(-5, 3, 12, 15, 40, 95, 130, 500)
        for (second in listOf(3, 500, -5, 15)) photo("$second.jpg", second)
        // 尚未寫入任何點時已列出, 但沒有位置.
        assertEquals(List(4) { null }, RecordingStatus.photos.value.map { it.at })
        assertEquals(4, h.journal().count { "photo" in it })

        fun assertPlaced() {
            val sections = RecordingStatus.parts.value.map { TrackSection(it) }
            for ((photo, at) in RecordingStatus.photos.value) {
                assertEquals(photo.key.file, photoPosition(sections, photo.key.takenAt), at)
            }
        }
        for ((i, t) in listOf(0, 10, 20, 14, 30, 60, 100, 110, 140, 300).withIndex()) {
            if (t == 100) {
                session.pause()
                session.resume()
            }
            val fix = RecordingSessionHarness.fixAt(t).copy(speedMps = 100f, lat = 24 + i * 0.001)
            session.onFix(fix)
            assertPlaced()
            // 在原處再次定位, 使時刻倒退的點獲得證實而成為最後一點.
            session.onFix(fix.copy(timeMs = fix.timeMs + 1000))
            assertPlaced()
            if (i == 3) for (second in photos - listOf(3, 500, -5, 15)) photo("$second.jpg", second)
        }
        assertEquals(10, RecordingStatus.parts.value.sumOf { it.size })
        assertEquals(photos.map { "$it.jpg" }, photoFiles())
        assertPlaced()

        session.removePhoto(key("12.jpg", 12))
        assertFalse("12.jpg" in photoFiles())
        assertPlaced()
    }

    @Test
    fun `the same photo is added once`() {
        session.startNew()
        h.walk(0, 10)
        session.addPhotos(listOf(key("a.jpg", 1), key("a.jpg", 1), key("a.jpg", 2)))
        session.describePhoto(key("a.jpg", 1), "描述")
        photo("a.jpg", 1)
        assertEquals(2, photoFiles().size)
        assertEquals(
            "描述",
            RecordingStatus.photos.value
                .first()
                .photo.description,
        )
        h.restart()
        assertEquals(2, photoFiles().size)
    }

    @Test
    fun `descriptions and removals survive a restart and are saved`() {
        session.startNew()
        h.walk(0, 10)
        for (i in 1..4) photo("$i.jpg", i)
        session.describePhoto(key("1.jpg", 1), " 登山口\n ")
        assertEquals(PhotoEdit(key("1.jpg", 1), isRemoval = false, null), edit())
        session.describePhoto(key("2.jpg", 2), "會清除")
        session.describePhoto(key("2.jpg", 2), null)
        session.describePhoto(key("3.jpg", 3), "會移除")
        session.removePhoto(key("3.jpg", 3))
        assertEquals(PhotoEdit(key("3.jpg", 3), isRemoval = true, null), edit())
        val expected = mapOf("1.jpg" to "登山口", "2.jpg" to null, "4.jpg" to null)
        assertEquals(expected, descriptions())
        h.restart()
        assertEquals(expected, descriptions())

        session.describePhoto(key("4.jpg", 4), "恢復後")
        session.save("a")
        val path = saved()
        assertEquals(expected + ("4.jpg" to "恢復後"), path.photos.associate { it.key.file to it.description })
        assertFalse("unphoto" in File(dirs.jiudge, h.files().single()).readText())
    }

    @Test
    fun `removing a photo that is not listed succeeds and describing it does not`() {
        session.startNew()
        h.walk(0)
        val journal = h.journal()
        session.removePhoto(key("a.jpg", 1))
        assertNull(edit()!!.error)
        session.describePhoto(key("a.jpg", 1), "x")
        assertEquals(ErrorCode.NOT_FOUND, edit()!!.error)
        assertEquals(journal, h.journal())
    }

    @Test
    fun `photos of the source can be neither described nor removed, also after a restart`() {
        session.startContinuation(installSource())
        h.walk(0, 10)
        photo("new.jpg", 5)
        for (isRestarted in listOf(false, true)) {
            if (isRestarted) h.restart()
            val journal = h.journal()
            session.describePhoto(key("old.jpg", -45), "x")
            assertEquals(ErrorCode.LOCKED, edit()!!.error)
            session.removePhoto(key("old.jpg", -45))
            assertEquals(ErrorCode.LOCKED, edit()!!.error)
            assertEquals(journal, h.journal())
            assertEquals("舊描述", descriptions()["old.jpg"])
            session.describePhoto(key("new.jpg", 5), "新 $isRestarted")
            assertNull(edit()!!.error)
        }
        assertEquals("新 true", descriptions()["new.jpg"])
    }

    @Test
    fun `a failed edit changes neither the photo nor the recording`() {
        session.startNew()
        h.walk(0, 10)
        photo("a.jpg", 5)
        session.describePhoto(key("a.jpg", 5), "原本")
        val journal = h.journal()
        h.failWrites()
        session.describePhoto(key("a.jpg", 5), "新的")
        assertEquals(PhotoEdit(key("a.jpg", 5), isRemoval = false, ErrorCode.NO_SPACE), edit())
        session.removePhoto(key("a.jpg", 5))
        assertEquals(PhotoEdit(key("a.jpg", 5), isRemoval = true, ErrorCode.NO_SPACE), edit())
        assertEquals(mapOf("a.jpg" to "原本"), descriptions())
        assertEquals(RecState.RECORDING, state)
        assertNull(outcome)
        assertEquals(0, h.writeFailures)
        h.writing = null
        // 失敗的編輯不於之後補寫.
        h.walk(20)
        assertEquals(journal.size + 1, h.journal().size)
        h.restart()
        assertEquals(mapOf("a.jpg" to "原本"), descriptions())
    }

    @Test
    fun `an edit writes the retained records first`() {
        session.startNew()
        h.walk(0, 10)
        h.failWrites()
        photo("a.jpg", 5)
        assertEquals(RecState.PAUSED, state)
        assertEquals(RecOutcome.WriteFailed(ErrorCode.NO_SPACE), outcome)
        session.describePhoto(key("a.jpg", 5), "x")
        assertEquals(ErrorCode.NO_SPACE, edit()!!.error)

        // 不完整的寫入先截去, 再依序寫入保留的紀錄與本次的描述.
        h.writing = { file, bytes ->
            file.write(bytes, 0, bytes.size / 2)
            throw JiudgeException(ErrorCode.NO_SPACE)
        }
        session.describePhoto(key("a.jpg", 5), "y")
        h.writing = null
        session.describePhoto(key("a.jpg", 5), "描述")
        val kinds = h.journal().drop(1).map { it.substringAfter("\"k\":\"").substringBefore('"') }
        assertEquals(listOf("sec", "pt", "pt", "photo", "end", "photo"), kinds)
        assertEquals(RecState.PAUSED, state)
        h.restart()
        assertEquals(mapOf("a.jpg" to "描述"), descriptions())
    }

    @Test
    fun `a photo finished after the pause still counts`() {
        session.startNew()
        h.walk(0, 10)
        session.pause()
        photo("late.jpg", 10)
        h.restart()
        assertEquals(listOf("late.jpg"), photoFiles())
    }

    @Test
    fun `discarding a new recording leaves nothing`() {
        session.startNew()
        photo("a.jpg", 0)
        session.discard()
        assertIdle()
        assertEquals(RecOutcome.Discarded(null), outcome)
    }

    @Test
    fun `discarding a recovered continuation leaves the source untouched`() {
        val source = installSource()
        val before = File(dirs.jiudge, source).readText()
        session.startContinuation(source)
        photo("before.jpg", 0)
        h.walk(0, 10)
        photo("new.jpg", 5)
        h.restart()
        assertEquals(listOf("old.jpg" to true, "before.jpg" to false, "new.jpg" to false), marks())
        assertEquals(source, RecordingStatus.sourceFile.value)
        assertThrows(JiudgeException::class.java) { h.store.delete(source) }

        session.discard()
        assertIdle()
        assertEquals(RecOutcome.Discarded(source), outcome)
        assertEquals(before, File(dirs.jiudge, source).readText())
        h.store.rename(source, "未鎖定")
    }

    private fun marks() = RecordingStatus.photos.value.map { it.photo.key.file to it.photo.fromSource }

    @Test
    fun `a journal of the previous version keeps every photo and tells the source apart by the sections`() {
        val source = installSource()
        val point = { second: Int -> """{"k":"pt","lat":24.0,"lon":121.0,"t":${time(second)}}""" }
        val photo = { file: String, second: Int -> """{"k":"photo","file":"$file","t":${time(second)}}""" }
        val header =
            """{"v":4,"name":"原檔","createdAt":${time(-500)},"origin":"import","recId":"20251219-104000-ab12",""" +
                """"startedAt":$T0,"source":"$source","sourcePoints":2}"""
        val lines =
            listOf(header, """{"k":"sec"}""", point(-100), photo("old.jpg", -95), point(-90), photo("late.jpg", -89)) +
                listOf("""{"k":"sec"}""", point(0), photo("new.jpg", 5), point(10))
        dirs.app.put("recording/journal.jsonl", lines.joinToString("\n", postfix = "\n"))
        h.restart()

        assertEquals(RecState.PAUSED, state)
        assertEquals(listOf("old.jpg" to true, "late.jpg" to true, "new.jpg" to false), marks())
        // 檔頭不改寫, 附加的紀錄依本版的規則.
        session.describePhoto(key("new.jpg", 5), "描述")
        session.removePhoto(key("late.jpg", -89))
        assertEquals(header, h.journal().first())
        session.resume()
        h.walk(20)
        h.restart()
        assertEquals(mapOf("old.jpg" to null, "late.jpg" to null, "new.jpg" to "描述"), descriptions())
        session.save("原檔")
        assertEquals(listOf("old.jpg", "late.jpg", "new.jpg"), saved().photos.map { it.key.file })
        assertEquals(5, JSONObject(File(dirs.jiudge, source).readLines().first()).getInt("v"))
    }

    @Test
    fun `recovery before the first point`() {
        session.startNew()
        val name = RecordingStatus.name.value
        photo("a.jpg", 0)
        h.restart()
        assertEquals(RecState.PAUSED, state)
        assertEquals(RecoveryInfo(T0, 0.0), RecordingStatus.recovered.value)
        assertEquals(name, RecordingStatus.name.value)
        assertNull(
            RecordingStatus.photos.value
                .single()
                .at,
        )
        session.resume()
        assertNull(RecordingStatus.recovered.value)
        h.walk(10)
        assertNotNull(
            RecordingStatus.photos.value
                .single()
                .at,
        )
    }

    @Test
    fun `a legacy recording converted after the first check is recovered`() {
        session.recover()
        dirs.app.put(
            "recording/journal.jsonl",
            """{"v":3,"name":"舊","origin":"jiudge","recId":"20251219-104000-ab12","startedAt":$T0}""" + "\n" + """{"k":"sec"}""" + "\n",
        )
        session.recover()
        assertEquals(RecState.PAUSED, state)
        assertEquals("舊", RecordingStatus.name.value)
    }

    @Test
    fun `starting never overwrites an unfinished recording`() {
        session.startNew()
        h.walk(0, 10)
        h.restart(recover = false)
        session.startNew()
        assertEquals(RecState.PAUSED, state)
        assertEquals(listOf(listOf(0, 10)), h.seconds())
    }

    @Test
    fun `intervals cover only the recorded time of this process`() {
        session.startNew()
        assertEquals(listOf(T0..Long.MAX_VALUE), session.recordingIntervals)
        h.walk(0, 10)
        session.pause()
        h.second = 50
        session.resume()
        h.second = 60
        h.failWrites()
        photo("a.jpg", 55)
        assertEquals(listOf(T0..time(10), time(50)..time(60)), session.recordingIntervals)
        h.restart()
        assertEquals(emptyList<LongRange>(), session.recordingIntervals)
    }

    @Test
    fun `a write failure pauses and keeps everything until resumed`() {
        session.startNew()
        h.walk(0, 10)
        val onDisk = h.journal()
        h.failWrites()
        h.walk(20)
        assertEquals(RecState.PAUSED, state)
        assertEquals(RecOutcome.WriteFailed(ErrorCode.NO_SPACE), outcome)
        assertEquals(1, h.writeFailures)
        assertEquals(listOf(listOf(0, 10, 20)), h.seconds())
        assertEquals(onDisk, h.journal())

        // 已暫停時的失敗不告知.
        RecordingStatus.mutableOutcome.value = null
        photo("a.jpg", 15)
        assertNull(outcome)
        session.resume()
        assertEquals(RecState.PAUSED, state)
        assertEquals(RecOutcome.WriteFailed(ErrorCode.NO_SPACE), outcome)

        h.writing = null
        h.second = 40
        session.resume()
        assertEquals(RecState.RECORDING, state)
        h.walk(50)
        val kinds = h.journal().drop(1).map { it.substringAfter("\"k\":\"").substringBefore('"') }
        assertEquals(listOf("sec", "pt", "pt", "pt", "end", "photo", "sec", "pt"), kinds)
        h.restart()
        assertEquals(listOf(listOf(0, 10, 20), listOf(50)), h.seconds())
        assertEquals(listOf("a.jpg"), photoFiles())
    }

    @Test
    fun `both points of a confirmed jump survive a write failure`() {
        session.startNew()
        h.walk(0)
        h.second = 20
        val jump = LocationFix(24.01, 121.0, time(10), true, 5f, 1f, null, null, null)
        session.onFix(jump)
        assertEquals(listOf(listOf(0)), h.seconds())
        h.failWrites()
        session.onFix(jump.copy(lat = 24.0101, timeMs = time(20)))
        assertEquals(listOf(listOf(0, 10, 20)), h.seconds())
        h.writing = null
        session.resume()
        h.restart()
        assertEquals(listOf(listOf(0, 10, 20)), h.seconds())
    }

    @Test
    fun `a failed pause still pauses`() {
        session.startNew()
        h.walk(0, 10)
        h.failWrites()
        session.pause()
        assertEquals(RecState.PAUSED, state)
        assertEquals(1, h.writeFailures)
    }

    @Test
    fun `retained points are saved after a write failure`() {
        session.startNew()
        h.walk(0)
        h.failWrites()
        h.walk(10)
        session.save("a")
        // 錄製暫存檔仍無法寫入, 因此儲存失敗, 且不留下暫存.
        assertEquals(RecOutcome.SaveFailed(ErrorCode.NO_SPACE, "a"), outcome)
        assertEquals(RecState.PAUSED, state)
        assertEquals(emptyList<String>(), h.files())
        h.writing = null
        session.save("a")
        assertEquals(listOf(listOf(0, 10)), seconds(saved()))
        assertEquals(time(10), saved().sections.single().endedAt)
    }

    @Test
    fun `a duplicate name leaves the recording running`() {
        installSource("重複")
        session.startNew()
        h.walk(0, 10)
        session.save("重複")
        assertEquals(RecOutcome.SaveFailed(ErrorCode.DUPLICATE_NAME, "重複"), outcome)
        assertEquals(RecState.RECORDING, state)
        h.walk(20)
        session.save("不重複")
        assertEquals(listOf(listOf(0, 10, 20)), seconds(saved()))
    }

    @Test
    fun `saving fails as a whole when the source cannot be deleted`() {
        val source = installSource()
        session.startContinuation(source)
        h.walk(0, 10)
        photo("new.jpg", 5)
        // 以非空的資料夾取代原檔, 使它無法刪除.
        File(dirs.jiudge, source).delete()
        dirs.jiudge.put("$source/x")
        session.save("改名")
        assertEquals(RecOutcome.SaveFailed(ErrorCode.IO_ERROR, "改名"), outcome)
        assertEquals(RecState.RECORDING, state)
        assertEquals(listOf(source), h.files())
        assertEquals(ErrorCode.LOCKED, assertThrows(JiudgeException::class.java) { h.store.delete(source) }.code)
        h.restart()
        assertEquals(RecState.PAUSED, state)
        assertEquals(listOf(0, 10), h.seconds().last())
    }

    /** 儲存的各個步驟中被結束. 傳回儲存前的點. */
    private fun interrupt(
        source: String?,
        name: String,
        step: Step,
    ): List<List<Int>> {
        if (source == null) session.startNew() else session.startContinuation(source)
        h.walk(0, 10)
        photo("new.jpg", 5)
        val before = h.seconds()
        if (step == Step.BEFORE_TEMP) return before
        h.writing = { file, bytes ->
            when (step) {
                Step.TEMP_WRITTEN -> Unit
                Step.HALF_COMMIT -> file.write(bytes, 0, bytes.size / 2)
                else -> file.write(bytes)
            }
            throw Killed()
        }
        h.killDuring { session.save(name) }
        val temp = h.files().single { it.endsWith(".tmp") }
        if (step >= Step.RENAMED) {
            val target = temp.replace("/.", "/").dropLast(".12345678.tmp".length)
            assertTrue(File(dirs.jiudge, temp).renameTo(File(dirs.jiudge, target)))
        }
        if (step == Step.SOURCE_DELETED && source != null && name != "原檔") File(dirs.jiudge, source).delete()
        return before
    }

    private enum class Step { BEFORE_TEMP, TEMP_WRITTEN, HALF_COMMIT, COMMITTED, RENAMED, SOURCE_DELETED }

    @Test
    fun `an interrupted save loses nothing and never revives a saved recording`() {
        for (step in Step.entries) {
            for (name in listOf(null, "原檔", "改名")) {
                dirs.reset()
                h.restart()
                h.second = 0
                val source = name?.let { installSource() }
                val sourceText = source?.let { File(dirs.jiudge, it).readText() }
                val message = "$step $name"
                val before = interrupt(source, name ?: "新的", step)
                h.second = 1000
                h.restart()

                if (step >= Step.RENAMED) {
                    assertIdle()
                    val path = h.store.load(h.files().single())
                    assertEquals(message, name ?: "新的", path.name)
                    assertEquals(message, before, seconds(path))
                    assertEquals(message, listOfNotNull(name?.let { "old.jpg" }, "new.jpg"), path.photos.map { it.key.file })
                    assertNull(message, outcome)
                    continue
                }
                assertEquals(message, RecState.PAUSED, state)
                assertEquals(message, before, h.seconds())
                assertEquals(message, listOfNotNull(name?.let { "old.jpg" }, "new.jpg"), photoFiles())
                assertEquals(message, listOfNotNull(source), h.files())
                if (source != null) assertEquals(message, sourceText, File(dirs.jiudge, source).readText())
                assertNotNull(message, RecordingStatus.recovered.value)

                session.resume()
                h.walk(1010)
                session.save(name ?: "新的")
                assertIdle()
                assertEquals(message, before + listOf(listOf(1010)), seconds(saved()))
                assertEquals(message, listOf((outcome as RecOutcome.Saved).file), h.files())
                assertEquals(message, 1, File(dirs.jiudge, h.files().single()).readLines().count { "new.jpg" in it })
            }
        }
    }

    /** 把檔案與錄製暫存檔改為前一版的位置與指稱, 即放在 `paths/` 而只以檔名指稱. */
    private fun revertToPreviousLayout() {
        assertTrue(File(dirs.jiudge, "tracks").renameTo(File(dirs.jiudge, "paths")))
        val journal = AppPaths.journal
        journal.writeText(journal.readText().replace("tracks\\/", "").replace("tracks/", ""))
    }

    @Test
    fun `a continuation interrupted before the update is recovered with the new references`() {
        val source = installSource()
        session.startContinuation(source)
        h.walk(0, 10)
        revertToPreviousLayout()
        h.restart()

        assertEquals(RecState.PAUSED, state)
        assertEquals(source, RecordingStatus.sourceFile.value)
        assertEquals(ErrorCode.LOCKED, assertThrows(JiudgeException::class.java) { h.store.delete(source) }.code)
        session.save("改名")
        assertEquals(listOf("tracks/改名-${time(-500)}.jsonl"), h.files())
    }

    @Test
    fun `a save finished before the update is recognized and its source is deleted`() {
        for (name in listOf("原檔", "改名")) {
            dirs.reset()
            h.restart()
            h.second = 0
            interrupt(installSource(), name, Step.RENAMED)
            revertToPreviousLayout()
            h.restart()

            assertIdle()
            assertEquals(name, h.store.load(h.files().single()).name)
        }
    }

    @Test
    fun `another file with the name of the source is never deleted`() {
        interrupt(installSource(), "改名", Step.RENAMED)
        // 原檔已由使用者移走, 而同名的檔案為另一條路線.
        val source = h.files().single { "原檔" in it }
        File(dirs.jiudge, source).writeText("""{"v":3,"name":"另一條","createdAt":5}""" + "\n" + """{"k":"pt","lat":24,"lon":121,"t":1}""")
        h.restart()

        assertIdle()
        assertEquals("另一條", h.store.load(source).name)
    }

    private fun stats(path: SavedPath) =
        TraceStatsCalculator.compute(
            path.parts(),
            path.sections.map { section -> section.points.map { it.timeMs } },
            path.sections.map { it.endedAt },
            ::hills,
        )

    private fun totalMs(path: SavedPath) = stats(path).time!!.totalMs

    private companion object {
        val NAME = Regex("""(\d{4}-\d\d-\d\d)_(\d\d)(\d\d)(\d\d)""")
    }
}
