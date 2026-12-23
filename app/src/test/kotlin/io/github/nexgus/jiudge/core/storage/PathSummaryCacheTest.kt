package io.github.nexgus.jiudge.core.storage

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PathSummaryCacheTest {
    @get:Rule
    val dirs = StorageRule()

    private val entries =
        mapOf(
            "上山-1.jsonl" to Summary(12, 34, PathSummary("上山-1.jsonl", "上山", PathKind.TRACK, "import", 1, 2, 8123.4)),
            "bad.jsonl" to Summary(5, 6, null),
        )

    @Test
    fun `entries survive, including unreadable files`() {
        PathSummaryCache.save(entries)
        assertEquals(entries, PathSummaryCache.load())
    }

    @Test
    fun `a missing, broken or newer cache is empty`() {
        assertEquals(emptyMap<String, Summary>(), PathSummaryCache.load())
        for (text in listOf("{", "", "[]", """{"v":1}""", """{"v":2,"entries":{"a":{"size":1,"mtime":1,"readable":false}}}""")) {
            dirs.app.put("state/path_summaries.json", text)
            assertEquals(text, emptyMap<String, Summary>(), PathSummaryCache.load())
        }
    }

    @Test
    fun `an entry with a wrong field is skipped and the others stay`() {
        PathSummaryCache.save(entries)
        val file = AppPaths.pathSummaries
        file.writeText(file.readText().replace("\"TRACK\"", "\"OTHER\""))
        assertEquals(entries - "上山-1.jsonl", PathSummaryCache.load())
    }

    @Test
    fun `a cache that cannot be saved is not an error`() {
        dirs.app.put("state")
        PathSummaryCache.save(entries)
        assertEquals(emptyMap<String, Summary>(), PathSummaryCache.load())
    }
}
