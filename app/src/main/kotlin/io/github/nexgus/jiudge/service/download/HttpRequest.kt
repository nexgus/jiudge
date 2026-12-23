package io.github.nexgus.jiudge.service.download

import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException

/** 網站回應的狀態碼不是成功. 作為 `HTTP_ERROR` 的原因, 供畫面顯示 [status]. */
internal class HttpStatusException(
    val status: Int,
) : IOException("HTTP $status")

/** `HTTP_ERROR` 的狀態碼, 其他錯誤為 null. */
internal val JiudgeException.httpStatus: Int? get() = (cause as? HttpStatusException)?.status

/**
 * 送出一個要求並以 [read] 讀取回應. 狀態碼不是 2xx, 也不在 [accepted] 之中時為 `HTTP_ERROR`.
 *
 * [read] 拋出的 IOException 視為網路的失敗, 讀寫檔案的失敗須先轉為 [JiudgeException].
 */
internal suspend fun <T> httpRequest(
    url: String,
    timeoutMs: Int,
    method: String = "GET",
    headers: Map<String, String> = emptyMap(),
    accepted: Set<Int> = emptySet(),
    read: suspend (HttpURLConnection) -> T,
): T =
    coroutineScope {
        val connection = URL(url).openConnection() as HttpURLConnection
        // 讀取為阻塞的呼叫, 取消時須中斷連線才能立即結束. 正常結束時同樣由此釋放連線.
        val closer =
            launch(Dispatchers.IO, start = CoroutineStart.UNDISPATCHED) {
                try {
                    awaitCancellation()
                } finally {
                    connection.disconnect()
                }
            }
        try {
            withContext(Dispatchers.IO) {
                var connected = false
                try {
                    connection.requestMethod = method
                    connection.connectTimeout = timeoutMs
                    connection.readTimeout = timeoutMs
                    // Android 預設要求以 gzip 傳送並隱藏 Content-Length, 使大小與續傳的位置無法判定.
                    connection.setRequestProperty("Accept-Encoding", "identity")
                    headers.forEach(connection::setRequestProperty)
                    connection.connect()
                    connected = true
                    val status = connection.responseCode
                    if (status !in 200..299 && status !in accepted) {
                        throw JiudgeException(ErrorCode.HTTP_ERROR, HttpStatusException(status))
                    }
                    read(connection)
                } catch (e: JiudgeException) {
                    throw e
                } catch (e: IOException) {
                    // 取消時中斷連線造成的例外不是網路的失敗.
                    ensureActive()
                    val code = if (connected && !isConnectFailure(e)) ErrorCode.NET_INTERRUPTED else ErrorCode.NET_UNREACHABLE
                    throw JiudgeException(code, e)
                }
            }
        } finally {
            closer.cancel()
        }
    }

/** 轉向後的網站在讀取回應時才連線, 因此另依例外的種類判定. */
private fun isConnectFailure(e: IOException): Boolean =
    e is ConnectException || e is UnknownHostException || e is NoRouteToHostException || e is SSLHandshakeException

/**
 * 檔案的版本時刻 (epoch 毫秒), 沒有回應時為 null.
 *
 * 以 Amazon S3 提供檔案的鏡像站, `Last-Modified` 為上傳的時刻, 原始檔案的時刻另以 [ORIGINAL_TIME] 回應 (秒),
 * 後者才與其他鏡像站相同.
 */
internal val HttpURLConnection.versionTime: Long?
    get() {
        val original = getHeaderField(ORIGINAL_TIME)?.toDoubleOrNull()?.toLong()?.takeIf { it > 0 }
        return original?.let { it * 1000 } ?: getHeaderFieldDate("Last-Modified", 0).takeIf { it > 0 }
    }

private const val ORIGINAL_TIME = "x-amz-meta-mtime"

/** `If-Range` 使用的條件, 即 `ETag`, 沒有時為 `Last-Modified`. */
internal val HttpURLConnection.validator: String?
    get() = (getHeaderField("ETag") ?: getHeaderField("Last-Modified"))?.takeIf { it.isNotBlank() }

/**
 * 依序嘗試 [urls], 直到 [attempt] 成功. 只有網路的失敗才改用下一個鏡像站, 其餘的失敗立即拋出.
 *
 * 全部失敗時, 只有每一個皆無法連線才是 `NET_UNREACHABLE`, 否則拋出最後一個連線成功後的失敗 (PIS §8.2).
 */
internal suspend fun <T> firstMirror(
    urls: List<String>,
    attempt: suspend (String) -> T,
): T {
    var failure: JiudgeException? = null
    for (url in urls) {
        try {
            return attempt(url)
        } catch (e: JiudgeException) {
            if (e.code !in NETWORK_ERRORS) throw e
            if (failure == null || e.code != ErrorCode.NET_UNREACHABLE) failure = e
        }
    }
    throw checkNotNull(failure) { "no url" }
}

private val NETWORK_ERRORS = setOf(ErrorCode.NET_UNREACHABLE, ErrorCode.HTTP_ERROR, ErrorCode.NET_INTERRUPTED)
