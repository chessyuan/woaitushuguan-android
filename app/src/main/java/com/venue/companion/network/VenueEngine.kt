package com.venue.companion.network

import android.util.Log
import com.venue.companion.data.SessionCredentials
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.PublicKey
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.Random
import javax.crypto.Cipher

enum class ResultType {
    SUCCESS,
    FAILURE,
    UNKNOWN,
    NETWORK_ERROR,
    AUTH_EXPIRED
}

data class OperationResult(
    val success: Boolean,
    val message: String,
    val durationMs: Long,
    val type: ResultType = if (success) ResultType.SUCCESS else ResultType.FAILURE,
    val isAuthExpired: Boolean = (type == ResultType.AUTH_EXPIRED),
    val isNetworkError: Boolean = (type == ResultType.NETWORK_ERROR)
)

data class CheckAuthResult(
    val success: Boolean,
    val message: String,
    val durationMs: Long,
    val newServerId: String? = null,
    val newSessionId: String? = null,
    val type: ResultType = if (success) ResultType.SUCCESS else ResultType.FAILURE,
    val isAuthExpired: Boolean = (type == ResultType.AUTH_EXPIRED),
    val isNetworkError: Boolean = (type == ResultType.NETWORK_ERROR)
)

data class HttpResponse(
    val statusCode: Int,
    val body: String,
    val headers: Map<String, List<String>>
)

interface HttpTransport {
    fun get(url: String, headers: Map<String, String> = emptyMap(), followRedirects: Boolean = true): HttpResponse
    fun post(url: String, body: String, headers: Map<String, String> = emptyMap(), followRedirects: Boolean = true): HttpResponse
}

class DefaultHttpTransport : HttpTransport {
    override fun get(url: String, headers: Map<String, String>, followRedirects: Boolean): HttpResponse {
        var conn: HttpURLConnection? = null
        try {
            val u = URL(url)
            conn = u.openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = followRedirects
            conn.requestMethod = "GET"
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let { readStream(it) } ?: ""
            return HttpResponse(code, body, conn.headerFields ?: emptyMap())
        } finally {
            conn?.disconnect()
        }
    }

    override fun post(url: String, body: String, headers: Map<String, String>, followRedirects: Boolean): HttpResponse {
        var conn: HttpURLConnection? = null
        try {
            val u = URL(url)
            conn = u.openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = followRedirects
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }

            val bytes = body.toByteArray(StandardCharsets.UTF_8)
            conn.setRequestProperty("Content-Length", bytes.size.toString())
            conn.outputStream.use { os ->
                os.write(bytes)
                os.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val responseBody = stream?.let { readStream(it) } ?: ""
            return HttpResponse(code, responseBody, conn.headerFields ?: emptyMap())
        } finally {
            conn?.disconnect()
        }
    }

    private fun readStream(stream: InputStream): String {
        return BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { reader ->
            val sb = StringBuilder()
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                sb.append(line)
            }
            sb.toString()
        }
    }
}

object VenueEngine {
    private const val TAG = "VenueEngine"

    var transport: HttpTransport = DefaultHttpTransport()

    const val PUBLIC_KEY_STR =
        "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA0dmmkW4xPa+HhBTyaa0dgAb0fVZRS67jK4y15BQthjJ/ZuUZQmrbGqhG7rwnxfm7g+nFH9zEyRU5KLX3ty9jpNrPjyg7FBF9OvBDYHEt83b77W3mfBjpmoTJOt27E7RZ4InHqJQjqSEo4bw1PDz2OBmtlNIlXMu0VA8I0Bh39hBBnm0oouRV7FdqEzAp8nsF7a3VuBYpx9xek+cRVip0pMXI1AXM6bmyWWNzV0oikQW4ZIbutgDziTMeW28zl/hRbW9Ht34w0sWYyxumuLr1qweW3qnxycn3zn47weFYe6nJp71z+lgVtNTGtowNPPqBLXqusvwf+uNhSy1wKQFpUwIDAQAB"

    const val GET_TIME_URL = "https://wechat.v2.traceint.com/index.php/wxApp/getTime.html"
    const val SIGN_URL = "https://wechat.v2.traceint.com/index.php/wxApp/sign.html"
    const val DEVICES_URL = "https://wechat.v2.traceint.com/index.php/wxApp/devices.html"
    const val MINIPROGRAM_REFERER = "https://servicewechat.com/wx3b9352e6b254ed2b/25/page-frame.html"
    const val TRACEINT_UA =
        "Mozilla/5.0 (iPhone; CPU iPhone OS 18_7 like Mac OS X) AppleWebKit/605.1.15 " +
        "(KHTML, like Gecko) Mobile/15E148 MicroMessenger/8.0.67(0x18004239) NetType/WIFI Language/zh_CN"

    fun encryptTimestamp(timestamp: String): String {
        val keyBytes = Base64.getDecoder().decode(PUBLIC_KEY_STR)
        val spec = X509EncodedKeySpec(keyBytes)
        val kf = KeyFactory.getInstance("RSA")
        val pubKey: PublicKey = kf.generatePublic(spec)
        val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        cipher.init(Cipher.ENCRYPT_MODE, pubKey)
        val encrypted = cipher.doFinal(timestamp.toByteArray(StandardCharsets.UTF_8))
        return Base64.getEncoder().encodeToString(encrypted)
    }

    fun maskCredential(value: String): String {
        return if (value.length <= 8) "****" else value.take(4) + "****" + value.takeLast(4)
    }

    fun commonHeaders(): Map<String, String> {
        return mapOf(
            "User-Agent" to TRACEINT_UA,
            "Referer" to MINIPROGRAM_REFERER,
            "Host" to "wechat.v2.traceint.com",
            "Origin" to "https://web.traceint.com",
            "App-Version" to "2.2.5"
        )
    }

    suspend fun performVenueCheckIn(
        sessionId: String,
        major: Int = 10,
        minor: Int = 7
    ): OperationResult = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        val creds = SessionCredentials.fromRaw(sessionId)
        if (creds.wechatSessId.isBlank()) {
            return@withContext OperationResult(
                success = false,
                message = "未配置有效授权凭证",
                durationMs = 0,
                type = ResultType.AUTH_EXPIRED
            )
        }

        try {
            Log.d(TAG, "Starting check-in")

            // 1. Fetch server timestamp
            val timeResp = transport.get(GET_TIME_URL, commonHeaders())
            if (timeResp.statusCode !in 200..299) {
                return@withContext OperationResult(
                    success = false,
                    message = "服务端时间服务异常 (HTTP ${timeResp.statusCode})",
                    durationMs = System.currentTimeMillis() - startTime,
                    type = ResultType.NETWORK_ERROR
                )
            }
            val timestamp = timeResp.body.trim()
            if (timestamp.isBlank()) {
                return@withContext OperationResult(
                    success = false,
                    message = "获取服务端时间戳失败",
                    durationMs = System.currentTimeMillis() - startTime,
                    type = ResultType.UNKNOWN
                )
            }

            // 2. Encrypt timestamp with RSA
            val password = encryptTimestamp(timestamp)

            // 3. Construct Beacon JSON
            val rnd = Random()
            val rssi = -(rnd.nextInt(21) + 60)
            val accuracy = 1.0 + rnd.nextDouble() * 3.5
            val beacon = JSONObject().apply {
                put("minor", minor)
                put("rssi", rssi)
                put("major", major)
                put("proximity", 2)
                put("accuracy", Math.round(accuracy * 100.0) / 100.0)
                put("uuid", "fda50693-a4e2-4fb1-afcf-c6eb07647825")
            }
            val devicesArr = JSONArray().apply { put(beacon) }
            val devicesJson = devicesArr.toString()

            // 4. POST sign request
            val body = "t=" + URLEncoder.encode(creds.rawToken, "UTF-8") +
                    "&devices=" + URLEncoder.encode(devicesJson, "UTF-8") +
                    "&pass=" + URLEncoder.encode(password, "UTF-8")

            val headers = commonHeaders().toMutableMap().apply {
                put("Content-Type", "application/x-www-form-urlencoded")
            }

            val resp = transport.post(SIGN_URL, body, headers)
            val duration = System.currentTimeMillis() - startTime

            if (resp.statusCode !in 200..299) {
                return@withContext OperationResult(
                    success = false,
                    message = "服务端响应异常 (HTTP ${resp.statusCode})",
                    durationMs = duration,
                    type = ResultType.NETWORK_ERROR
                )
            }

            val json = try {
                JSONObject(resp.body)
            } catch (_: Exception) {
                return@withContext OperationResult(
                    success = false,
                    message = "服务端响应格式无法识别",
                    durationMs = duration,
                    type = ResultType.UNKNOWN
                )
            }

            val code = json.optInt("code", -1)
            val rawMsg = json.optString("msg", json.optString("message", ""))

            if (code == 0 || code == 200) {
                val finalMsg = "到馆验证成功"
                OperationResult(
                    success = true,
                    message = finalMsg,
                    durationMs = duration,
                    type = ResultType.SUCCESS
                )
            } else {
                val isAuthFail = rawMsg.contains("登录") || rawMsg.contains("session") || rawMsg.contains("token")
                val isNoSeat = rawMsg.contains("没有选座") || rawMsg.contains("未选座")
                val (msg, type) = when {
                    isNoSeat -> "未找到有效选座，请先在官方渠道完成选座" to ResultType.FAILURE
                    isAuthFail -> "个人授权可能已失效，请重新导入" to ResultType.AUTH_EXPIRED
                    else -> "到馆验证未通过，请核对预约与授权状态" to ResultType.FAILURE
                }
                OperationResult(
                    success = false,
                    message = msg,
                    durationMs = duration,
                    type = type
                )
            }
        } catch (e: SocketTimeoutException) {
            val duration = System.currentTimeMillis() - startTime
            Log.w(TAG, "Check-in timeout")
            OperationResult(false, "网络连接超时，请重试", duration, ResultType.NETWORK_ERROR)
        } catch (e: UnknownHostException) {
            val duration = System.currentTimeMillis() - startTime
            Log.w(TAG, "Check-in host unreachable")
            OperationResult(false, "网络不可达，请检查网络连接", duration, ResultType.NETWORK_ERROR)
        } catch (e: Exception) {
            val duration = System.currentTimeMillis() - startTime
            Log.e(TAG, "Check-in exception: ${e.javaClass.simpleName}")
            OperationResult(false, "操作异常，请检查网络并重试", duration, ResultType.NETWORK_ERROR)
        }
    }

    suspend fun checkAuth(
        sessionId: String,
        serverId: String
    ): CheckAuthResult = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        val creds = SessionCredentials.fromRaw(sessionId, serverId)
        if (creds.wechatSessId.isBlank()) {
            return@withContext CheckAuthResult(
                success = false,
                message = "未配置授权凭证",
                durationMs = 0,
                type = ResultType.AUTH_EXPIRED
            )
        }

        try {
            Log.d(TAG, "Checking authorization")
            val cookieHeader = creds.toCookieHeader()
            val body = "t=" + URLEncoder.encode(creds.rawToken, "UTF-8")
            val headers = commonHeaders().toMutableMap().apply {
                put("Content-Type", "application/x-www-form-urlencoded")
                put("Cookie", cookieHeader)
            }

            val resp = transport.post(DEVICES_URL, body, headers, followRedirects = false)
            val duration = System.currentTimeMillis() - startTime

            if (resp.statusCode !in 200..299) {
                return@withContext CheckAuthResult(
                    success = false,
                    message = "授权检查服务异常 (HTTP ${resp.statusCode})",
                    durationMs = duration,
                    type = ResultType.NETWORK_ERROR
                )
            }

            val json = try {
                JSONObject(resp.body)
            } catch (_: Exception) {
                return@withContext CheckAuthResult(
                    success = false,
                    message = "授权响应数据格式异常",
                    durationMs = duration,
                    type = ResultType.UNKNOWN
                )
            }

            val code = json.optInt("code", -1)

            var newSrv: String? = null
            var newSessId: String? = null
            val setCookieList = resp.headers.entries
                .filter { it.key.equals("Set-Cookie", ignoreCase = true) }
                .flatMap { it.value }

            for (cookieHeaderLine in setCookieList) {
                val parts = cookieHeaderLine.split(";")
                if (parts.isNotEmpty()) {
                    val pair = parts[0].split("=", limit = 2)
                    if (pair.size == 2) {
                        val cookieName = pair[0].trim()
                        val cookieVal = pair[1].trim()
                        if (cookieName.equals("SERVERID", ignoreCase = true)) {
                            if (cookieVal.length in 1..256 && cookieVal.matches(Regex("[a-zA-Z0-9_.|:=-]+"))) {
                                newSrv = cookieVal
                            }
                        } else if (cookieName.equals("wechatSESS_ID", ignoreCase = true)) {
                            if (cookieVal.length in 16..512 && cookieVal.matches(Regex("[a-zA-Z0-9_.-]+"))) {
                                newSessId = cookieVal
                            }
                        }
                    }
                }
            }

            if (code == 0) {
                CheckAuthResult(
                    success = true,
                    message = "授权状态有效",
                    durationMs = duration,
                    newServerId = newSrv,
                    newSessionId = newSessId,
                    type = ResultType.SUCCESS
                )
            } else {
                val rawMsg = json.optString("msg", json.optString("message", "登录状态失效"))
                val isExpired = rawMsg.contains("登录") || rawMsg.contains("失效") || rawMsg.contains("session")
                val displayMsg = if (isExpired) "授权已失效，请重新导入" else "授权检查未通过，请稍后重试"
                CheckAuthResult(
                    success = false,
                    message = displayMsg,
                    durationMs = duration,
                    type = if (isExpired) ResultType.AUTH_EXPIRED else ResultType.FAILURE
                )
            }
        } catch (e: SocketTimeoutException) {
            val duration = System.currentTimeMillis() - startTime
            CheckAuthResult(false, "检查超时，请检查网络连接", duration, type = ResultType.NETWORK_ERROR)
        } catch (e: UnknownHostException) {
            val duration = System.currentTimeMillis() - startTime
            CheckAuthResult(false, "网络不可达，请检查联网状态", duration, type = ResultType.NETWORK_ERROR)
        } catch (e: Exception) {
            val duration = System.currentTimeMillis() - startTime
            Log.e(TAG, "Check auth error: ${e.javaClass.simpleName}")
            CheckAuthResult(false, "授权检查异常，请稍后重试", duration, type = ResultType.NETWORK_ERROR)
        }
    }

    suspend fun runDiagnostic(): String = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        try {
            val resp = transport.get(GET_TIME_URL, commonHeaders())
            val duration = System.currentTimeMillis() - start
            if (resp.statusCode in 200..299) {
                "连通正常 · 网关延迟 ${duration}ms"
            } else {
                "服务端响应异常 · HTTP ${resp.statusCode} (${duration}ms)"
            }
        } catch (e: SocketTimeoutException) {
            "连接超时 · 请检查当前蜂窝/Wi-Fi 网络"
        } catch (e: UnknownHostException) {
            "DNS 无法解析域名 · 请检查网络连接"
        } catch (e: Exception) {
            "诊断失败 · ${e.javaClass.simpleName}"
        }
    }
}