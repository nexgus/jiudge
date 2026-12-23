package io.github.nexgus.jiudge.service.download

import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.LegacyFixture
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread
import kotlin.random.Random

class DownloaderTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @get:Rule
    val site = TestSite()

    private val body = Random(1).nextBytes(300_000)
    private lateinit var target: File
    private val part get() = File(target.path + ".part")
    private val meta get() = File(target.path + ".part.meta")
    private val progress = mutableListOf<Pair<Long, Long>>()

    @Before
    fun setUp() {
        target = File(tmp.root, "item/file.bin")
    }

    private fun download(
        vararg urls: String = arrayOf(site.url("a")),
        verifier: Verifier = Verifier {},
        timeoutMs: Int = 5_000,
    ): Completed =
        runBlocking {
            Downloader(timeoutMs, retryDelayMs = 10).download(urls.toList(), target, { done, total -> progress += done to total }, verifier)
        }

    private fun failure(vararg urls: String = arrayOf(site.url("a"))): JiudgeException =
        assertThrows(JiudgeException::class.java) { download(*urls) }

    private fun leavePart(
        url: String,
        validator: String,
        content: ByteArray = body.copyOf(100_000),
    ) {
        part.parentFile!!.mkdirs()
        part.writeBytes(content)
        meta.writeText("$url\n$validator\n")
    }

    /** 送出標頭與一部分內容後, 以 [end] 結束連線的伺服器. */
    private fun rawServer(
        sent: Int,
        end: (Socket) -> Unit,
    ): String {
        val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
            server.use {
                val socket = it.accept()
                val reader = socket.getInputStream().bufferedReader()
                while (!reader.readLine().isNullOrEmpty()) Unit
                val output = socket.getOutputStream()
                output.write("HTTP/1.1 200 OK\r\nETag: \"raw\"\r\nContent-Length: ${body.size}\r\n\r\n".toByteArray())
                output.write(body, 0, sent)
                output.flush()
                end(socket)
            }
        }
        return "http://127.0.0.1:${server.localPort}/raw"
    }

    @Test
    fun `a new download reports the version, size and progress`() {
        site.files["a"] = SiteFile(body, lastModified = 1_766_112_000_000L)
        assertEquals(Completed(1_766_112_000_000L, body.size.toLong()), download())
        assertArrayEquals(body, target.readBytes())
        assertFalse(part.exists() || meta.exists())
        assertEquals(0L to body.size.toLong(), progress.first())
        assertEquals(body.size.toLong() to body.size.toLong(), progress.last())
        assertEquals("identity", site.requests.single().encoding)
        assertNull(site.requests.single().range)
    }

    @Test
    fun `an existing target is replaced and a missing version is null`() {
        site.files["a"] = SiteFile(body, lastModified = null)
        target.parentFile!!.mkdirs()
        target.writeText("old")
        assertNull(download().lastModified)
        assertArrayEquals(body, target.readBytes())
    }

    @Test
    fun `the part is resumed when the file is unchanged`() {
        val file = SiteFile(body)
        site.files["a"] = file
        leavePart(site.url("a"), file.etag!!)
        assertEquals(Completed(file.lastModified, body.size.toLong()), download())
        assertArrayEquals(body, target.readBytes())
        val request = site.requests.single()
        assertEquals("bytes=100000-", request.range)
        assertEquals(file.etag, request.ifRange)
        assertEquals(100_000L to body.size.toLong(), progress.first())
    }

    @Test
    fun `without an ETag the Last-Modified is the condition`() {
        val file = SiteFile(body, etag = null)
        site.files["a"] = file
        leavePart(site.url("a"), LegacyFixture.httpDate(file.lastModified!!))
        download()
        assertArrayEquals(body, target.readBytes())
        assertEquals(LegacyFixture.httpDate(file.lastModified), site.requests.single().ifRange)
    }

    @Test
    fun `a changed file is downloaded from the beginning`() {
        site.files["a"] = SiteFile(body)
        leavePart(site.url("a"), "\"old\"", ByteArray(100_000))
        download()
        assertArrayEquals(body, target.readBytes())
        assertEquals("\"old\"", site.requests.single().ifRange)
    }

    @Test
    fun `a site without range support sends the whole file`() {
        val file = SiteFile(body, supportsRange = false)
        site.files["a"] = file
        leavePart(site.url("a"), file.etag!!)
        download()
        assertArrayEquals(body, target.readBytes())
    }

    @Test
    fun `a part that is not shorter than the file is discarded`() {
        val file = SiteFile(body)
        site.files["a"] = file
        leavePart(site.url("a"), file.etag!!, ByteArray(body.size + 1))
        download()
        assertArrayEquals(body, target.readBytes())
        assertEquals(listOf("bytes=300001-", null), site.requests.map { it.range })
    }

    @Test
    fun `a part without a usable record is discarded`() {
        site.files["a"] = SiteFile(body)
        for (record in listOf(null, "", site.url("a") + "\n\n")) {
            leavePart(site.url("a"), "x", ByteArray(100_000))
            if (record == null) meta.delete() else meta.writeText(record)
            site.requests.clear()
            download()
            assertArrayEquals(body, target.readBytes())
            assertNull(site.requests.single().range)
        }
    }

    @Test
    fun `the next mirror starts from the beginning`() {
        site.files["a"] = SiteFile(body, status = 503)
        site.files["b"] = SiteFile(body)
        leavePart(site.url("a"), "\"a\"", ByteArray(100_000))
        download(site.url("a"), site.url("b"))
        assertArrayEquals(body, target.readBytes())
        assertNull(site.requests.last().range)
    }

    @Test
    fun `the mirror of the part is tried first`() {
        site.files["a"] = SiteFile(body)
        val second = SiteFile(body, etag = "\"b\"")
        site.files["b"] = second
        leavePart(site.url("b"), "\"b\"")
        download(site.url("a"), site.url("b"))
        assertArrayEquals(body, target.readBytes())
        assertEquals(listOf("b"), site.requests.map { it.path })
    }

    @Test
    fun `losing the network keeps the part and resumes later`() {
        val file = SiteFile(body)
        // 等對方讀完已送出的內容後, 以 RST 中斷連線.
        val raw =
            rawServer(100_000) {
                Thread.sleep(300)
                it.setSoLinger(true, 0)
                it.close()
            }
        val error = assertThrows(JiudgeException::class.java) { download(raw, TestSite.closedUrl()) }
        assertEquals(ErrorCode.NET_INTERRUPTED, error.code)
        assertEquals(listOf(raw, "\"raw\""), meta.readLines())
        assertTrue(part.length() in 1..100_000)
        assertArrayEquals(body.copyOf(part.length().toInt()), part.readBytes())

        site.files["a"] = file
        meta.writeText("${site.url("a")}\n${file.etag}\n")
        download()
        assertArrayEquals(body, target.readBytes())
        assertTrue(site.requests.single().range != null)
    }

    /** 前 [failures] 次要求各送出 50,000 位元組即中斷, 之後正常回應的網站. */
    private fun interruptingSite(failures: Int): String {
        var left = failures
        site.handle("shaky") { exchange ->
            val from =
                exchange.requestHeaders
                    .getFirst("Range")
                    ?.removePrefix("bytes=")
                    ?.removeSuffix("-")
                    ?.toInt() ?: 0
            exchange.responseHeaders.add("ETag", "\"s\"")
            if (from > 0) exchange.responseHeaders.add("Content-Range", "bytes $from-${body.size - 1}/${body.size}")
            exchange.sendResponseHeaders(if (from > 0) 206 else 200, (body.size - from).toLong())
            if (left-- > 0) {
                exchange.responseBody.write(body, from, 50_000)
                exchange.responseBody.flush()
                // 不結束回應, 使下載因逾時而中斷.
                Thread.sleep(600)
            } else {
                exchange.responseBody.write(body, from, body.size - from)
            }
            exchange.close()
        }
        return site.url("shaky")
    }

    @Test
    fun `an interruption is resumed at the same mirror`() {
        site.files["b"] = SiteFile(body)
        download(interruptingSite(failures = 4), site.url("b"), timeoutMs = 300)
        assertArrayEquals(body, target.readBytes())
        assertEquals(listOf("shaky"), site.requests.map { it.path }.distinct())
        assertEquals(listOf(null, "bytes=50000-", "bytes=100000-", "bytes=150000-", "bytes=200000-"), site.requests.map { it.range })
    }

    @Test
    fun `the next mirror is used when the interrupted one does not come back`() {
        site.files["b"] = SiteFile(body)
        val raw =
            rawServer(100_000) {
                Thread.sleep(300)
                it.setSoLinger(true, 0)
                it.close()
            }
        download(raw, site.url("b"))
        assertArrayEquals(body, target.readBytes())
        assertNull(site.requests.single().range)
    }

    @Test
    fun `the original time takes precedence over the upload time`() {
        site.handle("s3") { exchange ->
            exchange.responseHeaders.add("Last-Modified", "Wed, 16 Dec 2026 19:17:32 GMT")
            exchange.responseHeaders.add("x-amz-meta-mtime", "1797443575.25")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        assertEquals(1_797_443_575_000L, download(site.url("s3")).lastModified)
    }

    @Test
    fun `failures are classified`() {
        val closed = TestSite.closedUrl()
        site.files["busy"] = SiteFile(body, status = 503)
        assertEquals(ErrorCode.NET_UNREACHABLE, failure(closed, closed).code)
        assertEquals(ErrorCode.NET_UNREACHABLE, failure("http://no-such-host.invalid/").code)

        val http = failure(closed, site.url("busy"))
        assertEquals(ErrorCode.HTTP_ERROR, http.code)
        assertEquals(503, http.httpStatus)
        assertEquals(404, failure(site.url("busy"), site.url("missing")).httpStatus)
        // 有鏡像站可以連線時, 不是無法連線.
        assertEquals(503, failure(site.url("busy"), closed).httpStatus)
    }

    @Test
    fun `a stalled site is interrupted after the timeout`() {
        val release = CountDownLatch(1)
        val stalled = rawServer(1_000) { release.await() }
        val error = assertThrows(JiudgeException::class.java) { download(stalled, timeoutMs = 300) }
        release.countDown()
        assertEquals(ErrorCode.NET_INTERRUPTED, error.code)
        assertEquals(1_000L, part.length())
    }

    @Test
    fun `a wrong size fails at once and deletes the part`() {
        site.files["b"] = SiteFile(body)
        val short = rawServer(1_000) { it.shutdownOutput() }
        assertEquals(ErrorCode.FILE_CORRUPT, failure(short, site.url("b")).code)
        assertFalse(part.exists() || meta.exists() || target.exists())
        assertTrue(site.requests.isEmpty())
    }

    @Test
    fun `a rejected file is deleted`() {
        site.files["a"] = SiteFile(body)
        val error =
            assertThrows(JiudgeException::class.java) {
                download(verifier = { throw JiudgeException(ErrorCode.FILE_CORRUPT) })
            }
        assertEquals(ErrorCode.FILE_CORRUPT, error.code)
        assertFalse(part.exists() || meta.exists() || target.exists())
    }

    @Test
    fun `a failed write is not a network failure`() {
        site.files["a"] = SiteFile(body)
        site.files["b"] = SiteFile(body)
        // 以非空的資料夾佔用檔名, 使寫入失敗.
        File(part, "child").mkdirs()
        assertEquals(ErrorCode.IO_ERROR, failure(site.url("a"), site.url("b")).code)
        assertEquals(1, site.requests.size)
    }

    @Test
    fun `cancelling during a read keeps the part and tries no other mirror`() {
        val release = CountDownLatch(1)
        val stalled = rawServer(100_000) { release.await() }
        // JDK 中斷連線時等待進行中的讀取結束, 與 Android 不同, 因此以較短的逾時限制等待.
        runBlocking {
            val received = CompletableDeferred<Unit>()
            val job =
                launch(Dispatchers.Default) {
                    Downloader(timeoutMs = 1_000, retryDelayMs = 10).download(
                        listOf(stalled, site.url("a")),
                        target,
                        { done, _ -> if (done == 100_000L) received.complete(Unit) },
                        {},
                    )
                }
            received.await()
            withTimeout(10_000) { job.cancelAndJoin() }
        }
        release.countDown()
        assertEquals(100_000L, part.length())
        assertEquals(listOf(stalled, "\"raw\""), meta.readLines())
        assertTrue(site.requests.isEmpty())
    }

    @Test
    fun `resumable bytes count only when the site still has the same file`() {
        leavePart("url", "\"1\"")
        val remote = RemoteFile("url", 300_000, 1, "\"1\"")
        assertEquals(100_000L, Downloader.resumableBytes(target, remote))
        assertEquals(0L, Downloader.resumableBytes(target, remote.copy(validator = "\"2\"")))
        assertEquals(0L, Downloader.resumableBytes(target, remote.copy(url = "other")))
        part.delete()
        assertEquals(0L, Downloader.resumableBytes(target, remote))
    }
}
