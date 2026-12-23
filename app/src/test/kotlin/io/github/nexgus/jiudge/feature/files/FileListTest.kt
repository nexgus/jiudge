package io.github.nexgus.jiudge.feature.files

import io.github.nexgus.jiudge.core.paths.Listing
import io.github.nexgus.jiudge.core.storage.ManagerSort
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.PathSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class FileListTest {
    private fun path(
        name: String,
        createdAt: Long,
        activityAt: Long = createdAt,
        kind: PathKind = PathKind.TRACK,
    ) = PathSummary("$name-$createdAt.jsonl", name, kind, "jiudge", createdAt, activityAt, 0.0)

    private val listing =
        Listing(
            listOf(
                path("Yushan", 3, activityAt = 10),
                path("玉山 yushan 主峰", 1, activityAt = 30),
                path("合歡山", 2, activityAt = 20),
                path("計劃", 5, kind = PathKind.PLAN),
            ),
            unreadable = 2,
        )

    private fun list(
        query: String = "",
        kind: PathKind = PathKind.TRACK,
        sort: ManagerSort = ManagerSort.ADDED,
        listing: Listing? = this.listing,
        failure: String? = null,
    ) = fileListOf(listing, failure, kind, sort, query)

    private fun FileList.names() = rows.map { it.name }

    @Test
    fun `both orders are from new to old`() {
        assertEquals(listOf("Yushan", "合歡山", "玉山 yushan 主峰"), list().names())
        assertEquals(listOf("玉山 yushan 主峰", "合歡山", "Yushan"), list(sort = ManagerSort.ACTIVITY).names())
    }

    @Test
    fun `searching ignores case and surrounding spaces and keeps the counts`() {
        val found = list(query = " YUSHAN ")
        assertEquals(listOf("Yushan", "玉山 yushan 主峰"), found.names())
        assertEquals(mapOf(PathKind.TRACK to 3, PathKind.PLAN to 1), found.counts)
        assertEquals(2, found.unreadable)
        assertNull(found.note)
    }

    @Test
    fun `an empty list explains why`() {
        assertEquals("找不到符合的名稱。", list(query = "計劃").note)
        assertEquals("還沒有錄製軌跡。", list(listing = Listing(emptyList(), 0)).note)
        assertEquals("還沒有規劃路線。", list(query = "a", kind = PathKind.PLAN, listing = Listing(emptyList(), 0)).note)
        assertEquals("原因", list(listing = null, failure = "原因").note)
        assertTrue(list(listing = null).isLoading)
        assertNull(list(listing = null).note)
    }

    @Test
    fun `the date follows the time zone of the phone`() {
        val time = 1_766_160_000_000L // 2025-12-19T16:00Z
        assertEquals("2025-12-20", dateText(time, ZoneId.of("Asia/Taipei")))
        assertEquals("2025-12-19", dateText(time - 1, ZoneId.of("Asia/Taipei")))
        assertEquals("2025-12-19", dateText(time, ZoneId.of("UTC")))
    }
}
