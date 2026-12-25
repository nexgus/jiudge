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

    private fun names(dir: String): List<String> = File(dirs.jiudge, dir).list().orEmpty().sorted()

    /** 路線的各子資料夾中全部的檔案, 以相對於 Jiudge 資料夾的路徑表示. */
    private fun files(): List<String> = listOf("plans", "tracks", "paths").flatMap { dir -> names(dir).map { "$dir/$it" } }

    private fun text(file: String) = File(dirs.jiudge, file).readText()

    /** 沒有這個檔案或檔頭沒有版次時為 null. */
    private fun rev(file: String): String? = File(dirs.jiudge, file).takeIf { it.exists() }?.let { header(file).optString("rev") }

    private fun header(file: String) = JSONObject(text(file).lines().first())

    private fun assertFails(
        code: ErrorCode,
        block: () -> Unit,
    ) = assertEquals(code, assertThrows(JiudgeException::class.java, block).code)

    /** 列有 [photos] 的錄製軌跡. */
    private fun saveTrack(
        name: String,
        vararg photos: String,
        createdAt: Long = CREATED,
    ): String = store.saveNew(track(photos = photos.map { photo(it) }, createdAt = createdAt), name)

    private fun photosOf(file: String): List<Pair<String, String?>> = store.load(file).photos.map { it.key.file to it.description }

    @Test
    fun `a missing folder is an empty list and is not created`() {
        assertEquals(Listing(emptyList(), 0), store.list())
        assertEquals(emptyList<String>(), dirs.jiudge.list()!!.toList())
    }

    @Test
    fun `a saved path is listed and reads back`() {
        val file = store.saveNew(plan(), " 上山 ")
        assertEquals("plans/上山-$CREATED.jsonl", file)
        val summary = store.list().paths.single()
        assertEquals(listOf(file, "上山", PathKind.PLAN), listOf(summary.file, summary.name, summary.kind))
        assertTrue(summary.distanceM > 100)
        assertEquals(plan().copy(name = "上山"), store.load(file))
        assertTrue(header(file).getString("rev").matches(Regex("[0-9a-f]{8}")))
        assertEquals(header(file).getString("rev"), rev(file))
    }

    @Test
    fun `unreadable files are counted and other files are ignored`() {
        dirs.jiudge.put("tracks/a.jsonl", old)
        dirs.jiudge.put("tracks/b.jsonl", "garbage")
        dirs.jiudge.put("tracks/c.jsonl", old.replace("\"v\":2", "\"v\":6"))
        dirs.jiudge.put("tracks/d.jsonl", old.lines().first())
        dirs.jiudge.put("tracks/.recording-1.jsonl", old)
        dirs.jiudge.put("tracks/.a.jsonl.12345678.tmp", old)
        dirs.jiudge.put("tracks/e.jsonl.tmp", old)
        dirs.jiudge.put("tracks/dir.jsonl/x")
        val listing = store.list()
        assertEquals(listOf("tracks/a.jsonl"), listing.paths.map { it.file })
        assertEquals(3, listing.unreadable)
        assertFails(ErrorCode.UNREADABLE) { store.load("tracks/b.jsonl") }
        assertFails(ErrorCode.NOT_FOUND) { store.load("tracks/none.jsonl") }
    }

    @Test
    fun `scan uses the cache only when size and time are unchanged`() {
        val file = dirs.jiudge.put("tracks/a.jsonl", old)
        dirs.jiudge.put("tracks/bad.jsonl", "x")
        val first = store.scan(emptyMap())
        assertNull(first.getValue("tracks/bad.jsonl").path)
        val marked =
            first.mapValues { (_, s) -> s.copy(path = s.path?.copy(name = "cached")) } +
                ("tracks/gone.jsonl" to first.getValue("tracks/a.jsonl"))
        assertEquals(
            "cached",
            store
                .scan(marked)
                .getValue("tracks/a.jsonl")
                .path
                ?.name,
        )
        assertEquals(setOf("tracks/a.jsonl", "tracks/bad.jsonl"), store.scan(marked).keys)
        file.setLastModified(file.lastModified() - 5_000)
        assertEquals(
            "舊",
            store
                .scan(marked)
                .getValue("tracks/a.jsonl")
                .path
                ?.name,
        )
        file.appendText(pointLine(1) + "\n")
        file.setLastModified(first.getValue("tracks/a.jsonl").mtime)
        assertEquals(
            "舊",
            store
                .scan(marked)
                .getValue("tracks/a.jsonl")
                .path
                ?.name,
        )
    }

    @Test
    fun `names are unique across kinds and case but not against unreadable files`() {
        val file = store.saveNew(plan(), "Tour")
        assertFails(ErrorCode.DUPLICATE_NAME) { store.saveNew(track(), " tOUR ") }
        assertEquals(1, files().size)
        assertTrue(store.isNameAvailable("tour", except = file))
        assertFalse(store.isNameAvailable("tour", except = null))
        dirs.jiudge.put("tracks/x.jsonl", """{"v":3,"name":"空","createdAt":1}""")
        assertTrue(store.isNameAvailable("空", except = null))
    }

    @Test
    fun `different names that share a file name are numbered`() {
        assertEquals("plans/a_b-$CREATED.jsonl", store.saveNew(plan(), "a b"))
        assertEquals("plans/a_b-$CREATED-2.jsonl", store.saveNew(plan(), "a?b"))
        assertEquals("plans/a_b-$CREATED-3.jsonl", store.saveNew(plan(), "a!b"))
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
        dirs.jiudge.put("tracks/舊-1.jsonl", old + unknown + "\n")
        val before = store.load("tracks/舊-1.jsonl")
        assertEquals("tracks/新-1.jsonl", store.rename("tracks/舊-1.jsonl", "新"))
        assertEquals(listOf("tracks/新-1.jsonl"), files())
        assertEquals(before.copy(name = "新"), store.load("tracks/新-1.jsonl"))
        assertEquals(5, header("tracks/新-1.jsonl").getInt("v"))
        assertEquals(unknown, text("tracks/新-1.jsonl").trimEnd().lines().last())
    }

    @Test
    fun `rewriting a file loses nothing in either folder`() {
        for (kind in PathKind.entries) {
            dirs.reset()
            val path = everything(kind)
            val file = store.saveNew(path, "甲")
            assertEquals(path.copy(name = "甲"), store.load(file))
            val renamed = store.rename(file, "乙")
            assertEquals(path.copy(name = "乙"), store.load(renamed))
            // 移除與復原地點.
            val loaded = store.load(renamed)
            store.replace(renamed, loaded.copy(hidden = emptyList()), loaded.name)
            assertEquals(path.copy(name = "乙", hidden = emptyList()), store.load(renamed))
            store.replace(renamed, store.load(renamed).copy(hidden = path.hidden), "乙")
            assertEquals(path.copy(name = "乙"), store.load(renamed))
            // 另存新檔後, 兩條路線的照片與描述各自獨立.
            val copy = store.saveNew(path.copy(createdAt = 9), "丙")
            store.removePhoto(renamed, path.photos[0].key)
            store.describePhoto(renamed, path.photos[1].key, "池畔")
            store.addPhotos(renamed, listOf(photo("c.jpg", 40).key))
            val photos = listOf(photo("b.jpg", 21, "池畔"), photo("c.jpg", 40))
            assertEquals(path.copy(name = "乙", photos = photos), store.load(renamed))
            assertEquals(path.copy(name = "丙", createdAt = 9), store.load(copy))
            assertTrue(files().all { it.startsWith(if (kind == PathKind.PLAN) "plans/" else "tracks/") })
        }
    }

    @Test
    fun `moving a file to the other folder only changes its kind`() {
        val file = store.saveNew(everything(PathKind.TRACK), "甲")
        val moved = file.replace("tracks/", "plans/")
        File(dirs.jiudge, "plans").mkdirs()
        assertTrue(File(dirs.jiudge, file).renameTo(File(dirs.jiudge, moved)))
        assertEquals(everything(PathKind.PLAN).copy(name = "甲"), store.load(moved))
        assertEquals(listOf(moved to PathKind.PLAN), store.list().paths.map { it.file to it.kind })
    }

    @Test
    fun `renaming that only changes case keeps the file and its content`() {
        val file = store.saveNew(plan(), "tour")
        assertEquals(file, store.rename(file, "TOUR"))
        assertEquals("TOUR", store.load(file).name)
        assertEquals(1, files().size)
    }

    @Test
    fun `a new file name that differs only in case never deletes the content`() {
        val file = store.saveNew(plan(), "A b")
        val renamed = store.rename(file, "a_b")
        assertEquals("a_b", store.load(renamed).name)
        assertEquals(listOf(renamed), files())
    }

    @Test
    fun `renaming keeps the number of its own file and rejects names in use`() {
        store.saveNew(plan(), "a b")
        val second = store.saveNew(plan(), "a?b")
        assertEquals(second, store.rename(second, "a?b"))
        assertEquals(second, store.rename(second, "a*b"))
        assertFails(ErrorCode.DUPLICATE_NAME) { store.rename(second, "A B") }
        assertEquals("a*b", store.load(second).name)
        assertFails(ErrorCode.NOT_FOUND) { store.rename("tracks/none.jsonl", "z") }
    }

    @Test
    fun `one of two files with the same name can be replaced under that name only`() {
        val first = store.saveNew(plan(), "晨")
        dirs.jiudge.put("tracks/copy.jsonl", text(first))
        assertEquals("tracks/copy.jsonl", store.replace("tracks/copy.jsonl", plan(), "晨"))
        store.saveNew(plan(), "夕")
        assertFails(ErrorCode.DUPLICATE_NAME) { store.replace("tracks/copy.jsonl", plan(), "夕") }
        assertEquals("晨", store.load("tracks/copy.jsonl").name)
    }

    @Test
    fun `replacing under the same name keeps a file name jiudge would not choose`() {
        dirs.jiudge.put("tracks/備份 (1).jsonl", old)
        val path = store.load("tracks/備份 (1).jsonl")
        assertEquals("tracks/備份 (1).jsonl", store.replace("tracks/備份 (1).jsonl", path, "舊"))
        assertEquals("tracks/新-1.jsonl", store.replace("tracks/備份 (1).jsonl", path, "新"))
        assertEquals(listOf("tracks/新-1.jsonl"), files())
        assertFails(ErrorCode.NOT_FOUND) { store.replace("tracks/備份 (1).jsonl", path, "新") }
    }

    @Test
    fun `every write gets a new revision`() {
        val file = store.saveNew(plan(), "a")
        val rev = rev(file)
        store.replace(file, store.load(file), "a")
        assertNotEquals(rev, rev(file))
        assertEquals(file, store.findRev(file, rev(file)!!))
        assertNull(store.findRev(file, "00000000"))
    }

    @Test
    fun `a failed write leaves the original untouched`() {
        val file = store.saveNew(plan(), "a")
        val before = text(file)
        val dir = File(dirs.jiudge, "plans")
        assumeTrue(dir.setWritable(false) && !File(dir, "probe").runCatching { createNewFile() }.isSuccess)
        try {
            assertThrows(JiudgeException::class.java) { store.replace(file, track(), "b") }
            assertThrows(JiudgeException::class.java) { store.rename(file, "b") }
            assertThrows(JiudgeException::class.java) { store.saveNew(plan(), "c") }
            assertFails(ErrorCode.NO_ACCESS) { store.delete(file) }
        } finally {
            dir.setWritable(true)
        }
        assertEquals(before, text(file))
        assertEquals(listOf(file), files())
    }

    @Test
    fun `a folder that cannot be listed is reported as no access`() {
        store.saveNew(plan(), "a")
        val dir = File(dirs.jiudge, "plans")
        assumeTrue(dir.setReadable(false) && dir.listFiles() == null)
        try {
            assertFails(ErrorCode.NO_ACCESS) { store.list() }
        } finally {
            dir.setReadable(true)
        }
    }

    @Test
    fun `a locked file can be neither renamed, deleted nor given other photos, from any instance`() {
        val file = store.saveNew(plan(), "a")
        store.lock(file)
        store.lock(file)
        try {
            assertFails(ErrorCode.LOCKED) { PathStore().rename(file, "b") }
            assertFails(ErrorCode.LOCKED) { PathStore().delete(file) }
            assertFails(ErrorCode.LOCKED) { PathStore().addPhotos(file, listOf(photo("a.jpg").key)) }
            assertFails(ErrorCode.LOCKED) { PathStore().describePhoto(file, photo("a.jpg").key, "x") }
            assertFails(ErrorCode.LOCKED) { PathStore().removePhoto(file, photo("a.jpg").key) }
        } finally {
            store.unlock(file)
        }
        store.unlock(file)
        assertEquals("plans/b-$CREATED.jsonl", PathStore().rename(file, "b"))
    }

    @Test
    fun `a new recording is published in two steps`() {
        val target = store.targetFor(track(), "晨", null)
        val temp = store.writeTemp(track(), "晨", target)
        assertEquals("tracks/晨-$CREATED.jsonl", temp.target)
        assertTrue(SafeWrite.isTempName(temp.temp.name))
        assertEquals(emptyList<Any>(), store.list().paths)
        val rev = temp.rev
        assertEquals(target, store.publish(temp))
        assertEquals(rev, rev(target))
        assertEquals(listOf(target), files())
    }

    @Test
    fun `a continued recording replaces its original in place`() {
        val file = saveTrack("晨", "1.jpg")
        store.lock(file)
        try {
            val longer = store.load(file).let { it.copy(sections = it.sections + track(listOf(50, 60)).sections) }
            val target = store.targetFor(longer, "晨", file)
            assertEquals(file, target)
            store.publish(store.writeTemp(longer, "晨", target))
        } finally {
            store.unlock(file)
        }
        assertEquals(listOf(file), files())
        assertEquals(2, store.load(file).sections.size)
    }

    @Test
    fun `deleting the original of a renamed continuation keeps the photos`() {
        val file = saveTrack("晨", "1.jpg")
        val path = store.load(file)
        val target = store.targetFor(path, "昏", file)
        store.publish(store.writeTemp(path, "昏", target))
        store.delete(file)
        assertEquals(listOf(target), files())
        assertEquals(listOf("1.jpg"), store.load(target).photos.map { it.key.file })
    }

    @Test
    fun `a continuation of a file left in the previous folder may keep its name`() {
        dirs.jiudge.put("paths/t.jsonl", old)
        val source = "paths/t.jsonl"
        store.lock(source)
        try {
            val path = store.load(source)
            val target = store.targetFor(path, "舊", source)
            store.publish(store.writeTemp(path, "舊", target))
        } finally {
            store.unlock(source)
        }
        store.delete(source)
        assertEquals(listOf("tracks/舊-1.jsonl"), files())
        assertEquals("舊", store.load("tracks/舊-1.jsonl").name)
    }

    @Test
    fun `a name taken between the two steps fails without leaving the temporary file`() {
        val temp = store.writeTemp(track(createdAt = 7), "晨", store.targetFor(track(createdAt = 7), "晨", null))
        val other = store.saveNew(plan(), "晨")
        assertFails(ErrorCode.DUPLICATE_NAME) { store.publish(temp) }
        assertEquals(listOf(other), files())
        assertFails(ErrorCode.DUPLICATE_NAME) { store.writeTemp(track(createdAt = 7), "晨", temp.target) }
    }

    @Test
    fun `saving nothing or a blank name is refused`() {
        assertThrows(IllegalArgumentException::class.java) { store.saveNew(plan(), " \u3000") }
        assertThrows(IllegalArgumentException::class.java) { store.saveNew(track(emptyList()), "a") }
        assertEquals(emptyList<String>(), files())
    }

    @Test
    fun `deleting a file twice is fine`() {
        val file = saveTrack("a", "1.jpg")
        store.delete(file)
        store.delete(file)
        assertEquals(emptyList<String>(), files())
    }

    @Test
    fun `photos are added once and keep their order by time`() {
        val file = store.saveNew(track(photos = listOf(photo("1.jpg", 5, "描述"))), "a")
        val found = listOf(photo("3.jpg", 9).key, photo("1.jpg", 5).key, photo("2.jpg", 1).key, photo("3.jpg", 9).key)
        assertEquals(AddedPhotos(file, 2), store.addPhotos(file, found))
        assertEquals(listOf("2.jpg" to null, "1.jpg" to "描述", "3.jpg" to null), photosOf(file))
        // 同名而拍攝時刻不同者為另一張.
        assertEquals(1, store.addPhotos(file, listOf(photo("1.jpg", 6).key)).count)
        val before = rev(file)
        assertEquals(AddedPhotos(file, 0), store.addPhotos(file, found))
        assertEquals(before, rev(file))
    }

    @Test
    fun `a description is replaced and cleared, and is written only when it changes`() {
        val file = saveTrack("a", "1.jpg", "2.jpg")
        val key = photo("1.jpg").key
        assertEquals(file, store.describePhoto(file, key, " 三角點\n合照\u3000"))
        assertEquals(listOf("1.jpg" to "三角點 合照", "2.jpg" to null), photosOf(file))
        val before = rev(file)
        store.describePhoto(file, key, "三角點 合照")
        assertEquals(before, rev(file))
        store.describePhoto(file, key, " \n")
        assertEquals(null, photosOf(file).first().second)
        assertFalse("desc" in text(file))
        store.describePhoto(file, key, "x")
        store.describePhoto(file, key, null)
        assertEquals(null, photosOf(file).first().second)
        assertFails(ErrorCode.NOT_FOUND) { store.describePhoto(file, photo("1.jpg", 6).key, "x") }
    }

    @Test
    fun `removing a photo drops its record and description, even for files of the same name`() {
        val a = store.saveNew(track(photos = listOf(photo("1.jpg", 5, "描述"), photo("2.jpg", 6))), "a")
        File(dirs.jiudge, a).copyTo(File(dirs.jiudge, "tracks/copy.jsonl"))
        assertEquals(a, store.removePhoto(a, photo("1.jpg").key))
        assertEquals(listOf("2.jpg" to null), photosOf(a))
        assertEquals(2, photosOf("tracks/copy.jsonl").size)
        val before = rev(a)
        assertEquals(a, store.removePhoto(a, photo("1.jpg").key))
        assertEquals(before, rev(a))
    }

    @Test
    fun `changing photos keeps what others wrote meanwhile`() {
        val file = saveTrack("a", "1.jpg")
        val hidden = listOf(HiddenPlace("山", "peak", ll(24.0, 121.0)))
        store.replace(file, store.load(file).copy(hidden = hidden), "a")
        store.addPhotos(file, listOf(photo("2.jpg").key))
        assertEquals(hidden, store.load(file).hidden)
        assertFails(ErrorCode.NOT_FOUND) { store.addPhotos("tracks/none.jsonl", listOf(photo("2.jpg").key)) }
    }

    @Test
    fun `a file left in the previous folder moves when its photos change`() {
        dirs.jiudge.put("paths/t.jsonl", old)
        assertEquals("tracks/t.jsonl", store.addPhotos("paths/t.jsonl", listOf(photo("1.jpg").key)).file)
        assertEquals(listOf("1.jpg" to null), photosOf("tracks/t.jsonl"))
        // 沒有改變而不寫入時, 同樣回傳現行的指稱.
        assertEquals("tracks/t.jsonl", store.removePhoto("paths/t.jsonl", photo("9.jpg").key))
    }

    @Test
    fun `files of the previous folder are sorted by content, byte for byte`() {
        val plan = """{"v":2,"name":"規劃","createdAt":1}""" + "\n" + """{"k":"seg","i":0,"pts":[[24.0,121.0],[24.1,121.0]]}""" + "\n"
        val both = plan.replace("規劃", "兩者") + pointLine(0) + "\n"
        dirs.jiudge.put("paths/p.jsonl", plan)
        dirs.jiudge.put("paths/both.jsonl", both)
        dirs.jiudge.put("paths/t.jsonl", old)

        assertEquals(
            setOf("plans/p.jsonl", "plans/both.jsonl", "tracks/t.jsonl"),
            store
                .list()
                .paths
                .map { it.file }
                .toSet(),
        )
        assertEquals(listOf(plan, both, old), listOf("plans/p.jsonl", "plans/both.jsonl", "tracks/t.jsonl").map(::text))
        assertFalse(dirs.jiudge.has("paths"))
    }

    @Test
    fun `a file already sorted is not kept twice, and another file of the same name is numbered`() {
        dirs.jiudge.put("tracks/t.jsonl", old)
        val other = old.replace("舊", "另")
        // 使用者每次把同一份備份複製回來, 結果皆相同.
        repeat(3) {
            dirs.jiudge.put("paths/t.jsonl", if (it == 0) old else other)
            store.list()
            assertFalse(dirs.jiudge.has("paths"))
        }

        assertEquals(listOf("tracks/t-2.jsonl", "tracks/t.jsonl"), files())
        assertEquals(listOf(other, old), files().map(::text))
    }

    @Test
    fun `the two folders may hold the same file name`() {
        dirs.jiudge.put("plans/x.jsonl", old)
        dirs.jiudge.put("tracks/x.jsonl", old)
        assertEquals(setOf("plans/x.jsonl", "tracks/x.jsonl"), store.scan(emptyMap()).keys)
        store.rename("plans/x.jsonl", "新")
        assertEquals(listOf("plans/新-1.jsonl", "tracks/x.jsonl"), files())
    }

    @Test
    fun `files that cannot be sorted stay and are counted until they are fixed`() {
        val broken = dirs.jiudge.put("paths/x.jsonl", "garbage")
        dirs.jiudge.put("paths/.recording-1.jsonl", old)
        repeat(2) { assertEquals(Listing(emptyList(), 1), store.list()) }
        assertEquals(listOf("paths/.recording-1.jsonl", "paths/x.jsonl"), files())

        broken.writeText(old)
        assertEquals(listOf("tracks/x.jsonl"), store.list().paths.map { it.file })
        assertEquals(listOf("tracks/x.jsonl", "paths/.recording-1.jsonl"), files())
    }

    @Test
    fun `a file that cannot be moved is used where it is and moved later`() {
        dirs.jiudge.put("paths/p.jsonl", old)
        // 同名的檔案佔用資料夾的位置, 使搬移失敗.
        val blocker = dirs.jiudge.put("tracks", "")
        assertEquals(listOf("paths/p.jsonl"), store.list().paths.map { it.file })
        assertEquals("舊", store.load("paths/p.jsonl").name)

        blocker.delete()
        assertEquals(listOf("tracks/p.jsonl"), store.list().paths.map { it.file })
        assertEquals("tracks/p.jsonl", store.referenceOf("paths/p.jsonl"))
    }

    @Test
    fun `rewriting a file that could not be moved puts it in the folder of its kind`() {
        dirs.jiudge.put("paths/p.jsonl", old)
        store.lock("paths/p.jsonl")
        try {
            store.list()
            assertTrue(dirs.jiudge.has("paths/p.jsonl"))
            assertEquals("tracks/舊-1.jsonl", store.replace("paths/p.jsonl", store.load("paths/p.jsonl"), "舊"))
        } finally {
            store.unlock("paths/p.jsonl")
        }
        assertEquals(listOf("tracks/舊-1.jsonl"), files())
    }

    @Test
    fun `references saved by previous versions are found in the new folders`() {
        dirs.jiudge.put("plans/both.jsonl", old)
        dirs.jiudge.put("tracks/both.jsonl", old)
        dirs.jiudge.put("plans/p.jsonl", old)
        dirs.jiudge.put("tracks/t.jsonl", old)
        dirs.jiudge.put("paths/bad.jsonl", "garbage")

        assertEquals("tracks/both.jsonl", store.referenceOf("both.jsonl"))
        assertEquals("plans/both.jsonl", store.referenceOf("both.jsonl", PathKind.PLAN))
        assertEquals("plans/p.jsonl", store.referenceOf("p.jsonl"))
        assertEquals("tracks/t.jsonl", store.referenceOf("t.jsonl", PathKind.PLAN))
        assertEquals("plans/both.jsonl", store.referenceOf("../plans/both.jsonl"))
        assertEquals("tracks/both.jsonl", store.referenceOf("../tracks/both.jsonl", PathKind.PLAN))
        assertEquals("paths/bad.jsonl", store.referenceOf("bad.jsonl"))
        assertEquals("plans/gone.jsonl", store.referenceOf("plans/gone.jsonl"))
        assertFails(ErrorCode.NOT_FOUND) { store.load(store.referenceOf("gone.jsonl")) }
    }

    @Test
    fun `a saved file is found by its revision wherever it is`() {
        val file = store.saveNew(plan(), "a")
        val rev = rev(file)!!
        val name = file.removePrefix("plans/")
        assertEquals(file, store.findRev(name, rev))
        File(dirs.jiudge, "tracks").mkdirs()
        assertTrue(File(dirs.jiudge, file).renameTo(File(dirs.jiudge, "tracks/x.jsonl")))
        assertEquals("tracks/x.jsonl", store.findRev(name, rev))
    }
}
