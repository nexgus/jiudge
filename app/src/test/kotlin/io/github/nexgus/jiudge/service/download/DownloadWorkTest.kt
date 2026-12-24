package io.github.nexgus.jiudge.service.download

import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.MapDataManifest
import io.github.nexgus.jiudge.core.storage.StorageRule
import io.github.nexgus.jiudge.ui.Messages
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.CountDownLatch

class DownloadWorkTest {
    @get:Rule
    val storage = StorageRule()

    @get:Rule
    val site = TestSite()

    private lateinit var data: MapDataFixture
    private lateinit var work: DownloadWork

    @Before
    fun setUp() {
        data = MapDataFixture(site)
        data.publishAll()
        val remote = RemoteFiles(2_000)
        work = DownloadWork(data.catalog, MapDataInstaller(Downloader(2_000), remote), MapUpdateChecker(data.catalog, remote))
        resetStatus()
    }

    @After
    fun resetStatus() {
        DownloadStatus.setInstall(JobState.Idle)
        DownloadStatus.setUpdate(JobState.Idle)
        DownloadStatus.setCheck(CheckState.Idle)
    }

    private fun failRudyMap(name: String) = data.fail("m1/$name", "m2/$name")

    private fun installedItems() =
        MapDataManifest
            .current()
            ?.items
            .orEmpty()
            .map { it.id }

    @Test
    fun `installing makes every item usable`() {
        runBlocking { work.install(MapDataManifest.ITEMS.reversed()) }
        assertEquals(JobState.Done, DownloadStatus.install.value)
        assertEquals(MapDataManifest.ITEMS, installedItems())
        assertEquals(JobState.Idle, DownloadStatus.update.value)
    }

    @Test
    fun `items finished before a failure are kept`() {
        failRudyMap(MapDataFixture.DEM_ZIP)
        runBlocking { work.install(MapDataManifest.ITEMS) }
        val failed = DownloadStatus.install.value as JobState.Failed
        assertEquals(JobState.Failed("dem", ErrorCode.HTTP_ERROR, 503), failed)
        assertEquals(Messages.Download.reasonServerError(503), downloadFailureReason(failed))
        assertEquals(listOf("basemap", "theme"), installedItems())
    }

    @Test
    fun `an update waits to be applied and leaves the current data alone`() {
        runBlocking { work.install(MapDataManifest.ITEMS) }
        val before = MapDataManifest.current()
        data.touch("m1/${MapDataFixture.BASEMAP_ZIP}", MapDataFixture.T0 + 1_000)
        runBlocking { work.update(listOf("basemap")) }
        assertEquals(JobState.ReadyToApply, DownloadStatus.update.value)
        assertEquals(before, MapDataManifest.current())
        assertEquals(
            MapDataFixture.T0 + 1_000,
            MapDataManifest
                .pending()!!
                .item("basemap")!!
                .sources
                .single()
                .lastModified,
        )
        assertEquals(before!!.item("dem"), MapDataManifest.pending()!!.item("dem"))
    }

    @Test
    fun `a failed update applies nothing`() {
        failRudyMap(MapDataFixture.THEME_ZIP)
        runBlocking { work.update(listOf("basemap", "theme")) }
        assertEquals("theme", (DownloadStatus.update.value as JobState.Failed).item)
        assertNull(MapDataManifest.pending())
        assertTrue(installedItems().isEmpty())
    }

    @Test
    fun `cancelling returns to idle and reaching the time limit is a failure`() {
        val release = CountDownLatch(1)
        val body = ByteArray(1_000_000)
        // 停在最後一個鏡像站, 使中斷連線的例外沒有下一個鏡像站可以改用.
        data.fail("m1/${MapDataFixture.THEME_ZIP}")
        site.handle("m2/${MapDataFixture.THEME_ZIP}") { exchange ->
            exchange.sendResponseHeaders(200, if (exchange.requestMethod == "HEAD") -1 else body.size.toLong())
            exchange.responseBody.write(body, 0, 500_000)
            exchange.responseBody.flush()
            release.await()
        }
        val expected =
            listOf(
                CancellationException("cancelled") to JobState.Idle,
                TimeLimitException() to JobState.Failed("theme", ErrorCode.NET_INTERRUPTED, null),
            )
        for ((cause, state) in expected) {
            resetStatus()
            runBlocking {
                val job = launch(Dispatchers.Default) { work.install(listOf("theme")) }
                withTimeout(10_000) {
                    val running = DownloadStatus.install.first { it is JobState.Running && it.percent >= 40 }
                    assertEquals("theme", (running as JobState.Running).item)
                    job.cancel(cause)
                    job.join()
                }
            }
            assertEquals(state, DownloadStatus.install.value)
        }
        release.countDown()
    }

    @Test
    fun `a query stopped by the time limit is a failure`() {
        val release = CountDownLatch(1)
        site.handle("m1/${MapDataFixture.THEME_ZIP}") { release.await() }
        site.handle("m2/${MapDataFixture.THEME_ZIP}") { release.await() }
        runBlocking {
            val job = launch(Dispatchers.Default) { work.measure(listOf("theme")) }
            withTimeout(10_000) {
                DownloadStatus.check.first { it == CheckState.Checking }
                job.cancel(TimeLimitException())
                job.join()
            }
        }
        assertEquals(CheckState.Failed(ErrorCode.NET_INTERRUPTED), DownloadStatus.check.value)
        release.countDown()
    }

    @Test
    fun `measuring fails when any item cannot be queried`() {
        runBlocking { work.measure(listOf("basemap", "dem")) }
        assertEquals(listOf("basemap", "dem"), (DownloadStatus.check.value as CheckState.Checked).items.map { it.item })
        failRudyMap(MapDataFixture.DEM_ZIP)
        runBlocking { work.measure(listOf("basemap", "dem")) }
        assertEquals(CheckState.Failed(ErrorCode.NET_UNREACHABLE), DownloadStatus.check.value)
    }

    @Test
    fun `checking for updates fails only when every item fails`() {
        data.fail("profiles/lookups.dat")
        for (name in listOf(MapDataFixture.BASEMAP_ZIP, MapDataFixture.THEME_ZIP)) failRudyMap(name)
        runBlocking { work.checkUpdate() }
        val items = (DownloadStatus.check.value as CheckState.Checked).items
        assertEquals(listOf("basemap", "theme", "routing"), items.filter { it.status == ItemStatus.CHECK_FAILED }.map { it.item })
        failRudyMap(MapDataFixture.DEM_ZIP)
        runBlocking { work.checkUpdate() }
        assertEquals(CheckState.Failed(ErrorCode.NET_UNREACHABLE), DownloadStatus.check.value)
    }

    @Test
    fun `updates are not checked while one waits to be applied`() {
        runBlocking { work.update(listOf("dem")) }
        site.requests.clear()
        runBlocking { work.checkUpdate() }
        assertEquals(CheckState.Idle, DownloadStatus.check.value)
        assertEquals(JobState.ReadyToApply, DownloadStatus.update.value)
        assertTrue(site.requests.isEmpty())
        MapDataManifest.applyPending()
        runBlocking { work.checkUpdate() }
        assertTrue(DownloadStatus.check.value is CheckState.Checked)
        assertEquals(JobState.Idle, DownloadStatus.update.value)
    }

    @Test
    fun `a handled result does not discard a newer state`() {
        val running = JobState.Running("dem", Phase.DOWNLOADING, 1, 1, 1)
        DownloadStatus.setInstall(running)
        DownloadStatus.consumeInstall(JobState.Done)
        DownloadStatus.consumeInstall(running)
        assertEquals(running, DownloadStatus.install.value)
        DownloadStatus.setInstall(JobState.Done)
        DownloadStatus.consumeInstall(JobState.Done)
        assertEquals(JobState.Idle, DownloadStatus.install.value)
    }
}
