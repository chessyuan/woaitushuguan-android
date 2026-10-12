package com.venue.companion.data

import java.util.regex.Pattern

/**
 * Unified session credential model.
 * Guarantees that [wechatSessId] is strictly the raw token string (never prefixed with "wechatSESS_ID=").
 * Prevents recursive/duplicate "wechatSESS_ID=wechatSESS_ID=..." cookie headers.
 */
data class SessionCredentials(
    val wechatSessId: String,
    val serverId: String = ""
) {
    /**
     * The raw token used for the POST body "t" parameter in devices.html and sign.html.
     */
    val rawToken: String
        get() = wechatSessId

    /**
     * Clean, properly structured Cookie request header:
     * "wechatSESS_ID=<rawToken>" or "wechatSESS_ID=<rawToken>; SERVERID=<serverId>"
     */
    fun toCookieHeader(): String {
        return if (serverId.isNotBlank()) {
            "wechatSESS_ID=$wechatSessId; SERVERID=$serverId"
        } else {
            "wechatSESS_ID=$wechatSessId"
        }
    }

    val isValid: Boolean
        get() = wechatSessId.isNotBlank() &&
            wechatSessId.length in MIN_TOKEN_LEN..MAX_TOKEN_LEN &&
            SAFE_TOKEN_REGEX.matcher(wechatSessId).matches() &&
            (serverId.isBlank() || SAFE_SERVER_REGEX.matcher(serverId).matches())

    companion object {
        const val MIN_TOKEN_LEN = 16
        const val MAX_TOKEN_LEN = 512

        private val SAFE_TOKEN_REGEX = Pattern.compile("^[a-zA-Z0-9_.-]+$")
        // SERVERID in nginx / traceint frequently contains pipes, colons, dots, underscores, dashes
        private val SAFE_SERVER_REGEX = Pattern.compile("^[a-zA-Z0-9_.|:-]{1,256}$")

        /**
         * Safely normalizes arbitrary input into clean [SessionCredentials].
         * Strips any redundant "wechatSESS_ID=" or "t=" prefixes, extracts SERVERID if embedded,
         * and prevents accidental nested cookie string corruption.
         */
        fun fromRaw(sessionIdRaw: String?, serverIdRaw: String? = null): SessionCredentials {
            if (sessionIdRaw.isNullOrBlank()) {
                return SessionCredentials("", serverIdRaw?.trim().orEmpty())
            }

            var cleanSession = sessionIdRaw.trim()
            var cleanServer = serverIdRaw?.trim().orEmpty()

            // 1. If input is a multi-part Cookie string (e.g. "wechatSESS_ID=abc; SERVERID=123|456")
            if (cleanSession.contains("wechatSESS_ID=", ignoreCase = true) || cleanSession.contains(";")) {
                val parts = cleanSession.split(";")
                for (part in parts) {
                    val trimmedPart = part.trim()
                    if (trimmedPart.isEmpty() || !trimmedPart.contains("=")) continue
                    val key = trimmedPart.substringBefore("=").trim()
                    val value = trimmedPart.substringAfter("=").trim()

                    if (key.equals("wechatSESS_ID", ignoreCase = true)) {
                        // Recursively unwrap in case it was already doubly-wrapped: "wechatSESS_ID=wechatSESS_ID=..."
                        var unwrapped = value
                        while (unwrapped.startsWith("wechatSESS_ID=", ignoreCase = true)) {
                            unwrapped = unwrapped.substringAfter("=").trim()
                        }
                        cleanSession = unwrapped
                    } else if (key.equals("SERVERID", ignoreCase = true) && cleanServer.isBlank()) {
                        cleanServer = value
                    }
                }
            } else if (cleanSession.contains("t=")) {
                // If input was a URL query parameter or form body "t=..."
                cleanSession = cleanSession.substringAfter("t=").substringBefore("&").substringBefore(";").trim()
            }

            // Secondary safety check: strip any remaining leading "wechatSESS_ID=" prefix
            while (cleanSession.startsWith("wechatSESS_ID=", ignoreCase = true)) {
                cleanSession = cleanSession.substringAfter("=").trim()
            }

            return SessionCredentials(
                wechatSessId = cleanSession,
                serverId = cleanServer
            )
        }
    }
}
