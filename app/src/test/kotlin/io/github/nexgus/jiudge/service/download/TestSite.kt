package io.github.nexgus.jiudge.service.download

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.github.nexgus.jiudge.core.storage.LegacyFixture
import org.junit.rules.ExternalResource
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** 網站上的一個檔案. */
class SiteFile(
    val body: ByteArray,
    val lastModified: Long? = 1_766_000_000_000L,
    val etag: String? = "\"${body.contentHashCode()}\"",
    val supportsRange: Boolean = true,
    /** 不為 200 時, 一律以此狀態碼回應. */
    val status: Int = 200,
)

/** 收到的一個要求. */
data class SiteRequest(
    val method: String,
    val path: String,
    val range: String?,
    val ifRange: String?,
    val encoding: String?,
)

/** 本機的網站, 依 HTTP 的規定處理 Range 與 If-Range. */
class TestSite : ExternalResource() {
    private lateinit var server: HttpServer
    private val executor = Executors.newCachedThreadPool()
    val files = mutableMapOf<String, SiteFile>()
    val requests = CopyOnWriteArrayList<SiteRequest>()

    val gets: List<SiteRequest> get() = requests.filter { it.method == "GET" }

    override fun before() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = executor
        server.createContext("/", ::handle)
        server.start()
    }

    override fun after() {
        server.stop(0)
        executor.shutdownNow()
    }

    fun url(path: String): String = "http://127.0.0.1:${server.address.port}/$path"

    /** 自訂 [path] 的回應. */
    fun handle(
        path: String,
        handler: (HttpExchange) -> Unit,
    ) {
        server.createContext("/$path") { exchange ->
            record(exchange)
            handler(exchange)
        }
    }

    private fun record(exchange: HttpExchange): String {
        val path = exchange.requestURI.path.removePrefix("/")
        val headers = exchange.requestHeaders
        requests +=
            SiteRequest(
                exchange.requestMethod,
                path,
                headers.getFirst("Range"),
                headers.getFirst("If-Range"),
                headers.getFirst("Accept-Encoding"),
            )
        return path
    }

    private fun handle(exchange: HttpExchange) {
        val path = record(exchange)
        val file = files[path]
        if (file == null || file.status != 200) {
            exchange.sendResponseHeaders(file?.status ?: 404, -1)
            exchange.close()
            return
        }
        file.lastModified?.let { exchange.responseHeaders.add("Last-Modified", LegacyFixture.httpDate(it)) }
        file.etag?.let { exchange.responseHeaders.add("ETag", it) }
        val ifRange = exchange.requestHeaders.getFirst("If-Range")
        val unchanged = ifRange == null || ifRange == file.etag || ifRange == file.lastModified?.let(LegacyFixture::httpDate)
        val range = exchange.requestHeaders.getFirst("Range")?.takeIf { file.supportsRange && unchanged }
        val body =
            if (range == null) {
                file.body
            } else {
                val (start, end) = range.removePrefix("bytes=").split('-')
                val from = start.toInt()
                if (from >= file.body.size) {
                    exchange.sendResponseHeaders(416, -1)
                    exchange.close()
                    return
                }
                val until = end.toIntOrNull()?.plus(1) ?: file.body.size
                exchange.responseHeaders.add("Content-Range", "bytes $from-${until - 1}/${file.body.size}")
                file.body.copyOfRange(from, until)
            }
        if (exchange.requestMethod == "HEAD") {
            exchange.responseHeaders.add("Content-Length", body.size.toString())
            exchange.sendResponseHeaders(200, -1)
        } else {
            exchange.sendResponseHeaders(if (range == null) 200 else 206, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        exchange.close()
    }

    companion object {
        /** 沒有伺服器監聽的網址. */
        fun closedUrl(): String = ServerSocket(0).use { "http://127.0.0.1:${it.localPort}/" }

        fun zip(vararg entries: Pair<String, ByteArray>): ByteArray {
            val bytes = ByteArrayOutputStream()
            ZipOutputStream(bytes).use { zip ->
                for ((name, content) in entries) {
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(content)
                    zip.closeEntry()
                }
            }
            return bytes.toByteArray()
        }
    }
}
