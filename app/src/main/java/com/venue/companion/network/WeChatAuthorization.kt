package com.venue.companion.network

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

data class WeChatCallback(val code: String, val state: String)
data class WeChatExchangeResult(
    val sessionId: String? = null,
    val serverId: String = "",
    val needsFreshLink: Boolean = false,
    val message: String
)

/**
 * One-time authorization is exchanged locally, over HTTPS to Traceint only.
 * It NEVER sends a copied OAuth callback to a custom server, and NEVER retries
 * an already submitted code after an HTTP response (codes are single-use).
 */
object WeChatAuthorization {
    const val ENDPOINT = "https://wechat.v2.traceint.com/index.php/wxApp/wechatAuth.html"
    private const val REDIRECT = "https://web.traceint.com/web/index.html"
    private const val MAX_INPUT = 4096
    private val CODE = Regex("^[A-Za-z0-9_-]{4,512}$")
    private val STATE = Regex("^[A-Za-z0-9_.-]{1,100}$")
    private val COOKIE_VALUE = Regex("^[A-Za-z0-9_.|:-]{1,256}$")
    private val ERRORS = listOf("授权错误", "微信授权失败", "code been used", "IS_LOGIN = false")

    fun isOAuthCallback(raw: String): Boolean {
        val text = raw.trim()
        return text.startsWith("https://", true) &&
            Uri.parse(text).getQueryParameter("code") != null
    }

    fun parseCallback(raw: String): WeChatCallback? {
        if (raw.length > MAX_INPUT || raw.contains('\n') || raw.contains('\r')) return null
        return try {
            val uri = Uri.parse(raw.trim())
            if (uri.scheme != "https" || uri.host?.lowercase(Locale.ROOT) !in
                setOf("wechat.v2.traceint.com", "web.traceint.com")) return null
            val code = uri.getQueryParameter("code") ?: return null
            val state = uri.getQueryParameter("state")?.ifBlank { "1" } ?: "1"
            if (!CODE.matches(code) || !STATE.matches(state)) return null
            WeChatCallback(code, state)
        } catch (_: Exception) {
            null
        }
    }

    fun readCookie(headers: Map<String?, List<String>>, key: String): String? {
        val lines = headers.entries.filter { it.key.equals("Set-Cookie", true) }.flatMap { it.value }
        for (line in lines) {
            val first = line.substringBefore(';')
            val name = first.substringBefore('=', "")
            if (!name.equals(key, true)) continue
            val value = first.substringAfter('=', "")
            if (COOKIE_VALUE.matches(value)) return value
        }
        return null
    }

    suspend fun exchange(raw: String): WeChatExchangeResult = withContext(Dispatchers.IO) {
        val callback = parseCallback(raw)
            ?: return@withContext WeChatExchangeResult(
                needsFreshLink = true,
                message = "链接格式不正确，请复制微信授权页面的完整链接（包含 code 参数）"
            )
        var conn: HttpURLConnection? = null
        try {
            val url = ENDPOINT + "?r=" + URLEncoder.encode(REDIRECT, "UTF-8") +
                "&code=" + URLEncoder.encode(callback.code, "UTF-8") +
                "&state=" + URLEncoder.encode(callback.state, "UTF-8")
            conn = URL(url).openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 12000
            conn.readTimeout = 12000
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", VenueEngine.TRACEINT_UA)
            conn.setRequestProperty("Referer", VenueEngine.MINIPROGRAM_REFERER)
            conn.setRequestProperty("Accept", "*/*")
            val status = conn.responseCode
            val headers = conn.headerFields ?: emptyMap()
            val session = readCookie(headers, "wechatSESS_ID")
            val server = readCookie(headers, "SERVERID") ?: ""
            val body = runCatching {
                if (status in 300..399) "" else {
                    val stream = if (status in 200..299) conn.inputStream else conn.errorStream
                    stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText().take(8192) } ?: ""
                }
            }.getOrDefault("")
            if (status !in 200..399 || ERRORS.any { body.contains(it, ignoreCase = true) }) {
                return@withContext WeChatExchangeResult(
                    needsFreshLink = true, message = "本次授权链接未通过，请先回到公众号的选座页面，然后重新扫码获取新链接"
                )
            }
            if (session.isNullOrBlank()) {
                return@withContext WeChatExchangeResult(
                    needsFreshLink = true, message = "未获取到会话凭据，请使用同一个微信重新扫码、复制新链接后再试"
                )
            }
            WeChatExchangeResult(sessionId = session, serverId = server, message = "已获取会话，正在核验授权…")
        } catch (_: Exception) {
            WeChatExchangeResult(needsFreshLink = true, message = "授权请求未完成，请检查网络后重新扫码获取新链接")
        } finally {
            conn?.disconnect()
        }
    }
}
