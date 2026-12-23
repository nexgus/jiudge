package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.feature.preflight.MapVersionStatus
import io.github.nexgus.jiudge.service.download.CheckState
import io.github.nexgus.jiudge.service.download.ItemCheck
import io.github.nexgus.jiudge.service.download.ItemStatus
import io.github.nexgus.jiudge.service.download.JobState
import io.github.nexgus.jiudge.service.download.Phase
import io.github.nexgus.jiudge.ui.Messages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

/** PES §3.3 的對話框內容. */
class MapUpdateModelTest {
    private val taipei = ZoneId.of("Asia/Taipei")

    private fun item(
        id: String,
        status: ItemStatus,
        bytes: Long = 0,
    ) = ItemCheck(id, status, 1_766_160_000_000, bytes, bytes)

    private fun model(
        vararg items: ItemCheck,
        available: Long = Long.MAX_VALUE,
    ) = mapUpdateModel("v2025.12.01", JobState.Idle, false, CheckState.Checked(items.toList()), available, taipei)

    @Test
    fun version() {
        assertEquals("目前版本：v2025.12.01", model().version)
        assertEquals("目前版本：無法讀取", mapUpdateModel(null, JobState.Idle, false, CheckState.Idle, 0, taipei).version)
    }

    /** 檢查的命令送出後, 服務開始前狀態仍為 Idle. */
    @Test
    fun checking() {
        for (check in listOf(CheckState.Idle, CheckState.Checking)) {
            val model = mapUpdateModel("v", JobState.Idle, false, check, 0, taipei)
            assertTrue(model.isChecking)
            assertNull(model.button)
        }
    }

    @Test
    fun runningShowsProgressAndReadyCanBeApplied() {
        val checked = CheckState.Checked(listOf(item("basemap", ItemStatus.NEWER, 100)))
        val running = mapUpdateModel("v", JobState.Running("basemap", Phase.DOWNLOADING, 42, 1, 1), true, checked, 0, taipei)
        assertEquals(MapUpdateModel(running.version, message = "正在下載底圖（42%）", percent = 42), running)
        val installing = mapUpdateModel("v", JobState.Running("basemap", Phase.INSTALLING, 10, 1, 1), false, checked, 0, taipei)
        assertEquals("正在下載底圖（100%）", installing.message)
        assertEquals(100, installing.percent)
        val ready = mapUpdateModel("v", JobState.ReadyToApply, true, checked, 0, taipei)
        assertEquals(MapUpdateModel(ready.version, message = Messages.MapUpdate.READY, canApply = true), ready)
    }

    @Test
    fun allLatest() {
        val model = model(item("basemap", ItemStatus.UP_TO_DATE), item("dem", ItemStatus.UP_TO_DATE))
        assertEquals(Messages.MapUpdate.ALL_LATEST, model.message)
        assertEquals(listOf("底圖：已是最新版", "高程資料：已是最新版"), model.rows.map { it.text })
        assertNull(model.button)
        assertFalse(model.canRetry)
    }

    /** 日期以手機的時區換算. 1766160000000 為 UTC 2025-12-19 16:00. */
    @Test
    fun newerIncludesUnknownItems() {
        val model =
            model(
                item("basemap", ItemStatus.NEWER, 300_000_000),
                item("dem", ItemStatus.UNKNOWN, 28_000_000),
                item("routing", ItemStatus.UP_TO_DATE),
            )
        assertEquals("底圖：有新版（2025-12-20）", model.rows[0].text)
        assertEquals(MapUpdateButton("更新（約 328 MB）", listOf("basemap", "dem"), isEnabled = true), model.button)
        assertNull(model.message)
    }

    @Test
    fun unknownOnlyOffersRedownload() {
        val button = model(item("basemap", ItemStatus.UP_TO_DATE), item("dem", ItemStatus.UNKNOWN, 28_000_000)).button
        assertEquals("重新下載（約 28 MB）", button?.label)
        assertEquals(listOf("dem"), button?.items)
    }

    @Test
    fun noSpaceDisablesButton() {
        val model = model(item("basemap", ItemStatus.NEWER, 100_000_000), available = 219_000_000)
        assertEquals("儲存空間不足：更新需要約 220 MB，目前只剩 219 MB。", model.message)
        assertEquals(false, model.button?.isEnabled)
        assertEquals(true, model(item("basemap", ItemStatus.NEWER, 100_000_000), available = 220_000_000).button?.isEnabled)
    }

    @Test
    fun partialFailureKeepsButtonAndOffersRetry() {
        val model = model(item("basemap", ItemStatus.NEWER, 1_000_000), item("dem", ItemStatus.CHECK_FAILED))
        assertTrue(model.canRetry)
        assertEquals(listOf("basemap"), model.button?.items)
        assertEquals("高程資料：檢查失敗", model.rows[1].text)
    }

    @Test
    fun totalFailureShowsOnlyMessage() {
        val byItems = model(item("basemap", ItemStatus.CHECK_FAILED), item("dem", ItemStatus.CHECK_FAILED))
        val byState = mapUpdateModel("v2025.12.01", JobState.Idle, false, CheckState.Failed(ErrorCode.NET_UNREACHABLE), 0, taipei)
        assertEquals(byState, byItems)
        assertEquals(Messages.MapUpdate.CHECK_FAILED, byState.message)
        assertTrue(byState.rows.isEmpty() && byState.canRetry && byState.button == null)
    }

    @Test
    fun versionStatusForPreflight() {
        val status = { statuses: List<ItemStatus> -> mapVersionStatus(CheckState.Checked(statuses.map { item("dem", it) })) }
        assertEquals(MapVersionStatus.NEWER, status(listOf(ItemStatus.CHECK_FAILED, ItemStatus.NEWER)))
        assertEquals(MapVersionStatus.UP_TO_DATE, status(listOf(ItemStatus.UP_TO_DATE, ItemStatus.UP_TO_DATE)))
        assertEquals(MapVersionStatus.UNKNOWN, status(listOf(ItemStatus.UP_TO_DATE, ItemStatus.UNKNOWN)))
        assertEquals(MapVersionStatus.UNKNOWN, status(emptyList()))
        assertEquals(MapVersionStatus.UNKNOWN, mapVersionStatus(CheckState.Checking))
    }
}
