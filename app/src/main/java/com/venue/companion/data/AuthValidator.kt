package com.venue.companion.data

data class AuthParseResult(
    val sessionId: String?,
    val serverId: String?,
    val isValid: Boolean,
    val errorMessage: String? = null,
    val isWeChatOAuthCallback: Boolean = false,
    val weChatCallback: ParsedAuthInput.WeChatCallback? = null,
    val diagnostics: String? = null
)

/**
 * Validates and normalizes authorization credentials.
 * Integrates [AuthorizationInputParser] to cleanly distinguish WeChat OAuth callbacks,
 * cookies, and raw session tokens.
 */
object AuthValidator {
    fun parseAndValidate(input: String?): AuthParseResult {
        return when (val parsed = AuthorizationInputParser.parse(input)) {
            is ParsedAuthInput.CookieCredentials -> {
                AuthParseResult(
                    sessionId = parsed.credentials.wechatSessId,
                    serverId = parsed.credentials.serverId,
                    isValid = true,
                    diagnostics = parsed.diagnostics
                )
            }
            is ParsedAuthInput.RawToken -> {
                AuthParseResult(
                    sessionId = parsed.credentials.wechatSessId,
                    serverId = parsed.credentials.serverId,
                    isValid = true,
                    diagnostics = parsed.diagnostics
                )
            }
            is ParsedAuthInput.WeChatCallback -> {
                AuthParseResult(
                    sessionId = null,
                    serverId = null,
                    isValid = true,
                    isWeChatOAuthCallback = true,
                    weChatCallback = parsed,
                    diagnostics = parsed.diagnostics
                )
            }
            is ParsedAuthInput.Invalid -> {
                AuthParseResult(
                    sessionId = null,
                    serverId = null,
                    isValid = false,
                    errorMessage = parsed.userFriendlyReason,
                    diagnostics = parsed.diagnostics
                )
            }
        }
    }
}
