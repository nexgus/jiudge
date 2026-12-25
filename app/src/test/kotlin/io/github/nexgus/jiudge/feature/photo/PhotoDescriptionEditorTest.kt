package io.github.nexgus.jiudge.feature.photo

import io.github.nexgus.jiudge.core.paths.PathPhoto
import io.github.nexgus.jiudge.core.paths.PathStore
import io.github.nexgus.jiudge.core.paths.PhotoKey
import io.github.nexgus.jiudge.core.paths.track
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.StorageRule
import io.github.nexgus.jiudge.core.storage.put
import io.github.nexgus.jiudge.feature.map.OpenedPaths
import io.github.nexgus.jiudge.feature.map.RecordingStatusRule
import io.github.nexgus.jiudge.feature.transfer.QueuedDispatcher
import io.github.nexgus.jiudge.service.recording.PhotoEdit
import io.github.nexgus.jiudge.service.recording.RecState
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File

private val PHOTO = PhotoKey("a.jpg", 1_000L)

class PhotoDescriptionEditorTest {
    @get:Rule
    val dirs = StorageRule()

    @get:Rule
    internal val status = RecordingStatusRule()

    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val store = PathStore()
    private val opened = OpenedPaths(scope, store, { true }, Dispatchers.Unconfined)
    private val io = QueuedDispatcher()

    /** 錄製服務收到的描述命令. */
    private val commands = mutableListOf<Pair<PhotoKey, String?>>()
    private val renames = mutableListOf<Pair<String, String>>()
    private val saved = mutableListOf<SavedDescription>()
    private val editor =
        PhotoDescriptionEditor(
            scope,
            store,
            opened,
            onRenamed = { old, new ->
                renames += old to new
                opened.renamed(old, new)
            },
            describeRecorded = { photo, text -> commands += photo to text },
            io = io,
        )

    @Before
    fun collect() {
        scope.launch { editor.saved.collect { saved += it } }
    }

    @After
    fun tearDown() = scope.cancel()

    private fun openTrack(description: String? = null): String {
        val file = store.saveNew(track(photos = listOf(PathPhoto(PHOTO, description))), "a")
        runBlocking { opened.open(file) }
        return file
    }

    private fun description(file: String) =
        store
            .load(file)
            .photos
            .single()
            .description

    private fun openedDescription() =
        opened.paths.value
            .single()
            .path.photos
            .single()
            .description

    private fun edit(
        file: String?,
        old: String?,
        new: String,
    ) {
        editor.open(file, PathPhoto(PHOTO, old))
        editor.save(new)
    }

    private fun recording() {
        RecordingStatus.mutableState.value = RecState.RECORDING
    }

    private fun reply(error: ErrorCode? = null) {
        RecordingStatus.mutablePhotoEdit.value = PhotoEdit(PHOTO, isRemoval = false, error)
    }

    @Test
    fun theDialogStartsWithTheCurrentDescription() {
        editor.open("tracks/a.jsonl", PathPhoto(PHOTO, "舊"))
        assertEquals(DescriptionDialog("舊"), editor.dialog.value)
        editor.cancel()
        editor.open("tracks/a.jsonl", PathPhoto(PHOTO))
        assertEquals(DescriptionDialog(""), editor.dialog.value)
    }

    @Test
    fun savingWritesTheFileAndReloadsTheOpenedRoute() {
        val file = openTrack()
        edit(file, null, "  山頂  ")
        assertNull(editor.dialog.value)
        assertEquals("山頂", description(file))
        assertEquals("山頂", openedDescription())
        assertEquals(listOf(SavedDescription(file, PHOTO, "山頂")), saved)
        assertTrue(renames.isEmpty())
    }

    @Test
    fun emptyOrBlankTextRemovesTheDescription() {
        val file = openTrack("舊")
        edit(file, "舊", "")
        assertNull(description(file))
        edit(file, null, "新")
        edit(file, "新", " \u3000 ")
        assertNull(description(file))
        assertNull(saved.last().text)
    }

    @Test
    fun lineBreaksAreNeverStored() {
        val file = openTrack()
        edit(file, null, "上\n下")
        assertEquals("上 下", description(file))
    }

    @Test
    fun unchangedTextAndCancelWriteNothing() {
        val file = openTrack("舊")
        val before = File(dirs.jiudge, file).readText()
        edit(file, "舊", "舊 ")
        assertNull(editor.dialog.value)
        editor.open(file, PathPhoto(PHOTO, "舊"))
        editor.cancel()
        assertNull(editor.dialog.value)
        assertEquals(before, File(dirs.jiudge, file).readText())
        assertTrue(saved.isEmpty())
    }

    @Test
    fun nothingElseHappensWhileSaving() {
        val file = openTrack()
        io.isPaused = true
        edit(file, null, "新")
        editor.save("另一個")
        editor.cancel()
        assertEquals(DescriptionDialog("", isSaving = true), editor.dialog.value)
        io.runAll()
        assertNull(editor.dialog.value)
        assertEquals("新", description(file))
    }

    @Test
    fun aFailureKeepsTheDialogAndTheDescription() {
        val file = openTrack("舊")
        store.lock(file)
        try {
            edit(file, "舊", "新")
            assertEquals(DescriptionDialog("舊", failure = ErrorCode.LOCKED), editor.dialog.value)
            editor.dismissFailure()
            assertEquals(DescriptionDialog("舊"), editor.dialog.value)
        } finally {
            store.unlock(file)
        }
        assertEquals("舊", description(file))
        assertTrue(saved.isEmpty())
        editor.save("新")
        assertEquals("新", description(file))
    }

    @Test
    fun aWriteThatMovesTheFileReportsTheNewName() {
        val file = store.saveNew(track(photos = listOf(PathPhoto(PHOTO))), "a")
        File(dirs.jiudge, "tracks").renameTo(File(dirs.jiudge, "paths"))
        val blocker = dirs.jiudge.put("tracks", "")
        val old = file.replace("tracks/", "paths/")
        runBlocking { opened.open(old) }
        blocker.delete()
        edit(old, null, "新")
        assertEquals(listOf(old to file), renames)
        assertEquals(listOf(SavedDescription(file, PHOTO, "新")), saved)
    }

    @Test
    fun aRecordedPhotoWaitsForTheService() {
        recording()
        // 先前沒有處理的結果不視為這次的結果.
        reply(ErrorCode.IO_ERROR)
        edit(null, null, "新\n的")
        assertEquals(listOf<Pair<PhotoKey, String?>>(PHOTO to "新 的"), commands)
        assertTrue(editor.dialog.value!!.isSaving)
        // 移除的結果與描述無關.
        RecordingStatus.mutablePhotoEdit.value = PhotoEdit(PHOTO, isRemoval = true, null)
        assertTrue(editor.dialog.value!!.isSaving)
        reply()
        assertNull(editor.dialog.value)
        assertNull(RecordingStatus.photoEdit.value)
        assertEquals(listOf(SavedDescription(null, PHOTO, "新 的")), saved)
    }

    @Test
    fun aRecordedPhotoCanBeClearedAndAFailureLeavesTheRecordingAlone() {
        recording()
        edit(null, "舊", " ")
        assertEquals(listOf<Pair<PhotoKey, String?>>(PHOTO to null), commands)
        reply(ErrorCode.NO_SPACE)
        assertEquals(DescriptionDialog("舊", failure = ErrorCode.NO_SPACE), editor.dialog.value)
        assertEquals(RecState.RECORDING, RecordingStatus.state.value)
        assertTrue(saved.isEmpty())
    }

    @Test
    fun theEndOfTheRecordingClosesTheDialog() {
        recording()
        edit(null, null, "新")
        RecordingStatus.mutableState.value = RecState.IDLE
        assertNull(editor.dialog.value)
        assertTrue(saved.isEmpty())
    }

    @Test
    fun aPhotoFromTheContinuedTrackCannotBeEdited() {
        editor.open(null, PathPhoto(PHOTO, "舊", fromSource = true))
        assertNull(editor.dialog.value)
    }
}
