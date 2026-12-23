package io.github.nexgus.jiudge.core.paths

import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.SafeWrite
import io.github.nexgus.jiudge.core.storage.StorageRule
import io.github.nexgus.jiudge.core.storage.has
import io.github.nexgus.jiudge.core.storage.put
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

class PathStoreTest {
    @get:Rule
    val dirs = StorageRule()

    private val store = PathStore()
    private val old = """{"v":2,"name":"舊","createdAt":1,"app":"jiudge"}""" + "\n" + pointLine(0) + "\n"

    private fun pointLine(second: Int) = """{"k":"pt","lat":24.0,"lon":121.0,"t":${at(second)}}"""

    private fun names(dir: String = "paths"): List<String> = File(dirs.jiudge, dir).list().orEmpty().sorted()

    private fun text(file: String) = File(dirs.jiudge, "paths/$file").readText()

    private fun header(file: String) = JSONObject(text(file).lines().first())

    private fun assertFails(
        code: ErrorCode,
        block: () -> Unit,
    ) = assertEquals(code, assertThrows(JiudgeException::class.java, block).code)

    private fun photo(
        file: String,
        second: Int = 5,
    ) = PhotoMark(file, at(second), ll(24.0, 121.0))

    /** 列有 [photos] 的錄製軌跡, 複本皆已存在. */
    private fun saveTrack(
        name: String,
        vararg photos: String,
        createdAt: Long = CREATED,
    ): String {
        for (photo in photos) dirs.jiudge.put("photos/$REC_ID/$photo")
        return store.saveNew(track(recId = REC_ID, photos = photos.map { photo(it) }, createdAt = createdAt), name)
    }

    @Test
    fun `a missing folder is an empty list and is not created`() {
        assertEquals(Listing(emptyList(), 0), store.list())
        assertFalse(dirs.jiudge.has("paths"))
    }

    @Test
    fun `a saved path is listed and reads back`() {
        val file = store.saveNew(plan(), " 上山 ")
        assertEquals("上山-$CREATED.jsonl", file)
        val summary = store.list().paths.single()
        assertEquals(listOf(file, "上山", PathKind.PLAN), listOf(summary.file, summary.name, summary.kind))
        assertTrue(summary.distanceM > 100)
        assertEquals(plan().copy(name = "上山"), store.load(file))
        assertTrue(header(file).getString("rev").matches(Regex("[0-9a-f]{8}")))
        assertEquals(header(file).getString("rev"), store.rev(file))
    }

    @Test
    fun `unreadable files are counted and other files are ignored`() {
        dirs.jiudge.put("paths/a.jsonl", old)
        dirs.jiudge.put("paths/b.jsonl", "garbage")
        dirs.jiudge.put("paths/c.jsonl", old.replace("\"v\":2", "\"v\":4"))
        dirs.jiudge.put("paths/d.jsonl", old.lines().first())
        dirs.jiudge.put("paths/.recording-1.jsonl", old)
        dirs.jiudge.put("paths/.a.jsonl.12345678.tmp", old)
        dirs.jiudge.put("paths/e.jsonl.tmp", old)
        dirs.jiudge.put("paths/dir.jsonl/x")
        val listing = store.list()
        assertEquals(listOf("a.jsonl"), listing.paths.map { it.file })
        assertEquals(3, listing.unreadable)
        assertFails(ErrorCode.UNREADABLE) { store.load("b.jsonl") }
        assertFails(ErrorCode.NOT_FOUND) { store.load("none.jsonl") }
    }

    @Test
    fun `scan uses the cache only when size and time are unchanged`() {
        val file = dirs.jiudge.put("paths/a.jsonl", old)
        dirs.jiudge.put("paths/bad.jsonl", "x")
        val first = store.scan(emptyMap())
        assertNull(first.getValue("bad.jsonl").path)
        val marked =
            first.mapValues { (_, s) -> s.copy(path = s.path?.copy(name = "cached")) } + ("gone.jsonl" to first.getValue("a.jsonl"))
        assertEquals(
            "cached",
            store
                .scan(marked)
                .getValue("a.jsonl")
                .path
                ?.name,
        )
        assertEquals(setOf("a.jsonl", "bad.jsonl"), store.scan(marked).keys)
        file.setLastModified(file.lastModified() - 5_000)
        assertEquals(
            "舊",
            store
                .scan(marked)
                .getValue("a.jsonl")
                .path
                ?.name,
        )
        file.appendText(pointLine(1) + "\n")
        file.setLastModified(first.getValue("a.jsonl").mtime)
        assertEquals(
            "舊",
            store
                .scan(marked)
                .getValue("a.jsonl")
                .path
                ?.name,
        )
    }

    @Test
    fun `names are unique across kinds and case but not against unreadable files`() {
        val file = store.saveNew(plan(), "Tour")
        assertFails(ErrorCode.DUPLICATE_NAME) { store.saveNew(track(), " tOUR ") }
        assertEquals(1, names().size)
        assertTrue(store.isNameAvailable("tour", except = file))
        assertFalse(store.isNameAvailable("tour", except = null))
        dirs.jiudge.put("paths/x.jsonl", """{"v":3,"name":"空","createdAt":1}""")
        assertTrue(store.isNameAvailable("空", except = null))
    }

    @Test
    fun `different names that share a file name are numbered`() {
        assertEquals("a_b-$CREATED.jsonl", store.saveNew(plan(), "a b"))
        assertEquals("a_b-$CREATED-2.jsonl", store.saveNew(plan(), "a?b"))
        assertEquals("a_b-$CREATED-3.jsonl", store.saveNew(plan(), "a!b"))
        assertEquals(
            setOf("a b", "a?b", "a!b"),
            store
                .list()
                .paths
                .map { it.name }
                .toSet(),
        )
    }

    @Test
    fun `renaming changes the file name and keeps everything else`() {
        val unknown = """{"k":"new","x":1}"""
        dirs.jiudge.put("paths/舊-1.jsonl", old + unknown + "\n")
        val before = store.load("舊-1.jsonl")
        assertEquals("新-1.jsonl", store.rename("舊-1.jsonl", "新"))
        assertEquals(listOf("新-1.jsonl"), names())
        assertEquals(before.copy(name = "新"), store.load("新-1.jsonl"))
        assertEquals(3, header("新-1.jsonl").getInt("v"))
        assertEquals(unknown, text("新-1.jsonl").trimEnd().lines().last())
    }

    @Test
    fun `renaming that only changes case keeps the file and its content`() {
        val file = store.saveNew(plan(), "tour")
        assertEquals(file, store.rename(file, "TOUR"))
        assertEquals("TOUR", store.load(file).name)
        assertEquals(1, names().size)
    }

    @Test
    fun `a new file name that differs only in case never deletes the content`() {
        val file = store.saveNew(plan(), "A b")
        val renamed = store.rename(file, "a_b")
        assertEquals("a_b", store.load(renamed).name)
        assertEquals(listOf(renamed), names())
    }

    @Test
    fun `renaming keeps the number of its own file and rejects names in use`() {
        store.saveNew(plan(), "a b")
        val second = store.saveNew(plan(), "a?b")
        assertEquals(second, store.rename(second, "a?b"))
        assertEquals(second, store.rename(second, "a*b"))
        assertFails(ErrorCode.DUPLICATE_NAME) { store.rename(second, "A B") }
        assertEquals("a*b", store.load(second).name)
        assertFails(ErrorCode.NOT_FOUND) { store.rename("none.jsonl", "z") }
    }

    @Test
    fun `one of two files with the same name can be replaced under that name only`() {
        val first = store.saveNew(plan(), "晨")
        dirs.jiudge.put("paths/copy.jsonl", text(first))
        assertEquals("copy.jsonl", store.replace("copy.jsonl", plan(), "晨"))
        store.saveNew(plan(), "夕")
        assertFails(ErrorCode.DUPLICATE_NAME) { store.replace("copy.jsonl", plan(), "夕") }
        assertEquals("晨", store.load("copy.jsonl").name)
    }

    @Test
    fun `replacing under the same name keeps a file name jiudge would not choose`() {
        dirs.jiudge.put("paths/備份 (1).jsonl", old)
        val path = store.load("備份 (1).jsonl")
        assertEquals("備份 (1).jsonl", store.replace("備份 (1).jsonl", path, "舊"))
        assertEquals("新-1.jsonl", store.replace("備份 (1).jsonl", path, "新"))
        assertEquals(listOf("新-1.jsonl"), names())
        assertFails(ErrorCode.NOT_FOUND) { store.replace("備份 (1).jsonl", path, "新") }
    }

    @Test
    fun `every write gets a new revision`() {
        val file = store.saveNew(plan(), "a")
        val rev = store.rev(file)
        store.replace(file, store.load(file), "a")
        assertNotEquals(rev, store.rev(file))
        assertNull(store.rev("none.jsonl"))
    }

    @Test
    fun `a failed write leaves the original untouched`() {
        val file = store.saveNew(plan(), "a")
        val before = text(file)
        val dir = File(dirs.jiudge, "paths")
        assumeTrue(dir.setWritable(false) && !File(dir, "probe").runCatching { createNewFile() }.isSuccess)
        try {
            assertThrows(JiudgeException::class.java) { store.replace(file, track(), "b") }
            assertThrows(JiudgeException::class.java) { store.rename(file, "b") }
            assertThrows(JiudgeException::class.java) { store.saveNew(track(), "c") }
            assertFails(ErrorCode.NO_ACCESS) { store.delete(file) }
        } finally {
            dir.setWritable(true)
        }
        assertEquals(before, text(file))
        assertEquals(listOf(file), names())
    }

    @Test
    fun `a folder that cannot be listed is reported as no access`() {
        store.saveNew(plan(), "a")
        val dir = File(dirs.jiudge, "paths")
        assumeTrue(dir.setReadable(false) && dir.listFiles() == null)
        try {
            assertFails(ErrorCode.NO_ACCESS) { store.list() }
        } finally {
            dir.setReadable(true)
        }
    }

    @Test
    fun `an unreadable photo folder does not erase the photo records`() {
        val file = saveTrack("a", "1.jpg")
        val dir = File(dirs.jiudge, "photos/$REC_ID")
        assumeTrue(dir.setReadable(false) && dir.listFiles() == null)
        try {
            assertFails(ErrorCode.NO_ACCESS) { store.rename(file, "b") }
            assertEquals(1, store.list().paths.size)
        } finally {
            dir.setReadable(true)
        }
        assertEquals(1, store.load(file).photos.size)
    }

    @Test
    fun `a locked file can be neither renamed nor deleted, from any instance`() {
        val file = store.saveNew(plan(), "a")
        store.lock(file)
        store.lock(file)
        try {
            assertFails(ErrorCode.LOCKED) { PathStore().rename(file, "b") }
            assertFails(ErrorCode.LOCKED) { PathStore().delete(file) }
        } finally {
            store.unlock(file)
        }
        store.unlock(file)
        assertEquals("b-$CREATED.jsonl", PathStore().rename(file, "b"))
    }

    @Test
    fun `a new recording is published in two steps`() {
        val target = store.targetFor("晨", CREATED, null)
        val temp = store.writeTemp(track(), "晨", target)
        assertEquals("晨-$CREATED.jsonl", temp.target)
        assertTrue(SafeWrite.isTempName(temp.temp.name))
        assertEquals(emptyList<Any>(), store.list().paths)
        val rev = store.rev(temp.temp.name)
        assertEquals(target, store.publish(temp))
        assertEquals(rev, store.rev(target))
        assertEquals(listOf(target), names())
    }

    @Test
    fun `a continued recording replaces its original in place`() {
        val file = saveTrack("晨", "1.jpg")
        store.lock(file)
        try {
            val longer = store.load(file).let { it.copy(sections = it.sections + track(listOf(50, 60)).sections) }
            val target = store.targetFor("晨", longer.createdAt, file)
            assertEquals(file, target)
            store.publish(store.writeTemp(longer, "晨", target))
        } finally {
            store.unlock(file)
        }
        assertEquals(listOf(file), names())
        assertEquals(2, store.load(file).sections.size)
    }

    @Test
    fun `deleting the original of a renamed continuation keeps the photos`() {
        val file = saveTrack("晨", "1.jpg")
        val path = store.load(file)
        val target = store.targetFor("昏", path.createdAt, file)
        store.publish(store.writeTemp(path, "昏", target))
        store.delete(file)
        assertEquals(listOf(target), names())
        assertEquals(listOf("1.jpg"), store.load(target).photos.map { it.file })
    }

    @Test
    fun `a continuation of a file left in a previous folder may keep its name`() {
        dirs.jiudge.put("paths/t.jsonl", old)
        dirs.jiudge.put("tracks/t.jsonl", old.replace("舊", "另"))
        val source = "../tracks/t.jsonl"
        val path = store.load(source)
        store.lock(source)
        val target = store.targetFor("另", path.createdAt, source)
        try {
            store.publish(store.writeTemp(path, "另", target))
        } finally {
            store.unlock(source)
        }
        store.delete(source)
        assertEquals(mapOf("t.jsonl" to "舊", "另-1.jsonl" to "另"), store.list().paths.associate { it.file to it.name })
    }

    @Test
    fun `a name taken between the two steps fails without leaving the temporary file`() {
        val temp = store.writeTemp(track(createdAt = 7), "晨", store.targetFor("晨", 7, null))
        val other = store.saveNew(plan(), "晨")
        assertFails(ErrorCode.DUPLICATE_NAME) { store.publish(temp) }
        assertEquals(listOf(other), names())
        assertFails(ErrorCode.DUPLICATE_NAME) { store.writeTemp(track(createdAt = 7), "晨", temp.target) }
    }

    @Test
    fun `saving nothing or a blank name is refused`() {
        assertThrows(IllegalArgumentException::class.java) { store.saveNew(plan(), " \u3000") }
        assertThrows(IllegalArgumentException::class.java) { store.saveNew(track(emptyList()), "a") }
        assertEquals(emptyList<String>(), names())
    }

    @Test
    fun `photo records whose copy is gone are skipped and then removed`() {
        val file = saveTrack("a", "1.jpg", "2.jpg")
        val stale = store.load(file)
        PhotoFiles.remove(REC_ID, "1.jpg")
        assertEquals(listOf("2.jpg"), store.load(file).photos.map { it.file })
        assertTrue("1.jpg" in text(file))
        store.replace(file, stale, "a")
        assertFalse("1.jpg" in text(file))
        assertTrue("2.jpg" in text(file))
    }

    @Test
    fun `deleting the only user removes the whole photo folder`() {
        val file = saveTrack("a", "1.jpg")
        dirs.jiudge.put("photos/$REC_ID/unlisted.jpg")
        dirs.jiudge.put("photos/20200101-000000-0000/x.jpg")
        assertEquals(listOf("1.jpg"), store.exclusivePhotos(file))
        store.delete(file)
        store.delete(file)
        assertEquals(emptyList<String>(), names())
        assertEquals(listOf("20200101-000000-0000"), names("photos"))
    }

    @Test
    fun `deleting one of two users keeps the photos of the other`() {
        val a = saveTrack("a", "1.jpg", "shared.jpg")
        val b = saveTrack("b", "shared.jpg", "2.jpg")
        assertEquals(listOf("1.jpg"), store.exclusivePhotos(a))
        store.delete(a)
        assertEquals(listOf("2.jpg", "shared.jpg"), names("photos/$REC_ID"))
        assertEquals(2, store.load(b).photos.size)
    }

    @Test
    fun `an unreadable user of the same recording keeps every photo`() {
        val file = saveTrack("a", "1.jpg", "2.jpg")
        dirs.jiudge.put("paths/newer.jsonl", """{"v":4,"recId":"$REC_ID"}""")
        assertEquals(emptyList<String>(), store.exclusivePhotos(file))
        store.removePhoto(file, "1.jpg")
        assertEquals(listOf("2.jpg"), store.load(file).photos.map { it.file })
        store.delete(file)
        assertEquals(listOf("1.jpg", "2.jpg"), names("photos/$REC_ID"))
    }

    @Test
    fun `a file whose header cannot be parsed does not keep photos`() {
        val file = saveTrack("a", "1.jpg")
        dirs.jiudge.put("paths/broken.jsonl", """{"v":3,"recId":"$REC_ID"""")
        store.delete(file)
        assertFalse(dirs.jiudge.has("photos/$REC_ID"))
    }

    @Test
    fun `removing a photo deletes the copy and leaves the file alone`() {
        val file = saveTrack("a", "1.jpg", "2.jpg")
        val before = text(file)
        store.removePhoto(file, "1.jpg")
        store.removePhoto(file, "1.jpg")
        assertEquals(before, text(file))
        assertEquals(listOf("2.jpg"), names("photos/$REC_ID"))
    }

    @Test
    fun `removing a shared photo only drops the record, even for files of the same name`() {
        val a = saveTrack("a", "1.jpg")
        File(dirs.jiudge, "paths/$a").copyTo(File(dirs.jiudge, "paths/copy.jsonl"))
        store.removePhoto(a, "1.jpg")
        assertEquals(emptyList<Any>(), store.load(a).photos)
        assertEquals(1, store.load("copy.jsonl").photos.size)
        assertEquals(listOf("1.jpg"), names("photos/$REC_ID"))
    }

    @Test
    fun `files of the previous folders move over byte for byte`() {
        dirs.jiudge.put("plans/p.jsonl", old)
        dirs.jiudge.put("tracks/t.jsonl", old)
        assertEquals(
            setOf("p.jsonl", "t.jsonl"),
            store
                .list()
                .paths
                .map { it.file }
                .toSet(),
        )
        assertEquals(old, text("p.jsonl"))
        assertFalse(dirs.jiudge.has("plans") || dirs.jiudge.has("tracks"))
    }

    @Test
    fun `a previous file whose name is taken stays, is listed and can be used`() {
        dirs.jiudge.put("paths/p.jsonl", old)
        dirs.jiudge.put("plans/p.jsonl", old.replace("舊", "另"))
        dirs.jiudge.put("plans/note.txt")
        assertEquals(mapOf("p.jsonl" to "舊", "../plans/p.jsonl" to "另"), store.list().paths.associate { it.file to it.name })
        assertFails(ErrorCode.DUPLICATE_NAME) { store.saveNew(plan(), "另") }
        assertEquals("新-1.jsonl", store.rename("../plans/p.jsonl", "新"))
        assertEquals("新", store.load("新-1.jsonl").name)
        assertEquals(old, text("p.jsonl"))
        assertEquals(listOf("note.txt"), names("plans"))
        store.delete("../plans/p.jsonl")
        assertTrue(dirs.jiudge.has("paths/p.jsonl"))
    }
}
