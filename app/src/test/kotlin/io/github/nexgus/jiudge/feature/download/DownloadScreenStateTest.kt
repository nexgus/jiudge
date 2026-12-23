package io.github.nexgus.jiudge.feature.download

import io.github.nexgus.jiudge.core.storage.AppSettings
import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.FakePreferences
import io.github.nexgus.jiudge.service.download.CheckState
import io.github.nexgus.jiudge.service.download.DownloadStatus
import io.github.nexgus.jiudge.service.download.ItemCheck
import io.github.nexgus.jiudge.service.download.ItemStatus
import io.github.nexgus.jiudge.service.download.JobState
import io.github.nexgus.jiudge.service.download.Phase
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** 以記錄命令的假物件代替下載服務, 並直接設定它的共享狀態. */
class DownloadScreenStateTest {
    private val scope = CoroutineScope(Job() + Dispatchers.Unconfined)
    private val events = mutableListOf<String>()
    private val settings = AppSettings(FakePreferences())
    private var missing = listOf("basemap", "theme", "dem", "routing")
    private var available = 1_000_000_000L

    private val commands =
        object : DownloadCommands {
            override fun measure(items: List<String>) {
                events += "measure $items"
            }

            override fun startInstall(items: List<String>) {
                events += "install $items"
            }

            override fun cancel() {
                events += "cancel"
            }
        }

    private val state =
        DownloadScreenState(
            scope = scope,
            commands = commands,
            settings = settings,
            requestNotifications = { events += "notifications" },
            onCompleted = { events += "completed $it" },
            missingItems = { missing },
            availableBytes = { available },
            awaitStartup = {},
            io = Dispatchers.Unconfined,
        )

    private val phase get() = state.ui.value.phase
    private val items get() =
        state.ui.value.items
            .map { it.second }

    @Before
    fun resetStatus() {
        DownloadStatus.setInstall(JobState.Idle)
        DownloadStatus.setCheck(CheckState.Idle)
    }

    @After
    fun tearDown() {
        scope.cancel()
        resetStatus()
    }

    private fun show() {
        scope.launch { state.run() }
        scope.launch { state.onShown() }
    }

    private fun measured(vararg bytes: Long) {
        val checks = missing.zip(bytes.toList()) { id, size -> ItemCheck(id, ItemStatus.UNKNOWN, null, size, 0) }
        DownloadStatus.setCheck(CheckState.Checking)
        DownloadStatus.setCheck(CheckState.Checked(checks))
    }

    private fun running(
        item: String,
        percent: Int,
        index: Int,
    ) = DownloadStatus.setInstall(JobState.Running(item, Phase.DOWNLOADING, percent, index, missing.size))

    private fun takeEvents(): List<String> = events.toList().also { events.clear() }

    @Test
    fun `the size is queried when the screen opens and the user starts the download`() {
        show()
        assertEquals(DownloadPhase.Preparing, phase)
        assertEquals(null, state.ui.value.totalBytes)
        assertEquals(listOf("measure $missing"), takeEvents())
        measured(400, 300, 200, 100)
        assertEquals(DownloadPhase.Ready(1_000, 1_100, available), phase)
        assertEquals(DownloadItemState.Pending(400), items.first())

        state.start()
        assertEquals(DownloadPhase.Preparing, phase)
        state.start()
        assertEquals(listOf("notifications", "install $missing"), takeEvents())
        running("theme", 40, 2)
        assertTrue(phase is DownloadPhase.Running)
        assertEquals(1_000L, state.ui.value.totalBytes)
        assertEquals(
            listOf(
                DownloadItemState.Installed,
                DownloadItemState.Current(40),
                DownloadItemState.Pending(200),
                DownloadItemState.Pending(100),
            ),
            items,
        )
    }

    @Test
    fun `reopening the screen during the download keeps the sizes`() {
        measured(400, 300, 200, 100)
        running("theme", 40, 2)
        missing = listOf("theme", "dem", "routing")
        show()
        assertEquals(1_000L, state.ui.value.totalBytes)
        assertEquals(
            listOf(
                DownloadItemState.Installed,
                DownloadItemState.Current(40),
                DownloadItemState.Pending(200),
                DownloadItemState.Pending(100),
            ),
            items,
        )
        assertTrue(events.isEmpty())
    }

    @Test
    fun `only the missing items are downloaded`() {
        missing = listOf("theme", "routing")
        show()
        measured(30, 10)
        assertEquals(
            listOf(DownloadItemState.Installed, DownloadItemState.Pending(30), DownloadItemState.Installed, DownloadItemState.Pending(10)),
            items,
        )
        state.start()
        assertTrue("install [theme, routing]" in events)
    }

    @Test
    fun `without enough space the download cannot start`() {
        available = 1_099
        show()
        measured(1_000, 0, 0, 0)
        assertFalse((phase as DownloadPhase.Ready).hasSpace)
        available = 1_100
        scope.launch { state.onShown() }
        assertTrue((phase as DownloadPhase.Ready).hasSpace)
        assertEquals(listOf("measure $missing"), takeEvents())

        // 按下開始時空間已被其他 App 使用.
        available = 5
        state.start()
        assertEquals(listOf("notifications"), takeEvents())
        assertFalse((phase as DownloadPhase.Ready).hasSpace)
    }

    @Test
    fun `cancelling queries the remaining size again`() {
        show()
        measured(400, 300, 200, 100)
        state.start()
        running("theme", 10, 2)
        takeEvents()
        state.cancel()
        assertEquals(listOf("cancel"), takeEvents())
        missing = listOf("theme", "dem", "routing")
        DownloadStatus.setInstall(JobState.Idle)
        assertEquals(DownloadPhase.Preparing, phase)
        assertEquals(listOf("measure $missing"), takeEvents())
        measured(250, 200, 100)
        assertEquals(550L, (phase as DownloadPhase.Ready).totalBytes)
        assertTrue(events.isEmpty())
    }

    @Test
    fun `retrying continues without asking again`() {
        show()
        measured(400, 300, 200, 100)
        running("dem", 10, 3)
        DownloadStatus.setInstall(JobState.Failed("dem", ErrorCode.NET_INTERRUPTED, null))
        assertEquals(DownloadPhase.Failed(Messages.Download.REASON_INTERRUPTED), phase)
        assertEquals(DownloadItemState.Failed, items[2])
        assertEquals(null, state.ui.value.totalBytes)
        takeEvents()

        missing = listOf("dem", "routing")
        state.retry()
        assertEquals(DownloadPhase.Preparing, phase)
        assertEquals(listOf("measure [dem, routing]"), takeEvents())
        measured(150, 100)
        assertEquals(listOf("install [dem, routing]"), takeEvents())
    }

    @Test
    fun `retrying without enough space shows the shortage`() {
        show()
        DownloadStatus.setInstall(JobState.Failed("basemap", ErrorCode.NO_SPACE, null))
        available = 10
        state.retry()
        takeEvents()
        measured(400, 300, 200, 100)
        assertFalse((phase as DownloadPhase.Ready).hasSpace)
        assertTrue(events.isEmpty())
    }

    @Test
    fun `a failed query can be retried`() {
        show()
        takeEvents()
        DownloadStatus.setCheck(CheckState.Failed(ErrorCode.NET_UNREACHABLE))
        assertEquals(DownloadPhase.Failed(Messages.Download.REASON_CANNOT_CONNECT), phase)
        assertFalse(DownloadItemState.Failed in items)
        state.retry()
        assertEquals(DownloadPhase.Preparing, phase)
        assertEquals(listOf("measure $missing"), takeEvents())
        measured(1, 1, 1, 1)
        assertTrue(phase is DownloadPhase.Ready)
        assertTrue(events.isEmpty())
    }

    @Test
    fun `completion opens the preflight check only once`() {
        for (first in listOf(true, false)) {
            missing = listOf("dem")
            val job = scope.launch { state.run() }
            running("dem", 100, 1)
            takeEvents()
            missing = emptyList()
            DownloadStatus.setInstall(JobState.Done)
            assertEquals(listOf("completed $first"), takeEvents())
            assertEquals(JobState.Idle, DownloadStatus.install.value)
            assertTrue(settings.preflightAutoShown)
            // 在背景完成後回到前景時, 畫面可能尚未離開.
            scope.launch { state.onShown() }
            assertTrue(events.isEmpty())
            job.cancel()
        }
    }

    @Test
    fun `a map update check in progress is followed by a query of the missing items`() {
        DownloadStatus.setCheck(CheckState.Checking)
        val all = missing
        missing = listOf("dem")
        show()
        assertTrue(events.isEmpty())
        DownloadStatus.setCheck(CheckState.Checked(all.map { ItemCheck(it, ItemStatus.UP_TO_DATE, null, 9, 9) }))
        assertEquals(DownloadPhase.Preparing, phase)
        assertEquals(listOf("measure [dem]"), takeEvents())
        measured(5)
        assertEquals(5L, (phase as DownloadPhase.Ready).totalBytes)
    }

    @Test
    fun `the size is queried again when another item is found damaged at the start`() {
        missing = listOf("dem")
        show()
        measured(5)
        takeEvents()
        missing = listOf("theme", "dem")
        state.start()
        assertEquals(listOf("notifications", "measure [theme, dem]"), takeEvents())
        measured(5, 5)
        assertEquals(10L, (phase as DownloadPhase.Ready).totalBytes)
    }

    @Test
    fun `a stale completion does not leave the screen while items are missing`() {
        DownloadStatus.setInstall(JobState.Done)
        missing = listOf("dem")
        scope.launch { state.run() }
        assertEquals(listOf("measure [dem]"), takeEvents())
        assertEquals(DownloadPhase.Preparing, phase)
    }
}
