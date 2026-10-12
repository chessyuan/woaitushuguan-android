package com.venue.companion.data

import android.net.Uri
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.regex.Pattern

/**
 * Result of parsing authorization input from the user (clipboard paste or manual entry).
 */
sealed class ParsedAuthInput {
    /**
     * Successfully recognized WeChat OAuth callback URL.
     */
    data class WeChatCallback(
        val code: String,
        val state: String,
        val cleanUrl: String,
        val host: String,
        val diagnostics: String
    ) : ParsedAuthInput()

    /**
     * Recognized direct Cookie format (wechatSESS_ID=...; SERVERID=...).
     */
    data class CookieCredentials(
        val credentials: SessionCredentials,
        val diagnostics: String
    ) : ParsedAuthInput()

    /**
     * Recognized raw session token (e.g. 32-character hex or alphanumeric token).
     */
    data class RawToken(
        val credentials: SessionCredentials,
        val diagnostics: String
    ) : ParsedAuthInput()

    /**
     * Invalid or unrecognized input with actionable feedback.
     */
    data class Invalid(
        val userFriendlyReason: String,
        val diagnostics: String,
        val isWeChatUrlWithoutCode: Boolean = false,
        val isQrEntryUrl: Boolean = false
    ) : ParsedAuthInput()
}

/**
 * Unified input parser for WeChat authorization links, cookies, and raw session tokens.
 * Separates WeChat OAuth link processing from legacy cookie parsing to eliminate
 * false "未能识别有效授权凭证" failures on valid WeChat URLs.
 */
object AuthorizationInputParser {
    private const val MAX_INPUT_LENGTH = 4096
    private const val MIN_TOKEN_LENGTH = 16
    private const val MAX_TOKEN_LENGTH = 512

    private val CODE_REGEX = Pattern.compile("^[A-Za-z0-9_-]{4,512}$")
    private val STATE_REGEX = Pattern.compile("^[A-Za-z0-9_.-]{1,100}$")
    private val SAFE_TOKEN_PATTERN = Pattern.compile("^[a-zA-Z0-9_.-]+$")

    // Trusted domains where OAuth redirect is expected to land
    private val TRUSTED_OAUTH_HOSTS = setOf(
        "wechat.v2.traceint.com",
        "web.traceint.com"
    )

    private val URL_FINDER_PATTERN = Pattern.compile(
        "(?:https?://)?(?:[a-zA-Z0-9-]+\\.)*(?:traceint\\.com|weixin\\.qq\\.com)[^\\s\"'<>\\u4e00-\\u9fa5]+"
    )
    private val GENERIC_HTTP_URL_PATTERN = Pattern.compile("https?://[^\\s\"'<>\\u4e00-\\u9fa5]+")

    fun parse(rawInput: String?): ParsedAuthInput {
        if (rawInput.isNullOrBlank()) {
            return ParsedAuthInput.Invalid(
                userFriendlyReason = "输入内容不能为空",
                diagnostics = "Input is null or blank"
            )
        }

        if (rawInput.length > MAX_INPUT_LENGTH) {
            return ParsedAuthInput.Invalid(
                userFriendlyReason = "输入内容超出最大长度限制",
                diagnostics = "Input length () exceeds max "
            )
        }

        val trimmed = rawInput.trim()

        // 1. Try to extract and inspect WeChat / Traceint URL first
        val weChatResult = tryParseWeChatCallback(trimmed)
        if (weChatResult != null) {
            return weChatResult
        }

        // 2. Reject CRLF in non-URL token or cookie inputs (prevents HTTP header / cookie injection)
        if (trimmed.contains("\r") || trimmed.contains("\n")) {
            return ParsedAuthInput.Invalid(
                userFriendlyReason = "输入内容包含非法换行字符",
                diagnostics = "Input contains CRLF characters"
            )
        }

        // 3. Check for URL query parameter format (e.g. "?t=..." or "t=...")
        if (trimmed.contains("t=")) {
            val tokenMatcher = Pattern.compile("[?&]?t=([^&;\\s]+)").matcher(trimmed)
            if (tokenMatcher.find()) {
                val token = tokenMatcher.group(1)?.trim().orEmpty()
                val creds = SessionCredentials.fromRaw(token)
                if (creds.isValid) {
                    return ParsedAuthInput.RawToken(
                        credentials = creds,
                        diagnostics = "Parsed t= query parameter: tokenLen="
                    )
                }
            }
        }

        // 4. Check for Cookie format (wechatSESS_ID=...)
        if (trimmed.contains("wechatSESS_ID=", ignoreCase = true)) {
            val creds = SessionCredentials.fromRaw(trimmed)
            if (creds.isValid) {
                return ParsedAuthInput.CookieCredentials(
                    credentials = creds,
                    diagnostics = "Parsed Cookie format: tokenLen=, hasServerId="
                )
            } else {
                return ParsedAuthInput.Invalid(
                    userFriendlyReason = "凭证格式不符合规范或包含非法字符",
                    diagnostics = "SessionCredentials invalid: tokenLen="
                )
            }
        }

        // 5. Check direct raw token (e.g. 32-char hex session or alphanumeric token)
        if (!trimmed.contains("http") && !trimmed.contains("=") && !trimmed.contains("/")) {
            if (trimmed.length in MIN_TOKEN_LENGTH..MAX_TOKEN_LENGTH && SAFE_TOKEN_PATTERN.matcher(trimmed).matches()) {
                val creds = SessionCredentials(wechatSessId = trimmed)
                return ParsedAuthInput.RawToken(
                    credentials = creds,
                    diagnostics = "Parsed raw token: tokenLen="
                )
            }
        }

        // 6. If it contains a generic http/https URL that is NOT Traceint/WeChat
        val genericUrlMatcher = GENERIC_HTTP_URL_PATTERN.matcher(trimmed)
        if (genericUrlMatcher.find()) {
            val urlString = genericUrlMatcher.group()
            return try {
                val parsedUri = Uri.parse(urlString)
                val host = parsedUri.host?.lowercase(Locale.ROOT) ?: "unknown"
                ParsedAuthInput.Invalid(
                    userFriendlyReason = "不支持的链接来源：System.Management.Automation.Internal.Host.InternalHost。请复制微信扫码打开的「我去图书馆」官方授权页面完整链接",
                    diagnostics = "Rejected untrusted URL host=System.Management.Automation.Internal.Host.InternalHost"
                )
            } catch (_: Exception) {
                ParsedAuthInput.Invalid(
                    userFriendlyReason = "未能识别有效授权凭证，请检查粘贴内容",
                    diagnostics = "Malformed generic URL"
                )
            }
        }

        return ParsedAuthInput.Invalid(
            userFriendlyReason = "未能识别有效授权凭证，请检查粘贴内容",
            diagnostics = "Unrecognized text: length="
        )
    }

    private fun tryParseWeChatCallback(input: String): ParsedAuthInput? {
        // If input contains ?t=... and NOT a real OAuth code (e.g. devices.html?t=...), treat as token, not callback
        if (input.contains("t=") && !input.contains("code=") && !input.contains("graphql")) {
            return null
        }

        // Find URL in text
        var candidateUrl = extractUrlFromText(input) ?: return null

        // Replace HTML encoded entities: &amp; -> &
        candidateUrl = candidateUrl.replace("&amp;", "&")

        // Ensure scheme
        if (!candidateUrl.startsWith("http://", ignoreCase = true) &&
            !candidateUrl.startsWith("https://", ignoreCase = true)
        ) {
            candidateUrl = "https://"
        }

        val uri = try {
            Uri.parse(candidateUrl)
        } catch (_: Exception) {
            return null
        }

        val host = uri.host?.lowercase(Locale.ROOT) ?: return null

        // Case A: User pasted QR code entry point URL (open.weixin.qq.com/connect/oauth2/authorize)
        if (host == "open.weixin.qq.com") {
            return ParsedAuthInput.Invalid(
                userFriendlyReason = "您复制的是授权入口二维码链接，请先使用微信扫描该二维码并打开页面，然后点击右上角「…」复制网页链接",
                diagnostics = "QR entrance URL detected (open.weixin.qq.com), not redirect callback",
                isQrEntryUrl = true
            )
        }

        // Case B: Traceint callback domain
        if (host in TRUSTED_OAUTH_HOSTS || host.endsWith(".traceint.com")) {
            // Check if this is a devices.html / sign.html URL with t=... instead of OAuth code
            if (candidateUrl.contains("/devices.html") && candidateUrl.contains("t=")) {
                return null
            }

            // Extract code and state
            val code = extractQueryParameter(uri, candidateUrl, "code")
            val state = extractQueryParameter(uri, candidateUrl, "state")?.ifBlank { "1" } ?: "1"

            if (code.isNullOrBlank()) {
                return ParsedAuthInput.Invalid(
                    userFriendlyReason = "未找到微信授权 code，请复制授权页面的完整链接",
                    diagnostics = "Traceint host (System.Management.Automation.Internal.Host.InternalHost) matched but 'code' query parameter is missing",
                    isWeChatUrlWithoutCode = true
                )
            }

            // If code is "0" or not matching OAuth code format
            if (!CODE_REGEX.matcher(code).matches()) {
                return ParsedAuthInput.Invalid(
                    userFriendlyReason = "微信授权 code 包含非法字符或长度异常",
                    diagnostics = "Invalid code format: len="
                )
            }

            if (!STATE_REGEX.matcher(state).matches()) {
                return ParsedAuthInput.Invalid(
                    userFriendlyReason = "微信授权 state 参数包含非法字符",
                    diagnostics = "Invalid state format: len="
                )
            }

            return ParsedAuthInput.WeChatCallback(
                code = code,
                state = state,
                cleanUrl = candidateUrl,
                host = host,
                diagnostics = "Successfully parsed WeChat callback: host=System.Management.Automation.Internal.Host.InternalHost, codeLen=, state="
            )
        }

        // If the URL host is not trusted, but has ?code=
        if (uri.getQueryParameter("code") != null || candidateUrl.contains("code=")) {
            return ParsedAuthInput.Invalid(
                userFriendlyReason = "安全保护：不支持向未经信任的第三方域名 (System.Management.Automation.Internal.Host.InternalHost) 发送授权凭据",
                diagnostics = "Untrusted host (System.Management.Automation.Internal.Host.InternalHost) with code parameter rejected"
            )
        }

        return null
    }

    private fun extractUrlFromText(text: String): String? {
        val matcher = URL_FINDER_PATTERN.matcher(text)
        if (matcher.find()) {
            var url = matcher.group()
            url = url.trimEnd('.', ',', ';', ')', ']', '}', '\"', '\'', '>', '，', '。', '、', '）', '」', '』')
            return url
        }

        val genericMatcher = GENERIC_HTTP_URL_PATTERN.matcher(text)
        if (genericMatcher.find()) {
            var url = genericMatcher.group()
            url = url.trimEnd('.', ',', ';', ')', ']', '}', '\"', '\'', '>', '，', '。', '、', '）', '」', '』')
            return url
        }

        return null
    }

    private fun extractQueryParameter(uri: Uri, rawUrl: String, paramName: String): String? {
        val fromUri = uri.getQueryParameter(paramName)
        if (!fromUri.isNullOrBlank()) {
            return fromUri
        }

        val pattern = Pattern.compile("[?&]=([^&#\\s]+)")
        val matcher = pattern.matcher(rawUrl)
        if (matcher.find()) {
            val rawVal = matcher.group(1) ?: return null
            return try {
                URLDecoder.decode(rawVal, StandardCharsets.UTF_8.name())
            } catch (_: Exception) {
                rawVal
            }
        }

        return null
    }
}
