package com.venue.companion.data

import java.util.regex.Pattern

data class AuthParseResult(
    val sessionId: String?,
    val serverId: String?,
    val isValid: Boolean,
    val errorMessage: String? = null
)

object AuthValidator {
    private const val MAX_INPUT_LENGTH = 4096
    private const val MIN_SESSION_LENGTH = 16
    private const val MAX_SESSION_LENGTH = 256

    private val SESSION_PATTERN = Pattern.compile("wechatSESS_ID=([^;\\s]+)")
    private val SERVER_PATTERN = Pattern.compile("SERVERID=([^;\\s]+)")
    private val URL_PARAM_PATTERN = Pattern.compile("[?&]t=([^&\\s]+)")
    private val SAFE_TOKEN_PATTERN = Pattern.compile("^[a-zA-Z0-9_.-]+$")

    fun parseAndValidate(input: String?): AuthParseResult {
        if (input.isNullOrBlank()) {
            return AuthParseResult(null, null, false, "输入内容不能为空")
        }

        // CRLF check to prevent HTTP header / cookie injection
        if (input.contains("\r") || input.contains("\n")) {
            return AuthParseResult(null, null, false, "输入内容包含非法换行字符")
        }

        if (input.length > MAX_INPUT_LENGTH) {
            return AuthParseResult(null, null, false, "输入内容超出最大长度限制")
        }

        val trimmed = input.trim()
        var extractedSession: String? = null
        var extractedServer: String? = null

        // 1. Check Cookie header format
        val sessionMatcher = SESSION_PATTERN.matcher(trimmed)
        if (sessionMatcher.find()) {
            extractedSession = sessionMatcher.group(1)
        }

        val serverMatcher = SERVER_PATTERN.matcher(trimmed)
        if (serverMatcher.find()) {
            extractedServer = serverMatcher.group(1)
        }

        // 2. Check URL query parameter format (?t=... or &t=...)
        if (extractedSession == null) {
            val urlMatcher = URL_PARAM_PATTERN.matcher(trimmed)
            if (urlMatcher.find()) {
                extractedSession = urlMatcher.group(1)
            }
        }

        // 3. Check direct raw token
        if (extractedSession == null && !trimmed.contains("http") && !trimmed.contains("=")) {
            if (SAFE_TOKEN_PATTERN.matcher(trimmed).matches() &&
                trimmed.length in MIN_SESSION_LENGTH..MAX_SESSION_LENGTH
            ) {
                extractedSession = trimmed
            }
        }

        val finalSession = extractedSession?.trim()
        if (finalSession.isNullOrBlank()) {
            return AuthParseResult(null, null, false, "未能识别有效授权凭证，请检查粘贴内容")
        }

        if (finalSession.length !in MIN_SESSION_LENGTH..MAX_SESSION_LENGTH ||
            !SAFE_TOKEN_PATTERN.matcher(finalSession).matches()
        ) {
            return AuthParseResult(null, null, false, "凭证格式不符合规范或包含非法字符")
        }

        val finalServer = extractedServer?.trim()?.takeIf { it.length in 1..256 && it.matches(Regex("[a-zA-Z0-9_.|:-]+")) }
        return AuthParseResult(finalSession, finalServer ?: "", true, null)
    }
}
