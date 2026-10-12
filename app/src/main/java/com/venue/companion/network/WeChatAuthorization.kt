package com.venue.companion.network

import android.util.Log
import com.venue.companion.data.AuthorizationInputParser
import com.venue.companion.data.ParsedAuthInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.URLEncoder
import java.util.regex.Pattern

data class OAuthTokenResult(
    val value: String? = null,
    val serverId: String? = null,
    val statusCode: Int? = null,
    val isErrorPage: Boolean = false,
    val errorMessage: String? = null
)

sealed class DualExchangeResult {
    data class Success(
        val wechatSessId: String,
        val serverId: String,
        val authorization: String? = null,
        val message: String = "微信授权成功，已获取签到凭据"
    ) : DualExchangeResult()

    data class RequiresSecondLink(
        val pendingCode: String,
        val authorization: String? = null,
        val serverId: String = "",
        val message: String = "第一次授权已完成，请使用同一个微信重新扫码，并粘贴第二条新链接"
    ) : DualExchangeResult()

    data class Failed(
        val message: String,
        val isCodeUsedOrExpired: Boolean = false
    ) : DualExchangeResult()

    data class NetworkError(
        val message: String
    ) : DualExchangeResult()
}

sealed class SecondStageResult {
    data class Success(
        val wechatSessId: String,
        val serverId: String,
        val message: String = "第二步授权成功，已获取签到凭据"
    ) : SecondStageResult()

    data class SameCodeRejected(
        val message: String = "第二步需要重新授权生成一条新链接，请重新扫码，不能重复使用旧链接！"
    ) : SecondStageResult()

    data class Failed(
        val message: String,
        val isCodeUsedOrExpired: Boolean = false
    ) : SecondStageResult()

    data class NetworkError(
        val message: String
    ) : SecondStageResult()
}

data class WeChatCallback(val code: String, val state: String)

data class WeChatExchangeResult(
    val sessionId: String? = null,
    val serverId: String = "",
    val authorization: String? = null,
    val needsFreshLink: Boolean = false,
    val isSameCode: Boolean = false,
    val pendingCode: String? = null,
    val message: String
)

/**
 * WeChat OAuth exchange implementation faithfully reproducing WegoLibrary's traceint_client.py protocol.
 * Supports:
 * 1. Single scan direct dual exchange (racing auth.html and wechatAuth.html).
 * 2. Two-stage scan workflow when first stage partially succeeds (requires second fresh link).
 * 3. Prevention of duplicate/reused code submissions.
 * 4. Error page and Set-Cookie detection across redirects.
 * 5. Re-authorization for already-configured users via direct session exchange.
 * 6. Local HTTPS execution with strictly scoped cleartext permission for legacy endpoints.
 */
object WeChatAuthorization {
    private const val TAG = "WeChatAuthorization"

    const val WECHAT_AUTH_URL = "https://wechat.v2.traceint.com/index.php/wxApp/wechatAuth.html"
    const val AUTH_HTML_URL = "http://wechat.v2.traceint.com/index.php/urlNew/auth.html"
    const val AUTH_HTML_HTTPS_URL = "https://wechat.v2.traceint.com/index.php/urlNew/auth.html"
    const val REDIRECT_R = "https://web.traceint.com/web/index.html"

    private val COOKIE_VALUE_REGEX = Pattern.compile("^[A-Za-z0-9_.|:=-]{1,512}$")
    private val ERROR_MARKERS = listOf("授权错误", "微信授权失败", "code been used", "IS_LOGIN = false")

    fun isOAuthCallback(raw: String): Boolean {
        return AuthorizationInputParser.parse(raw) is ParsedAuthInput.WeChatCallback
    }

    fun parseCallback(raw: String): WeChatCallback? {
        val parsed = AuthorizationInputParser.parse(raw)
        return if (parsed is ParsedAuthInput.WeChatCallback) {
            WeChatCallback(parsed.code, parsed.state)
        } else {
            null
        }
    }

    fun readCookie(headers: Map<out String?, List<String>>, key: String): String? {
        val lines = headers.entries
            .filter { it.key?.equals("Set-Cookie", ignoreCase = true) == true }
            .flatMap { it.value }

        for (line in lines) {
            val first = line.substringBefore(';')
            val name = first.substringBefore('=', "").trim()
            if (!name.equals(key, ignoreCase = true)) continue
            val value = first.substringAfter('=', "").trim()
            if (COOKIE_VALUE_REGEX.matcher(value).matches()) return value
        }
        return null
    }

    private fun hasErrorMarker(body: String): Boolean {
        if (body.isBlank()) return false
        return ERROR_MARKERS.any { body.contains(it, ignoreCase = true) }
    }

    /**
     * Exchange code for Authorization (JWT) via urlNew/auth.html.
     */
    suspend fun exchangeAuthorization(
        code: String,
        state: String = "1",
        transport: HttpTransport = VenueEngine.transport
    ): OAuthTokenResult = withContext(Dispatchers.IO) {
        val params = "?r=" + URLEncoder.encode(REDIRECT_R, "UTF-8") +
                "&code=" + URLEncoder.encode(code, "UTF-8") +
                "&state=" + URLEncoder.encode(state, "UTF-8")

        val headers = VenueEngine.commonHeaders().toMutableMap().apply {
            put("Accept", "*/*")
        }

        val urlsToTry = listOf(AUTH_HTML_URL + params, AUTH_HTML_HTTPS_URL + params)
        var lastResult = OAuthTokenResult(isErrorPage = false, errorMessage = "未能连接到 auth.html")

        for (url in urlsToTry) {
            try {
                val resp = transport.get(url, headers, followRedirects = false)
                val isError = hasErrorMarker(resp.body)
                val authCookie = readCookie(resp.headers, "Authorization")
                val serverId = readCookie(resp.headers, "SERVERID")

                if (authCookie != null && !isError) {
                    return@withContext OAuthTokenResult(
                        value = authCookie,
                        serverId = serverId,
                        statusCode = resp.statusCode,
                        isErrorPage = false
                    )
                }

                lastResult = OAuthTokenResult(
                    value = authCookie,
                    serverId = serverId,
                    statusCode = resp.statusCode,
                    isErrorPage = isError,
                    errorMessage = if (isError) "Traceint auth.html 返回授权错误" else null
                )

                if (isError) break
            } catch (e: Exception) {
                Log.w(TAG, "auth.html request error: ${e.javaClass.simpleName}")
            }
        }
        lastResult
    }

    /**
     * Exchange code for wechatSESS_ID via wxApp/wechatAuth.html.
     */
    suspend fun exchangeWechatSessId(
        code: String,
        state: String = "1",
        transport: HttpTransport = VenueEngine.transport
    ): OAuthTokenResult = withContext(Dispatchers.IO) {
        val params = "?r=" + URLEncoder.encode(REDIRECT_R, "UTF-8") +
                "&code=" + URLEncoder.encode(code, "UTF-8") +
                "&state=" + URLEncoder.encode(state, "UTF-8")

        val url = WECHAT_AUTH_URL + params
        val headers = VenueEngine.commonHeaders().toMutableMap().apply {
            put("Accept", "*/*")
        }

        try {
            val resp = transport.get(url, headers, followRedirects = false)
            val isError = hasErrorMarker(resp.body)
            val sessCookie = readCookie(resp.headers, "wechatSESS_ID")
            val serverId = readCookie(resp.headers, "SERVERID")

            if (sessCookie != null && !isError) {
                OAuthTokenResult(
                    value = sessCookie,
                    serverId = serverId,
                    statusCode = resp.statusCode,
                    isErrorPage = false
                )
            } else {
                OAuthTokenResult(
                    value = sessCookie,
                    serverId = serverId,
                    statusCode = resp.statusCode,
                    isErrorPage = isError,
                    errorMessage = if (isError) "Traceint wechatAuth.html 返回授权错误（code 可能已被使用）" else "未能获取 wechatSESS_ID"
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "wechatAuth.html request error: ${e.javaClass.simpleName}")
            OAuthTokenResult(
                value = null,
                serverId = null,
                isErrorPage = false,
                errorMessage = "网络连接异常：${e.javaClass.simpleName}"
            )
        }
    }

    /**
     * Races auth.html and wechatAuth.html concurrently on the same OAuth code.
     */
    suspend fun exchangeDual(
        code: String,
        state: String = "1",
        transport: HttpTransport = VenueEngine.transport
    ): DualExchangeResult = withContext(Dispatchers.IO) {
        try {
            coroutineScope {
                val sessDeferred = async(Dispatchers.IO) { exchangeWechatSessId(code, state, transport) }
                val authDeferred = async(Dispatchers.IO) { exchangeAuthorization(code, state, transport) }

                val sessRes = sessDeferred.await()
                val authRes = authDeferred.await()

                val sessId = sessRes.value
                val serverId = sessRes.serverId ?: authRes.serverId.orEmpty()

                // Case 1: wechatSESS_ID successfully obtained!
                if (!sessId.isNullOrBlank() && !sessRes.isErrorPage) {
                    return@coroutineScope DualExchangeResult.Success(
                        wechatSessId = sessId,
                        serverId = serverId,
                        authorization = authRes.value
                    )
                }

                // Case 2: wechatSESS_ID failed/error, but auth.html got Authorization (JWT)
                if (!authRes.value.isNullOrBlank() && !authRes.isErrorPage) {
                    return@coroutineScope DualExchangeResult.RequiresSecondLink(
                        pendingCode = code,
                        authorization = authRes.value,
                        serverId = authRes.serverId.orEmpty()
                    )
                }

                // Case 3: Both returned error markers (code already used / expired)
                if (sessRes.isErrorPage || authRes.isErrorPage) {
                    return@coroutineScope DualExchangeResult.Failed(
                        message = "微信授权失败：授权 code 已被使用或已过期，请重新扫码生成新链接",
                        isCodeUsedOrExpired = true
                    )
                }

                // Case 4: Neither endpoint got a valid token
                if (sessRes.errorMessage?.contains("网络") == true || authRes.errorMessage?.contains("网络") == true) {
                    DualExchangeResult.NetworkError("授权网络请求未完成，请检查网络连接后重试")
                } else {
                    DualExchangeResult.Failed("未能换取有效授权凭证，请重新扫码获取新链接")
                }
            }
        } catch (e: Exception) {
            DualExchangeResult.NetworkError("授权网络请求异常：${e.javaClass.simpleName}")
        }
    }

    /**
     * Stage 2: Exchanges a second fresh OAuth link for wechatSESS_ID without racing auth.html.
     */
    suspend fun exchangeSecondLink(
        code: String,
        state: String = "1",
        pendingCode: String? = null,
        transport: HttpTransport = VenueEngine.transport
    ): SecondStageResult = withContext(Dispatchers.IO) {
        if (!pendingCode.isNullOrBlank() && code == pendingCode) {
            return@withContext SecondStageResult.SameCodeRejected(
                "第二步需要重新授权生成一条新链接，请重新扫码，不能重复使用旧链接！"
            )
        }

        try {
            val sessRes = exchangeWechatSessId(code, state, transport)
            val sessId = sessRes.value
            val serverId = sessRes.serverId.orEmpty()

            if (!sessId.isNullOrBlank() && !sessRes.isErrorPage) {
                SecondStageResult.Success(wechatSessId = sessId, serverId = serverId)
            } else if (sessRes.isErrorPage) {
                SecondStageResult.Failed(
                    message = "第二条链接授权失败：Traceint 返回授权错误（code 可能已被使用或已过期），请重新扫码",
                    isCodeUsedOrExpired = true
                )
            } else if (sessRes.errorMessage?.contains("网络") == true) {
                SecondStageResult.NetworkError("第二步授权网络请求未完成，请检查网络连接后重试")
            } else {
                SecondStageResult.Failed("未能换取第二步签到凭据，请重新扫码获取新链接")
            }
        } catch (e: Exception) {
            SecondStageResult.NetworkError("第二步授权网络请求异常：${e.javaClass.simpleName}")
        }
    }

    /**
     * Unified exchange method compatible with both single and two-stage authorization.
     */
    suspend fun exchange(
        raw: String,
        pendingCode: String? = null,
        isSecondStage: Boolean = false,
        transport: HttpTransport = VenueEngine.transport
    ): WeChatExchangeResult = withContext(Dispatchers.IO) {
        val parsed = AuthorizationInputParser.parse(raw)
        if (parsed !is ParsedAuthInput.WeChatCallback) {
            val errorMsg = when (parsed) {
                is ParsedAuthInput.Invalid -> parsed.userFriendlyReason
                else -> "链接格式不正确，请复制微信官方授权页面的完整链接（包含 code 参数）"
            }
            return@withContext WeChatExchangeResult(
                needsFreshLink = true,
                message = errorMsg
            )
        }

        if (isSecondStage || !pendingCode.isNullOrBlank()) {
            when (val secondRes = exchangeSecondLink(parsed.code, parsed.state, pendingCode, transport)) {
                is SecondStageResult.Success -> {
                    WeChatExchangeResult(
                        sessionId = secondRes.wechatSessId,
                        serverId = secondRes.serverId,
                        message = "已获取签到凭据，正在核验授权…"
                    )
                }
                is SecondStageResult.SameCodeRejected -> {
                    WeChatExchangeResult(
                        needsFreshLink = true,
                        isSameCode = true,
                        pendingCode = pendingCode,
                        message = secondRes.message
                    )
                }
                is SecondStageResult.Failed -> {
                    WeChatExchangeResult(
                        needsFreshLink = true,
                        pendingCode = pendingCode,
                        message = secondRes.message
                    )
                }
                is SecondStageResult.NetworkError -> {
                    WeChatExchangeResult(
                        needsFreshLink = false,
                        pendingCode = pendingCode,
                        message = secondRes.message
                    )
                }
            }
        } else {
            when (val dualRes = exchangeDual(parsed.code, parsed.state, transport)) {
                is DualExchangeResult.Success -> {
                    WeChatExchangeResult(
                        sessionId = dualRes.wechatSessId,
                        serverId = dualRes.serverId,
                        authorization = dualRes.authorization,
                        message = "已获取签到凭据，正在核验授权…"
                    )
                }
                is DualExchangeResult.RequiresSecondLink -> {
                    WeChatExchangeResult(
                        needsFreshLink = true,
                        pendingCode = dualRes.pendingCode,
                        authorization = dualRes.authorization,
                        serverId = dualRes.serverId,
                        message = dualRes.message
                    )
                }
                is DualExchangeResult.Failed -> {
                    WeChatExchangeResult(
                        needsFreshLink = true,
                        message = dualRes.message
                    )
                }
                is DualExchangeResult.NetworkError -> {
                    WeChatExchangeResult(
                        needsFreshLink = false,
                        message = dualRes.message
                    )
                }
            }
        }
    }
}